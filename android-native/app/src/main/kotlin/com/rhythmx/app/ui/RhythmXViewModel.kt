package com.rhythmx.app.ui

import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.rhythmx.app.audio.PlaybackService
import com.rhythmx.app.data.AuthManager
import com.rhythmx.app.data.AuthUserSnapshot
import com.rhythmx.app.data.PreferencesStore
import com.rhythmx.app.data.PusherSyncClient
import com.rhythmx.app.data.RhythmXApi
import com.rhythmx.app.data.StreamingQuality
import com.rhythmx.app.model.AppTab
import com.rhythmx.app.model.ChatMessageItem
import com.rhythmx.app.model.DynamicPaletteMode
import com.rhythmx.app.model.FloatingReaction
import com.rhythmx.app.model.HomeCategory
import com.rhythmx.app.model.LibraryFilter
import com.rhythmx.app.model.LyricLine
import com.rhythmx.app.model.PartySyncEvent
import com.rhythmx.app.model.PlayerViewMode
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.model.TrackInsights
import com.rhythmx.app.model.VisualizerTheme
import com.rhythmx.app.ui.theme.DynamicThemeColors
import com.rhythmx.app.ui.theme.deriveSeededRgb
import com.rhythmx.app.ui.theme.extractDominantRgb
import com.rhythmx.app.ui.theme.generateDynamicThemeColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

data class PlaybackSlice(
  val currentSong: SongDto? = null,
  val queue: List<SongDto> = emptyList(),
  val isPlaying: Boolean = false,
  val isBuffering: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val shuffleEnabled: Boolean = false,
  val repeatMode: Int = Player.REPEAT_MODE_OFF,
  val playbackSpeed: Float = 1f,
  val isMuted: Boolean = false,
  val is8DEnabled: Boolean = false,
  val sleepRemainingSec: Int = 0,
  val isPlayerExpanded: Boolean = false,
  val playerViewMode: PlayerViewMode = PlayerViewMode.VISUALIZER,
  val isMiniDismissed: Boolean = false,
)

data class CatalogSlice(
  val songs: List<SongDto> = emptyList(),
  val localSongs: List<SongDto> = emptyList(),
  val recentSongs: List<SongDto> = emptyList(),
  val likedIds: Set<String> = emptySet(),
  val likeCounts: Map<String, Int> = emptyMap(),
  val followedArtists: Set<String> = emptySet(),
  val recentSearches: List<String> = emptyList(),
  val activeTab: AppTab = AppTab.HOME,
  val homeCategory: HomeCategory = HomeCategory.ALL,
  val libraryFilter: LibraryFilter = LibraryFilter.ALL,
  val isLoading: Boolean = true,
  val catalogError: String? = null,
  val isOnline: Boolean = true,
  val paletteMode: DynamicPaletteMode = DynamicPaletteMode.EXPRESSIVE,
  val visualizerTheme: VisualizerTheme = VisualizerTheme.NEON,
  val streamingQuality: StreamingQuality = StreamingQuality.HIGH,
  val crossfadeSeconds: Int = 0,
  val autoShowLyrics: Boolean = false,
)

data class LyricsInsightsSlice(
  val lyrics: List<LyricLine> = emptyList(),
  val isSynced: Boolean = false,
  val isLoadingLyrics: Boolean = false,
  val activeLyricIndex: Int = -1,
  val insights: TrackInsights? = null,
  val isLoadingInsights: Boolean = false,
)

data class PartySlice(
  val roomId: String? = null,
  val hostKey: String? = null,
  val isHost: Boolean = false,
  val isConnected: Boolean = false,
  val syncOffsetMs: Int = 0,
  val chatMessages: List<ChatMessageItem> = emptyList(),
  val reactions: List<FloatingReaction> = emptyList(),
  val statusMessage: String? = null,
)

data class StudioUploadSlice(
  val isUploading: Boolean = false,
  val progress: Float = 0f,
  val stage: String = "",
)

data class AppModalsSlice(
  val showPartySheet: Boolean = false,
  val showAuthSheet: Boolean = false,
  val showSettingsSheet: Boolean = false,
  val showSupportSheet: Boolean = false,
  val showQueueSheet: Boolean = false,
  val showControlsSheet: Boolean = false,
  val showSleepSheet: Boolean = false,
  val editingSong: SongDto? = null,
  val deletingSong: SongDto? = null,
)

class RhythmXViewModel(application: Application) : AndroidViewModel(application) {
  val api = RhythmXApi(application)
  val prefs = PreferencesStore(application)
  val authManager = AuthManager(application)

  private val _playback = MutableStateFlow(PlaybackSlice())
  val playback: StateFlow<PlaybackSlice> = _playback.asStateFlow()

  private val initialCachedSongs = prefs.loadCachedCatalog()

