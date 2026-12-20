package com.rhythmx.app.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.rhythmx.app.MainActivity
import com.rhythmx.app.R
import com.rhythmx.app.data.PreferencesStore
import com.rhythmx.app.data.RhythmXApi
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.model.TrackRanking
import com.rhythmx.app.model.VoiceCommandPlanner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground-capable Media3 library service providing background audio, lock-screen
 * controls, Now Bar / status bar pill notification integration, Google Assistant / Gemini /
 * Android Auto browsable catalog + voice search playback, and shared DSP spectrum + 8D audio.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {

  companion object {
    const val MEDIA_CHANNEL_ID = "rhythmx_media_playback_v2"
    const val EXTRA_OPEN_PLAYER = "rhythmx_open_player"
    val audioProcessor = SpectrumAnd8DAudioProcessor()
    val effectsController = RhythmAudioEffectsController()
    @Volatile private var activePlayerRef: ExoPlayer? = null
    @Volatile private var forceDisableSkipSilence: Boolean = false

    fun setSkipSilenceOverride(disable: Boolean, fallbackPref: Boolean) {
      forceDisableSkipSilence = disable
      activePlayerRef?.skipSilenceEnabled = if (disable) false else fallbackPref
    }

    fun applyPreferences(ctx: Context) {
      val prefs = com.rhythmx.app.data.PreferencesStore(ctx)
      val preset = ProgenitorReverbPreset.fromName(prefs.reverbPreset)
      audioProcessor.stereoWidth = if (prefs.stereoWidenerEnabled) 1.35f else 1.0f
      audioProcessor.reverbPreset = preset
      audioProcessor.reverbRoomSize = prefs.reverbRoomSize
      audioProcessor.reverbWetMix = prefs.reverbWetMix
      activePlayerRef?.let { player ->
        player.skipSilenceEnabled = if (forceDisableSkipSilence) false else prefs.skipSilenceEnabled
        effectsController.bindSession(
          audioSessionId = player.audioSessionId,
          eqEnabled = prefs.equalizerEnabled,
          bandGains10 = prefs.equalizerBandGains,
          // Bypass hardware PresetReverb when pure-Kotlin Schroeder stereo reverb handles it cleanly
          reverbPreset = ProgenitorReverbPreset.OFF,
          normalizationEnabled = prefs.audioNormalizationEnabled,
        )
      }
    }
  }

  private var mediaSession: MediaLibrarySession? = null
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val prefs by lazy { PreferencesStore(applicationContext) }
  private val api by lazy { RhythmXApi.sharedInstance(applicationContext) }

  override fun onCreate() {
    super.onCreate()

    // Ensure channel and notification provider are registered before creating MediaSession.
    ensurePlaybackNotificationChannel()
    setMediaNotificationProvider(RhythmXMediaNotificationProvider(this))
    setListener(object : MediaSessionService.Listener {
      override fun onForegroundServiceStartNotAllowedException() {
        // Gracefully ignore background foreground-start restrictions on Android 14+
      }
    })

    val renderersFactory = object : DefaultRenderersFactory(this) {
      override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
      ): AudioSink {
        return DefaultAudioSink.Builder(context)
          .setAudioProcessors(arrayOf(audioProcessor))
          .setEnableFloatOutput(enableFloatOutput)
          .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
          // Echo-Music deep AudioTrack PCM buffer (0.75s - 1.2s) preventing GC/scrolling underruns
          .setAudioTrackBufferSizeProvider(
            androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider.Builder()
              .setMinPcmBufferDurationUs(750_000)
              .setMaxPcmBufferDurationUs(1_200_000)
              .build(),
          )
          .build()
      }
    }

    // Echo-Music fast-start (150ms!) + deep rebuffer-proof LoadControl
    val lowLatencyLoadControl = DefaultLoadControl.Builder()
      .setBufferDurationsMs(180_000, 360_000, 150, 500)
      .setPrioritizeTimeOverSizeThresholds(true)
      .build()

    val httpDataSourceFactory = DefaultHttpDataSource.Factory()
      .setAllowCrossProtocolRedirects(true)
      .setConnectTimeoutMs(15_000)
      .setReadTimeoutMs(20_000)
      .setUserAgent("Mozilla/5.0 (Linux; Android 15; RhythmX) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36")
    val mediaSourceFactory = DefaultMediaSourceFactory(
      DefaultDataSource.Factory(this, httpDataSourceFactory),
    )

    val player = ExoPlayer.Builder(this, renderersFactory)
      .setMediaSourceFactory(mediaSourceFactory)
      .setLoadControl(lowLatencyLoadControl)
      .setAudioAttributes(
        AudioAttributes.Builder()
          .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
          .setUsage(C.USAGE_MEDIA)
          .build(),
        true,
      )
      .setHandleAudioBecomingNoisy(true)
      .setWakeMode(C.WAKE_MODE_NETWORK)
      .build()

    activePlayerRef = player
    player.addListener(object : Player.Listener {
      override fun onAudioSessionIdChanged(audioSessionId: Int) {
        applyPreferences(this@PlaybackService)
      }
    })
    applyPreferences(this)

    mediaSession = MediaLibrarySession.Builder(this, player, RhythmXLibraryCallback())
      .setSessionActivity(createSessionActivityPendingIntent())
      .setBitmapLoader(CacheBitmapLoader(DataSourceBitmapLoader(this)))
      .build()
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaSession

  private fun cachedLibrarySongs(): List<SongDto> = (
    prefs.loadDownloadedTracks() +
      prefs.loadCachedCatalog() +
      prefs.loadRecentTracks() +
      prefs.loadLocalTracks() +
      prefs.loadSavedArtistTracks()
    ).distinctBy { it.songKey }

  private fun songToLibraryItem(song: SongDto): MediaItem {
    val artist = song.resolvedArtist.ifBlank { "RhythmX" }
    val art = api.resolveUrl(song.imageUrl).takeIf { it.isNotBlank() }
    val metaBuilder = MediaMetadata.Builder()
      .setTitle(song.cleanTitle)
      .setDisplayTitle(song.cleanTitle)
      .setArtist(artist)
      .setSubtitle(artist)
      .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
      .setIsPlayable(true)
      .setIsBrowsable(false)
    if (art != null) metaBuilder.setArtworkUri(Uri.parse(art))
    val streamUrl = if (song.isLocal || song.id.startsWith("dl-")) song.url else api.resolveStreamUrl(song)
    return MediaItem.Builder()
      .setMediaId(song.songKey)
      .setUri(streamUrl)
      .setMediaMetadata(metaBuilder.build())
      .build()
  }

  private fun folderMediaItem(id: String, title: String): MediaItem {
    val meta = MediaMetadata.Builder()
      .setTitle(title)
      .setDisplayTitle(title)
      .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
      .setIsPlayable(false)
      .setIsBrowsable(true)
      .build()
    return MediaItem.Builder()
      .setMediaId(id)
      .setMediaMetadata(meta)
      .build()
  }

  private suspend fun searchSongsForAssistant(query: String): List<SongDto> {
    val cleanQuery = VoiceCommandPlanner.cleanSearchPhrase(query)
    val localPool = cachedLibrarySongs()
    val localMatches = if (cleanQuery.isBlank()) {
      localPool
    } else {
      localPool.filter {
        it.cleanTitle.contains(cleanQuery, ignoreCase = true) ||
          it.resolvedArtist.contains(cleanQuery, ignoreCase = true) ||
          (it.mood?.contains(cleanQuery, ignoreCase = true) == true)
      }
    }
    val remoteMatches = if (cleanQuery.isBlank()) {
      runCatching { api.fetchSongs() }.getOrDefault(emptyList())
    } else {
      runCatching { api.searchUnlimitedCatalog(query = cleanQuery, limit = 12) }.getOrDefault(emptyList())
    }
    return TrackRanking.rankAndDeduplicate(
      songs = localMatches + remoteMatches,
      rawQuery = cleanQuery,
      limit = 20,
    )
  }

  private inner class RhythmXLibraryCallback : MediaLibrarySession.Callback {
    override fun onConnect(
      session: MediaSession,
      controller: MediaSession.ControllerInfo,
    ): MediaSession.ConnectionResult {
      val pkg = controller.packageName
      val isTrusted =
        pkg == packageName ||
          pkg == "com.android.systemui" ||
          pkg.startsWith("com.google.android.projection") ||
          pkg.startsWith("com.google.android.googlequicksearchbox") ||
          pkg.startsWith("com.google.android.apps.gsa") ||
          pkg.startsWith("com.google.android.as") ||
          pkg.startsWith("com.samsung.") ||
          pkg.startsWith("com.amazon.dee.app") ||
          controller.isTrusted
      if (isTrusted) {
        return super.onConnect(session, controller)
      }
      val safePlayerCommands = Player.Commands.Builder()
        .addAll(
          Player.COMMAND_PLAY_PAUSE,
          Player.COMMAND_PREPARE,
          Player.COMMAND_STOP,
          Player.COMMAND_SEEK_TO_NEXT,
          Player.COMMAND_SEEK_TO_PREVIOUS,
          Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
          Player.COMMAND_GET_METADATA,
        )
        .build()
      return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
        .setAvailableSessionCommands(androidx.media3.session.SessionCommands.EMPTY)
        .setAvailablePlayerCommands(safePlayerCommands)
        .build()
    }

    override fun onGetLibraryRoot(
      session: MediaLibrarySession,
      browser: MediaSession.ControllerInfo,
      params: LibraryParams?,
    ): ListenableFuture<LibraryResult<MediaItem>> =
      Futures.immediateFuture(LibraryResult.ofItem(folderMediaItem("root", "RhythmX"), params))

    override fun onGetChildren(
      session: MediaLibrarySession,
      browser: MediaSession.ControllerInfo,
      parentId: String,
      page: Int,
      pageSize: Int,
      params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
      val safePageSize = pageSize.coerceIn(1, 50)
      val offset = (page.coerceAtLeast(0)) * safePageSize
      if (parentId == "root") {
        val folders = listOf(
          folderMediaItem("trending", "Trending & Hits"),
          folderMediaItem("liked", "Liked Songs"),
          folderMediaItem("recent", "Recently Played"),
          folderMediaItem("downloads", "Offline Downloads"),
          folderMediaItem("local", "Device Audio"),
        )
        val slice = folders.drop(offset).take(safePageSize)
        return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(slice), params))
      }

      val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
      serviceScope.launch {
        val songs = when (parentId) {
          "liked" -> {
            val likedIds = prefs.loadLikedIds()
            cachedLibrarySongs().filter { it.songKey in likedIds }
          }
          "recent" -> prefs.loadRecentTracks()
          "downloads" -> prefs.loadDownloadedTracks()
          "local" -> prefs.loadLocalTracks()
          else -> {
            val cached = prefs.loadCachedCatalog()
            cached.ifEmpty { runCatching { api.fetchSongs() }.getOrDefault(emptyList()) }
          }
        }
        val items = songs.drop(offset).take(safePageSize).map(::songToLibraryItem)
        future.set(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
      }
      return future
    }

    override fun onGetItem(
      session: MediaLibrarySession,
      browser: MediaSession.ControllerInfo,
      mediaId: String,
    ): ListenableFuture<LibraryResult<MediaItem>> {
      val hit = cachedLibrarySongs().firstOrNull { it.songKey == mediaId || it.id == mediaId }
      return if (hit != null) {
        Futures.immediateFuture(LibraryResult.ofItem(songToLibraryItem(hit), null))
      } else {
        Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
      }
    }

    override fun onSearch(
      session: MediaLibrarySession,
      browser: MediaSession.ControllerInfo,
      query: String,
      params: LibraryParams?,
    ): ListenableFuture<LibraryResult<Void>> {
      val future = SettableFuture.create<LibraryResult<Void>>()
      serviceScope.launch {
        val hits = searchSongsForAssistant(query)
        session.notifySearchResultChanged(browser, query, hits.size, params)
        future.set(LibraryResult.ofVoid())
      }
      return future
    }

    override fun onGetSearchResult(
      session: MediaLibrarySession,
      browser: MediaSession.ControllerInfo,
      query: String,
      page: Int,
      pageSize: Int,
      params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
      val safePageSize = pageSize.coerceIn(1, 50)
      val offset = (page.coerceAtLeast(0)) * safePageSize
      val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
      serviceScope.launch {
        val hits = searchSongsForAssistant(query).drop(offset).take(safePageSize).map(::songToLibraryItem)
        future.set(LibraryResult.ofItemList(ImmutableList.copyOf(hits), params))
      }
      return future
    }

    override fun onAddMediaItems(
      mediaSession: MediaSession,
      controller: MediaSession.ControllerInfo,
      mediaItems: List<MediaItem>,
    ): ListenableFuture<List<MediaItem>> {
      val allHaveUri = mediaItems.all { it.localConfiguration != null }
      if (allHaveUri) {
        return Futures.immediateFuture(mediaItems)
      }
      val future = SettableFuture.create<List<MediaItem>>()
      serviceScope.launch {
        val cached = cachedLibrarySongs()
        val resolved = mutableListOf<MediaItem>()
        for (item in mediaItems) {
          if (item.localConfiguration != null) {
            resolved += item
            continue
          }
          val byId = cached.firstOrNull { it.songKey == item.mediaId || it.id == item.mediaId }
          if (byId != null) {
            resolved += songToLibraryItem(byId)
            continue
          }
          val voiceQuery = item.requestMetadata.searchQuery
            ?.takeIf { it.isNotBlank() }
            ?: item.mediaMetadata.title?.toString()
            ?: item.mediaId
          if (voiceQuery.isNotBlank()) {
            val hits = searchSongsForAssistant(voiceQuery)
            if (hits.isNotEmpty()) {
              resolved.addAll(hits.take(10).map(::songToLibraryItem))
            }
          }
        }
        if (resolved.isEmpty() && cached.isNotEmpty()) {
          resolved.addAll(cached.take(10).map(::songToLibraryItem))
        }
        future.set(resolved)
      }
      return future
    }

    override fun onPlaybackResumption(
      mediaSession: MediaSession,
      controller: MediaSession.ControllerInfo,
    ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
      val queue = (prefs.loadRecentTracks() + prefs.loadCachedCatalog())
        .distinctBy { it.songKey }
        .take(15)
        .map(::songToLibraryItem)
      return Futures.immediateFuture(
        MediaSession.MediaItemsWithStartPosition(queue, 0, C.TIME_UNSET),
      )
    }
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    val player = mediaSession?.player
    if (player == null || !player.playWhenReady || player.playbackState == Player.STATE_ENDED) {
      stopSelf()
    }
  }

  override fun onDestroy() {
    serviceScope.cancel()
    activePlayerRef = null
    effectsController.release()
    mediaSession?.run {
      player.release()
      release()
      mediaSession = null
    }
    super.onDestroy()
  }

  private fun createSessionActivityPendingIntent(): PendingIntent {
    val intent = Intent(this, MainActivity::class.java).apply {
      action = Intent.ACTION_MAIN
      addCategory(Intent.CATEGORY_LAUNCHER)
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(EXTRA_OPEN_PLAYER, true)
    }
    return PendingIntent.getActivity(
      this,
      1001,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun ensurePlaybackNotificationChannel() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val nm = getSystemService(NotificationManager::class.java) ?: return
    val channel = NotificationChannel(
      MEDIA_CHANNEL_ID,
      getString(R.string.media_notification_channel_name),
      // IMPORTANCE_DEFAULT (with no sound/vibration) avoids OEM "silent/minimized" suppression
      // so One UI Now Bar, status bar pill, and lockscreen media cards always surface cleanly.
      NotificationManager.IMPORTANCE_DEFAULT,
    ).apply {
      description = "Active song controls in status bar, notification panel, and lock screen"
      setSound(null, null)
      enableVibration(false)
      enableLights(false)
      setShowBadge(false)
      lockscreenVisibility = Notification.VISIBILITY_PUBLIC
    }
    nm.createNotificationChannel(channel)
  }

  /**
   * Delegates standard MediaStyle notification building to Media3's DefaultMediaNotificationProvider
   * while applying a monochrome status-bar icon, public lockscreen visibility, transport category,
   * and ongoing flag during active playback.
   */
  private class RhythmXMediaNotificationProvider(
    context: Context,
  ) : MediaNotification.Provider {

    private val delegate = DefaultMediaNotificationProvider.Builder(context)
      .setChannelId(MEDIA_CHANNEL_ID)
      .setChannelName(R.string.media_notification_channel_name)
      .build()
      .apply {
        setSmallIcon(R.drawable.ic_notification_rhythmx)
      }

    override fun createNotification(
      mediaSession: MediaSession,
      customLayout: ImmutableList<CommandButton>,
      actionFactory: MediaNotification.ActionFactory,
      onNotificationChangedCallback: MediaNotification.Provider.Callback,
    ): MediaNotification {
      val wrappedCallback = MediaNotification.Provider.Callback { updated ->
        enrichNotification(mediaSession, updated.notification)
        onNotificationChangedCallback.onNotificationChanged(updated)
      }
      val notification = delegate.createNotification(
        mediaSession,
        customLayout,
        actionFactory,
        wrappedCallback,
      )
      enrichNotification(mediaSession, notification.notification)
      return notification
    }

    override fun handleCustomCommand(
      session: MediaSession,
      action: String,
      extras: Bundle,
    ): Boolean = delegate.handleCustomCommand(session, action, extras)

    private fun enrichNotification(mediaSession: MediaSession, notification: Notification) {
      notification.category = Notification.CATEGORY_TRANSPORT
      notification.visibility = Notification.VISIBILITY_PUBLIC
      notification.flags = notification.flags or Notification.FLAG_ONLY_ALERT_ONCE
      val player = mediaSession.player
      val isPlayingOrBuffering = player.playWhenReady &&
        (player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING)
      if (isPlayingOrBuffering) {
        notification.flags = notification.flags or Notification.FLAG_ONGOING_EVENT
      }
    }
  }
}
