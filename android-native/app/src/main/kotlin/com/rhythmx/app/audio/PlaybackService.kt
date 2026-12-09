package com.rhythmx.app.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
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
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.collect.ImmutableList
import com.rhythmx.app.MainActivity
import com.rhythmx.app.R

/**
 * Foreground-capable Media3 playback service providing background audio, lock-screen
 * controls, Now Bar / status bar pill notification integration, headset detach handling,
 * and shared DSP spectrum + 8D audio processing.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

  companion object {
    const val MEDIA_CHANNEL_ID = "rhythmx_media_playback_v2"
    const val EXTRA_OPEN_PLAYER = "rhythmx_open_player"
    val audioProcessor = SpectrumAnd8DAudioProcessor()
    val effectsController = RhythmAudioEffectsController()
    @Volatile private var activePlayerRef: ExoPlayer? = null

    fun applyPreferences(ctx: Context) {
      val prefs = com.rhythmx.app.data.PreferencesStore(ctx)
      audioProcessor.stereoWidth = if (prefs.stereoWidenerEnabled) 1.35f else 1.0f
      activePlayerRef?.let { player ->
        player.skipSilenceEnabled = prefs.skipSilenceEnabled
        effectsController.bindSession(
          audioSessionId = player.audioSessionId,
          eqEnabled = prefs.equalizerEnabled,
          bandGains10 = prefs.equalizerBandGains,
          reverbPreset = ProgenitorReverbPreset.fromName(prefs.reverbPreset),
          normalizationEnabled = prefs.audioNormalizationEnabled,
        )
      }
    }
  }

  private var mediaSession: MediaSession? = null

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
          .build()
      }
    }

    val lowLatencyLoadControl = DefaultLoadControl.Builder()
      .setBufferDurationsMs(15_000, 45_000, 450, 900)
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

    mediaSession = MediaSession.Builder(this, player)
      .setSessionActivity(createSessionActivityPendingIntent())
      .setBitmapLoader(CacheBitmapLoader(DataSourceBitmapLoader(this)))
      .setCallback(object : MediaSession.Callback {
        override fun onConnect(
          session: MediaSession,
          controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
          val pkg = controller.packageName
          val isTrusted =
            pkg == packageName ||
              pkg == "com.android.systemui" ||
              pkg.startsWith("com.google.android.projection") ||
              pkg.startsWith("com.samsung.") ||
              controller.isTrusted
          if (isTrusted) {
            return super.onConnect(session, controller)
          }
          // Untrusted third-party apps only receive safe standard media transport commands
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
      })
      .build()
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

  override fun onTaskRemoved(rootIntent: Intent?) {
    val player = mediaSession?.player
    if (player == null || !player.playWhenReady || player.playbackState == Player.STATE_ENDED) {
      stopSelf()
    }
  }

  override fun onDestroy() {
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