  private val _catalog = MutableStateFlow(
    CatalogSlice(
      songs = initialCachedSongs,
      localSongs = prefs.loadLocalTracks(),
      recentSongs = prefs.loadRecentTracks(),
      likedIds = prefs.loadLikedIds(),
      followedArtists = prefs.loadFollowedArtists(),
      recentSearches = prefs.loadRecentSearches(),
      isLoading = initialCachedSongs.isEmpty(),
      paletteMode = prefs.paletteMode,
      visualizerTheme = prefs.visualizerTheme,
      streamingQuality = prefs.streamingQuality,
      crossfadeSeconds = prefs.crossfadeSeconds,
      autoShowLyrics = prefs.autoShowLyrics,
      isOnline = checkNetworkOnline(application),
    ),
  )
  val catalog: StateFlow<CatalogSlice> = _catalog.asStateFlow()

  private val _lyricsInsights = MutableStateFlow(LyricsInsightsSlice())
  val lyricsInsights: StateFlow<LyricsInsightsSlice> = _lyricsInsights.asStateFlow()

  private val _party = MutableStateFlow(PartySlice())
  val party: StateFlow<PartySlice> = _party.asStateFlow()

  private val _upload = MutableStateFlow(StudioUploadSlice())
  val upload: StateFlow<StudioUploadSlice> = _upload.asStateFlow()

  private val _modals = MutableStateFlow(AppModalsSlice())
  val modals: StateFlow<AppModalsSlice> = _modals.asStateFlow()

  private val _authUser = MutableStateFlow<AuthUserSnapshot?>(authManager.currentSnapshot())
  val authUser: StateFlow<AuthUserSnapshot?> = _authUser.asStateFlow()

  private val _dynamicTheme = MutableStateFlow(
    generateDynamicThemeColors(deriveSeededRgb("RhythmX"), prefs.paletteMode),
  )
  val dynamicTheme: StateFlow<DynamicThemeColors> = _dynamicTheme.asStateFlow()

  private val _toast = MutableStateFlow<String?>(null)
  val toast: StateFlow<String?> = _toast.asStateFlow()

  private var controllerFuture: ListenableFuture<MediaController>? = null
  private var controller: MediaController? = null
  private var progressTickerJob: Job? = null
  private var sleepTimerJob: Job? = null
  private var partyHeartbeatJob: Job? = null
  private var toastJob: Job? = null
  private var connectivityCallback: ConnectivityManager.NetworkCallback? = null

  private val pusherClient = PusherSyncClient(
    api = api,
    onSyncReceived = { event -> handleRemotePartySync(event) },
    onReactionReceived = { emoji -> spawnFloatingReaction(emoji) },
    onChatReceived = { msg -> _party.update { it.copy(chatMessages = (it.chatMessages + msg).takeLast(60)) } },
    onPartyEnded = {
      leavePartyInternal()
      showToast("Host ended the listening party.")
    },
    onConnectionState = { connected, status ->
      _party.update { it.copy(isConnected = connected, statusMessage = status) }
    },
  )

  private val playerListener = object : Player.Listener {
    override fun onIsPlayingChanged(isPlaying: Boolean) {
      _playback.update { it.copy(isPlaying = isPlaying) }
      if (_party.value.isHost) pushHostSyncSnapshot()
    }

    override fun onPlaybackStateChanged(state: Int) {
      _playback.update { it.copy(isBuffering = state == Player.STATE_BUFFERING) }
      if (state == Player.STATE_READY) {
        val dur = controller?.duration?.takeIf { it > 0L } ?: 0L
        _playback.update { it.copy(durationMs = dur) }
      }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
      val mediaId = mediaItem?.mediaId ?: return
      val matched = findSongByKey(mediaId) ?: return
      onActiveSongUpdated(matched)
      if (_party.value.isHost && reason != Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) {
        pushHostSyncSnapshot()
      }
    }

    override fun onPlayerError(error: PlaybackException) {
      _playback.update { it.copy(isBuffering = false, isPlaying = false) }
      showToast("Playback error: ${error.errorCodeName}")
    }
  }

  init {
    observeAuth()
    observeConnectivity()
    connectMediaController()
    refreshCatalog()
    startProgressTicker()
  }

  private fun observeAuth() {
    viewModelScope.launch {
      authManager.currentUserFlow.collect { user ->
        _authUser.value = user
        syncLikesFromServer()
      }
    }
  }

  private fun observeConnectivity() {
    val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      ?: return
    val callback = object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        _catalog.update { it.copy(isOnline = true) }
        if (_catalog.value.songs.isEmpty()) refreshCatalog()
      }

      override fun onLost(network: Network) {
        val stillOnline = checkNetworkOnline(getApplication())
        _catalog.update { it.copy(isOnline = stillOnline) }
      }
    }
    connectivityCallback = callback
    runCatching { cm.registerDefaultNetworkCallback(callback) }
  }

  private fun connectMediaController() {
    val app = getApplication<Application>()
    val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
    val future = MediaController.Builder(app, token).buildAsync()
    controllerFuture = future
    future.addListener(
      {
        runCatching { future.get() }.onSuccess { mc ->
          controller = mc
          mc.addListener(playerListener)
          mc.repeatMode = _playback.value.repeatMode
          mc.shuffleModeEnabled = _playback.value.shuffleEnabled
        }
      },
      ContextCompat.getMainExecutor(app),
    )
  }

  fun refreshCatalog() {
    viewModelScope.launch {
      if (_catalog.value.songs.isEmpty()) {
        _catalog.update { it.copy(isLoading = true, catalogError = null) }
      }
      val startedAt = System.currentTimeMillis()
      val loaded = runCatching {
        api.fetchSongsIncremental { batch ->
          _catalog.update { state ->
            state.copy(
              songs = batch,
              isLoading = false,
              catalogError = null,
            )
          }
        }
      }.onFailure { err ->
        _catalog.update { state ->
          state.copy(
            isLoading = false,
            catalogError = if (state.songs.isEmpty()) (err.message ?: "Unable to connect to RhythmX catalog.") else null,
          )
        }
      }.getOrElse { emptyList() }

      syncLikesFromServer()
      val elapsed = System.currentTimeMillis() - startedAt
      if (loaded.isNotEmpty() && elapsed < 320L) delay(320L - elapsed)
      if (loaded.isNotEmpty()) {
        prefs.saveCachedCatalog(loaded)
        _catalog.update { state ->
          state.copy(
            songs = loaded,
            isLoading = false,
            catalogError = null,
          )
        }
      } else {
        _catalog.update { it.copy(isLoading = false) }
      }
    }
  }

  private suspend fun syncLikesFromServer() {
    val token = authManager.getIdToken()
    val res = runCatching { api.fetchLikes(prefs.guestId, token) }.getOrNull() ?: return
    val merged = res.likedIds.toSet()
    prefs.saveLikedIds(merged)
    _catalog.update { it.copy(likedIds = merged, likeCounts = res.counts) }
  }

  /**
   * Starts playing `song` within `queueContext` via Media3 Playlist + rich MediaMetadata so
   * background service, lockscreen notification, and auto-next transition seamlessly.
   */
  fun playSong(
    song: SongDto,
    queueContext: List<SongDto> = allKnownSongs(),
    openExpanded: Boolean = true,
  ) {
    val list = queueContext.ifEmpty { listOf(song) }.distinctBy { it.songKey }
    val targetIdx = list.indexOfFirst { it.songKey == song.songKey }.coerceAtLeast(0)
    val mc = controller
    if (mc != null) {
      val mediaItems = list.map { it.toMediaItem() }
      mc.setMediaItems(mediaItems, targetIdx, 0L)
      mc.prepare()
      mc.setPlaybackSpeed(_playback.value.playbackSpeed)
      mc.volume = if (_playback.value.isMuted) 0f else 1f
      mc.play()
    }

    onActiveSongUpdated(song)
    _playback.update {
      it.copy(
        currentSong = song,
        queue = list,
        isMiniDismissed = false,
        isPlayerExpanded = if (openExpanded) true else it.isPlayerExpanded,
        playerViewMode = if (openExpanded && _catalog.value.autoShowLyrics) {
          PlayerViewMode.LYRICS
        } else {
          it.playerViewMode
        },
      )
    }

    if (_party.value.isHost) {
      viewModelScope.launch {
        runCatching {
          api.updatePartyRoom(
            roomId = _party.value.roomId ?: return@launch,
            hostKey = _party.value.hostKey ?: return@launch,
            song = song,
            currentTime = 0.0,
            isPlaying = true,
          )
        }
        pusherClient.sendClientSync(PartySyncEvent(song = song, currentTime = 0.0, isPlaying = true))
      }
    }
  }

  private fun onActiveSongUpdated(song: SongDto) {
    _playback.update { it.copy(currentSong = song) }
    val updatedRecent = (listOf(song) + _catalog.value.recentSongs.filterNot { it.songKey == song.songKey }).take(24)
    prefs.saveRecentTracks(updatedRecent)
    _catalog.update { it.copy(recentSongs = updatedRecent) }

    updateDynamicThemeForSong(song)
    loadLyricsForSong(song)
    loadInsightsForSong(song)
  }

  private fun updateDynamicThemeForSong(song: SongDto) {
    viewModelScope.launch {
      val art = api.resolveUrl(song.imageUrl).takeIf { it.isNotBlank() }
        ?: api.lookupArtworkCached(song.cleanTitle)
      val rgb = extractDominantRgb(getApplication(), art, song.cleanTitle)
      _dynamicTheme.value = generateDynamicThemeColors(rgb, _catalog.value.paletteMode)
    }
  }

  private fun loadLyricsForSong(song: SongDto) {
    viewModelScope.launch {
      _lyricsInsights.update {
        it.copy(lyrics = emptyList(), isSynced = false, isLoadingLyrics = true, activeLyricIndex = -1)
      }
      val result = api.fetchLyrics(song)
      if (_playback.value.currentSong?.songKey == song.songKey) {
        _lyricsInsights.update {
          it.copy(
            lyrics = result.lines,
            isSynced = result.isSynced,
            isLoadingLyrics = false,
            activeLyricIndex = computeActiveLyricIndex(result.lines, result.isSynced, _playback.value.positionMs),
          )
        }
      }
    }
  }

  private fun loadInsightsForSong(song: SongDto) {
    viewModelScope.launch {
      _lyricsInsights.update { it.copy(insights = null, isLoadingInsights = true) }
      val info = api.fetchTrackInsights(song)
      if (_playback.value.currentSong?.songKey == song.songKey) {
        _lyricsInsights.update { it.copy(insights = info, isLoadingInsights = false) }
      }
    }
  }

  fun togglePlayPause() {
    val mc = controller ?: return
    if (mc.isPlaying) mc.pause() else mc.play()
  }

  fun seekToMs(positionMs: Long) {
    val mc = controller ?: return
    mc.seekTo(positionMs.coerceAtLeast(0L))
    _playback.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    if (_party.value.isHost) pushHostSyncSnapshot()
  }

  fun skipNext() {
    val mc = controller ?: return
    if (mc.hasNextMediaItem()) {
      mc.seekToNextMediaItem()
      mc.play()
    }
  }

  fun skipPrevious() {
    val mc = controller ?: return
    if (mc.currentPosition > 3500L) {
      mc.seekTo(0L)
    } else if (mc.hasPreviousMediaItem()) {
      mc.seekToPreviousMediaItem()
      mc.play()
    }
  }

  fun toggleShuffle() {
    val next = !_playback.value.shuffleEnabled
    controller?.shuffleModeEnabled = next
    _playback.update { it.copy(shuffleEnabled = next) }
  }

  fun cycleRepeatMode() {
    val next = when (_playback.value.repeatMode) {
      Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
      Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
      else -> Player.REPEAT_MODE_OFF
    }
    controller?.repeatMode = next
    _playback.update { it.copy(repeatMode = next) }
  }

  fun toggle8DMode() {
    val next = !_playback.value.is8DEnabled
    PlaybackService.audioProcessor.is8DEnabled = next
    _playback.update { it.copy(is8DEnabled = next) }
    showToast(if (next) "8D Spatial Orbit Enabled" else "Stereo Standard Restored")
  }

  fun setPlaybackSpeed(speed: Float) {
    val safe = speed.coerceIn(0.5f, 2.0f)
    controller?.setPlaybackSpeed(safe)
    _playback.update { it.copy(playbackSpeed = safe) }
  }

  fun cyclePlaybackSpeed() {
    val speeds = listOf(1.0f, 1.25f, 1.5f, 0.75f)
    val idx = speeds.indexOf(_playback.value.playbackSpeed)
    val next = speeds[(idx + 1) % speeds.size]
    setPlaybackSpeed(next)
  }

  fun toggleMute() {
    val next = !_playback.value.isMuted
    controller?.volume = if (next) 0f else 1f
    _playback.update { it.copy(isMuted = next) }
  }

  fun addToQueue(song: SongDto) {
    val mc = controller
    val currentQueue = _playback.value.queue
    if (currentQueue.any { it.songKey == song.songKey }) {
      showToast("\"${song.cleanTitle}\" is already in queue")
      return
    }
    mc?.addMediaItem(song.toMediaItem())
    _playback.update { it.copy(queue = currentQueue + song) }
    showToast("Added \"${song.cleanTitle}\" to queue")
  }

  fun clearQueue() {
    val current = _playback.value.currentSong ?: return
    val mc = controller
    if (mc != null && mc.mediaItemCount > 1) {
      val curIdx = mc.currentMediaItemIndex
      for (i in mc.mediaItemCount - 1 downTo 0) {
        if (i != curIdx) mc.removeMediaItem(i)
      }
    }
    _playback.update { it.copy(queue = listOf(current)) }
    showToast("Cleared upcoming queue")
  }

  fun setSleepTimerMinutes(minutes: Int) {
    sleepTimerJob?.cancel()
    if (minutes <= 0) {
      _playback.update { it.copy(sleepRemainingSec = 0) }
      showToast("Sleep timer cleared")
      return
    }
    _playback.update { it.copy(sleepRemainingSec = minutes * 60) }
    showToast("Sleep timer set for $minutes min")
    sleepTimerJob = viewModelScope.launch {
      while (_playback.value.sleepRemainingSec > 0 && isActive) {
        delay(1000L)
        val rem = (_playback.value.sleepRemainingSec - 1).coerceAtLeast(0)
        _playback.update { it.copy(sleepRemainingSec = rem) }
        if (rem == 0) {
          controller?.pause()
          showToast("Sleep timer paused playback")
        }
      }
    }
  }

  fun expandPlayer() {
    if (_playback.value.currentSong != null) {
      _playback.update {
        it.copy(
          isPlayerExpanded = true,
          isMiniDismissed = false,
          playerViewMode = if (_catalog.value.autoShowLyrics) PlayerViewMode.LYRICS else it.playerViewMode,
        )
      }
    }
  }

  fun collapsePlayer() {
    _playback.update { it.copy(isPlayerExpanded = false) }
  }

  fun dismissMiniPlayer() {
    controller?.pause()
    _playback.update { it.copy(isMiniDismissed = true, isPlayerExpanded = false) }
  }

  fun setPlayerViewMode(mode: PlayerViewMode) {
    _playback.update { it.copy(playerViewMode = mode) }
  }

  fun selectTab(tab: AppTab) {
    _catalog.update { it.copy(activeTab = tab) }
  }

  fun selectHomeCategory(category: HomeCategory) {
    _catalog.update { it.copy(homeCategory = category) }
  }

  fun selectLibraryFilter(filter: LibraryFilter) {
    _catalog.update { it.copy(libraryFilter = filter) }
  }

  fun toggleLike(song: SongDto) {
    val key = song.songKey
    val wasLiked = _catalog.value.likedIds.contains(key)
    val nextLiked = !wasLiked
    val optimisticIds = if (nextLiked) _catalog.value.likedIds + key else _catalog.value.likedIds - key
    val currentCount = _catalog.value.likeCounts[key] ?: song.likesCount
    val optimisticCounts = _catalog.value.likeCounts + (key to (currentCount + if (nextLiked) 1 else -1).coerceAtLeast(0))

    prefs.saveLikedIds(optimisticIds)
    _catalog.update { it.copy(likedIds = optimisticIds, likeCounts = optimisticCounts) }

    if (song.isLocal) return
    viewModelScope.launch {
      val token = authManager.getIdToken()
      runCatching { api.toggleLike(key, nextLiked, prefs.guestId, token) }.onSuccess { res ->
        _catalog.update {
          it.copy(likeCounts = it.likeCounts + (key to res.likesCount))
        }
      }
    }
  }

  fun toggleFollowArtist(artistName: String) {
    val clean = artistName.trim()
    if (clean.isBlank()) return
    val current = _catalog.value.followedArtists
    val next = if (clean in current) current - clean else current + clean
    prefs.saveFollowedArtists(next)
    _catalog.update { it.copy(followedArtists = next) }
  }

  fun recordRecentSearch(query: String) {
    val clean = query.trim()
    if (clean.isBlank()) return
    val next = (listOf(clean) + _catalog.value.recentSearches.filterNot { it.equals(clean, true) }).take(8)
    prefs.saveRecentSearches(next)
    _catalog.update { it.copy(recentSearches = next) }
  }

  fun removeRecentSearch(query: String) {
    val next = _catalog.value.recentSearches.filterNot { it == query }
    prefs.saveRecentSearches(next)
    _catalog.update { it.copy(recentSearches = next) }
  }

  fun clearRecentSearches() {
    prefs.saveRecentSearches(emptyList())
    _catalog.update { it.copy(recentSearches = emptyList()) }
  }

  fun importLocalAudioUris(uris: List<Uri>) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      showToast("Reading local track metadata...")
      val extracted = api.extractLocalTracksFromUris(uris)
      if (extracted.isEmpty()) {
        showToast("Could not read selected audio files")
        return@launch
      }
      val merged = (extracted + _catalog.value.localSongs).distinctBy { it.url }
      prefs.saveLocalTracks(merged)
      _catalog.update { it.copy(localSongs = merged, libraryFilter = LibraryFilter.LOCAL) }
      showToast("Imported ${extracted.size} offline track(s)")
    }
  }

  fun downloadTrack(song: SongDto) {
    if (song.isLocal) {
      showToast("Track is already stored locally on device")
      return
    }
    if (api.enqueueSystemDownload(song)) {
      showToast("Downloading to Downloads/RhythmX...")
    } else {
      showToast("Unable to start system download")
    }
  }

  fun shareSong(activity: Activity, song: SongDto) {
    val shareLink = "${api.baseUrl}/player?song=${Uri.encode(song.songKey)}"
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, "${song.cleanTitle} — RhythmX")
      putExtra(
        Intent.EXTRA_TEXT,
        "Listen to \"${song.cleanTitle}\" by ${song.resolvedArtist} on RhythmX:\n$shareLink",
      )
    }
    activity.startActivity(Intent.createChooser(intent, "Share Track"))
  }

  fun publishSongToCloud(
    title: String,
    artist: String,
    language: String,
    mood: String,
    audioUri: Uri,
    coverUri: Uri?,
    durationSec: Double,
    onSuccess: () -> Unit,
  ) {
    viewModelScope.launch {
      val token = authManager.getIdToken(forceRefresh = true)
      if (token.isNullOrBlank()) {
        _modals.update { it.copy(showAuthSheet = true) }
        showToast("Please sign in first to publish tracks")
        return@launch
      }
      _upload.value = StudioUploadSlice(isUploading = true, progress = 0.04f, stage = "Uploading audio...")
      runCatching {
        val audioUrl = api.uploadToCloudinary(
          uri = audioUri,
          resourceType = "video",
          fallbackName = "track.mp3",
          onProgress = { p ->
            _upload.value = StudioUploadSlice(
              isUploading = true,
              progress = 0.05f + p * 0.65f,
              stage = "Uploading audio ${(p * 100).toInt()}%",
            )
          },
        )
        val imageUrl = if (coverUri != null) {
          _upload.value = StudioUploadSlice(isUploading = true, progress = 0.74f, stage = "Uploading artwork...")
          api.uploadToCloudinary(
            uri = coverUri,
            resourceType = "image",
            fallbackName = "cover.jpg",
            onProgress = { p ->
              _upload.value = StudioUploadSlice(
                isUploading = true,
                progress = 0.74f + p * 0.16f,
                stage = "Uploading artwork ${(p * 100).toInt()}%",
              )
            },
          )
        } else {
          null
        }
        _upload.value = StudioUploadSlice(isUploading = true, progress = 0.94f, stage = "Saving to RhythmX catalog...")
        val created = api.createSong(
          token = token,
          title = title,
          artist = artist,
          language = language,
          mood = mood,
          url = audioUrl,
          imageUrl = imageUrl,
          duration = durationSec,
        )
        if (created != null) {
          _catalog.update { it.copy(songs = listOf(created) + it.songs) }
        } else {
          refreshCatalog()
        }
      }.onSuccess {
        _upload.value = StudioUploadSlice()
        showToast("Published \"$title\" to RhythmX!")
        onSuccess()
      }.onFailure { err ->
        _upload.value = StudioUploadSlice()
        showToast(err.message ?: "Upload failed")
      }
    }
  }

  fun saveEditedSong(
    song: SongDto,
    title: String,
    artist: String,
    language: String,
    mood: String,
    imageUrl: String?,
  ) {
    viewModelScope.launch {
      val token = authManager.getIdToken(forceRefresh = true) ?: return@launch
      runCatching {
        api.updateSong(token, song.id, title, artist, language, mood, imageUrl)
      }.onSuccess { updated ->
        val nextItem = updated ?: song.copy(
          title = title.trim(),
          artist = artist.trim(),
          language = language.trim(),
          mood = mood.trim(),
          imageUrl = imageUrl?.takeIf { it.isNotBlank() } ?: song.imageUrl,
        )
        _catalog.update { state ->
          state.copy(songs = state.songs.map { if (it.id == song.id) nextItem else it })
        }
        if (_playback.value.currentSong?.id == song.id) {
          onActiveSongUpdated(nextItem)
        }
        _modals.update { it.copy(editingSong = null) }
        showToast("Updated track metadata")
      }.onFailure { err ->
        showToast(err.message ?: "Failed to update track")
      }
    }
  }

  fun confirmDeleteSong(song: SongDto) {
    viewModelScope.launch {
      if (song.isLocal) {
        val next = _catalog.value.localSongs.filterNot { it.songKey == song.songKey }
        prefs.saveLocalTracks(next)
        _catalog.update { it.copy(localSongs = next) }
        _modals.update { it.copy(deletingSong = null) }
        showToast("Removed from Offline Studio")
        return@launch
      }
      val token = authManager.getIdToken(forceRefresh = true) ?: return@launch
      runCatching { api.deleteSong(token, song.id) }.onSuccess {
        _catalog.update { state -> state.copy(songs = state.songs.filterNot { it.id == song.id }) }
        _modals.update { it.copy(deletingSong = null) }
        showToast("Track deleted")
      }.onFailure { err ->
        showToast(err.message ?: "Could not delete track")
      }
    }
  }

  // ---- Party Sync ----

  fun createPartySession() {
    val active = _playback.value.currentSong ?: _catalog.value.songs.firstOrNull()
    if (active == null) {
      showToast("Play a song first to host a Party")
      return
    }
    if (_playback.value.currentSong == null) {
      playSong(active, _catalog.value.songs, openExpanded = false)
    }
    viewModelScope.launch {
      runCatching {
        api.createPartyRoom(
          song = active,
          currentTime = _playback.value.positionMs / 1000.0,
          isPlaying = _playback.value.isPlaying,
        )
      }.onSuccess { room ->
        _party.value = PartySlice(
          roomId = room.id,
          hostKey = room.hostKey,
          isHost = true,
          statusMessage = "Connecting live room...",
        )
        pusherClient.connect(room.id)
        startPartyHeartbeat()
        showToast("Party created! Share code ${room.id.takeLast(6).uppercase()}")
      }.onFailure { err ->
        showToast(err.message ?: "Failed to create party")
      }
    }
  }

  fun joinPartyByInput(rawInput: String) {
    val roomId = extractPartyId(rawInput)
    if (roomId == null) {
      showToast("Enter a valid Party ID or link")
      return
    }
    viewModelScope.launch {
      runCatching { api.fetchPartyRoom(roomId) }.onSuccess { room ->
        _party.value = PartySlice(
          roomId = room.id,
          isHost = false,
          statusMessage = "Joining live room...",
        )
        pusherClient.connect(room.id)
        room.song?.let { partySong ->
          val driftSec = if (room.isPlaying && room.updatedAt > 0L) {
            ((room.serverTime - room.updatedAt).coerceAtLeast(0L)) / 1000.0
          } else {
            0.0
          }
          playSong(partySong, allKnownSongs(), openExpanded = false)
          val seekMs = ((room.currentTime + driftSec) * 1000.0).toLong().coerceAtLeast(0L)
          delay(250L)
          seekToMs(seekMs)
          if (!room.isPlaying) controller?.pause()
        }
        showToast("Joined Listening Party")
      }.onFailure { err ->
        showToast(err.message ?: "Party room not found")
      }
    }
  }

  fun leaveOrEndParty() {
    val current = _party.value
    viewModelScope.launch {
      if (current.isHost && current.roomId != null && current.hostKey != null) {
        runCatching { api.endPartyRoom(current.roomId, current.hostKey) }
      }
      leavePartyInternal()
      showToast("Left Listening Party")
    }
  }

  private fun leavePartyInternal() {
    partyHeartbeatJob?.cancel()
    pusherClient.disconnect()
    _party.value = PartySlice()
  }

  fun sendPartyReaction(emoji: String) {
    spawnFloatingReaction(emoji)
    pusherClient.sendReaction(emoji)
  }

  fun sendPartyChat(text: String) {
    val clean = text.trim()
    if (clean.isBlank()) return
    val author = _authUser.value?.displayName ?: "You"
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    val localMsg = ChatMessageItem(
      id = UUID.randomUUID().toString(),
      sender = "user",
      author = author,
      text = clean,
      time = time,
    )
    _party.update { it.copy(chatMessages = (it.chatMessages + localMsg).takeLast(60)) }
    pusherClient.sendChat(author, clean)
  }

  fun adjustPartySyncOffset(deltaMs: Int) {
    _party.update { it.copy(syncOffsetMs = (it.syncOffsetMs + deltaMs).coerceIn(-3000, 3000)) }
  }

  private fun startPartyHeartbeat() {
    partyHeartbeatJob?.cancel()
    partyHeartbeatJob = viewModelScope.launch {
      while (isActive && _party.value.isHost) {
        delay(5000L)
        if (_playback.value.isPlaying) pushHostSyncSnapshot()
      }
    }
  }

  private fun pushHostSyncSnapshot() {
    val p = _party.value
    if (!p.isHost || p.roomId == null) return
    val snap = _playback.value
    val event = PartySyncEvent(
      song = snap.currentSong,
      currentTime = snap.positionMs / 1000.0,
      isPlaying = snap.isPlaying,
      updatedAt = System.currentTimeMillis(),
      serverTime = System.currentTimeMillis(),
    )
    pusherClient.sendClientSync(event)
  }

  private fun handleRemotePartySync(event: PartySyncEvent) {
    if (_party.value.isHost) return
    viewModelScope.launch {
      val incomingSong = event.song
      val activeKey = _playback.value.currentSong?.songKey
      if (incomingSong != null && incomingSong.songKey != activeKey) {
        playSong(incomingSong, allKnownSongs(), openExpanded = false)
        delay(220L)
      }
      val offsetSec = _party.value.syncOffsetMs / 1000.0
      val targetMs = ((event.currentTime + offsetSec) * 1000.0).toLong().coerceAtLeast(0L)
      val currentMs = controller?.currentPosition ?: 0L
      if (abs(currentMs - targetMs) > 1800L) {
        controller?.seekTo(targetMs)
      }
      if (event.isPlaying) controller?.play() else controller?.pause()
    }
  }

  private fun spawnFloatingReaction(emoji: String) {
    val item = FloatingReaction(
      id = UUID.randomUUID().toString(),
      emoji = emoji,
      xFraction = (0.15f + (System.nanoTime() % 70) / 100f),
    )
    _party.update { it.copy(reactions = (it.reactions + item).takeLast(16)) }
    viewModelScope.launch {
      delay(2400L)
      _party.update { state -> state.copy(reactions = state.reactions.filterNot { it.id == item.id }) }
    }
  }

  // ---- Settings & Preferences ----

  fun setPaletteMode(mode: DynamicPaletteMode) {
    prefs.paletteMode = mode
    _catalog.update { it.copy(paletteMode = mode) }
    val active = _playback.value.currentSong
    if (active != null) {
      updateDynamicThemeForSong(active)
    } else {
      _dynamicTheme.value = generateDynamicThemeColors(deriveSeededRgb("RhythmX"), mode)
    }
  }

  fun setVisualizerTheme(theme: VisualizerTheme) {
    prefs.visualizerTheme = theme
    _catalog.update { it.copy(visualizerTheme = theme) }
  }

  fun setStreamingQuality(quality: StreamingQuality) {
    prefs.streamingQuality = quality
    _catalog.update { it.copy(streamingQuality = quality) }
  }

  fun setCrossfadeSeconds(seconds: Int) {
    val safe = seconds.coerceIn(0, 12)
    prefs.crossfadeSeconds = safe
    _catalog.update { it.copy(crossfadeSeconds = safe) }
  }

  fun setAutoShowLyrics(enabled: Boolean) {
    prefs.autoShowLyrics = enabled
    _catalog.update { it.copy(autoShowLyrics = enabled) }
  }

  fun updateModals(transform: (AppModalsSlice) -> AppModalsSlice) {
    _modals.update(transform)
  }

  fun showToast(message: String) {
    _toast.value = message
    toastJob?.cancel()
    toastJob = viewModelScope.launch {
      delay(2800L)
      _toast.value = null
    }
  }

  fun handleDeepLinkIntent(intent: Intent?) {
    val data = intent?.data ?: return
    val partyParam = data.getQueryParameter("party")
    if (!partyParam.isNullOrBlank()) {
      joinPartyByInput(partyParam)
      _modals.update { it.copy(showPartySheet = true) }
      return
    }
    val songParam = data.getQueryParameter("song")
    if (!songParam.isNullOrBlank()) {
      viewModelScope.launch {
        repeat(15) {
          val match = findSongByKey(songParam)
          if (match != null) {
            playSong(match, allKnownSongs(), openExpanded = true)
            return@launch
          }
          delay(300L)
        }
      }
    }
  }

  fun allKnownSongs(): List<SongDto> =
    (_catalog.value.songs + _catalog.value.localSongs).distinctBy { it.songKey }

  fun findSongByKey(key: String): SongDto? =
    allKnownSongs().firstOrNull { it.songKey == key || it.id == key }

  private fun SongDto.toMediaItem(): MediaItem {
    val metaBuilder = MediaMetadata.Builder()
      .setTitle(cleanTitle)
      .setArtist(resolvedArtist)
      .setAlbumTitle(language)
    val art = api.resolveUrl(imageUrl).takeIf { it.isNotBlank() }
      ?: RhythmXApi.cachedArtworkForTitle(cleanTitle)
    if (art != null) metaBuilder.setArtworkUri(Uri.parse(art))
    val extras = Bundle().apply { putString("songKey", songKey) }
    metaBuilder.setExtras(extras)

    return MediaItem.Builder()
      .setMediaId(songKey)
      .setUri(api.resolveStreamUrl(this))
      .setMediaMetadata(metaBuilder.build())
      .build()
  }

  private fun startProgressTicker() {
    progressTickerJob?.cancel()
    progressTickerJob = viewModelScope.launch {
      while (isActive) {
        val mc = controller
        if (mc != null && (_playback.value.isPlaying || mc.isPlaying)) {
          val pos = mc.currentPosition.coerceAtLeast(0L)
          val dur = mc.duration.takeIf { it > 0L } ?: _playback.value.durationMs
          _playback.update { it.copy(positionMs = pos, durationMs = dur) }

          val lyrState = _lyricsInsights.value
          if (lyrState.lyrics.isNotEmpty() && lyrState.isSynced) {
            val nextIdx = computeActiveLyricIndex(lyrState.lyrics, true, pos)
            if (nextIdx != lyrState.activeLyricIndex) {
              _lyricsInsights.update { it.copy(activeLyricIndex = nextIdx) }
            }
          }

          val fadeSec = _catalog.value.crossfadeSeconds
          if (_playback.value.isMuted) {
            if (mc.volume > 0f) mc.volume = 0f
          } else if (fadeSec > 0 && dur > 5000L && mc.hasNextMediaItem()) {
            val remainingSec = (dur - pos) / 1000f
            mc.volume = if (remainingSec in 0f..fadeSec.toFloat()) {
              (remainingSec / fadeSec.toFloat()).coerceIn(0.12f, 1f)
            } else {
              1f
            }
          } else if (mc.volume < 0.99f) {
            mc.volume = 1f
          }
        }
        delay(140L)
      }
    }
  }

  private fun computeActiveLyricIndex(lines: List<LyricLine>, isSynced: Boolean, posMs: Long): Int {
    if (!isSynced || lines.isEmpty()) return -1
    val posSec = (posMs + 250L) / 1000.0
    var active = -1
    for (i in lines.indices) {
      if (lines[i].timeSec <= posSec) active = i else break
    }
    return active
  }

  private fun extractPartyId(raw: String): String? {
    val trimmed = raw.trim()
    val urlParam = runCatching { Uri.parse(trimmed).getQueryParameter("party") }.getOrNull()
    val candidate = (urlParam ?: trimmed).trim()
    return candidate.takeIf { Regex("^[a-fA-F0-9]{24}$").matches(it) }
  }

  private fun checkNetworkOnline(ctx: Context): Boolean {
    val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val active = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(active) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }

  override fun onCleared() {
    progressTickerJob?.cancel()
    sleepTimerJob?.cancel()
    partyHeartbeatJob?.cancel()
    pusherClient.disconnect()
    connectivityCallback?.let { cb ->
      val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      runCatching { cm?.unregisterNetworkCallback(cb) }
    }
    controller?.removeListener(playerListener)
    controllerFuture?.let { MediaController.releaseFuture(it) }
    super.onCleared()
  }
}
