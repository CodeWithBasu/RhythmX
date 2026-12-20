package com.rhythmx.app.ui

import android.app.Activity
import android.app.Application
import android.app.SearchManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.rhythmx.app.BuildConfig
import com.rhythmx.app.audio.PlaybackService
import com.rhythmx.app.audio.ProgenitorReverbPreset
import com.rhythmx.app.audio.RhythmEqPresets
import com.rhythmx.app.audio.UvrAiVocalSeparator
import com.rhythmx.app.data.AuthManager
import com.rhythmx.app.data.AuthUserSnapshot
import com.rhythmx.app.data.PreferencesStore
import com.rhythmx.app.data.PusherSyncClient
import com.rhythmx.app.data.RhythmXApi
import com.rhythmx.app.data.StreamingQuality
import com.rhythmx.app.model.AppAppearanceMode
import com.rhythmx.app.model.AppTab
import com.rhythmx.app.model.AppThemePalette
import com.rhythmx.app.model.AppUpdateChecker
import com.rhythmx.app.model.PlayLaunchCountdownPlanner
import com.rhythmx.app.model.AppUpdateMetadataDto
import com.rhythmx.app.model.ArtistAlbumDto
import com.rhythmx.app.model.ArtistProfileDto
import com.rhythmx.app.model.ArtistSummaryDto
import com.rhythmx.app.model.AutoDownloadLimit
import com.rhythmx.app.model.BestPartDetector
import com.rhythmx.app.model.BestPartSource
import com.rhythmx.app.model.ChatMessageItem
import com.rhythmx.app.model.CrossmixStyle
import com.rhythmx.app.model.DynamicPaletteMode
import com.rhythmx.app.model.EqualPowerCurve
import com.rhythmx.app.model.FloatingReaction
import com.rhythmx.app.model.FriendlyErrors
import com.rhythmx.app.model.HapticIntensity
import com.rhythmx.app.model.HomeCategory
import com.rhythmx.app.model.HomeMixRotation
import com.rhythmx.app.model.KaraokeMatcher
import com.rhythmx.app.model.LibraryFilter
import com.rhythmx.app.model.LyricLine
import com.rhythmx.app.model.PlaylistImporter
import com.rhythmx.app.model.NotificationContentPlanner
import com.rhythmx.app.model.PartySyncEngine
import com.rhythmx.app.model.PartySyncEvent
import com.rhythmx.app.model.PlayerViewMode
import com.rhythmx.app.model.RhythmBackupPayload
import com.rhythmx.app.model.RhythmBrain
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.model.TrackInsights
import com.rhythmx.app.model.TrackRanking
import com.rhythmx.app.model.VisualizerTheme
import com.rhythmx.app.model.VoiceCommandAction
import com.rhythmx.app.model.VoiceCommandPlanner
import com.rhythmx.app.model.categorizeSongs
import com.rhythmx.app.model.extractPartyRoomId
import com.rhythmx.app.notifications.RhythmNotifications
import com.rhythmx.app.ui.theme.DynamicThemeColors
import com.rhythmx.app.ui.theme.Rgb
import com.rhythmx.app.ui.theme.deriveSeededRgb
import com.rhythmx.app.ui.theme.extractArtworkPalette
import com.rhythmx.app.ui.theme.generateDynamicThemeColors
import com.rhythmx.app.ui.theme.themePaletteSeedRgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

enum class KaraokeMode(val label: String) {
  TUNE("Tune"),
  GUIDE("Original"),
  MUTE("Silent"),
}

enum class KaraokeSourceType {
  SEARCHING,
  AI_PREPARING,
  AI_INSTRUMENTAL,
  INSTRUMENTAL,
  DSP_FALLBACK,
  GUIDE,
  MUTE,
}

data class PlaybackSlice(
  val currentSong: SongDto? = null,
  val queue: List<SongDto> = emptyList(),
  val isPlaying: Boolean = false,
  val isBuffering: Boolean = false,
  val shuffleEnabled: Boolean = false,
  val repeatMode: Int = Player.REPEAT_MODE_OFF,
  val playbackSpeed: Float = 1f,
  val isMuted: Boolean = false,
  val is8DEnabled: Boolean = false,
  val karaokeEnabled: Boolean = false,
  val karaokeMode: KaraokeMode = KaraokeMode.TUNE,
  val karaokeSourceType: KaraokeSourceType = KaraokeSourceType.SEARCHING,
  val karaokeActiveTrack: SongDto? = null,
  val karaokeCandidates: List<SongDto> = emptyList(),
  val karaokeSearchResults: List<SongDto> = emptyList(),
  val karaokeIsManualSearching: Boolean = false,
  val karaokeIsSearching: Boolean = false,
  val karaokeLabel: String = "",
  val karaokeAiProgress: Float = 0f,
  val karaokeAiStage: String = "",
  val karaokeAiError: String? = null,
  val karaokeVocalCut: Float = 1.0f,
  val karaokeBassPreserve: Boolean = true,
  val sleepRemainingSec: Int = 0,
  val isPlayerExpanded: Boolean = false,
  val playerViewMode: PlayerViewMode = PlayerViewMode.VISUALIZER,
  val isMiniDismissed: Boolean = false,
)

data class CatalogSlice(
  val songs: List<SongDto> = emptyList(),
  val localSongs: List<SongDto> = emptyList(),
  val downloadedSongs: List<SongDto> = emptyList(),
  val downloadingSongKeys: Map<String, Float> = emptyMap(),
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
  val appearanceMode: AppAppearanceMode = AppAppearanceMode.SYSTEM,
  val themePalette: AppThemePalette = AppThemePalette.CRIMSON,
  val glassEffectEnabled: Boolean = true,
  val glassBlurDp: Float = 20f,
  val glassOpacity: Float = 0.40f,
  val glassVibrancy: Float = 1.50f,
  val hapticIntensity: HapticIntensity = HapticIntensity.MEDIUM,
  val visualizerTheme: VisualizerTheme = VisualizerTheme.NEON,
  val streamingQuality: StreamingQuality = StreamingQuality.HIGH,
  val crossfadeSeconds: Int = 0,
  val manualSkipCrossfadeEnabled: Boolean = false,
  val crossmixStyle: CrossmixStyle = CrossmixStyle.AUTO,
  val showBestPartEnabled: Boolean = true,
  val translateTargetLanguage: String = "Hindi",
  val autoTranslateLyrics: Boolean = false,
  val autoDownloadOnLike: Boolean = false,
  val autoDownloadLimit: AutoDownloadLimit = AutoDownloadLimit.LIMIT_50,
  val autoShowLyrics: Boolean = false,
  val discoverResults: List<SongDto> = emptyList(),
  val discoverCategory: String = "trending",
  val isDiscoverLoading: Boolean = false,
  val homeWorldMix: List<SongDto> = emptyList(),
  val homeWorldCategory: String = "odia",
  val isHomeWorldLoading: Boolean = false,
  val homeMixSeed: Long = (System.currentTimeMillis() / 1000L) xor System.nanoTime(),
  val savingExternalKeys: Set<String> = emptySet(),
  val flowMixTracks: List<SongDto> = emptyList(),
  val appUpdateNotificationsEnabled: Boolean = true,
  val trendingMoodNotificationsEnabled: Boolean = true,
  val notificationsGranted: Boolean = false,
  val isPullRefreshing: Boolean = false,
  val artistSearchResults: List<ArtistSummaryDto> = emptyList(),
  val isSearchingArtists: Boolean = false,
  val savedArtistTracks: List<SongDto> = emptyList(),
)

data class HomeShelvesSlice(
  val activePool: List<SongDto> = emptyList(),
  val heroCarouselSongs: List<SongDto> = emptyList(),
  val savedArtistsMix: List<SongDto> = emptyList(),
  val todaysHits: List<SongDto> = emptyList(),
  val feelGoodRelax: List<SongDto> = emptyList(),
  val romanceRelief: List<SongDto> = emptyList(),
  val workoutEnergized: List<SongDto> = emptyList(),
  val partyCommute: List<SongDto> = emptyList(),
  val focusSleep: List<SongDto> = emptyList(),
  val sadSongs: List<SongDto> = emptyList(),
  val hindiSongs: List<SongDto> = emptyList(),
  val englishSongs: List<SongDto> = emptyList(),
)

data class LyricsInsightsSlice(
  val lyrics: List<LyricLine> = emptyList(),
  val isSynced: Boolean = false,
  val isLoadingLyrics: Boolean = false,
  val lyricsProvider: String? = null,
  val activeLyricIndex: Int = -1,
  val lyricOffsetMs: Long = 0L,
  val snapScrollToken: Long = 0L,
  val translatedLines: List<String> = emptyList(),
  val translatedLanguage: String = "",
  val isTranslatingLyrics: Boolean = false,
  val bestPartMs: Long? = null,
  val bestPartSource: BestPartSource? = null,
  val insights: TrackInsights? = null,
  val isLoadingInsights: Boolean = false,
)

data class PartySlice(
  val roomId: String? = null,
  val hostKey: String? = null,
  val isHost: Boolean = false,
  val isConnected: Boolean = false,
  val syncOffsetMs: Int = 0,
  val username: String = "",
  val chatMessages: List<ChatMessageItem> = emptyList(),
  val reactions: List<FloatingReaction> = emptyList(),
  val statusMessage: String? = null,
)

data class StudioUploadSlice(
  val isUploading: Boolean = false,
  val progress: Float = 0f,
  val stage: String = "",
)

data class BatchAudioDraft(
  val title: String,
  val artist: String,
  val language: String,
  val mood: String,
  val audioUri: Uri,
  val coverUri: Uri? = null,
  val durationSec: Double = 0.0,
)

data class AppModalsSlice(
  val showPartySheet: Boolean = false,
  val showAuthSheet: Boolean = false,
  val showSettingsSheet: Boolean = false,
  val showSupportSheet: Boolean = false,
  val showQueueSheet: Boolean = false,
  val showControlsSheet: Boolean = false,
  val showSleepSheet: Boolean = false,
  val showSongDnaSheet: Boolean = false,
  val editingSong: SongDto? = null,
  val deletingSong: SongDto? = null,
  val availableAppUpdate: AppUpdateMetadataDto? = null,
  val isCheckingAppUpdate: Boolean = false,
  val appUpdateDownloadProgress: Float? = null,
  val appUpdateDownloadedBytes: Long = 0L,
  val appUpdateTotalBytes: Long = 0L,
  val downloadedApkPath: String? = null,
  val showNotificationConsentDialog: Boolean = false,
  val showVoiceAssistantSheet: Boolean = false,
  val shareCardSong: SongDto? = null,
  val showWrappedStory: Boolean = false,
  val showKaraokeStudio: Boolean = false,
  val showSongFinderSheet: Boolean = false,
  val songFinderResults: List<SongDto> = emptyList(),
  val isSongFinderSearching: Boolean = false,
  val songFinderQuery: String = "",
)

data class AudioSettingsSlice(
  val equalizerEnabled: Boolean = false,
  val equalizerPresetId: String = "flat",
  val equalizerSimpleMode: Boolean = true,
  val equalizerBandGains: List<Float> = List(10) { 0f },
  val reverbPreset: String = ProgenitorReverbPreset.OFF.name,
  val reverbRoomSize: Float = 0.58f,
  val reverbWetMix: Float = 0.24f,
  val stereoWidenerEnabled: Boolean = false,
  val audioNormalizationEnabled: Boolean = false,
  val skipSilenceEnabled: Boolean = false,
  val keepScreenOn: Boolean = false,
  val autoLoadMore: Boolean = true,
  val pauseOnMute: Boolean = false,
  val downloadWifiOnly: Boolean = false,
  val flowAutoplay: Boolean = true,
  val flowAutoNext: Boolean = false,
  val flowHideRecent: Boolean = false,
  val flowAnimatedBackground: Boolean = true,
  val flowShowLyrics: Boolean = true,
  val contentLanguageFilter: String = "all",
  val hideExplicitContent: Boolean = false,
  val pauseListenHistory: Boolean = false,
  val pauseSearchHistory: Boolean = false,
  val disableScreenshots: Boolean = false,
  val highRefreshRateEnabled: Boolean = true,
  val listenTogetherAutoApprove: Boolean = true,
  val listenTogetherSmartResync: Boolean = true,
  val dailyListeningSeconds: Map<String, Long> = emptyMap(),
)

data class ArtistSlice(
  val artistId: String = "",
  val artistName: String = "",
  val coArtists: List<String> = emptyList(),
  val avatarHint: String? = null,
  val isLoading: Boolean = false,
  val isLoadingMore: Boolean = false,
  val profile: ArtistProfileDto? = null,
  val allSongs: List<SongDto> = emptyList(),
  val currentPage: Int = 0,
  val selectedAlbumTitle: String? = null,
  val selectedAlbumArtUrl: String? = null,
  val selectedAlbumSongs: List<SongDto> = emptyList(),
  val isLoadingAlbum: Boolean = false,
  val previousTab: AppTab = AppTab.SEARCH,
)

class RhythmXViewModel(application: Application) : AndroidViewModel(application) {
  val api = RhythmXApi.sharedInstance(application)
  val prefs = PreferencesStore(application)
  val authManager = AuthManager(application)

  private val _playback = MutableStateFlow(PlaybackSlice())
  val playback: StateFlow<PlaybackSlice> = _playback.asStateFlow()

  private val _positionMs = MutableStateFlow(0L)
  val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

  private val _durationMs = MutableStateFlow(0L)
  val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

  private val _catalog = MutableStateFlow(
    CatalogSlice(
      isLoading = true,
      paletteMode = prefs.paletteMode,
      appearanceMode = prefs.appearanceMode,
      themePalette = prefs.themePalette,
      glassEffectEnabled = prefs.glassEffectEnabled,
      glassBlurDp = prefs.glassBlurDp,
      glassOpacity = prefs.glassOpacity,
      glassVibrancy = prefs.glassVibrancy,
      hapticIntensity = prefs.hapticIntensity,
      visualizerTheme = prefs.visualizerTheme,
      streamingQuality = prefs.streamingQuality,
      crossfadeSeconds = prefs.crossfadeSeconds,
      manualSkipCrossfadeEnabled = prefs.manualSkipCrossfadeEnabled,
      crossmixStyle = prefs.crossmixStyle,
      showBestPartEnabled = prefs.showBestPartEnabled,
      translateTargetLanguage = prefs.translateTargetLanguage,
      autoTranslateLyrics = prefs.autoTranslateLyrics,
      autoDownloadOnLike = prefs.autoDownloadOnLike,
      autoDownloadLimit = prefs.autoDownloadLimit,
      autoShowLyrics = prefs.autoShowLyrics,
      isOnline = checkNetworkOnline(application),
      appUpdateNotificationsEnabled = prefs.appUpdateNotificationsEnabled,
      trendingMoodNotificationsEnabled = prefs.trendingMoodNotificationsEnabled,
      notificationsGranted = RhythmNotifications.hasNotificationPermission(application),
    ),
  )
  val catalog: StateFlow<CatalogSlice> = _catalog.asStateFlow()

  private val _homeShelves = MutableStateFlow(HomeShelvesSlice())
  val homeShelves: StateFlow<HomeShelvesSlice> = _homeShelves.asStateFlow()

  private val _listeningStats = MutableStateFlow(prefs.loadDailyListeningSeconds())
  val listeningStats: StateFlow<Map<String, Long>> = _listeningStats.asStateFlow()

  private val _lyricsInsights = MutableStateFlow(LyricsInsightsSlice())
  val lyricsInsights: StateFlow<LyricsInsightsSlice> = _lyricsInsights.asStateFlow()

  private val _party = MutableStateFlow(
    PartySlice(
      username = prefs.partyUsername.ifBlank { authManager.currentSnapshot()?.displayName ?: "Listener" },
    ),
  )
  val party: StateFlow<PartySlice> = _party.asStateFlow()

  private val _upload = MutableStateFlow(StudioUploadSlice())
  val upload: StateFlow<StudioUploadSlice> = _upload.asStateFlow()

  private val _modals = MutableStateFlow(AppModalsSlice())
  val modals: StateFlow<AppModalsSlice> = _modals.asStateFlow()

  private val _authUser = MutableStateFlow<AuthUserSnapshot?>(authManager.currentSnapshot())
  val authUser: StateFlow<AuthUserSnapshot?> = _authUser.asStateFlow()

  private val _dynamicTheme = MutableStateFlow(
    generateDynamicThemeColors(
      if (prefs.themePalette == AppThemePalette.CRIMSON) deriveSeededRgb("RhythmX") else themePaletteSeedRgb(prefs.themePalette),
      prefs.paletteMode,
    ),
  )
  val dynamicTheme: StateFlow<DynamicThemeColors> = _dynamicTheme.asStateFlow()

  private val _toast = MutableStateFlow<String?>(null)
  val toast: StateFlow<String?> = _toast.asStateFlow()

  private val _audioSettings = MutableStateFlow(
    AudioSettingsSlice(
      equalizerEnabled = prefs.equalizerEnabled,
      equalizerPresetId = prefs.equalizerPresetId,
      equalizerSimpleMode = prefs.equalizerSimpleMode,
      equalizerBandGains = prefs.equalizerBandGains,
      reverbPreset = prefs.reverbPreset,
      reverbRoomSize = prefs.reverbRoomSize,
      reverbWetMix = prefs.reverbWetMix,
      stereoWidenerEnabled = prefs.stereoWidenerEnabled,
      audioNormalizationEnabled = prefs.audioNormalizationEnabled,
      skipSilenceEnabled = prefs.skipSilenceEnabled,
      keepScreenOn = prefs.keepScreenOn,
      autoLoadMore = prefs.autoLoadMore,
      pauseOnMute = prefs.pauseOnMute,
      downloadWifiOnly = prefs.downloadWifiOnly,
      flowAutoplay = prefs.flowAutoplay,
      flowAutoNext = prefs.flowAutoNext,
      flowHideRecent = prefs.flowHideRecent,
      flowAnimatedBackground = prefs.flowAnimatedBackground,
      flowShowLyrics = prefs.flowShowLyrics,
      contentLanguageFilter = prefs.contentLanguageFilter,
      hideExplicitContent = prefs.hideExplicitContent,
      pauseListenHistory = prefs.pauseListenHistory,
      pauseSearchHistory = prefs.pauseSearchHistory,
      disableScreenshots = prefs.disableScreenshots,
      highRefreshRateEnabled = prefs.highRefreshRateEnabled,
      listenTogetherAutoApprove = prefs.listenTogetherAutoApprove,
      listenTogetherSmartResync = prefs.listenTogetherSmartResync,
      dailyListeningSeconds = prefs.loadDailyListeningSeconds(),
    ),
  )
  val audioSettings: StateFlow<AudioSettingsSlice> = _audioSettings.asStateFlow()

  private val _artistState = MutableStateFlow(ArtistSlice())
  val artistState: StateFlow<ArtistSlice> = _artistState.asStateFlow()

  private val _latestReleaseInfo = MutableStateFlow<AppUpdateMetadataDto?>(null)
  val latestReleaseInfo: StateFlow<AppUpdateMetadataDto?> = _latestReleaseInfo.asStateFlow()

  private var preSettingsTab: AppTab = AppTab.HOME
  private var artistSearchJob: Job? = null
  private var artistProfileJob: Job? = null
  private var eqApplyJob: Job? = null
  private var playingAccumMs: Long = 0L
  private val backupJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

  private var controllerFuture: ListenableFuture<MediaController>? = null
  private var controller: MediaController? = null
  private var progressTickerJob: Job? = null
  private var sleepTimerJob: Job? = null
  private var partyHeartbeatJob: Job? = null
  private var partyPollJob: Job? = null
  private var pendingControllerPlay: Boolean? = null
  private var lastRemoteSeekAtMs: Long = 0L
  private var lastRestSyncAtMs: Long = 0L
  private var hostSyncSeq: Long = 0L
  private var guestAnchor: PartySyncEngine.PartySyncAnchor? = null
  private var lastAppliedServerMs: Long = 0L
  private var lastAppliedSeq: Long = 0L
  private var pendingGuestSnap: Boolean = false
  private var isGuestWarpingSpeed: Boolean = false
  private var clockCalibrationJob: Job? = null
  private var lastArtworkPalette: List<Rgb> = emptyList()
  private var toastJob: Job? = null
  private var voiceSearchJob: Job? = null
  private var connectivityCallback: ConnectivityManager.NetworkCallback? = null
  private val partySyncMutex = Mutex()
  private val retriedStreamKeys = HashSet<String>()
  private var currentShareablePartySong: SongDto? = null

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
      if (_party.value.isHost) {
        pushHostSyncSnapshot()
        syncHostRoomRestAsync(isPlaying = isPlaying)
      } else if (isPlaying && _party.value.roomId != null && pendingGuestSnap) {
        applyGuestPhaseLock(isSnapWindow = true)
      }
    }

    override fun onPlaybackStateChanged(state: Int) {
      _playback.update { it.copy(isBuffering = state == Player.STATE_BUFFERING) }
      if (state == Player.STATE_READY) {
        val dur = controller?.duration?.takeIf { it > 0L } ?: 0L
        _durationMs.value = dur
        if (_party.value.isHost) {
          pushHostSyncSnapshot()
        } else if (_party.value.roomId != null && pendingGuestSnap) {
          applyGuestPhaseLock(isSnapWindow = true)
        }
      }
    }

    override fun onPositionDiscontinuity(
      oldPosition: Player.PositionInfo,
      newPosition: Player.PositionInfo,
      reason: Int,
    ) {
      if (_party.value.isHost && (
          reason == Player.DISCONTINUITY_REASON_SEEK ||
            reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT ||
            reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION
          )
      ) {
        pushHostSyncSnapshot()
        syncHostRoomRestAsync(currentTimeSec = newPosition.positionMs / 1000.0)
      }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
      if (!_party.value.isHost && _party.value.roomId != null &&
        reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED
      ) {
        return
      }
      val mediaId = mediaItem?.mediaId ?: return
      if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED &&
        mediaId == _playback.value.currentSong?.songKey
      ) {
        return
      }
      val matched = findSongByKey(mediaId) ?: return
      onActiveSongUpdated(matched)
      if (mcHasEndedQueueAndCanAutoLoad()) {
        maybeAutoLoadMoreSongs(matched)
      }
      if (_party.value.isHost && reason != Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) {
        val srvMs = api.estimatedServerNowMs()
        val seq = ++hostSyncSeq
        val rate = _playback.value.playbackSpeed
        val playing = controller?.playWhenReady ?: true
        pusherClient.sendClientSync(
          PartySyncEvent(
            song = matched,
            currentTime = 0.0,
            isPlaying = playing,
            playbackRate = rate,
            syncSeq = seq,
            updatedAt = srvMs,
            serverTime = srvMs,
          ),
        )
        syncHostRoomRestAsync(currentTimeSec = 0.0, isPlaying = playing, songOverride = matched)
      }
    }

    override fun onPlayerError(error: PlaybackException) {
      if (karaokeUsingExternalStream && _modals.value.showKaraokeStudio) {
        selectKaraokeDspFallback()
        showToast("Instrumental stream unavailable — switched to Vocal Filter")
        return
      }
      val cur = _playback.value.currentSong
      val isOnline = _catalog.value.isOnline
      if (isOnline && cur != null &&
        !FriendlyErrors.isPlayableOffline(cur) &&
        error.errorCode in listOf(2000, 2001, 2002, 2004) &&
        retriedStreamKeys.add(cur.songKey)
      ) {
        attemptStreamRecovery(cur, error)
        return
      }
      _playback.update { it.copy(isBuffering = false, isPlaying = false) }
      showToast(
        FriendlyErrors.fromPlaybackError(
          errorCode = error.errorCode,
          errorCodeName = error.errorCodeName,
          isOnline = isOnline,
        ),
      )
    }
  }

  private var skipFadeJob: Job? = null
  private var homeShelvesJob: Job? = null
  private var translateJob: Job? = null

  init {
    RhythmNotifications.ensureChannels(getApplication())
    observeHomeShelvesPipeline()
    viewModelScope.launch(Dispatchers.IO) {
      val cachedSongs = prefs.loadCachedCatalog().distinctBy { it.songKey }
      val localSongs = prefs.loadLocalTracks().distinctBy { it.songKey }
      val downloaded = prefs.loadDownloadedTracks().distinctBy { it.songKey }
      val recents = prefs.loadRecentTracks().distinctBy { it.songKey }
      val liked = prefs.loadLikedIds()
      val followed = prefs.loadFollowedArtists()
      val savedArtists = prefs.loadSavedArtistTracks().distinctBy { it.songKey }
      val searches = prefs.loadRecentSearches()
      val stats = prefs.loadDailyListeningSeconds()
      _catalog.update { cur ->
        cur.copy(
          songs = if (cur.songs.isEmpty()) cachedSongs else cur.songs,
          localSongs = localSongs,
          downloadedSongs = downloaded,
          recentSongs = recents,
          likedIds = liked + cur.likedIds,
          followedArtists = followed + cur.followedArtists,
          savedArtistTracks = savedArtists,
          recentSearches = searches,
          isLoading = cur.isLoading && cur.songs.isEmpty() && cachedSongs.isEmpty(),
        )
      }
      _listeningStats.value = stats
      PlaybackService.applyPreferences(getApplication())
    }
    observeAuth()
    observeConnectivity()
    connectMediaController()
    viewModelScope.launch { api.warmEdgeConnection() }
    refreshCatalog()
    loadHomeWorldMix("odia")
    startProgressTicker()
    startHomeRotationTicker()
    checkForAppUpdate(manual = false)
    val granted = RhythmNotifications.hasNotificationPermission(getApplication())
    _catalog.update { it.copy(notificationsGranted = granted) }
    if (granted && (prefs.appUpdateNotificationsEnabled || prefs.trendingMoodNotificationsEnabled)) {
      RhythmNotifications.schedulePeriodicWork(getApplication())
    } else if (!granted && !prefs.notificationsOptInShown) {
      _modals.update { it.copy(showNotificationConsentDialog = true) }
    }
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
        if (_modals.value.availableAppUpdate == null) checkForAppUpdate(manual = false)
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
          val pendingSong = _playback.value.currentSong
          if (pendingSong != null && mc.mediaItemCount == 0) {
            val q = _playback.value.queue.ifEmpty { listOf(pendingSong) }.distinctBy { it.songKey }
            val idx = q.indexOfFirst { it.songKey == pendingSong.songKey }.coerceAtLeast(0)
            mc.setMediaItems(q.map { it.toMediaItem() }, idx, _positionMs.value.coerceAtLeast(0L))
            mc.prepare()
            mc.setPlaybackSpeed(_playback.value.playbackSpeed)
            mc.volume = if (_playback.value.isMuted) 0f else 1f
            if (pendingControllerPlay != false) mc.play() else mc.pause()
            pendingControllerPlay = null
          }
        }
      },
      ContextCompat.getMainExecutor(app),
    )
  }

  private var pullRefreshJob: Job? = null

  fun pullToRefresh(activeTab: AppTab = _catalog.value.activeTab) {
    if (_catalog.value.isPullRefreshing || pullRefreshJob?.isActive == true) return
    _catalog.update { it.copy(isPullRefreshing = true) }
    pullRefreshJob = viewModelScope.launch {
      val startedAt = System.currentTimeMillis()
      val isOnline = _catalog.value.isOnline
      try {
        val nextSeed = _catalog.value.homeMixSeed + System.nanoTime().and(0xFFFFL) + 1L
        _catalog.update { it.copy(homeMixSeed = nextSeed) }

        if (isOnline) {
          withTimeoutOrNull(5000L) {
            coroutineScope {
              val catalogDeferred = async { refreshCatalogInternal(showInitialSpinner = false) }
              loadHomeWorldMix(_catalog.value.homeWorldCategory)
              if (activeTab == AppTab.SEARCH && _catalog.value.discoverResults.isEmpty()) {
                searchUnlimitedCatalog("", _catalog.value.discoverCategory)
              }
              runCatching { catalogDeferred.await() }
              runCatching { homeWorldJob?.join() }
              runCatching { checkForAppUpdate(manual = false) }
            }
          }
        }

        val elapsed = System.currentTimeMillis() - startedAt
        if (elapsed < 1700L) delay(1700L - elapsed)
      } finally {
        _catalog.update { it.copy(isPullRefreshing = false) }
      }

      if (isOnline) {
        val msg = when (activeTab) {
          AppTab.HOME -> "Fresh mixes & catalog loaded"
          AppTab.SEARCH -> "Search & discovery catalog refreshed"
          else -> "Refreshed library & tunes"
        }
        showToast(msg)
      } else {
        showToast("Offline · Using cached & downloaded music")
      }
    }
  }

  fun refreshCatalog() {
    viewModelScope.launch {
      refreshCatalogInternal(showInitialSpinner = true)
    }
  }

  private suspend fun refreshCatalogInternal(showInitialSpinner: Boolean) {
    if (showInitialSpinner && _catalog.value.songs.isEmpty()) {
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
          catalogError = if (state.songs.isEmpty()) {
            FriendlyErrors.fromThrowable(err, "Unable to connect to RhythmX catalog.", state.isOnline)
          } else null,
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

  private suspend fun syncLikesFromServer() {
    val token = authManager.getIdToken()
    val res = runCatching { api.fetchLikes(prefs.signedGuestToken, token) }.getOrNull() ?: return
    res.guestToken?.takeIf { it.isNotBlank() }?.let { prefs.signedGuestToken = it }
    val merged = res.likedIds.toSet()
    withContext(Dispatchers.IO) { prefs.saveLikedIds(merged) }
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
    val offlineCopy = if (FriendlyErrors.isPlayableOffline(song)) {
      song
    } else {
      val rawKey = song.songKey.removePrefix("dl-")
      _catalog.value.downloadedSongs.firstOrNull {
        it.songKey == "dl-$rawKey" || it.songKey == rawKey
      }
    }
    val effectiveSong = offlineCopy ?: song

    if (!_catalog.value.isOnline && !FriendlyErrors.isPlayableOffline(effectiveSong)) {
      showToast(FriendlyErrors.OFFLINE_PLAYBACK_MSG)
      return
    }

    val effectiveQueue = if (offlineCopy != null && offlineCopy.songKey != song.songKey) {
      queueContext.map { if (it.songKey == song.songKey) effectiveSong else it }
    } else {
      queueContext
    }

    val ensuredQueue = if (effectiveQueue.any { it.songKey == effectiveSong.songKey }) {
      effectiveQueue
    } else {
      listOf(effectiveSong) + effectiveQueue
    }
    val list = ensuredQueue.distinctBy { it.songKey }
    val targetIdx = list.indexOfFirst { it.songKey == effectiveSong.songKey }.coerceAtLeast(0)
    retriedStreamKeys.remove(effectiveSong.songKey)

    _playback.update {
      it.copy(
        currentSong = effectiveSong,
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
    syncVisualizerFftState()
    onActiveSongUpdated(effectiveSong)

    val mc = controller
    if (mc != null) {
      pendingControllerPlay = null
      val mediaItems = list.map { it.toMediaItem() }
      mc.setMediaItems(mediaItems, targetIdx, 0L)
      mc.prepare()
      mc.setPlaybackSpeed(_playback.value.playbackSpeed)
      mc.volume = if (_playback.value.isMuted) 0f else 1f
      mc.play()
    } else {
      pendingControllerPlay = true
    }

    if (_party.value.isHost) {
      viewModelScope.launch {
        val shareable = resolveShareablePartySong(effectiveSong)
        if (shareable == null) {
          showToast("Local-only track can't sync to guests — choose a cloud/Trending track.")
          return@launch
        }
        currentShareablePartySong = shareable
        val srvMs = api.estimatedServerNowMs()
        val seq = ++hostSyncSeq
        val rate = _playback.value.playbackSpeed
        pusherClient.sendClientSync(
          PartySyncEvent(
            song = shareable,
            currentTime = 0.0,
            isPlaying = true,
            playbackRate = rate,
            syncSeq = seq,
            updatedAt = srvMs,
            serverTime = srvMs,
          ),
        )
        runCatching {
          api.updatePartyRoom(
            roomId = _party.value.roomId ?: return@launch,
            hostKey = _party.value.hostKey ?: return@launch,
            song = shareable,
            currentTime = 0.0,
            isPlaying = true,
            playbackRate = rate,
            syncSeq = seq,
            updatedAt = srvMs,
          )
        }
      }
    }
  }

  private fun attemptStreamRecovery(failedSong: SongDto, originalError: PlaybackException) {
    viewModelScope.launch {
      val candidate = resolveCloudMirror(failedSong)
      val mc = controller
      if (candidate != null && mc != null && _playback.value.currentSong?.songKey == failedSong.songKey) {
        val recovered = candidate.copy(
          id = failedSong.id.ifBlank { candidate.resolvedId },
          title = failedSong.title.ifBlank { candidate.title },
          artist = if (failedSong.resolvedArtist.equals("Unknown Artist", true)) candidate.artist else failedSong.artist,
          imageUrl = failedSong.imageUrl?.takeIf { it.isNotBlank() } ?: candidate.imageUrl,
        )
        val idx = mc.currentMediaItemIndex
        val pos = mc.currentPosition.coerceAtLeast(0L)
        if (idx in 0 until mc.mediaItemCount) {
          mc.replaceMediaItem(idx, recovered.toMediaItem())
          mc.seekTo(idx, pos)
          mc.prepare()
          mc.play()
          _playback.update { it.copy(currentSong = recovered, isBuffering = true) }
          updateDynamicThemeForSong(recovered)
          return@launch
        }
      }
      _playback.update { it.copy(isBuffering = false, isPlaying = false) }
      showToast(
        FriendlyErrors.fromPlaybackError(
          errorCode = originalError.errorCode,
          errorCodeName = originalError.errorCodeName,
          isOnline = _catalog.value.isOnline,
        ),
      )
    }
  }

  private suspend fun resolveCloudMirror(song: SongDto): SongDto? {
    val rawKey = song.songKey.removePrefix("dl-")
    val cleanTarget = song.searchCleanTitle.ifBlank { song.cleanTitle }.lowercase()
    val pool = _catalog.value.songs + _catalog.value.homeWorldMix + _catalog.value.discoverResults
    val inPool = pool.firstOrNull { cand ->
      val candUrl = api.resolveStreamUrl(cand)
      val playableHttp = candUrl.startsWith("https://") || candUrl.startsWith("http://") || candUrl.startsWith("/")
      playableHttp &&
        cand.url != song.url &&
        !cand.isLocal &&
        !cand.id.startsWith("dl-") &&
        (cand.songKey == rawKey || cand.resolvedId == rawKey || cand.searchCleanTitle.lowercase() == cleanTarget)
    }
    if (inPool != null) return inPool

    val query = buildString {
      append(song.searchCleanTitle.ifBlank { song.cleanTitle })
      if (!song.resolvedArtist.equals("Unknown Artist", ignoreCase = true) && song.resolvedArtist.isNotBlank()) {
        append(' ')
        append(song.resolvedArtist.substringBefore(',').trim())
      }
    }.trim()
    if (query.isBlank()) return null

    val remoteMatches = runCatching { api.searchUnlimitedCatalog(query = query, limit = 8) }.getOrDefault(emptyList())
    return remoteMatches.firstOrNull { cand ->
      val u = api.resolveStreamUrl(cand)
      (u.startsWith("https://") || u.startsWith("http://")) && u != api.resolveStreamUrl(song)
    }
  }

  private suspend fun resolveShareablePartySong(song: SongDto): SongDto? {
    val resolvedUrl = api.resolveStreamUrl(song)
    val hasValidRemoteUrl = resolvedUrl.startsWith("https://") ||
      resolvedUrl.startsWith("http://") ||
      resolvedUrl.startsWith("/")
    if (!song.isLocal && !song.id.startsWith("dl-") && hasValidRemoteUrl) {
      val safeId = song.resolvedId.ifBlank { song.songKey }
      return if (song.id == safeId) song else song.copy(id = safeId)
    }
    val mirror = resolveCloudMirror(song) ?: return null
    val safeId = mirror.resolvedId.ifBlank { mirror.songKey }
    return mirror.copy(id = safeId)
  }

  private fun onActiveSongUpdated(song: SongDto) {
    _positionMs.value = 0L
    _durationMs.value = (song.duration * 1000.0).toLong().coerceAtLeast(0L)
    _playback.update { it.copy(currentSong = song) }
    if (!prefs.pauseListenHistory) {
      val updatedRecent = (listOf(song) + _catalog.value.recentSongs.filterNot { it.songKey == song.songKey }).take(24)
      _catalog.update { it.copy(recentSongs = updatedRecent) }
      viewModelScope.launch(Dispatchers.IO) { prefs.saveRecentTracks(updatedRecent) }
    }

    updateDynamicThemeForSong(song)
    loadLyricsForSong(song)
    loadInsightsForSong(song)
    if (_modals.value.showKaraokeStudio && song.songKey != karaokeOriginalSong?.songKey) {
      karaokeAiJob?.cancel()
      karaokeOriginalSong = song
      karaokeUsingExternalStream = false
      karaokeResumePosMs = 0L
      PlaybackService.audioProcessor.karaokeEnabled = false
      PlaybackService.audioProcessor.karaokeMuteSong = false
      controller?.pause()
      _playback.update {
        it.copy(
          karaokeActiveTrack = null,
          karaokeCandidates = emptyList(),
          karaokeSearchResults = emptyList(),
          karaokeIsManualSearching = false,
          karaokeIsSearching = true,
          karaokeAiProgress = 0f,
          karaokeAiStage = "Preparing AI Instrumental…",
          karaokeAiError = null,
          karaokeMode = KaraokeMode.TUNE,
          karaokeSourceType = KaraokeSourceType.AI_PREPARING,
          karaokeLabel = "AI PREPARING…",
        )
      }
      startAiVocalRemovalForSong(song, forceRebuild = false)
      loadStudioAlternativesAsync(song)
    }
  }

  private var themeJob: Job? = null
  private var lyricsJob: Job? = null
  private var insightsJob: Job? = null
  private var karaokeJob: Job? = null
  private var karaokeAiJob: Job? = null
  private var karaokeOriginalSong: SongDto? = null
  private var karaokeUsingExternalStream: Boolean = false
  private var karaokeResumePosMs: Long = 0L
  private val preferredKaraokeTrackBySong = mutableMapOf<String, SongDto>()

  private fun updateDynamicThemeForSong(song: SongDto) {
    themeJob?.cancel()
    themeJob = viewModelScope.launch {
      runCatching {
        val art = api.resolveUrl(song.imageUrl).takeIf { it.isNotBlank() }
          ?: RhythmXApi.lookupArtworkCached(song.searchCleanTitle, song.resolvedArtist)
        if (!art.isNullOrBlank()) {
          val mc = controller
          if (mc != null) {
            val idx = mc.currentMediaItemIndex
            val cur = if (idx in 0 until mc.mediaItemCount) mc.getMediaItemAt(idx) else null
            if (cur != null && cur.mediaId == song.songKey && cur.mediaMetadata.artworkUri == null) {
              mc.replaceMediaItem(
                idx,
                cur.buildUpon()
                  .setMediaMetadata(
                    cur.mediaMetadata.buildUpon()
                      .setArtworkUri(Uri.parse(art))
                      .build(),
                  )
                  .build(),
              )
            }
          }
        }
        val palette = extractArtworkPalette(getApplication(), art, song.cleanTitle)
        if (_playback.value.currentSong?.songKey == song.songKey || _playback.value.currentSong == null) {
          lastArtworkPalette = palette
          val primary = palette.firstOrNull() ?: deriveSeededRgb(song.cleanTitle)
          _dynamicTheme.value = generateDynamicThemeColors(primary, _catalog.value.paletteMode, palette)
        }
      }
    }
  }

  private fun observeHomeShelvesPipeline() {
    var lastSig: String? = null
    viewModelScope.launch {
      _catalog.collect { state ->
        val sig = "${state.songs.size}:${state.songs.firstOrNull()?.songKey}:${state.savedArtistTracks.size}:" +
          "${state.followedArtists.size}:${state.homeCategory.id}:${state.homeMixSeed}"
        if (sig == lastSig) return@collect
        lastSig = sig
        homeShelvesJob?.cancel()
        homeShelvesJob = viewModelScope.launch(Dispatchers.Default) {
          val built = buildHomeShelvesSnapshot(
            songs = state.songs,
            savedArtistTracks = state.savedArtistTracks,
            followedArtists = state.followedArtists,
            activeCategory = state.homeCategory,
            homeMixSeed = state.homeMixSeed,
          )
          _homeShelves.value = built
        }
      }
    }
  }

  private fun buildHomeShelvesSnapshot(
    songs: List<SongDto>,
    savedArtistTracks: List<SongDto>,
    followedArtists: Set<String>,
    activeCategory: HomeCategory,
    homeMixSeed: Long,
  ): HomeShelvesSlice {
    if (songs.isEmpty() && savedArtistTracks.isEmpty()) return HomeShelvesSlice()
    val mergedHomeCatalog = if (followedArtists.isEmpty()) songs else (savedArtistTracks + songs).distinctBy { it.songKey }
    val categorized = categorizeSongs(mergedHomeCatalog, activeCategory)
    val activePool = HomeMixRotation.buildSavedArtistFirstMix(categorized, emptyList(), followedArtists, homeMixSeed, "pool:${activeCategory.id}")
    val heroCarouselSongs = HomeMixRotation.buildTrendingCarousel(
      songs = activePool,
      seed = homeMixSeed,
      targetCount = 18,
      followedArtists = followedArtists,
      savedArtistTracks = savedArtistTracks,
    )
    val savedArtistsMix = if (followedArtists.isEmpty()) {
      emptyList()
    } else {
      val matching = (savedArtistTracks + mergedHomeCatalog)
        .distinctBy { it.songKey }
        .filter { HomeMixRotation.matchesSavedArtists(it, followedArtists) }
      HomeMixRotation.buildRotatingShelf(matching, homeMixSeed, "saved-artists")
    }
    val todaysHits = HomeMixRotation.buildSavedArtistFirstMix(songs, savedArtistTracks, followedArtists, homeMixSeed, "todays-hits")
    val feelGoodRelax = HomeMixRotation.buildRotatingShelf(
      (categorizeSongs(songs, HomeCategory.FEEL_GOOD) + categorizeSongs(songs, HomeCategory.RELAX)).distinctBy { it.songKey },
      homeMixSeed,
      "feelgood-relax",
    )
    val romanceRelief = HomeMixRotation.buildRotatingShelf(
      (categorizeSongs(songs, HomeCategory.ROMANCE) + categorizeSongs(songs, HomeCategory.RELIEF)).distinctBy { it.songKey },
      homeMixSeed,
      "romance-relief",
    )
    val workoutEnergized = HomeMixRotation.buildRotatingShelf(
      (categorizeSongs(songs, HomeCategory.WORKOUT) + categorizeSongs(songs, HomeCategory.ENERGIZED)).distinctBy { it.songKey },
      homeMixSeed,
      "workout-energized",
    )
    val partyCommute = HomeMixRotation.buildRotatingShelf(
      (categorizeSongs(songs, HomeCategory.PARTY) + categorizeSongs(songs, HomeCategory.COMMUTE)).distinctBy { it.songKey },
      homeMixSeed,
      "party-commute",
    )
    val focusSleep = HomeMixRotation.buildRotatingShelf(
      (categorizeSongs(songs, HomeCategory.FOCUS) + categorizeSongs(songs, HomeCategory.SLEEP)).distinctBy { it.songKey },
      homeMixSeed,
      "focus-sleep",
    )
    val sadSongs = HomeMixRotation.buildRotatingShelf(categorizeSongs(songs, HomeCategory.SAD), homeMixSeed, "sad")
    val hindiSongs = HomeMixRotation.buildRotatingShelf(
      songs.filter {
        it.language.contains("hindi", true) || it.language.contains("punjabi", true) ||
          it.language.contains("urdu", true) || it.language.contains("odia", true)
      }.ifEmpty { songs },
      homeMixSeed,
      "india-best",
    )
    val englishSongs = HomeMixRotation.buildRotatingShelf(
      songs.filter { it.language.contains("english", true) }.ifEmpty { songs },
      homeMixSeed,
      "intl-hits",
    )
    return HomeShelvesSlice(
      activePool = activePool,
      heroCarouselSongs = heroCarouselSongs,
      savedArtistsMix = savedArtistsMix,
      todaysHits = todaysHits,
      feelGoodRelax = feelGoodRelax,
      romanceRelief = romanceRelief,
      workoutEnergized = workoutEnergized,
      partyCommute = partyCommute,
      focusSleep = focusSleep,
      sadSongs = sadSongs,
      hindiSongs = hindiSongs,
      englishSongs = englishSongs,
    )
  }

  private fun loadLyricsForSong(song: SongDto, forceRefresh: Boolean = false) {
    lyricsJob?.cancel()
    translateJob?.cancel()
    lyricsJob = viewModelScope.launch {
      _lyricsInsights.update {
        it.copy(
          lyrics = emptyList(),
          isSynced = false,
          isLoadingLyrics = true,
          lyricsProvider = null,
          activeLyricIndex = -1,
          lyricOffsetMs = 0L,
          translatedLines = emptyList(),
          translatedLanguage = "",
          isTranslatingLyrics = false,
          bestPartMs = null,
          bestPartSource = null,
        )
      }
      val result = runCatching { api.fetchLyrics(song, forceRefresh = forceRefresh) }.getOrNull()
      if (_playback.value.currentSong?.songKey == song.songKey) {
        val loadedLines = result?.lines ?: emptyList()
        val isSynced = result?.isSynced ?: false
        val durMs = (controller?.duration?.takeIf { it > 0L } ?: (song.duration * 1000.0).toLong()).coerceAtLeast(0L)
        val bestPart = withContext(Dispatchers.Default) {
          BestPartDetector.detect(if (isSynced) loadedLines else emptyList(), durMs)
        }
        _lyricsInsights.update {
          it.copy(
            lyrics = loadedLines,
            isSynced = isSynced,
            isLoadingLyrics = false,
            lyricsProvider = result?.provider,
            lyricOffsetMs = 0L,
            snapScrollToken = it.snapScrollToken + 1L,
            bestPartMs = bestPart?.startMs,
            bestPartSource = bestPart?.source,
            activeLyricIndex = computeActiveLyricIndex(
              loadedLines,
              isSynced,
              controller?.currentPosition ?: _positionMs.value,
              0L,
            ),
          )
        }
        if (prefs.autoTranslateLyrics && loadedLines.isNotEmpty()) {
          translateActiveLyrics(_catalog.value.translateTargetLanguage, silent = true)
        }
      }
    }
  }

  fun jumpToBestPart() {
    val bestMs = _lyricsInsights.value.bestPartMs ?: run {
      val cur = _playback.value.currentSong ?: return
      val durMs = _durationMs.value.takeIf { it > 0L } ?: (cur.duration * 1000.0).toLong()
      BestPartDetector.detect(
        if (_lyricsInsights.value.isSynced) _lyricsInsights.value.lyrics else emptyList(),
        durMs,
      )?.startMs ?: return
    }
    seekToMs(bestMs)
    val sec = (bestMs / 1000L).toInt()
    showToast("Jumped to Best Part (${sec / 60}:${(sec % 60).toString().padStart(2, '0')}) ✨")
  }

  fun translateActiveLyrics(
    targetLanguage: String = _catalog.value.translateTargetLanguage,
    silent: Boolean = false,
  ) {
    val song = _playback.value.currentSong ?: return
    val lines = _lyricsInsights.value.lyrics
    if (lines.isEmpty()) {
      if (!silent) showToast("Load lyrics first to translate")
      return
    }
    translateJob?.cancel()
    translateJob = viewModelScope.launch {
      _lyricsInsights.update { it.copy(isTranslatingLyrics = true) }
      val translated = RhythmXApi.translateLyricsFree(
        lines = lines.map { it.text },
        targetLanguage = targetLanguage,
      )
      if (_playback.value.currentSong?.songKey != song.songKey) return@launch
      if (translated != null && translated.size == lines.size) {
        _lyricsInsights.update {
          it.copy(
            translatedLines = translated,
            translatedLanguage = targetLanguage,
            isTranslatingLyrics = false,
          )
        }
        if (!silent) showToast("Translated lyrics to $targetLanguage")
      } else {
        _lyricsInsights.update { it.copy(isTranslatingLyrics = false) }
        if (!silent) showToast("Unable to translate right now — check connection")
      }
    }
  }

  fun clearTranslatedLyrics() {
    translateJob?.cancel()
    _lyricsInsights.update {
      it.copy(translatedLines = emptyList(), translatedLanguage = "", isTranslatingLyrics = false)
    }
  }

  fun adjustLyricOffset(deltaMs: Long) {
    val curPos = controller?.currentPosition ?: _positionMs.value
    _lyricsInsights.update { state ->
      val nextOffset = (state.lyricOffsetMs + deltaMs).coerceIn(-15_000L, 15_000L)
      val nextIdx = computeActiveLyricIndex(state.lyrics, state.isSynced, curPos, nextOffset)
      state.copy(
        lyricOffsetMs = nextOffset,
        activeLyricIndex = nextIdx,
        snapScrollToken = state.snapScrollToken + 1L,
      )
    }
  }

  fun resyncLyrics(forceRefresh: Boolean = false) {
    val currentSong = _playback.value.currentSong ?: return
    val lyr = _lyricsInsights.value
    if (forceRefresh || lyr.lyrics.isEmpty()) {
      loadLyricsForSong(currentSong, forceRefresh = true)
      return
    }
    val curPos = controller?.currentPosition ?: _positionMs.value
    _positionMs.value = curPos.coerceAtLeast(0L)
    _lyricsInsights.update { state ->
      state.copy(
        lyricOffsetMs = 0L,
        activeLyricIndex = computeActiveLyricIndex(state.lyrics, state.isSynced, curPos, 0L),
        snapScrollToken = state.snapScrollToken + 1L,
      )
    }
  }

  private fun loadInsightsForSong(song: SongDto) {
    insightsJob?.cancel()
    insightsJob = viewModelScope.launch {
      _lyricsInsights.update { it.copy(insights = null, isLoadingInsights = true) }
      val info = runCatching { api.fetchTrackInsights(song) }.getOrNull()
      if (_playback.value.currentSong?.songKey == song.songKey) {
        _lyricsInsights.update { it.copy(insights = info, isLoadingInsights = false) }
      }
    }
  }

  fun togglePlayPause() {
    val mc = controller ?: return
    if (mc.isPlaying) {
      mc.pause()
      return
    }
    val curSong = _playback.value.currentSong
    if (!_catalog.value.isOnline && curSong != null && !FriendlyErrors.isPlayableOffline(curSong)) {
      showToast(FriendlyErrors.OFFLINE_PLAYBACK_MSG)
      return
    }
    mc.play()
  }

  fun seekToMs(positionMs: Long) {
    val mc = controller ?: return
    val clamped = positionMs.coerceAtLeast(0L)
    mc.seekTo(clamped)
    _positionMs.value = clamped
    val lyr = _lyricsInsights.value
    if (lyr.lyrics.isNotEmpty() && lyr.isSynced) {
      val nextIdx = computeActiveLyricIndex(lyr.lyrics, true, clamped, lyr.lyricOffsetMs)
      _lyricsInsights.update {
        it.copy(activeLyricIndex = nextIdx, snapScrollToken = it.snapScrollToken + 1L)
      }
    }
    if (_party.value.isHost) {
      pushHostSyncSnapshot()
      syncHostRoomRestAsync(currentTimeSec = clamped / 1000.0)
    }
  }

  fun skipNext() {
    val mc = controller ?: return
    if (mc.hasNextMediaItem()) {
      runWithSkipFade {
        mc.seekToNextMediaItem()
        mc.play()
      }
    }
  }

  fun skipPrevious() {
    val mc = controller ?: return
    if (mc.currentPosition > 3500L) {
      mc.seekTo(0L)
    } else if (mc.hasPreviousMediaItem()) {
      runWithSkipFade {
        mc.seekToPreviousMediaItem()
        mc.play()
      }
    }
  }

  private fun runWithSkipFade(performSkip: () -> Unit) {
    val mc = controller ?: return
    if (!_catalog.value.manualSkipCrossfadeEnabled || _playback.value.isMuted || !mc.isPlaying) {
      performSkip()
      return
    }
    skipFadeJob?.cancel()
    skipFadeJob = viewModelScope.launch {
      val steps = 6
      for (i in steps downTo 1) {
        if (!isActive) return@launch
        mc.volume = (i / steps.toFloat()).coerceIn(0.08f, 1f)
        delay(28L)
      }
      performSkip()
      for (i in 1..steps) {
        if (!isActive) return@launch
        if (_playback.value.isMuted) {
          mc.volume = 0f
          return@launch
        }
        mc.volume = (i / steps.toFloat()).coerceIn(0.15f, 1f)
        delay(28L)
      }
      mc.volume = if (_playback.value.isMuted) 0f else 1f
    }
  }

  fun startMixSession(tracks: List<SongDto>, title: String = "Smart Mix") {
    val pool = tracks.distinctBy { it.songKey }
    if (pool.isEmpty()) {
      showToast("No playable tracks found for Mix")
      return
    }
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    val ordered = RhythmBrain.buildSmartQueue(
      seedSong = _playback.value.currentSong,
      recentSongs = _catalog.value.recentSongs,
      pool = pool,
      likedIds = _catalog.value.likedIds,
      followedArtists = _catalog.value.followedArtists,
      hourOfDay = hour,
      limit = pool.size.coerceAtMost(30),
    ).ifEmpty { pool }
    if (_catalog.value.crossfadeSeconds == 0) {
      setCrossfadeSeconds(5)
    }
    playSong(ordered.first(), ordered, openExpanded = false)
    showToast("RhythmX Brain Mix: ${ordered.size} smart-matched tracks ✨")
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
    if (_party.value.isHost) {
      pushHostSyncSnapshot()
      syncHostRoomRestAsync()
    }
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
    if (next && prefs.pauseOnMute) {
      controller?.pause()
    }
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

  private fun syncVisualizerFftState() {
    val snap = _playback.value
    PlaybackService.audioProcessor.isVisualizerActive =
      snap.isPlayerExpanded && snap.playerViewMode != PlayerViewMode.LYRICS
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
      syncVisualizerFftState()
    }
  }

  fun collapsePlayer() {
    _playback.update { it.copy(isPlayerExpanded = false) }
    syncVisualizerFftState()
  }

  fun dismissMiniPlayer() {
    controller?.pause()
    _playback.update { it.copy(isMiniDismissed = true, isPlayerExpanded = false) }
    syncVisualizerFftState()
  }

  fun setPlayerViewMode(mode: PlayerViewMode) {
    _playback.update { it.copy(playerViewMode = mode) }
    syncVisualizerFftState()
  }

  fun selectTab(tab: AppTab) {
    if (tab == AppTab.SETTINGS && _catalog.value.activeTab != AppTab.SETTINGS) {
      val cur = _catalog.value.activeTab
      if (cur != AppTab.ARTIST) preSettingsTab = cur
    }
    if (tab == AppTab.MUSIC_FLOW) {
      val recentKeys = if (prefs.flowHideRecent) _catalog.value.recentSongs.map { it.songKey }.toSet() else emptySet()
      val basePool = (_catalog.value.songs + _catalog.value.homeWorldMix).distinctBy { it.songKey }
      val pool = if (recentKeys.isNotEmpty()) {
        basePool.filterNot { it.songKey in recentKeys }.ifEmpty { basePool }
      } else {
        basePool
      }
      val active = _playback.value.currentSong
      val shuffled = if (active != null && _playback.value.isPlaying) {
        listOf(active) + pool.filterNot { it.songKey == active.songKey }.shuffled()
      } else {
        pool.shuffled()
      }
      _catalog.update { it.copy(activeTab = tab, flowMixTracks = shuffled) }
    } else {
      _catalog.update { it.copy(activeTab = tab) }
    }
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

    _catalog.update { it.copy(likedIds = optimisticIds, likeCounts = optimisticCounts) }
    showToast(if (nextLiked) "Liked \"${song.cleanTitle}\"" else "Removed \"${song.cleanTitle}\" from Liked")
    if (nextLiked && _catalog.value.autoDownloadOnLike && _catalog.value.isOnline) {
      val maxAuto = _catalog.value.autoDownloadLimit.maxCount
      val currentOffline = _catalog.value.downloadedSongs.size
      if (maxAuto == null || currentOffline < maxAuto) {
        downloadTrack(song)
      } else {
        showToast("Auto-download limit reached ($maxAuto songs)")
      }
    }

    viewModelScope.launch(Dispatchers.IO) {
      prefs.saveLikedIds(optimisticIds)
      if (song.isLocal) return@launch
      val token = authManager.getIdToken()
      val guestToken = prefs.signedGuestToken
      runCatching { api.toggleLike(key, nextLiked, guestToken, token) }.onSuccess { res ->
        res.guestToken?.takeIf { it.isNotBlank() }?.let { prefs.signedGuestToken = it }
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
    val existingKey = current.firstOrNull { it.equals(clean, ignoreCase = true) }
    val adding = existingKey == null
    val next = if (adding) current + clean else current - existingKey

    val nextSavedTracks = if (adding) {
      val artistSongs = (_artistState.value.allSongs + allKnownSongs() + _catalog.value.discoverResults)
        .filter { com.rhythmx.app.model.HomeMixRotation.matchesSavedArtists(it, setOf(clean)) }
        .take(15)
      (artistSongs + _catalog.value.savedArtistTracks).distinctBy { it.songKey }.take(80)
    } else {
      _catalog.value.savedArtistTracks.filter {
        com.rhythmx.app.model.HomeMixRotation.matchesSavedArtists(it, next)
      }
    }

    val rotatedSeed = _catalog.value.homeMixSeed + 17L
    _catalog.update {
      it.copy(
        followedArtists = next,
        savedArtistTracks = nextSavedTracks,
        homeMixSeed = rotatedSeed,
      )
    }

    viewModelScope.launch(Dispatchers.IO) {
      prefs.saveFollowedArtists(next)
      prefs.saveSavedArtistTracks(nextSavedTracks)
      if (adding) {
        val matchedCount = nextSavedTracks.count {
          com.rhythmx.app.model.HomeMixRotation.matchesSavedArtists(it, setOf(clean))
        }
        if (matchedCount < 5) {
          val fetched = runCatching { api.fetchArtistProfile(artistName = clean, page = 0) }.getOrNull()
          val extra = fetched?.topSongs.orEmpty().take(15)
          if (extra.isNotEmpty() && _catalog.value.followedArtists.any { it.equals(clean, true) }) {
            val merged = (extra + _catalog.value.savedArtistTracks).distinctBy { it.songKey }.take(80)
            prefs.saveSavedArtistTracks(merged)
            _catalog.update {
              it.copy(
                savedArtistTracks = merged,
                homeMixSeed = it.homeMixSeed + 1L,
              )
            }
          }
        }
      }
    }

    if (adding) {
      showToast("Saved $clean — their songs will lead your Home feed!")
    } else {
      showToast("Removed $clean from saved artists")
    }
  }

  fun recordRecentSearch(query: String) {
    if (prefs.pauseSearchHistory) return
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

  fun clearSearchHistory() {
    clearRecentSearches()
    showToast("Search history cleared")
  }

  fun clearListenHistory() {
    prefs.saveRecentTracks(emptyList())
    prefs.clearDailyListeningStats()
    _catalog.update { it.copy(recentSongs = emptyList()) }
    _listeningStats.value = emptyMap()
    _audioSettings.update { it.copy(dailyListeningSeconds = emptyMap()) }
    showToast("Listen history & stats cleared")
  }

  private var discoverJob: Job? = null
  private var artistPrefetchJob: Job? = null

  private fun prefetchArtistQuietly(summary: ArtistSummaryDto) {
    if (api.cachedArtistProfile(summary.id, summary.name) != null) return
    artistPrefetchJob?.cancel()
    artistPrefetchJob = viewModelScope.launch {
      delay(80)
      runCatching {
        api.fetchArtistProfile(artistId = summary.id, artistName = summary.name, page = 0)
      }
    }
  }

  fun searchUnlimitedCatalog(
    query: String,
    category: String = _catalog.value.discoverCategory,
  ) {
    val cleanQuery = query.trim()
    val safeCat = category.ifBlank { "trending" }
    discoverJob?.cancel()
    artistSearchJob?.cancel()

    val cachedArtists = if (cleanQuery.length >= 2) api.cachedArtistSearch(cleanQuery) else null
    _catalog.update {
      it.copy(
        discoverCategory = safeCat,
        isDiscoverLoading = cleanQuery.length != 1,
        isSearchingArtists = cleanQuery.length >= 2 && cachedArtists == null,
        artistSearchResults = when {
          cleanQuery.length < 2 -> emptyList()
          cachedArtists != null -> cachedArtists
          else -> it.artistSearchResults
        },
      )
    }

    if (cachedArtists != null && cachedArtists.isNotEmpty()) {
      prefetchArtistQuietly(cachedArtists.first())
    }

    if (cleanQuery.length == 1) {
      return
    }

    // 1. Fast, independent Artist Search (never blocked by track discovery!)
    if (cleanQuery.length >= 2 && cachedArtists == null) {
      artistSearchJob = viewModelScope.launch {
        delay(110)
        val artists = runCatching { api.searchArtists(cleanQuery) }.getOrDefault(emptyList())
        _catalog.update { state ->
          state.copy(
            artistSearchResults = artists,
            isSearchingArtists = false,
          )
        }
        if (artists.isNotEmpty()) {
          prefetchArtistQuietly(artists.first())
        }
      }
    }

    // 2. Worldwide Song Discovery (including middle-lyric matching)
    discoverJob = viewModelScope.launch {
      if (cleanQuery.length >= 2) {
        val wordCount = cleanQuery.split(Regex("""\s+""")).count { it.isNotBlank() }
        delay(if (wordCount >= 3) 260 else 160)
      }
      val tracks = runCatching {
        api.searchUnlimitedCatalog(query = cleanQuery, category = safeCat, limit = 24)
      }.getOrDefault(emptyList())
      val ranked = com.rhythmx.app.model.TrackRanking.rankAndDeduplicate(
        songs = tracks,
        rawQuery = cleanQuery,
        limit = 24,
      )
      _catalog.update { state ->
        state.copy(
          discoverResults = ranked,
          isDiscoverLoading = false,
        )
      }
    }
  }

  private var homeWorldJob: Job? = null
  private var homeRotationJob: Job? = null

  private fun startHomeRotationTicker() {
    homeRotationJob?.cancel()
    homeRotationJob = viewModelScope.launch {
      while (isActive) {
        delay(75_000L)
        if (_catalog.value.activeTab == AppTab.HOME && (_catalog.value.songs.isNotEmpty() || _catalog.value.savedArtistTracks.isNotEmpty())) {
          val nextSeed = _catalog.value.homeMixSeed + 1L
          _catalog.update { it.copy(homeMixSeed = nextSeed) }
        }
      }
    }
  }

  fun reshuffleHomeMix() {
    val nextSeed = _catalog.value.homeMixSeed + System.nanoTime().and(0xFFFFL) + 1L
    _catalog.update { it.copy(homeMixSeed = nextSeed) }
    loadHomeWorldMix(_catalog.value.homeWorldCategory)
    showToast("Fresh mix loaded across Home & Carousel")
  }

  fun loadHomeWorldMix(category: String = _catalog.value.homeWorldCategory) {
    val safeCat = category.ifBlank { "odia" }
    val seed = (_catalog.value.homeMixSeed and 0x7FFFFFFFL).coerceAtLeast(1L)
    homeWorldJob?.cancel()
    _catalog.update { it.copy(homeWorldCategory = safeCat, isHomeWorldLoading = true) }
    homeWorldJob = viewModelScope.launch {
      val rawTracks = runCatching {
        api.searchUnlimitedCatalog(query = "", category = safeCat, limit = 14, seed = seed)
      }.getOrDefault(emptyList())
      val tracks = com.rhythmx.app.model.TrackRanking.rankAndDeduplicate(
        songs = rawTracks,
        rawQuery = "",
        limit = 14,
      )
      val rotated = com.rhythmx.app.model.HomeMixRotation.buildRotatingShelf(tracks, seed, "world:$safeCat")
      _catalog.update { state ->
        state.copy(
          homeWorldMix = if (rotated.isNotEmpty()) rotated else state.homeWorldMix,
          isHomeWorldLoading = false,
        )
      }
    }
  }

  fun isSavedInLibrary(song: SongDto): Boolean {
    if (!song.isExternal) return true
    val u = song.url.trim().lowercase()
    val candBase = com.rhythmx.app.model.TrackRanking.canonicalBaseTitle(song.title, song.resolvedArtist)
    val candArtists = com.rhythmx.app.model.TrackRanking.artistTokenSet(song.title, song.resolvedArtist)
    return _catalog.value.songs.any { existing ->
      if (u.isNotBlank() && existing.url.trim().lowercase() == u) return@any true
      val exBase = com.rhythmx.app.model.TrackRanking.canonicalBaseTitle(existing.title, existing.resolvedArtist)
      if (candBase.isBlank() || exBase != candBase) return@any false
      val exArtists = com.rhythmx.app.model.TrackRanking.artistTokenSet(existing.title, existing.resolvedArtist)
      candArtists.isEmpty() || exArtists.isEmpty() || candArtists.any { it in exArtists }
    }
  }

  fun saveDiscoverTrackToLibrary(song: SongDto) {
    val key = song.songKey
    if (!song.isExternal || isSavedInLibrary(song)) {
      showToast("\"${song.cleanTitle}\" is already in Library")
      return
    }
    if (key in _catalog.value.savingExternalKeys) return
    viewModelScope.launch {
      val token = authManager.getIdToken(forceRefresh = true)
      if (token.isNullOrBlank()) {
        _modals.update { it.copy(showAuthSheet = true) }
        showToast("Sign in to save tracks to your Library")
        return@launch
      }
      _catalog.update { it.copy(savingExternalKeys = it.savingExternalKeys + key) }
      runCatching {
        api.createSong(
          token = token,
          title = song.cleanTitle,
          artist = song.resolvedArtist,
          language = song.language.ifBlank { "Unknown" },
          mood = song.mood ?: "Auto",
          url = song.url,
          imageUrl = song.imageUrl,
          duration = song.duration,
        )
      }.onSuccess { saved ->
        if (saved != null) {
          val nextSongs = (_catalog.value.songs + saved).distinctBy { it.songKey }
          prefs.saveCachedCatalog(nextSongs)
          _catalog.update {
            it.copy(
              songs = nextSongs,
              savingExternalKeys = it.savingExternalKeys - key,
            )
          }
          showToast("Saved \"${song.cleanTitle}\" to Library!")
        } else {
          _catalog.update { it.copy(savingExternalKeys = it.savingExternalKeys - key) }
          showToast("Could not save track")
        }
      }.onFailure { err ->
        _catalog.update { it.copy(savingExternalKeys = it.savingExternalKeys - key) }
        showToast(FriendlyErrors.fromThrowable(err, "Unable to save track", _catalog.value.isOnline))
      }
    }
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
      val merged = (extracted + _catalog.value.localSongs).distinctBy { it.songKey }
      prefs.saveLocalTracks(merged)
      _catalog.update { it.copy(localSongs = merged, libraryFilter = LibraryFilter.LOCAL) }
      showToast("Imported ${extracted.size} offline track(s)")
    }
  }

  fun downloadTrack(song: SongDto) {
    val rawKey = song.songKey.removePrefix("dl-")
    val dlKey = "dl-$rawKey"
    val existing = _catalog.value.downloadedSongs.any { it.songKey == dlKey || it.songKey == rawKey }
    if (existing) {
      showToast("\"${song.cleanTitle}\" is already in Downloads")
      return
    }
    if (rawKey in _catalog.value.downloadingSongKeys) {
      showToast("Download already in progress...")
      return
    }
    if (song.isLocal && !song.url.startsWith("http")) {
      showToast("Track is already stored locally on device")
      return
    }
    if (prefs.downloadWifiOnly && !isOnUnmeteredWifi(getApplication())) {
      showToast("Wi-Fi only downloads active — disable in Storage settings to download over mobile data")
      return
    }

    viewModelScope.launch {
      _catalog.update { it.copy(downloadingSongKeys = it.downloadingSongKeys + (rawKey to 0.03f)) }
      showToast("Downloading \"${song.cleanTitle}\"...")
      runCatching {
        api.downloadTrackOffline(song) { progress ->
          _catalog.update { state ->
            state.copy(downloadingSongKeys = state.downloadingSongKeys + (rawKey to progress))
          }
        }
      }.onSuccess { savedSong ->
        val nextDownloaded = (listOf(savedSong) + _catalog.value.downloadedSongs).distinctBy { it.songKey }
        prefs.saveDownloadedTracks(nextDownloaded)
        _catalog.update { state ->
          state.copy(
            downloadedSongs = nextDownloaded,
            downloadingSongKeys = state.downloadingSongKeys - rawKey,
          )
        }
        showToast("Saved \"${song.cleanTitle}\" to Downloads")
      }.onFailure { err ->
        _catalog.update { state ->
          state.copy(downloadingSongKeys = state.downloadingSongKeys - rawKey)
        }
        if (!_catalog.value.isOnline) {
          showToast(FriendlyErrors.OFFLINE_ACTION_MSG)
          return@onFailure
        }
        val fallbackStarted = api.enqueueSystemDownload(song)
        if (fallbackStarted) {
          showToast("Downloading to system Downloads...")
        } else {
          showToast(FriendlyErrors.fromThrowable(err, "Unable to download track", _catalog.value.isOnline))
        }
      }
    }
  }

  fun deleteDownloadedTrack(song: SongDto) {
    api.deleteOfflineDownloadFile(song)
    val next = _catalog.value.downloadedSongs.filterNot { it.songKey == song.songKey }
    prefs.saveDownloadedTracks(next)
    _catalog.update { it.copy(downloadedSongs = next) }
    showToast("Removed from Downloads")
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
    runCatching {
      activity.startActivity(Intent.createChooser(intent, "Share Track"))
    }.onFailure {
      showToast("Unable to open share sheet")
    }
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
        val audioUrl = api.uploadMediaAsset(
          token = token,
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
          api.uploadMediaAsset(
            token = token,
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
          _catalog.update { it.copy(songs = (listOf(created) + it.songs).distinctBy { s -> s.songKey }) }
        } else {
          refreshCatalog()
        }
      }.onSuccess {
        _upload.value = StudioUploadSlice()
        showToast("Published \"$title\" to RhythmX!")
        onSuccess()
      }.onFailure { err ->
        _upload.value = StudioUploadSlice()
        showToast(FriendlyErrors.fromThrowable(err, "Upload failed", _catalog.value.isOnline))
      }
    }
  }

  fun publishBatchToCloud(
    drafts: List<BatchAudioDraft>,
    onSuccess: () -> Unit,
  ) {
    if (drafts.isEmpty()) return
    viewModelScope.launch {
      val token = authManager.getIdToken(forceRefresh = true)
      if (token.isNullOrBlank()) {
        _modals.update { it.copy(showAuthSheet = true) }
        showToast("Please sign in first to upload tracks")
        return@launch
      }

      val total = drafts.size
      _upload.value = StudioUploadSlice(isUploading = true, progress = 0.02f, stage = "Preparing $total tracks...")
      val uploadedBodies = mutableListOf<com.rhythmx.app.data.SongCreateBody>()

      runCatching {
        drafts.forEachIndexed { idx, draft ->
          val baseFraction = idx.toFloat() / total.toFloat()
          val sliceSpan = 0.90f / total.toFloat()
          val audioUrl = api.uploadMediaAsset(
            token = token,
            uri = draft.audioUri,
            resourceType = "video",
            fallbackName = "track_${idx + 1}.mp3",
            onProgress = { p ->
              _upload.value = StudioUploadSlice(
                isUploading = true,
                progress = (baseFraction * 0.90f + p * sliceSpan * 0.85f).coerceIn(0.02f, 0.92f),
                stage = "Uploading ${idx + 1}/$total: ${draft.title} (${(p * 100).toInt()}%)",
              )
            },
          )
          val imageUrl = draft.coverUri?.let { cUri ->
            api.uploadMediaAsset(
              token = token,
              uri = cUri,
              resourceType = "image",
              fallbackName = "cover_${idx + 1}.jpg",
              onProgress = {},
            )
          }
          uploadedBodies += com.rhythmx.app.data.SongCreateBody(
            title = draft.title.trim(),
            artist = draft.artist.trim().ifBlank { "Unknown Artist" },
            mood = draft.mood.trim().ifBlank { "All Hits" },
            url = audioUrl,
            imageUrl = imageUrl,
            language = draft.language.trim().ifBlank { "Hindi" },
            duration = draft.durationSec,
          )
        }

        _upload.value = StudioUploadSlice(isUploading = true, progress = 0.95f, stage = "Saving $total tracks to RhythmX...")
        val created = api.createSongsBatch(token = token, tracks = uploadedBodies)
        if (created.isNotEmpty()) {
          _catalog.update { it.copy(songs = (created + it.songs).distinctBy { s -> s.songKey }) }
        } else {
          refreshCatalog()
        }
        created.size
      }.onSuccess { count ->
        _upload.value = StudioUploadSlice()
        showToast("Uploaded $count tracks to RhythmX!")
        onSuccess()
      }.onFailure { err ->
        _upload.value = StudioUploadSlice()
        showToast(FriendlyErrors.fromThrowable(err, "Batch upload failed", _catalog.value.isOnline))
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
        showToast(FriendlyErrors.fromThrowable(err, "Failed to update track", _catalog.value.isOnline))
      }
    }
  }

  fun confirmDeleteSong(song: SongDto) {
    viewModelScope.launch {
      if (song.id.startsWith("dl-")) {
        deleteDownloadedTrack(song)
        _modals.update { it.copy(deletingSong = null) }
        return@launch
      }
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
        showToast(FriendlyErrors.fromThrowable(err, "Could not delete track", _catalog.value.isOnline))
      }
    }
  }

  // ---- Listen Together / Party Sync ----

  fun setPartyUsername(name: String) {
    val clean = name.take(28)
    prefs.partyUsername = clean
    _party.update { it.copy(username = clean) }
  }

  fun createPartySession() {
    val active = _playback.value.currentSong ?: _catalog.value.songs.firstOrNull()
    if (active == null) {
      showToast("Play a song first to host Listen Together")
      return
    }
    if (_playback.value.currentSong == null) {
      playSong(active, _catalog.value.songs, openExpanded = false)
    }
    val displayName = _party.value.username.trim().ifBlank { _authUser.value?.displayName ?: "Listener" }
    prefs.partyUsername = displayName
    viewModelScope.launch {
      val shareable = resolveShareablePartySong(active)
      if (shareable == null) {
        showToast("Offline local tracks without a cloud match can't be shared live. Pick any online or Discover track.")
        return@launch
      }
      currentShareablePartySong = shareable
      api.calibrateServerClock(3)
      val currentPosMs = controller?.currentPosition?.coerceAtLeast(0L) ?: _positionMs.value
      runCatching {
        api.createPartyRoom(
          song = shareable,
          currentTime = currentPosMs / 1000.0,
          isPlaying = _playback.value.isPlaying,
        )
      }.onSuccess { room ->
        partyPollJob?.cancel()
        guestAnchor = null
        lastAppliedSeq = 0L
        lastAppliedServerMs = 0L
        pendingGuestSnap = false
        isGuestWarpingSpeed = false
        hostSyncSeq = 1L
        lastRemoteSeekAtMs = 0L
        lastRestSyncAtMs = System.currentTimeMillis()
        _party.value = PartySlice(
          roomId = room.id,
          hostKey = room.hostKey,
          isHost = true,
          username = displayName,
          syncOffsetMs = _party.value.syncOffsetMs,
          statusMessage = "Connecting live room...",
        )
        val authToken = authManager.getIdToken()
        pusherClient.connect(room.id, room.joinToken, authToken)
        startPartyHeartbeat()
        startPartyClockCalibration()
        syncHostRoomRestAsync(currentTimeSec = currentPosMs / 1000.0)
        showToast("Room live! Share code ${room.id}")
      }.onFailure { err ->
        showToast(FriendlyErrors.fromThrowable(err, "Failed to create room", _catalog.value.isOnline))
      }
    }
  }

  fun joinPartyByInput(rawInput: String) {
    val roomId = extractPartyId(rawInput)
    if (roomId == null) {
      showToast("Enter a valid 24-char Room ID or invite link")
      return
    }
    val displayName = _party.value.username.trim().ifBlank { _authUser.value?.displayName ?: "Listener" }
    viewModelScope.launch {
      withContext(Dispatchers.IO) { prefs.partyUsername = displayName }
      api.calibrateServerClock(3)
      runCatching { api.fetchPartyRoom(roomId) }.onSuccess { room ->
        partyHeartbeatJob?.cancel()
        lastAppliedSeq = room.syncSeq
        lastAppliedServerMs = room.updatedAt.takeIf { it > 0L } ?: room.serverTime
        lastRemoteSeekAtMs = 0L
        isGuestWarpingSpeed = false
        _party.value = PartySlice(
          roomId = room.id,
          isHost = false,
          username = displayName,
          syncOffsetMs = _party.value.syncOffsetMs,
          statusMessage = "Syncing with host...",
        )
        val authToken = authManager.getIdToken()
        pusherClient.connect(room.id, room.joinToken, authToken)
        startGuestPollingFallback(room.id)
        startPartyClockCalibration()
        room.song?.let { partySong ->
          val anchorMs = room.updatedAt.takeIf { it > 0L }
            ?: room.serverTime.takeIf { it > 0L }
            ?: api.estimatedServerNowMs()
          val anchor = PartySyncEngine.PartySyncAnchor(
            songKey = partySong.songKey,
            basePosMs = (room.currentTime * 1000.0).toLong().coerceAtLeast(0L),
            anchorServerMs = anchorMs,
            isPlaying = room.isPlaying,
            playbackRate = room.playbackRate.coerceIn(0.5f, 2f),
            syncSeq = room.syncSeq,
          )
          guestAnchor = anchor
          pendingGuestSnap = true
          val initialTargetMs = PartySyncEngine.computeTargetPositionMs(
            anchor = anchor,
            estimatedServerNowMs = api.estimatedServerNowMs(),
            manualOffsetMs = _party.value.syncOffsetMs,
          )
          loadGuestPartyMedia(
            incomingSong = partySong,
            initialSeekMs = initialTargetMs,
            shouldPlay = room.isPlaying,
            playbackRate = anchor.playbackRate,
          )
        }
        showToast("Joined Listen Together • Tight Sync active")
      }.onFailure { err ->
        showToast(FriendlyErrors.fromThrowable(err, "Room not found or ended", _catalog.value.isOnline))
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
      showToast("Disconnected from Listen Together")
    }
  }

  private fun leavePartyInternal() {
    partyHeartbeatJob?.cancel()
    partyPollJob?.cancel()
    clockCalibrationJob?.cancel()
    guestAnchor = null
    pendingGuestSnap = false
    if (isGuestWarpingSpeed) {
      isGuestWarpingSpeed = false
      controller?.setPlaybackSpeed(_playback.value.playbackSpeed)
    }
    pusherClient.disconnect()
    _party.update { old -> PartySlice(username = old.username, syncOffsetMs = old.syncOffsetMs) }
  }

  private fun startPartyClockCalibration() {
    clockCalibrationJob?.cancel()
    clockCalibrationJob = viewModelScope.launch {
      while (isActive && _party.value.roomId != null) {
        delay(35_000L)
        if (_party.value.roomId != null) {
          api.calibrateServerClock(2)
        }
      }
    }
  }

  fun sendPartyReaction(emoji: String) {
    spawnFloatingReaction(emoji)
    pusherClient.sendReaction(emoji)
  }

  fun sendPartyChat(text: String) {
    val clean = text.trim()
    if (clean.isBlank()) return
    val author = _party.value.username.trim().ifBlank { _authUser.value?.displayName ?: "You" }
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
    val currentOffset = _party.value.syncOffsetMs
    val nextOffset = (currentOffset + deltaMs).coerceIn(-3000, 3000)
    val appliedDelta = nextOffset - currentOffset
    _party.update { it.copy(syncOffsetMs = nextOffset) }
    if (!_party.value.isHost && _party.value.roomId != null && appliedDelta != 0) {
      controller?.let { mc ->
        val nextPos = (mc.currentPosition + appliedDelta).coerceAtLeast(0L)
        mc.seekTo(nextPos)
        _positionMs.value = nextPos
      }
    }
  }

  private fun startPartyHeartbeat() {
    partyHeartbeatJob?.cancel()
    partyHeartbeatJob = viewModelScope.launch {
      while (isActive && _party.value.isHost) {
        delay(5_000L)
        if (_playback.value.isPlaying) {
          pushHostSyncSnapshot()
          val now = System.currentTimeMillis()
          if (now - lastRestSyncAtMs >= 12_000L) {
            lastRestSyncAtMs = now
            syncHostRoomRestAsync()
          }
        }
      }
    }
  }

  private fun startGuestPollingFallback(roomId: String) {
    partyPollJob?.cancel()
    partyPollJob = viewModelScope.launch {
      while (isActive && !_party.value.isHost && _party.value.roomId == roomId) {
        delay(if (_party.value.isConnected) 12_000L else 2_500L)
        if (_party.value.isHost || _party.value.roomId != roomId) break
        runCatching { api.fetchPartyRoom(roomId) }.onSuccess { room ->
          val anchorMs = room.updatedAt.takeIf { it > 0L } ?: room.serverTime
          handleRemotePartySync(
            PartySyncEvent(
              song = room.song,
              currentTime = room.currentTime,
              isPlaying = room.isPlaying,
              playbackRate = room.playbackRate,
              syncSeq = room.syncSeq,
              updatedAt = anchorMs,
              serverTime = room.serverTime,
            ),
            fromServer = true,
          )
        }
      }
    }
  }

  private fun syncHostRoomRestAsync(
    currentTimeSec: Double? = null,
    isPlaying: Boolean? = null,
    songOverride: SongDto? = null,
  ) {
    val p = _party.value
    val roomId = p.roomId ?: return
    val hostKey = p.hostKey ?: return
    if (!p.isHost) return
    val snap = _playback.value
    val mc = controller
    val posSec = currentTimeSec ?: ((mc?.currentPosition?.coerceAtLeast(0L) ?: _positionMs.value) / 1000.0)
    val srvMs = api.estimatedServerNowMs()
    val seq = ++hostSyncSeq
    val candidate = songOverride ?: snap.currentSong
    val syncSong = candidate?.let { s ->
      val u = api.resolveStreamUrl(s)
      if (!s.isLocal && !s.id.startsWith("dl-") && (u.startsWith("http") || u.startsWith("/"))) {
        s
      } else {
        currentShareablePartySong
      }
    }
    viewModelScope.launch {
      lastRestSyncAtMs = System.currentTimeMillis()
      runCatching {
        api.updatePartyRoom(
          roomId = roomId,
          hostKey = hostKey,
          song = syncSong,
          currentTime = posSec,
          isPlaying = isPlaying ?: snap.isPlaying,
          playbackRate = snap.playbackSpeed,
          syncSeq = seq,
          updatedAt = srvMs,
        )
      }
    }
  }

  private fun pushHostSyncSnapshot() {
    val p = _party.value
    if (!p.isHost || p.roomId == null) return
    val snap = _playback.value
    val mc = controller
    val posMs = mc?.currentPosition?.coerceAtLeast(0L) ?: _positionMs.value
    val playing = mc?.isPlaying ?: snap.isPlaying
    val srvMs = api.estimatedServerNowMs()
    val seq = ++hostSyncSeq
    val partySong = snap.currentSong?.let { s ->
      val u = api.resolveStreamUrl(s)
      if (!s.isLocal && !s.id.startsWith("dl-") && (u.startsWith("http") || u.startsWith("/"))) {
        s
      } else {
        currentShareablePartySong
      }
    }
    val event = PartySyncEvent(
      song = partySong,
      currentTime = posMs / 1000.0,
      isPlaying = playing,
      playbackRate = snap.playbackSpeed,
      syncSeq = seq,
      updatedAt = srvMs,
      serverTime = srvMs,
    )
    pusherClient.sendClientSync(event)
  }

  private fun loadGuestPartyMedia(
    incomingSong: SongDto,
    initialSeekMs: Long,
    shouldPlay: Boolean,
    playbackRate: Float,
  ) {
    val rawUrl = api.resolveStreamUrl(incomingSong)
    if (!rawUrl.startsWith("http") && !rawUrl.startsWith("/")) {
      viewModelScope.launch {
        val healed = resolveShareablePartySong(incomingSong)
        if (healed != null) {
          applyGuestPartySongImmediate(healed, initialSeekMs, shouldPlay, playbackRate)
        } else {
          showToast("Host selected an offline track not available online.")
        }
      }
      return
    }
    applyGuestPartySongImmediate(incomingSong, initialSeekMs, shouldPlay, playbackRate)
  }

  private fun applyGuestPartySongImmediate(
    incomingSong: SongDto,
    initialSeekMs: Long,
    shouldPlay: Boolean,
    playbackRate: Float,
  ) {
    val singleQueue = listOf(incomingSong)
    val item = incomingSong.toMediaItem()
    _positionMs.value = initialSeekMs
    onActiveSongUpdated(incomingSong)
    _playback.update {
      it.copy(
        currentSong = incomingSong,
        queue = singleQueue,
        isMiniDismissed = false,
        isBuffering = true,
      )
    }
    val mc = controller
    if (mc != null) {
      pendingControllerPlay = shouldPlay
      mc.stop()
      mc.setMediaItems(listOf(item), 0, initialSeekMs)
      mc.prepare()
      mc.setPlaybackSpeed(playbackRate)
      mc.volume = if (_playback.value.isMuted) 0f else 1f
      if (shouldPlay) mc.play() else mc.pause()
    } else {
      pendingControllerPlay = shouldPlay
    }
  }

  private fun handleRemotePartySync(event: PartySyncEvent, fromServer: Boolean = false) {
    if (_party.value.isHost) return
    viewModelScope.launch {
      partySyncMutex.withLock {
        if (_party.value.isHost || _party.value.roomId == null) return@withLock
        val incomingSong = event.song
        val activeSong = _playback.value.currentSong
        val activeKey = activeSong?.songKey
        val songKey = incomingSong?.songKey ?: activeKey ?: return@withLock
        val eventServerMs = when {
          event.updatedAt > 0L -> event.updatedAt
          event.serverTime > 0L -> event.serverTime
          else -> api.estimatedServerNowMs()
        }

        val activeResolvedUrl = activeSong?.let { api.resolveStreamUrl(it) }.orEmpty()
        val incomingResolvedUrl = incomingSong?.let { api.resolveStreamUrl(it) }.orEmpty()
        val isTrackChanged = incomingSong != null && (
          activeSong == null ||
            incomingSong.songKey != activeSong.songKey ||
            (incomingResolvedUrl.isNotBlank() && incomingResolvedUrl != activeResolvedUrl)
          )

        if (!isTrackChanged && event.syncSeq > 0L && event.syncSeq < lastAppliedSeq) {
          return@withLock
        }
        if (!isTrackChanged && fromServer && eventServerMs in 1L..(lastAppliedServerMs - 120L)) {
          return@withLock
        }
        if (event.syncSeq > lastAppliedSeq) lastAppliedSeq = event.syncSeq
        if (eventServerMs > lastAppliedServerMs) lastAppliedServerMs = eventServerMs

        val anchor = PartySyncEngine.PartySyncAnchor(
          songKey = songKey,
          basePosMs = (event.currentTime * 1000.0).toLong().coerceAtLeast(0L),
          anchorServerMs = eventServerMs,
          isPlaying = event.isPlaying,
          playbackRate = event.playbackRate.coerceIn(0.5f, 2f),
          syncSeq = event.syncSeq,
        )
        guestAnchor = anchor

        if (isTrackChanged) {
          pendingGuestSnap = true
          val initialTargetMs = PartySyncEngine.computeTargetPositionMs(
            anchor = anchor,
            estimatedServerNowMs = api.estimatedServerNowMs(),
            manualOffsetMs = _party.value.syncOffsetMs,
          )
          loadGuestPartyMedia(
            incomingSong = incomingSong,
            initialSeekMs = initialTargetMs,
            shouldPlay = event.isPlaying,
            playbackRate = anchor.playbackRate,
          )
          return@withLock
        }

        val mc = controller ?: return@withLock
        if (event.isPlaying && !mc.playWhenReady) {
          mc.play()
        } else if (!event.isPlaying && mc.playWhenReady) {
          mc.pause()
        }

        if (mc.playbackState == Player.STATE_READY) {
          applyGuestPhaseLock(isSnapWindow = pendingGuestSnap)
        }
      }
    }
  }

  private fun applyGuestPhaseLock(isSnapWindow: Boolean) {
    val partyState = _party.value
    if (partyState.isHost || partyState.roomId == null) return
    val anchor = guestAnchor ?: return
    val mc = controller ?: return
    val activeKey = _playback.value.currentSong?.songKey ?: return
    if (activeKey != anchor.songKey || mc.playbackState != Player.STATE_READY) return

    val targetMs = PartySyncEngine.computeTargetPositionMs(
      anchor = anchor,
      estimatedServerNowMs = api.estimatedServerNowMs(),
      manualOffsetMs = partyState.syncOffsetMs,
    )
    val actualMs = mc.currentPosition.coerceAtLeast(0L)
    val decision = PartySyncEngine.decideDriftCorrection(
      targetPosMs = targetMs,
      actualPosMs = actualMs,
      baseSpeed = anchor.playbackRate,
      currentlyWarping = isGuestWarpingSpeed,
      isSnapWindow = isSnapWindow,
    )

    when (decision) {
      is PartySyncEngine.SyncDecision.HardSeek -> {
        val now = System.currentTimeMillis()
        val cooldown = if (isSnapWindow) 220L else 650L
        if (now - lastRemoteSeekAtMs > cooldown) {
          lastRemoteSeekAtMs = now
          pendingGuestSnap = false
          isGuestWarpingSpeed = false
          mc.seekTo(decision.targetPosMs)
          mc.setPlaybackSpeed(anchor.playbackRate)
          _positionMs.value = decision.targetPosMs
        }
      }

      is PartySyncEngine.SyncDecision.MicroNudge -> {
        pendingGuestSnap = false
        isGuestWarpingSpeed = true
        if (kotlin.math.abs(mc.playbackParameters.speed - decision.speed) > 0.006f) {
          mc.setPlaybackSpeed(decision.speed)
        }
      }

      is PartySyncEngine.SyncDecision.Locked -> {
        pendingGuestSnap = false
        if (isGuestWarpingSpeed || kotlin.math.abs(mc.playbackParameters.speed - decision.speed) > 0.006f) {
          mc.setPlaybackSpeed(decision.speed)
        }
        isGuestWarpingSpeed = false
      }
    }
  }

  fun clearLocalCache() {
    _catalog.update { it.copy(recentSearches = emptyList()) }
    viewModelScope.launch(Dispatchers.IO) {
      runCatching {
        getApplication<Application>().cacheDir?.listFiles()?.forEach { file ->
          file.deleteRecursively()
        }
      }
      prefs.saveRecentSearches(emptyList())
    }
    showToast("Audio & image cache cleared")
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
    if (active != null && _catalog.value.themePalette == AppThemePalette.CRIMSON) {
      val cachedPalette = lastArtworkPalette
      if (cachedPalette.isNotEmpty()) {
        _dynamicTheme.value = generateDynamicThemeColors(cachedPalette.first(), mode, cachedPalette)
      }
      updateDynamicThemeForSong(active)
    } else {
      val seed = themePaletteSeedRgb(_catalog.value.themePalette)
      _dynamicTheme.value = generateDynamicThemeColors(seed, mode, listOf(seed))
    }
  }

  fun setAppearanceMode(mode: AppAppearanceMode) {
    prefs.appearanceMode = mode
    _catalog.update { it.copy(appearanceMode = mode) }
  }

  fun setThemePalette(palette: AppThemePalette) {
    prefs.themePalette = palette
    _catalog.update { it.copy(themePalette = palette) }
    val seed = if (palette == AppThemePalette.CRIMSON && lastArtworkPalette.isNotEmpty()) {
      lastArtworkPalette.first()
    } else {
      themePaletteSeedRgb(palette)
    }
    _dynamicTheme.value = generateDynamicThemeColors(seed, _catalog.value.paletteMode, listOf(seed))
    showToast("Theme updated: ${palette.label}")
  }

  fun setGlassEffectEnabled(enabled: Boolean) {
    prefs.glassEffectEnabled = enabled
    _catalog.update { it.copy(glassEffectEnabled = enabled) }
  }

  fun setGlassBlurDp(blurDp: Float) {
    val safe = blurDp.coerceIn(6f, 32f)
    prefs.glassBlurDp = safe
    _catalog.update { it.copy(glassBlurDp = safe) }
  }

  fun setGlassOpacity(opacity: Float) {
    val safe = opacity.coerceIn(0.10f, 0.85f)
    prefs.glassOpacity = safe
    _catalog.update { it.copy(glassOpacity = safe) }
  }

  fun setGlassVibrancy(vibrancy: Float) {
    val safe = vibrancy.coerceIn(0.80f, 2.20f)
    prefs.glassVibrancy = safe
    _catalog.update { it.copy(glassVibrancy = safe) }
  }

  fun setHapticIntensity(intensity: HapticIntensity) {
    prefs.hapticIntensity = intensity
    _catalog.update { it.copy(hapticIntensity = intensity) }
  }

  fun setManualSkipCrossfade(enabled: Boolean) {
    prefs.manualSkipCrossfadeEnabled = enabled
    _catalog.update { it.copy(manualSkipCrossfadeEnabled = enabled) }
  }

  fun setCrossmixStyle(style: CrossmixStyle) {
    prefs.crossmixStyle = style
    _catalog.update { it.copy(crossmixStyle = style) }
  }

  fun setShowBestPartEnabled(enabled: Boolean) {
    prefs.showBestPartEnabled = enabled
    _catalog.update { it.copy(showBestPartEnabled = enabled) }
  }

  fun setTranslateTargetLanguage(lang: String) {
    prefs.translateTargetLanguage = lang
    _catalog.update { it.copy(translateTargetLanguage = lang) }
  }

  fun setAutoTranslateLyrics(enabled: Boolean) {
    prefs.autoTranslateLyrics = enabled
    _catalog.update { it.copy(autoTranslateLyrics = enabled) }
    if (enabled && _lyricsInsights.value.lyrics.isNotEmpty()) {
      translateActiveLyrics(_catalog.value.translateTargetLanguage, silent = true)
    } else if (!enabled) {
      clearTranslatedLyrics()
    }
  }

  fun setAutoDownloadOnLike(enabled: Boolean) {
    prefs.autoDownloadOnLike = enabled
    _catalog.update { it.copy(autoDownloadOnLike = enabled) }
  }

  fun setAutoDownloadLimit(limit: AutoDownloadLimit) {
    prefs.autoDownloadLimit = limit
    _catalog.update { it.copy(autoDownloadLimit = limit) }
    showToast("Auto-download limit set to ${limit.label}")
  }

  fun openSongShareCard(song: SongDto) {
    _modals.update { it.copy(shareCardSong = song) }
  }

  fun closeSongShareCard() {
    _modals.update { it.copy(shareCardSong = null) }
  }

  fun openWrappedStory() {
    _modals.update { it.copy(showWrappedStory = true) }
  }

  fun closeWrappedStory() {
    _modals.update { it.copy(showWrappedStory = false) }
  }

  fun openKaraokeStudio() {
    val song = _playback.value.currentSong
    if (song == null) {
      showToast("Play or select a song first to open Sing Studio")
      return
    }
    karaokeOriginalSong = song
    karaokeUsingExternalStream = false
    karaokeResumePosMs = (controller?.currentPosition ?: _positionMs.value).coerceAtLeast(0L)
    // Disable skipSilenceEnabled while Sing Studio is open so intros never fast-forward ahead of lyrics
    PlaybackService.setSkipSilenceOverride(disable = true, fallbackPref = prefs.skipSilenceEnabled)
    PlaybackService.audioProcessor.karaokeBassPreserve = _playback.value.karaokeBassPreserve
    PlaybackService.audioProcessor.karaokeVocalCut = 1.0f
    PlaybackService.audioProcessor.karaokeEnabled = false
    PlaybackService.audioProcessor.karaokeMuteSong = false
    PlaybackService.audioProcessor.isVisualizerActive = true

    val cached = UvrAiVocalSeparator.getCachedInstrumental(getApplication(), song.songKey)
    _modals.update { it.copy(showKaraokeStudio = true) }
    if (cached != null) {
      applyAiInstrumentalFile(song, cached.absolutePath, karaokeResumePosMs, announce = false)
      loadStudioAlternativesAsync(song)
      return
    }

    // Pause cleanly while separating so zero vocals leak and lyrics never run ahead
    controller?.pause()
    flushAudioSinkNow()
    _playback.update {
      it.copy(
        karaokeEnabled = false,
        karaokeMode = KaraokeMode.TUNE,
        karaokeSourceType = KaraokeSourceType.AI_PREPARING,
        karaokeActiveTrack = null,
        karaokeCandidates = emptyList(),
        karaokeSearchResults = emptyList(),
        karaokeIsManualSearching = false,
        karaokeIsSearching = true,
        karaokeAiProgress = 0.01f,
        karaokeAiStage = "Starting AI Vocal Remover…",
        karaokeAiError = null,
        karaokeLabel = "AI PREPARING…",
        karaokeVocalCut = 1.0f,
      )
    }
    startAiVocalRemovalForSong(song, forceRebuild = false)
    loadStudioAlternativesAsync(song)
  }

  fun retryAiVocalRemoval() {
    val orig = karaokeOriginalSong ?: _playback.value.currentSong ?: return
    controller?.pause()
    karaokeResumePosMs = (controller?.currentPosition ?: _positionMs.value).coerceAtLeast(0L)
    startAiVocalRemovalForSong(orig, forceRebuild = true)
  }

  fun closeKaraokeStudio() {
    karaokeJob?.cancel()
    karaokeJob = null
    karaokeAiJob?.cancel()
    karaokeAiJob = null
    PlaybackService.setSkipSilenceOverride(disable = false, fallbackPref = prefs.skipSilenceEnabled)
    val orig = karaokeOriginalSong
    if (karaokeUsingExternalStream && orig != null) {
      val mc = controller
      val posMs = (mc?.currentPosition ?: _positionMs.value).coerceAtLeast(0L)
      val wasPlaying = mc?.playWhenReady ?: _playback.value.isPlaying
      swapStreamKeepingDisplay(orig, orig, posMs, wasPlaying)
    }
    karaokeOriginalSong = null
    karaokeUsingExternalStream = false
    PlaybackService.audioProcessor.karaokeEnabled = false
    PlaybackService.audioProcessor.karaokeMuteSong = false
    flushAudioSinkNow()
    if (!_playback.value.isPlayerExpanded || _playback.value.playerViewMode != PlayerViewMode.VISUALIZER) {
      PlaybackService.audioProcessor.isVisualizerActive = false
    }
    _playback.update {
      it.copy(
        karaokeEnabled = false,
        karaokeMode = KaraokeMode.TUNE,
        karaokeSourceType = KaraokeSourceType.SEARCHING,
        karaokeActiveTrack = null,
        karaokeCandidates = emptyList(),
        karaokeSearchResults = emptyList(),
        karaokeIsManualSearching = false,
        karaokeIsSearching = false,
        karaokeAiProgress = 0f,
        karaokeAiStage = "",
        karaokeAiError = null,
        karaokeLabel = "",
      )
    }
    _modals.update { it.copy(showKaraokeStudio = false) }
  }

  private fun startAiVocalRemovalForSong(song: SongDto, forceRebuild: Boolean) {
    karaokeAiJob?.cancel()
    val offlineCopy = _catalog.value.downloadedSongs.firstOrNull {
      it.id == "dl-${song.songKey}" || it.songKey == song.songKey
    }
    val sourceUri = when {
      offlineCopy != null && offlineCopy.url.isNotBlank() -> offlineCopy.url
      song.isLocal || song.id.startsWith("dl-") -> song.url
      else -> api.resolveStreamUrl(song)
    }
    if (sourceUri.isBlank()) {
      _playback.update {
        it.copy(
          karaokeIsSearching = false,
          karaokeSourceType = KaraokeSourceType.AI_PREPARING,
          karaokeAiError = "Audio stream URL unavailable for AI separation.",
          karaokeAiStage = "",
        )
      }
      return
    }
    _playback.update {
      it.copy(
        karaokeIsSearching = true,
        karaokeSourceType = KaraokeSourceType.AI_PREPARING,
        karaokeAiProgress = 0.01f,
        karaokeAiStage = "Preparing AI Vocal Remover…",
        karaokeAiError = null,
        karaokeLabel = "AI PREPARING…",
      )
    }
    karaokeAiJob = viewModelScope.launch {
      runCatching {
        UvrAiVocalSeparator.separateToInstrumentalWav(
          context = getApplication(),
          songKey = song.songKey,
          sourceUrlOrPath = sourceUri,
          httpClient = api.httpClient,
          forceRebuild = forceRebuild,
          onProgress = { stage, prog ->
            if (_modals.value.showKaraokeStudio && karaokeOriginalSong?.songKey == song.songKey) {
              _playback.update {
                it.copy(
                  karaokeAiStage = stage,
                  karaokeAiProgress = prog.coerceIn(0f, 1f),
                  karaokeLabel = stage.uppercase(),
                )
              }
            }
          },
        )
      }.onSuccess { wavFile ->
        if (!_modals.value.showKaraokeStudio || karaokeOriginalSong?.songKey != song.songKey) return@onSuccess
        applyAiInstrumentalFile(song, wavFile.absolutePath, karaokeResumePosMs, announce = true)
      }.onFailure { err ->
        if (!_modals.value.showKaraokeStudio || karaokeOriginalSong?.songKey != song.songKey) return@onFailure
        if (err is kotlinx.coroutines.CancellationException) return@onFailure
        _playback.update {
          it.copy(
            karaokeIsSearching = false,
            karaokeSourceType = KaraokeSourceType.AI_PREPARING,
            karaokeAiError = err.message ?: "Could not separate vocals on this device.",
            karaokeAiStage = "",
            karaokeLabel = "RETRY AI TUNE",
          )
        }
        showToast("AI Vocal Remover error — tap Retry or pick another tune")
      }
    }
  }

  private fun applyAiInstrumentalFile(original: SongDto, wavPath: String, startPosMs: Long, announce: Boolean) {
    val fileSong = original.copy(url = Uri.fromFile(java.io.File(wavPath)).toString(), isLocal = true)
    val swapped = swapStreamKeepingDisplay(original, fileSong, startPosMs, autoPlay = true)
    if (!swapped) return
    karaokeUsingExternalStream = true
    PlaybackService.audioProcessor.karaokeMuteSong = false
    PlaybackService.audioProcessor.karaokeEnabled = false
    PlaybackService.audioProcessor.karaokeVocalCut = 0f
    _playback.update {
      it.copy(
        karaokeMode = KaraokeMode.TUNE,
        karaokeSourceType = KaraokeSourceType.AI_INSTRUMENTAL,
        karaokeActiveTrack = null,
        karaokeEnabled = false,
        karaokeVocalCut = 0f,
        karaokeIsSearching = false,
        karaokeAiProgress = 1f,
        karaokeAiStage = "",
        karaokeAiError = null,
        karaokeLabel = "AI INSTRUMENTAL · ZERO VOCALS",
      )
    }
    if (announce) {
      showToast("Pure AI Instrumental ready — sing along!")
    }
  }

  private fun loadStudioAlternativesAsync(song: SongDto) {
    karaokeJob?.cancel()
    karaokeJob = viewModelScope.launch {
      val candidates = runCatching { api.fetchKaraokeTracks(song) }.getOrDefault(emptyList())
      if (!_modals.value.showKaraokeStudio || karaokeOriginalSong?.songKey != song.songKey) return@launch
      _playback.update { it.copy(karaokeCandidates = candidates) }
    }
  }

  private fun resolveKaraokeForSong(song: SongDto) {
    startAiVocalRemovalForSong(song, forceRebuild = false)
    loadStudioAlternativesAsync(song)
  }

  private fun applyExternalInstrumental(original: SongDto, track: SongDto, announce: Boolean) {
    val mc = controller
    val posMs = (mc?.currentPosition ?: _positionMs.value).coerceAtLeast(0L)
    val wasPlaying = mc?.playWhenReady ?: _playback.value.isPlaying
    val swapped = swapStreamKeepingDisplay(original, track, posMs, wasPlaying)
    if (!swapped) return
    karaokeUsingExternalStream = true
    // Real studio instrumental plays cleanly at 100% fidelity without phase-distorting DSP cut
    PlaybackService.audioProcessor.karaokeMuteSong = false
    PlaybackService.audioProcessor.karaokeEnabled = false
    PlaybackService.audioProcessor.karaokeVocalCut = 0f
    val label = KaraokeMatcher.describeTrack(track)
    _playback.update {
      it.copy(
        karaokeMode = KaraokeMode.TUNE,
        karaokeSourceType = KaraokeSourceType.INSTRUMENTAL,
        karaokeActiveTrack = track,
        karaokeEnabled = false,
        karaokeVocalCut = 0f,
        karaokeLabel = "$label · ${track.resolvedArtist}",
      )
    }
    if (announce) {
      showToast("$label loaded — sing along!")
    }
  }

  private fun restoreOriginalStreamIfNeeded(original: SongDto?) {
    if (!karaokeUsingExternalStream || original == null) return
    val mc = controller
    val posMs = (mc?.currentPosition ?: _positionMs.value).coerceAtLeast(0L)
    val wasPlaying = mc?.playWhenReady ?: _playback.value.isPlaying
    if (swapStreamKeepingDisplay(original, original, posMs, wasPlaying)) {
      karaokeUsingExternalStream = false
    }
  }

  private fun swapStreamKeepingDisplay(
    displaySong: SongDto,
    streamSong: SongDto,
    targetPosMs: Long,
    autoPlay: Boolean,
  ): Boolean {
    val mc = controller ?: return false
    val curIdx = mc.currentMediaItemIndex
    val idx = if (curIdx in 0 until mc.mediaItemCount && mc.getMediaItemAt(curIdx).mediaId == displaySong.songKey) {
      curIdx
    } else {
      (0 until mc.mediaItemCount).firstOrNull { mc.getMediaItemAt(it).mediaId == displaySong.songKey } ?: return false
    }
    val streamUrl = if (streamSong.isLocal || streamSong.id.startsWith("dl-")) {
      streamSong.url
    } else {
      api.resolveStreamUrl(streamSong)
    }
    if (streamUrl.isBlank()) return false
    val baseItem = displaySong.toMediaItem()
    val swapped = baseItem.buildUpon()
      .setMediaId(displaySong.songKey)
      .setUri(streamUrl)
      .build()
    val maxMs = if (streamSong.duration > 5.0) (streamSong.duration * 1000.0 - 800.0).toLong().coerceAtLeast(0L) else Long.MAX_VALUE
    val clampedPos = targetPosMs.coerceIn(0L, maxMs)
    mc.replaceMediaItem(idx, swapped)
    mc.prepare()
    mc.seekTo(idx, clampedPos)
    mc.setPlaybackSpeed(_playback.value.playbackSpeed)
    mc.volume = if (_playback.value.isMuted) 0f else 1f
    if (autoPlay) mc.play()
    return true
  }

  private fun flushAudioSinkNow() {
    val mc = controller ?: return
    val pos = mc.currentPosition.coerceAtLeast(0L)
    val wasPlaying = mc.playWhenReady
    mc.seekTo(pos)
    if (wasPlaying) mc.play()
  }

  fun selectKaraokeTrack(track: SongDto) {
    val orig = karaokeOriginalSong ?: _playback.value.currentSong ?: return
    preferredKaraokeTrackBySong[orig.songKey] = track
    applyExternalInstrumental(orig, track, announce = true)
  }

  private var karaokeManualSearchJob: Job? = null

  fun searchManualKaraokeTracks(rawQuery: String) {
    val q = rawQuery.trim()
    if (q.length < 2) {
      _playback.update { it.copy(karaokeSearchResults = emptyList(), karaokeIsManualSearching = false) }
      return
    }
    karaokeManualSearchJob?.cancel()
    _playback.update { it.copy(karaokeIsManualSearching = true) }
    karaokeManualSearchJob = viewModelScope.launch {
      val results = runCatching { api.searchCustomKaraokeTracks(q, 10) }.getOrDefault(emptyList())
      _playback.update { it.copy(karaokeSearchResults = results, karaokeIsManualSearching = false) }
    }
  }

  fun selectKaraokeDspFallback() {
    val orig = karaokeOriginalSong ?: _playback.value.currentSong
    restoreOriginalStreamIfNeeded(orig)
    PlaybackService.audioProcessor.karaokeMuteSong = false
    PlaybackService.audioProcessor.karaokeEnabled = true
    PlaybackService.audioProcessor.karaokeVocalCut = 1.0f
    flushAudioSinkNow()
    _playback.update {
      it.copy(
        karaokeMode = KaraokeMode.TUNE,
        karaokeSourceType = KaraokeSourceType.DSP_FALLBACK,
        karaokeActiveTrack = null,
        karaokeEnabled = true,
        karaokeVocalCut = 1.0f,
        karaokeLabel = "STFT Tune Isolation",
      )
    }
    showToast("STFT Tune Isolation active")
  }

  fun setKaraokeMode(mode: KaraokeMode) {
    val orig = karaokeOriginalSong ?: _playback.value.currentSong
    when (mode) {
      KaraokeMode.TUNE -> {
        val candidates = _playback.value.karaokeCandidates
        val active = _playback.value.karaokeActiveTrack
        val chosen = active ?: orig?.let { preferredKaraokeTrackBySong[it.songKey] } ?: candidates.firstOrNull()
        if (orig != null && chosen != null) {
          applyExternalInstrumental(orig, chosen, announce = false)
          return
        }
        if (orig != null && !_playback.value.karaokeIsSearching && candidates.isEmpty() && _playback.value.karaokeSourceType != KaraokeSourceType.DSP_FALLBACK) {
          _playback.update {
            it.copy(
              karaokeMode = mode,
              karaokeIsSearching = true,
              karaokeSourceType = KaraokeSourceType.SEARCHING,
              karaokeLabel = "Finding studio tuning…",
            )
          }
          resolveKaraokeForSong(orig)
          return
        }
        PlaybackService.audioProcessor.karaokeMuteSong = false
        PlaybackService.audioProcessor.karaokeEnabled = true
        PlaybackService.audioProcessor.karaokeVocalCut = 1.0f
        _playback.update {
          it.copy(
            karaokeMode = mode,
            karaokeSourceType = KaraokeSourceType.DSP_FALLBACK,
            karaokeEnabled = true,
            karaokeVocalCut = 1.0f,
            karaokeLabel = "Vocal Filter · No studio tune",
          )
        }
        showToast("Vocal Filter active")
      }
      KaraokeMode.GUIDE -> {
        restoreOriginalStreamIfNeeded(orig)
        PlaybackService.audioProcessor.karaokeMuteSong = false
        PlaybackService.audioProcessor.karaokeEnabled = false
        PlaybackService.audioProcessor.karaokeVocalCut = 0f
        _playback.update {
          it.copy(
            karaokeMode = mode,
            karaokeSourceType = KaraokeSourceType.GUIDE,
            karaokeEnabled = false,
            karaokeVocalCut = 0f,
            karaokeLabel = "Original Guide",
          )
        }
        showToast("Original track playing")
      }
      KaraokeMode.MUTE -> {
        PlaybackService.audioProcessor.karaokeEnabled = false
        PlaybackService.audioProcessor.karaokeMuteSong = true
        _playback.update {
          it.copy(
            karaokeMode = mode,
            karaokeSourceType = KaraokeSourceType.MUTE,
            karaokeEnabled = false,
            karaokeLabel = "Silent Teleprompter",
          )
        }
        showToast("Silent mode — sing freely with synced lyrics")
      }
    }
  }

  fun toggleKaraokeVocalGuide() {
    val next = if (_playback.value.karaokeMode == KaraokeMode.TUNE) KaraokeMode.GUIDE else KaraokeMode.TUNE
    setKaraokeMode(next)
  }

  fun setKaraokeVocalCut(cut: Float) {
    val safe = cut.coerceIn(0f, 1f)
    if (karaokeUsingExternalStream) {
      restoreOriginalStreamIfNeeded(karaokeOriginalSong)
    }
    val enabled = safe > 0.02f
    val mode = if (safe >= 0.7f) KaraokeMode.TUNE else KaraokeMode.GUIDE
    PlaybackService.audioProcessor.karaokeMuteSong = false
    PlaybackService.audioProcessor.karaokeVocalCut = safe
    PlaybackService.audioProcessor.karaokeEnabled = enabled
    _playback.update {
      it.copy(
        karaokeVocalCut = safe,
        karaokeEnabled = enabled,
        karaokeMode = mode,
        karaokeActiveTrack = null,
        karaokeSourceType = if (enabled) KaraokeSourceType.DSP_FALLBACK else KaraokeSourceType.GUIDE,
        karaokeLabel = if (enabled) "Vocal Filter ${(safe * 100).toInt()}%" else "Original Guide",
      )
    }
  }

  fun setKaraokeBassPreserve(preserve: Boolean) {
    PlaybackService.audioProcessor.karaokeBassPreserve = preserve
    _playback.update { it.copy(karaokeBassPreserve = preserve) }
    showToast(if (preserve) "Bass & kick anchor ON" else "Bass anchor OFF")
  }

  fun openSongFinder() {
    _modals.update {
      it.copy(
        showSongFinderSheet = true,
        songFinderResults = emptyList(),
        isSongFinderSearching = false,
        songFinderQuery = "",
      )
    }
  }

  fun closeSongFinder() {
    _modals.update { it.copy(showSongFinderSheet = false, isSongFinderSearching = false) }
  }

  fun findSongsByHeardLyrics(rawQuery: String) {
    val q = rawQuery.trim()
    if (q.length < 2) {
      showToast("Speak or type at least 2 words")
      return
    }
    _modals.update { it.copy(isSongFinderSearching = true, songFinderQuery = q) }
    viewModelScope.launch {
      val hits = runCatching {
        api.searchUnlimitedCatalog(query = q, category = "all", limit = 6)
      }.getOrDefault(emptyList())
      _modals.update { it.copy(songFinderResults = hits, isSongFinderSearching = false) }
      if (hits.isEmpty()) showToast("No match found for \"$q\" — try another line")
    }
  }

  fun setReverbRoomSize(room: Float) {
    val safe = room.coerceIn(0.10f, 0.95f)
    prefs.reverbRoomSize = safe
    _audioSettings.update { it.copy(reverbRoomSize = safe) }
    applyPlaybackPreferences()
  }

  fun setReverbWetMix(wet: Float) {
    val safe = wet.coerceIn(0.05f, 0.70f)
    prefs.reverbWetMix = safe
    _audioSettings.update { it.copy(reverbWetMix = safe) }
    applyPlaybackPreferences()
  }

  fun importPlaylistFromUri(ctx: Context, uri: Uri) {
    viewModelScope.launch {
      showToast("Reading playlist file...")
      val parsed = withContext(Dispatchers.IO) {
        runCatching {
          val raw = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
          PlaylistImporter.parse(raw)
        }.getOrDefault(emptyList())
      }
      if (parsed.isEmpty()) {
        showToast("No tracks found in M3U/CSV file")
        return@launch
      }
      val pool = allKnownSongs()
      val matchedTracks = mutableListOf<SongDto>()
      val toFetch = mutableListOf<String>()
      for (entry in parsed.take(30)) {
        val localMatch = pool.firstOrNull {
          it.cleanTitle.equals(entry.title, ignoreCase = true) ||
            (entry.title.length >= 4 && it.cleanTitle.contains(entry.title, ignoreCase = true))
        }
        if (localMatch != null) matchedTracks += localMatch else toFetch += entry.query
      }
      if (toFetch.isNotEmpty() && _catalog.value.isOnline) {
        coroutineScope {
          toFetch.take(12).map { q ->
            async { runCatching { api.searchUnlimitedCatalog(query = q, limit = 1).firstOrNull() }.getOrNull() }
          }.forEach { job -> job.await()?.let { matchedTracks += it } }
        }
      }
      val finalQueue = matchedTracks.distinctBy { it.songKey }
      if (finalQueue.isEmpty()) {
        showToast("Could not resolve playable tracks from playlist")
        return@launch
      }
      playSong(finalQueue.first(), finalQueue, openExpanded = false)
      showToast("Imported & playing ${finalQueue.size} playlist track(s) ✨")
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

  fun openSongDnaSheet() {
    val active = _playback.value.currentSong ?: return
    _modals.update { it.copy(showSongDnaSheet = true) }
    val currentInsights = _lyricsInsights.value
    if (currentInsights.insights == null && !currentInsights.isLoadingInsights) {
      loadInsightsForSong(active)
    }
  }

  fun closeSongDnaSheet() {
    _modals.update { it.copy(showSongDnaSheet = false) }
  }

  fun showToast(message: String) {
    _toast.value = message
    toastJob?.cancel()
    toastJob = viewModelScope.launch {
      delay(2800L)
      _toast.value = null
    }
  }

  fun openVoiceAssistantSheet() {
    _modals.update { it.copy(showVoiceAssistantSheet = true) }
  }

  fun closeVoiceAssistantSheet() {
    _modals.update { it.copy(showVoiceAssistantSheet = false) }
  }

  fun executeVoiceCommand(
    rawQuery: String,
    artistHint: String? = null,
    moodHint: String? = null,
  ) {
    when (val action = VoiceCommandPlanner.parse(rawQuery, artistHint, moodHint)) {
      is VoiceCommandAction.Toggle8D -> {
        if (_playback.value.is8DEnabled != action.enable) {
          toggle8DMode()
        } else {
          showToast(if (action.enable) "8D Spatial Orbit is already ON" else "Stereo Standard active")
        }
      }

      is VoiceCommandAction.Control -> {
        when (action.command) {
          "pause" -> {
            controller?.pause()
            showToast("Paused")
          }
          "resume" -> {
            val pool = allKnownSongs()
            if (_playback.value.currentSong == null && pool.isNotEmpty()) {
              playSong(pool.first(), pool, openExpanded = true)
            } else {
              controller?.play()
              showToast("Resumed playback")
            }
          }
          "next" -> skipNext()
          "previous" -> skipPrevious()
          "shuffle" -> {
            val pool = allKnownSongs()
            if (pool.isNotEmpty()) {
              val shuffled = pool.shuffled()
              playSong(shuffled.first(), shuffled, openExpanded = true)
              showToast("Playing Shuffled Mix")
            }
          }
          "mute" -> if (!_playback.value.isMuted) toggleMute()
          "unmute" -> if (_playback.value.isMuted) toggleMute()
        }
      }

      is VoiceCommandAction.OpenMode -> {
        when (action.target) {
          "visualizer" -> {
            setPlayerViewMode(PlayerViewMode.VISUALIZER)
            if (_playback.value.currentSong != null) expandPlayer()
            showToast("Visualizer Mode")
          }
          "lyrics" -> {
            setPlayerViewMode(PlayerViewMode.LYRICS)
            if (_playback.value.currentSong != null) expandPlayer()
            showToast("Synced Lyrics View")
          }
          "party" -> {
            collapsePlayer()
            selectTab(AppTab.LISTEN_TOGETHER)
          }
          "flow" -> {
            collapsePlayer()
            selectTab(AppTab.MUSIC_FLOW)
          }
          "downloads" -> {
            collapsePlayer()
            selectTab(AppTab.DOWNLOADS)
          }
        }
      }

      is VoiceCommandAction.PlayMood -> {
        val pool = categorizeSongs(allKnownSongs(), action.category).ifEmpty { allKnownSongs() }
        selectHomeCategory(action.category)
        selectTab(AppTab.HOME)
        if (pool.isNotEmpty()) {
          val picked = pool.shuffled()
          playSong(picked.first(), picked, openExpanded = true)
          showToast("Playing ${action.category.label} Mix")
        } else {
          showToast("Opened ${action.category.label}")
        }
      }

      is VoiceCommandAction.PlaySearch -> {
        val searchQ = action.query.trim()
        if (searchQ.isBlank()) {
          val pool = allKnownSongs()
          if (pool.isNotEmpty()) {
            val picked = pool.shuffled()
            playSong(picked.first(), picked, openExpanded = true)
            showToast("Playing \"${picked.first().cleanTitle}\"")
          }
          return
        }
        voiceSearchJob?.cancel()
        voiceSearchJob = viewModelScope.launch {
          showToast("Finding \"$searchQ\"…")
          val localPool = (allKnownSongs() + _catalog.value.homeWorldMix + _catalog.value.discoverResults)
            .distinctBy { it.songKey }
          val localMatches = localPool.filter {
            it.cleanTitle.contains(searchQ, ignoreCase = true) ||
              it.resolvedArtist.contains(searchQ, ignoreCase = true) ||
              (it.mood?.contains(searchQ, ignoreCase = true) == true)
          }
          val remoteMatches = if (_catalog.value.isOnline) {
            runCatching { api.searchUnlimitedCatalog(query = searchQ, limit = 15) }.getOrDefault(emptyList())
          } else {
            emptyList()
          }
          val ranked = TrackRanking.rankAndDeduplicate(
            songs = localMatches + remoteMatches,
            rawQuery = searchQ,
          )
          val best = ranked.firstOrNull()
          if (best != null) {
            playSong(best, ranked, openExpanded = true)
            val suffix = if (!best.matchedLyric.isNullOrBlank()) " (matched lyrics)" else ""
            showToast("Playing \"${best.cleanTitle}\"$suffix")
          } else {
            selectTab(AppTab.SEARCH)
            showToast("No direct match for \"$searchQ\" — check Discover")
          }
        }
      }
    }
  }

  fun handleDeepLinkIntent(intent: Intent?) {
    val action = intent?.action
    if (action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH ||
      action == "com.google.android.gms.actions.SEARCH_ACTION"
    ) {
      @Suppress("DEPRECATION")
      val q = intent.getStringExtra(SearchManager.QUERY)
        ?: intent.getStringExtra("query")
        ?: intent.getStringExtra(MediaStore.EXTRA_MEDIA_TITLE)
        ?: ""
      @Suppress("DEPRECATION")
      val artist = intent.getStringExtra(MediaStore.EXTRA_MEDIA_ARTIST)
      executeVoiceCommand(rawQuery = q, artistHint = artist)
      return
    }

    val isInternalLaunch = intent?.data == null && intent?.scheme == null
    if (isInternalLaunch &&
      intent?.getBooleanExtra(PlaybackService.EXTRA_OPEN_PLAYER, false) == true &&
      _playback.value.currentSong != null
    ) {
      _playback.update { it.copy(isMiniDismissed = false, isPlayerExpanded = true) }
    }
    if (isInternalLaunch) {
      when (intent?.getStringExtra(RhythmNotifications.EXTRA_NOTIF_ACTION)) {
        "update" -> {
          _modals.update { it.copy(showSettingsSheet = false) }
          checkForAppUpdate(manual = true)
        }
        "trending", "mood", "artist" -> {
          val notifAction = intent.getStringExtra(RhythmNotifications.EXTRA_NOTIF_ACTION).orEmpty()
          val query = intent.getStringExtra(RhythmNotifications.EXTRA_NOTIF_SONG_QUERY).orEmpty()
          val targetCategory = if (notifAction == "mood") HomeCategory.FEEL_GOOD else HomeCategory.ALL
          _catalog.update { it.copy(activeTab = AppTab.HOME, homeCategory = targetCategory) }
          if (query.isNotBlank()) {
            val pool = allKnownSongs()
            val match = pool.firstOrNull {
              query.contains(it.cleanTitle, ignoreCase = true) ||
                it.cleanTitle.contains(query, ignoreCase = true)
            }
            if (match != null) {
              playSong(match, pool, openExpanded = true)
            } else {
              viewModelScope.launch {
                val found = runCatching { api.searchUnlimitedCatalog(query = query, limit = 6) }
                  .getOrDefault(emptyList())
                val best = found.firstOrNull()
                if (best != null) {
                  playSong(best, (listOf(best) + allKnownSongs()).distinctBy { it.songKey }, openExpanded = true)
                } else if (notifAction == "mood") {
                  val moodPool = categorizeSongs(allKnownSongs(), HomeCategory.FEEL_GOOD)
                  if (moodPool.isNotEmpty()) playSong(moodPool.first(), moodPool, openExpanded = false)
                }
              }
            }
          } else if (notifAction == "mood") {
            val moodPool = categorizeSongs(allKnownSongs(), HomeCategory.FEEL_GOOD)
            if (moodPool.isNotEmpty() && !_playback.value.isPlaying) {
              playSong(moodPool.first(), moodPool, openExpanded = false)
            }
          }
        }
        PlayLaunchCountdownPlanner.ACTION_COUNTDOWN -> {
          _catalog.update { it.copy(activeTab = AppTab.HOME) }
          showToast("Launching on Google Play Store: Feb 11 (Maa Saraswati Puja)!")
        }
        PlayLaunchCountdownPlanner.ACTION_LIVE -> {
          showToast("Happy Saraswati Puja! Opening RhythmX on Google Play 🪷")
          openPlayStoreListing(getApplication())
        }
      }
    }
    val data = intent?.data ?: return
    if (data.scheme == "rhythmx") {
      when (data.host) {
        "voice" -> {
          openVoiceAssistantSheet()
          return
        }
        "flow" -> {
          collapsePlayer()
          selectTab(AppTab.MUSIC_FLOW)
          return
        }
      }
    }
    val partyParam = data.getQueryParameter("party")
      ?: extractPartyRoomId(data.toString())
    if (!partyParam.isNullOrBlank()) {
      _catalog.update { it.copy(activeTab = AppTab.LISTEN_TOGETHER) }
      joinPartyByInput(partyParam)
      return
    }
    val songParam = data.getQueryParameter("song")
      ?: if (data.host == "song") data.pathSegments.firstOrNull() else null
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
    (_catalog.value.songs + _catalog.value.savedArtistTracks + _catalog.value.downloadedSongs + _catalog.value.localSongs)
      .distinctBy { it.songKey }

  fun findSongByKey(key: String): SongDto? =
    (
      _playback.value.queue +
        allKnownSongs() +
        _catalog.value.homeWorldMix +
        _catalog.value.discoverResults +
        _artistState.value.allSongs +
        _artistState.value.selectedAlbumSongs
      ).firstOrNull { it.songKey == key || it.id == key }

  fun onNotificationPermissionGranted() {
    val mc = controller ?: return
    val idx = mc.currentMediaItemIndex
    val curSong = _playback.value.currentSong ?: return
    if (idx in 0 until mc.mediaItemCount) {
      val cur = mc.getMediaItemAt(idx)
      val existingArt = cur.mediaMetadata.artworkUri?.toString()
      val refreshedMeta = curSong.toMediaItem(artworkOverride = existingArt).mediaMetadata
      mc.replaceMediaItem(idx, cur.buildUpon().setMediaMetadata(refreshedMeta).build())
    }
  }

  private fun SongDto.toMediaItem(artworkOverride: String? = null): MediaItem {
    val artist = resolvedArtist.ifBlank { "RhythmX" }
    val metaBuilder = MediaMetadata.Builder()
      .setTitle(cleanTitle)
      .setDisplayTitle(cleanTitle)
      .setSubtitle(artist)
      .setArtist(artist)
      .setAlbumTitle(language)
      .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
      .setIsPlayable(true)
      .setIsBrowsable(false)
    val offlineMatch = _catalog.value.downloadedSongs.firstOrNull {
      it.id == "dl-${this.songKey}" || it.songKey == this.songKey
    }
    val art = artworkOverride?.takeIf { it.isNotBlank() }
      ?: api.resolveUrl(offlineMatch?.imageUrl ?: imageUrl).takeIf { it.isNotBlank() }
      ?: RhythmXApi.cachedArtworkForTitle(cleanTitle, resolvedArtist)
    if (art != null) metaBuilder.setArtworkUri(Uri.parse(art))
    val extras = Bundle().apply { putString("songKey", songKey) }
    metaBuilder.setExtras(extras)

    val streamUri = offlineMatch?.url?.takeIf { it.isNotBlank() } ?: api.resolveStreamUrl(this)
    return MediaItem.Builder()
      .setMediaId(songKey)
      .setUri(streamUri)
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
          val dur = mc.duration.takeIf { it > 0L } ?: _durationMs.value
          if (pos != _positionMs.value) _positionMs.value = pos
          if (dur != _durationMs.value) _durationMs.value = dur

          val lyrState = _lyricsInsights.value
          if (lyrState.lyrics.isNotEmpty() && lyrState.isSynced) {
            val nextIdx = computeActiveLyricIndex(lyrState.lyrics, true, pos, lyrState.lyricOffsetMs)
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
              val progress = (1f - (remainingSec / fadeSec.toFloat())).coerceIn(0f, 1f)
              EqualPowerCurve.calculateGains(progress).outgoingGain.coerceIn(0.08f, 1f)
            } else {
              1f
            }
          } else if (mc.volume < 0.99f) {
            mc.volume = 1f
          }

          if (!_party.value.isHost && _party.value.roomId != null) {
            applyGuestPhaseLock(isSnapWindow = pendingGuestSnap)
          }

          if (!prefs.pauseListenHistory) {
            playingAccumMs += 140L
            if (playingAccumMs >= 10_000L) {
              playingAccumMs -= 10_000L
              val dayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
              viewModelScope.launch(Dispatchers.IO) {
                prefs.addListeningSeconds(dayIso, 10L)
                val updatedStats = prefs.loadDailyListeningSeconds()
                _listeningStats.value = updatedStats
              }
            }
          }
        }
        delay(140L)
      }
    }
  }

  private fun computeActiveLyricIndex(
    lines: List<LyricLine>,
    isSynced: Boolean,
    posMs: Long,
    offsetMs: Long = 0L,
  ): Int {
    if (!isSynced || lines.isEmpty()) return -1
    val posSec = (posMs + offsetMs).coerceAtLeast(0L) / 1000.0
    var active = -1
    for (i in lines.indices) {
      if (lines[i].timeSec <= posSec) active = i else break
    }
    return active
  }

  private fun extractPartyId(raw: String): String? = extractPartyRoomId(raw)

  private fun checkNetworkOnline(ctx: Context): Boolean {
    val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val active = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(active) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }

  private var appUpdatePromptDismissedInSession = false
  private var appUpdateDownloadJob: Job? = null

  private fun openPlayStoreListing(ctx: Context) {
    val storeWebUrl = "https://play.google.com/store/apps/details?id=${ctx.packageName}"
    runCatching {
      ctx.startActivity(
        Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${ctx.packageName}"))
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
      )
    }.onFailure { openUpdateInBrowser(ctx, storeWebUrl) }
  }

  fun checkForAppUpdate(manual: Boolean = false) {
    if (!BuildConfig.ALLOW_SELF_UPDATE_APK) {
      if (manual) openPlayStoreListing(getApplication())
      return
    }
    if (_modals.value.isCheckingAppUpdate) return
    viewModelScope.launch {
      _modals.update { it.copy(isCheckingAppUpdate = true) }
      val info = runCatching { api.fetchLatestAppRelease() }.getOrNull()
      _modals.update { it.copy(isCheckingAppUpdate = false) }
      if (info == null) {
        if (manual) showToast("Unable to check updates right now")
        return@launch
      }
      _latestReleaseInfo.value = info
      if (AppUpdateChecker.isUpdateAvailable(BuildConfig.VERSION_CODE, info)) {
        RhythmNotifications.showUpdateAvailableNotification(getApplication(), info, force = false)
      }
      if (AppUpdateChecker.shouldPromptOnStartup(
          currentVersionCode = BuildConfig.VERSION_CODE,
          info = info,
          sessionDismissed = appUpdatePromptDismissedInSession,
          forceManual = manual,
        )
      ) {
        _modals.update { it.copy(availableAppUpdate = info, showSettingsSheet = false) }
      } else if (manual) {
        showToast("You're on the latest RhythmX v${BuildConfig.VERSION_NAME}")
      }
    }
  }

  fun openNotificationConsentDialog() {
    _modals.update { it.copy(showNotificationConsentDialog = true) }
  }

  fun dismissNotificationConsentDialog() {
    prefs.notificationsOptInShown = true
    _modals.update { it.copy(showNotificationConsentDialog = false) }
  }

  fun onSystemNotificationPermissionResult(granted: Boolean) {
    prefs.notificationsOptInShown = true
    _modals.update { it.copy(showNotificationConsentDialog = false) }
    _catalog.update { it.copy(notificationsGranted = granted) }
    if (granted) {
      RhythmNotifications.ensureChannels(getApplication())
      RhythmNotifications.schedulePeriodicWork(getApplication())
      onNotificationPermissionGranted()
      showToast("Notifications active! You'll get Update, Trending & Mood alerts.")
    } else {
      showToast("Enable notifications in Settings anytime for Update & Mood alerts.")
    }
  }

  fun setAppUpdateNotificationsEnabled(enabled: Boolean) {
    prefs.appUpdateNotificationsEnabled = enabled
    _catalog.update { it.copy(appUpdateNotificationsEnabled = enabled) }
    syncNotificationSchedule()
  }

  fun setTrendingMoodNotificationsEnabled(enabled: Boolean) {
    prefs.trendingMoodNotificationsEnabled = enabled
    _catalog.update { it.copy(trendingMoodNotificationsEnabled = enabled) }
    syncNotificationSchedule()
  }

  private fun syncNotificationSchedule() {
    val ctx = getApplication<Application>()
    val enabled = prefs.appUpdateNotificationsEnabled || prefs.trendingMoodNotificationsEnabled
    if (enabled && RhythmNotifications.hasNotificationPermission(ctx)) {
      RhythmNotifications.schedulePeriodicWork(ctx)
    } else if (!enabled) {
      RhythmNotifications.cancelPeriodicWork(ctx)
    }
  }

  fun triggerTestBilingualNotification() {
    val ctx = getApplication<Application>()
    if (!RhythmNotifications.hasNotificationPermission(ctx)) {
      _modals.update { it.copy(showNotificationConsentDialog = true) }
      return
    }
    viewModelScope.launch {
      showToast("Preparing fresh trending artist alert...")
      val sent = withContext(Dispatchers.IO) {
        RhythmNotifications.dispatchFreshTrendingNotificationNow(ctx, force = true)
      }
      if (sent) {
        showToast("Sent new trending artist notification • pull down shade")
      } else {
        showToast("Enable notifications in Android Settings for RhythmX")
      }
    }
  }

  fun triggerTestUpdateNotification() {
    val ctx = getApplication<Application>()
    if (!RhythmNotifications.hasNotificationPermission(ctx)) {
      _modals.update { it.copy(showNotificationConsentDialog = true) }
      return
    }
    viewModelScope.launch {
      val info = _modals.value.availableAppUpdate ?: runCatching { api.fetchLatestAppRelease() }.getOrNull()
      val effective = info ?: AppUpdateMetadataDto(
        latestVersionCode = BuildConfig.VERSION_CODE,
        latestVersionName = BuildConfig.VERSION_NAME,
      )
      if (RhythmNotifications.showUpdateAvailableNotification(ctx, effective, force = true)) {
        showToast("Update notification preview sent")
      } else {
        showToast("Enable notifications in Android Settings for RhythmX")
      }
    }
  }

  private var launchPreviewIndex = 0

  fun triggerTestPlayLaunchNotification() {
    val ctx = getApplication<Application>()
    if (!RhythmNotifications.hasNotificationPermission(ctx)) {
      _modals.update { it.copy(showNotificationConsentDialog = true) }
      return
    }
    val previewDays = listOf(41, 1, 0)[launchPreviewIndex % 3]
    val copy = PlayLaunchCountdownPlanner.buildForDaysRemaining(previewDays)
    if (RhythmNotifications.showPlayLaunchCountdownNotification(ctx, copy, force = true)) {
      launchPreviewIndex = (launchPreviewIndex + 1) % 3
      val label = when (previewDays) {
        41 -> "Jan 1 Kickoff (41d)"
        1 -> "Feb 10 Tomorrow (1d)"
        else -> "Feb 11 Saraswati Puja Launch"
      }
      showToast("Preview sent: $label • tap again for next stage")
    } else {
      showToast("Enable notifications in Android Settings for RhythmX")
    }
  }

  fun dismissAppUpdateDialog() {
    appUpdatePromptDismissedInSession = true
    _modals.update { it.copy(availableAppUpdate = null) }
  }

  fun openUpdateInBrowser(ctx: Context, url: String) {
    runCatching {
      ctx.startActivity(
        Intent(Intent.ACTION_VIEW, Uri.parse(api.resolveUrl(url))).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
      )
    }.onFailure {
      showToast("Unable to open update link")
    }
  }

  fun startOrInstallAppUpdate(ctx: Context) {
    if (!BuildConfig.ALLOW_SELF_UPDATE_APK) {
      openPlayStoreListing(ctx)
      return
    }
    val info = _modals.value.availableAppUpdate ?: return
    if (appUpdateDownloadJob?.isActive == true) return
    val existingPath = _modals.value.downloadedApkPath
    val apkUrl = info.apkUrl.ifBlank { "${api.baseUrl}/downloads/RhythmX.apk" }
    appUpdateDownloadJob = viewModelScope.launch {
      if (!existingPath.isNullOrBlank()) {
        val cachedValid = withContext(Dispatchers.IO) {
          val cachedFile = java.io.File(existingPath)
          if (!cachedFile.exists() || cachedFile.length() <= 1_000_000L) return@withContext null
          val expected = info.apkSha256?.trim()?.lowercase(Locale.ROOT).orEmpty()
          if (expected.isNotBlank()) {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            cachedFile.inputStream().use { input ->
              val buf = ByteArray(16 * 1024)
              while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
              }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (actual != expected) {
              cachedFile.delete()
              return@withContext null
            }
          }
          cachedFile
        }
        if (cachedValid != null) {
          launchApkInstaller(ctx, cachedValid, apkUrl)
          return@launch
        }
      }
      _modals.update {
        it.copy(appUpdateDownloadProgress = 0f, appUpdateDownloadedBytes = 0L, appUpdateTotalBytes = 0L)
      }
      runCatching {
        api.downloadUpdateApk(
          ctx = ctx,
          apkUrl = apkUrl,
          versionName = info.latestVersionName.ifBlank { "latest" },
          expectedSha256 = info.apkSha256,
        ) { frac, read, total ->
          _modals.update {
            it.copy(
              appUpdateDownloadProgress = frac,
              appUpdateDownloadedBytes = read,
              appUpdateTotalBytes = total,
            )
          }
        }
      }.onSuccess { apkFile ->
        _modals.update {
          it.copy(
            appUpdateDownloadProgress = null,
            downloadedApkPath = apkFile.absolutePath,
          )
        }
        launchApkInstaller(ctx, apkFile, apkUrl)
      }.onFailure { err ->
        _modals.update { it.copy(appUpdateDownloadProgress = null) }
        showToast(FriendlyErrors.fromThrowable(err, "Download failed — opening browser fallback", _catalog.value.isOnline))
        if (_catalog.value.isOnline) {
          openUpdateInBrowser(ctx, apkUrl)
        }
      }
    }
  }

  private fun launchApkInstaller(ctx: Context, apkFile: java.io.File, fallbackUrl: String) {
    if (!BuildConfig.ALLOW_SELF_UPDATE_APK) {
      openPlayStoreListing(ctx)
      return
    }
    runCatching {
      val apkUri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", apkFile)
      val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(apkUri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      ctx.startActivity(intent)
    }.onFailure {
      openUpdateInBrowser(ctx, fallbackUrl)
    }
  }

  // ---- Echo Audio Effects, Settings, Backup & Artist Navigation ----

  private fun applyPlaybackPreferences() {
    PlaybackService.applyPreferences(getApplication())
  }

  private fun isOnUnmeteredWifi(ctx: Context): Boolean {
    val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val active = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(active) ?: return false
    return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
  }

  private fun mcHasEndedQueueAndCanAutoLoad(): Boolean {
    val mc = controller ?: return false
    return _audioSettings.value.autoLoadMore &&
      _party.value.roomId == null &&
      mc.mediaItemCount > 0 &&
      mc.currentMediaItemIndex >= mc.mediaItemCount - 1
  }

  private fun maybeAutoLoadMoreSongs(current: SongDto) {
    val mc = controller ?: return
    val existingKeys = _playback.value.queue.map { it.songKey }.toHashSet()
    val candidates = allKnownSongs()
      .filter { it.songKey !in existingKeys }
      .sortedByDescending { cand ->
        var score = 0
        if (cand.language.equals(current.language, ignoreCase = true)) score += 2
        if (!current.mood.isNullOrBlank() && cand.mood.equals(current.mood, ignoreCase = true)) score += 2
        score
      }
      .take(5)
    if (candidates.isEmpty()) return
    mc.addMediaItems(candidates.map { it.toMediaItem() })
    _playback.update { it.copy(queue = (it.queue + candidates).distinctBy { s -> s.songKey }) }
  }

  fun setEqualizerEnabled(enabled: Boolean) {
    prefs.equalizerEnabled = enabled
    _audioSettings.update { it.copy(equalizerEnabled = enabled) }
    applyPlaybackPreferences()
  }

  fun setEqualizerSimpleMode(simple: Boolean) {
    prefs.equalizerSimpleMode = simple
    _audioSettings.update { it.copy(equalizerSimpleMode = simple) }
  }

  private fun applyEqualizerAsync(presetId: String, gains: List<Float>, debounceMs: Long) {
    _audioSettings.update {
      it.copy(
        equalizerEnabled = true,
        equalizerPresetId = presetId,
        equalizerBandGains = gains,
      )
    }
    eqApplyJob?.cancel()
    eqApplyJob = viewModelScope.launch(Dispatchers.IO) {
      if (debounceMs > 0L) delay(debounceMs)
      prefs.equalizerEnabled = true
      prefs.equalizerPresetId = presetId
      prefs.equalizerBandGains = gains
      withContext(Dispatchers.Main) { applyPlaybackPreferences() }
    }
  }

  fun selectEqPreset(presetId: String) {
    val spec = RhythmEqPresets.findById(presetId) ?: RhythmEqPresets.ALL.first()
    applyEqualizerAsync(presetId = spec.id, gains = spec.gains10, debounceMs = 0L)
    showToast("Equalizer: ${spec.title}")
  }

  fun setEqualizerCustomBands(gains: List<Float>) {
    val safe = List(10) { idx -> gains.getOrElse(idx) { 0f }.coerceIn(-600f, 600f) }
    applyEqualizerAsync(presetId = "custom", gains = safe, debounceMs = 45L)
  }

  fun setReverbPreset(presetName: String) {
    val safe = ProgenitorReverbPreset.fromName(presetName)
    prefs.reverbPreset = safe.name
    _audioSettings.update { it.copy(reverbPreset = safe.name) }
    applyPlaybackPreferences()
  }

  fun setStereoWidener(enabled: Boolean) {
    prefs.stereoWidenerEnabled = enabled
    _audioSettings.update { it.copy(stereoWidenerEnabled = enabled) }
    applyPlaybackPreferences()
  }

  fun setAudioNormalization(enabled: Boolean) {
    prefs.audioNormalizationEnabled = enabled
    _audioSettings.update { it.copy(audioNormalizationEnabled = enabled) }
    applyPlaybackPreferences()
  }

  fun setSkipSilence(enabled: Boolean) {
    prefs.skipSilenceEnabled = enabled
    _audioSettings.update { it.copy(skipSilenceEnabled = enabled) }
    applyPlaybackPreferences()
  }

  fun setKeepScreenOn(enabled: Boolean) {
    prefs.keepScreenOn = enabled
    _audioSettings.update { it.copy(keepScreenOn = enabled) }
  }

  fun setAutoLoadMore(enabled: Boolean) {
    prefs.autoLoadMore = enabled
    _audioSettings.update { it.copy(autoLoadMore = enabled) }
  }

  fun setPauseOnMute(enabled: Boolean) {
    prefs.pauseOnMute = enabled
    _audioSettings.update { it.copy(pauseOnMute = enabled) }
  }

  fun setDownloadWifiOnly(enabled: Boolean) {
    prefs.downloadWifiOnly = enabled
    _audioSettings.update { it.copy(downloadWifiOnly = enabled) }
  }

  fun setFlowAutoplay(enabled: Boolean) {
    prefs.flowAutoplay = enabled
    _audioSettings.update { it.copy(flowAutoplay = enabled) }
  }

  fun setFlowAutoNext(enabled: Boolean) {
    prefs.flowAutoNext = enabled
    _audioSettings.update { it.copy(flowAutoNext = enabled) }
  }

  fun setFlowHideRecent(enabled: Boolean) {
    prefs.flowHideRecent = enabled
    _audioSettings.update { it.copy(flowHideRecent = enabled) }
  }

  fun setFlowAnimatedBackground(enabled: Boolean) {
    prefs.flowAnimatedBackground = enabled
    _audioSettings.update { it.copy(flowAnimatedBackground = enabled) }
  }

  fun setFlowShowLyrics(enabled: Boolean) {
    prefs.flowShowLyrics = enabled
    _audioSettings.update { it.copy(flowShowLyrics = enabled) }
  }

  fun setContentLanguageFilter(lang: String) {
    val clean = lang.trim().lowercase().ifBlank { "all" }
    prefs.contentLanguageFilter = clean
    _audioSettings.update { it.copy(contentLanguageFilter = clean) }
  }

  fun setHideExplicitContent(hide: Boolean) {
    prefs.hideExplicitContent = hide
    _audioSettings.update { it.copy(hideExplicitContent = hide) }
  }

  fun setPauseListenHistory(paused: Boolean) {
    prefs.pauseListenHistory = paused
    _audioSettings.update { it.copy(pauseListenHistory = paused) }
  }

  fun setPauseSearchHistory(paused: Boolean) {
    prefs.pauseSearchHistory = paused
    _audioSettings.update { it.copy(pauseSearchHistory = paused) }
  }

  fun setDisableScreenshots(disabled: Boolean) {
    viewModelScope.launch(Dispatchers.IO) { prefs.disableScreenshots = disabled }
    _audioSettings.update { it.copy(disableScreenshots = disabled) }
    showToast(if (disabled) "Screen capture protection enabled" else "Screen capture allowed")
  }

  fun setHighRefreshRateEnabled(enabled: Boolean) {
    viewModelScope.launch(Dispatchers.IO) { prefs.highRefreshRateEnabled = enabled }
    _audioSettings.update { it.copy(highRefreshRateEnabled = enabled) }
  }

  fun setListenTogetherAutoApprove(enabled: Boolean) {
    prefs.listenTogetherAutoApprove = enabled
    _audioSettings.update { it.copy(listenTogetherAutoApprove = enabled) }
  }

  fun setListenTogetherSmartResync(enabled: Boolean) {
    prefs.listenTogetherSmartResync = enabled
    _audioSettings.update { it.copy(listenTogetherSmartResync = enabled) }
  }

  fun openSettingsTab() {
    _modals.update { it.copy(showSettingsSheet = false) }
    selectTab(AppTab.SETTINGS)
  }

  fun backFromSettings() {
    val target = if (preSettingsTab == AppTab.SETTINGS) AppTab.HOME else preSettingsTab
    _catalog.update { it.copy(activeTab = target) }
  }

  fun exportBackupToUri(ctx: Context, uri: Uri) {
    viewModelScope.launch {
      val saved = withContext(Dispatchers.IO) {
        runCatching {
          val payload = RhythmBackupPayload(
            exportedAt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()),
            appVersion = BuildConfig.VERSION_NAME,
            likedIds = _catalog.value.likedIds,
            followedArtists = _catalog.value.followedArtists,
            recentSearches = _catalog.value.recentSearches,
            recentTracks = _catalog.value.recentSongs.take(24),
            savedExternalTracks = emptyList(),
            paletteMode = _catalog.value.paletteMode.id,
            visualizerTheme = _catalog.value.visualizerTheme.id,
            equalizerPresetId = _audioSettings.value.equalizerPresetId,
            equalizerBandGains = _audioSettings.value.equalizerBandGains,
          )
          val text = backupJson.encodeToString(RhythmBackupPayload.serializer(), payload)
          ctx.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
            out.flush()
          } ?: error("Cannot write backup file")
          true
        }.getOrDefault(false)
      }
      showToast(if (saved) "Backup saved successfully!" else "Could not write backup file")
    }
  }

  fun importBackupFromUri(ctx: Context, uri: Uri) {
    viewModelScope.launch {
      val payload = withContext(Dispatchers.IO) {
        runCatching {
          val raw = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
          if (raw.isBlank()) null else backupJson.decodeFromString(RhythmBackupPayload.serializer(), raw)
        }.getOrNull()
      }
      if (payload == null) {
        showToast("Invalid or unsupported backup JSON file")
        return@launch
      }
      val mergedLikes = _catalog.value.likedIds + payload.likedIds
      val mergedArtists = _catalog.value.followedArtists + payload.followedArtists
      val mergedSearches = (payload.recentSearches + _catalog.value.recentSearches).distinct().take(8)
      val mergedRecent = (payload.recentTracks + _catalog.value.recentSongs).distinctBy { it.songKey }.take(24)
      prefs.saveLikedIds(mergedLikes)
      prefs.saveFollowedArtists(mergedArtists)
      prefs.saveRecentSearches(mergedSearches)
      prefs.saveRecentTracks(mergedRecent)
      if (payload.equalizerBandGains.size == 10) {
        prefs.equalizerPresetId = payload.equalizerPresetId.ifBlank { "custom" }
        prefs.equalizerBandGains = payload.equalizerBandGains
      }
      val restoredPalette = DynamicPaletteMode.fromId(payload.paletteMode)
      val restoredViz = VisualizerTheme.entries.firstOrNull { it.id == payload.visualizerTheme } ?: VisualizerTheme.NEON
      prefs.paletteMode = restoredPalette
      prefs.visualizerTheme = restoredViz

      _catalog.update {
        it.copy(
          likedIds = mergedLikes,
          followedArtists = mergedArtists,
          recentSearches = mergedSearches,
          recentSongs = mergedRecent,
          paletteMode = restoredPalette,
          visualizerTheme = restoredViz,
        )
      }
      _audioSettings.update {
        it.copy(
          equalizerPresetId = prefs.equalizerPresetId,
          equalizerBandGains = prefs.equalizerBandGains,
        )
      }
      applyPlaybackPreferences()
      showToast("Restored ${payload.likedIds.size} likes & ${payload.followedArtists.size} artists!")
    }
  }

  fun openArtistProfile(
    artistName: String,
    artistId: String? = null,
    avatarHint: String? = null,
    fromTab: AppTab = _catalog.value.activeTab,
  ) {
    val cleanName = artistName.trim()
    val cleanId = artistId?.trim().orEmpty()
    if (cleanName.isBlank() && cleanId.isBlank()) return

    if (_playback.value.isPlayerExpanded) collapsePlayer()
    val safePrev = if (fromTab == AppTab.ARTIST || fromTab == AppTab.SETTINGS) _artistState.value.previousTab else fromTab
    artistProfileJob?.cancel()
    _catalog.update { it.copy(activeTab = AppTab.ARTIST) }

    val splitCoArtists = cleanName
      .split(Regex("\\s*(?:,|&|\\bfeat\\.?\\b|\\bft\\.?\\b|\\bfeaturing\\b|\\band\\b|\\bx\\b|/|\\+)\\s*", RegexOption.IGNORE_CASE))
      .map { it.trim() }
      .filter { it.length >= 2 && !it.equals("Unknown Artist", true) && !it.equals("RhythmX", true) }
      .distinct()
    val displayFallbackName = splitCoArtists.firstOrNull() ?: cleanName

    val localMatching = allKnownSongs().filter { song ->
      (splitCoArtists + cleanName).any { candidate ->
        candidate.isNotBlank() && (
          song.resolvedArtist.contains(candidate, ignoreCase = true) ||
            song.title.contains(candidate, ignoreCase = true)
          )
      }
    }

    val cachedProfile = api.cachedArtistProfile(cleanId.ifBlank { null }, cleanName)
      ?.takeIf { it.topSongs.isNotEmpty() || !it.imageUrl.isNullOrBlank() }
    if (cachedProfile != null) {
      val resolvedSongs = (cachedProfile.topSongs + localMatching).distinctBy { it.songKey }
      _artistState.value = ArtistSlice(
        artistId = cachedProfile.id.ifBlank { cleanId },
        artistName = cachedProfile.name.ifBlank { displayFallbackName },
        coArtists = splitCoArtists,
        avatarHint = cachedProfile.imageUrl ?: avatarHint,
        isLoading = false,
        profile = cachedProfile,
        allSongs = resolvedSongs,
        currentPage = 0,
        previousTab = safePrev,
      )
      return
    }

    _artistState.value = ArtistSlice(
      artistId = cleanId,
      artistName = displayFallbackName,
      coArtists = splitCoArtists,
      avatarHint = avatarHint,
      isLoading = true,
      allSongs = localMatching,
      previousTab = safePrev,
    )

    artistProfileJob = viewModelScope.launch {
      val fetched = runCatching {
        api.fetchArtistProfile(artistId = cleanId.ifBlank { null }, artistName = cleanName, page = 0)
      }.getOrNull()

      if (fetched == null) {
        _artistState.update { state ->
          val fallbackName = state.artistName.ifBlank { cleanName }
          state.copy(
            artistName = fallbackName,
            isLoading = false,
            profile = ArtistProfileDto(
              id = cleanId,
              name = fallbackName,
              imageUrl = avatarHint ?: state.allSongs.firstOrNull()?.imageUrl,
              topSongs = state.allSongs,
              hasMoreSongs = false,
            ),
          )
        }
        return@launch
      }

      val resolvedSongs = (fetched.topSongs + localMatching).distinctBy { it.songKey }
      _artistState.update { state ->
        state.copy(
          artistId = fetched.id.ifBlank { state.artistId },
          artistName = fetched.name.ifBlank { state.artistName },
          avatarHint = fetched.imageUrl ?: state.avatarHint,
          isLoading = false,
          profile = fetched,
          allSongs = resolvedSongs,
          currentPage = 0,
        )
      }
    }
  }

  fun loadMoreArtistSongs() {
    val cur = _artistState.value
    if (cur.isLoading || cur.isLoadingMore) return
    val profile = cur.profile ?: return
    if (!profile.hasMoreSongs) return
    val nextPage = cur.currentPage + 1
    _artistState.update { it.copy(isLoadingMore = true) }
    viewModelScope.launch {
      val more = runCatching {
        api.fetchArtistProfile(
          artistId = cur.artistId.ifBlank { null },
          artistName = cur.artistName,
          page = nextPage,
        )
      }.getOrNull()
      if (more != null) {
        _artistState.update { state ->
          val merged = (state.allSongs + more.topSongs).distinctBy { it.songKey }
          state.copy(
            isLoadingMore = false,
            currentPage = nextPage,
            allSongs = merged,
            profile = state.profile?.copy(hasMoreSongs = more.hasMoreSongs && more.topSongs.isNotEmpty()),
          )
        }
      } else {
        _artistState.update { it.copy(isLoadingMore = false) }
      }
    }
  }

  fun openArtistAlbum(album: ArtistAlbumDto) {
    if (album.id.isBlank()) return
    _artistState.update {
      it.copy(
        selectedAlbumTitle = album.title,
        selectedAlbumArtUrl = album.imageUrl,
        selectedAlbumSongs = emptyList(),
        isLoadingAlbum = true,
      )
    }
    viewModelScope.launch {
      val tracks = runCatching { api.fetchAlbumTracks(album.id) }.getOrDefault(emptyList())
      _artistState.update { it.copy(selectedAlbumSongs = tracks, isLoadingAlbum = false) }
      if (tracks.isEmpty()) showToast("No playable tracks found in ${album.title}")
    }
  }

  fun closeArtistAlbum() {
    _artistState.update {
      it.copy(
        selectedAlbumTitle = null,
        selectedAlbumArtUrl = null,
        selectedAlbumSongs = emptyList(),
        isLoadingAlbum = false,
      )
    }
  }

  fun playArtistAll(shuffle: Boolean = false) {
    val st = _artistState.value
    val songs = st.allSongs
    val label = st.profile?.name?.takeIf { it.isNotBlank() } ?: st.artistName
    if (songs.isEmpty()) {
      showToast("Loading tracks for $label...")
      return
    }
    val queue = if (shuffle) songs.shuffled() else songs
    playSong(queue.first(), queue, openExpanded = true)
    showToast(if (shuffle) "Shuffling ${songs.size} tracks by $label" else "Playing $label Radio (${songs.size} tracks)")
  }

  fun backFromArtist() {
    val st = _artistState.value
    if (st.selectedAlbumTitle != null) {
      closeArtistAlbum()
      return
    }
    val target = if (st.previousTab == AppTab.ARTIST || st.previousTab == AppTab.SETTINGS) AppTab.SEARCH else st.previousTab
    _catalog.update { it.copy(activeTab = target) }
  }

  fun checkDueNotificationsOnForeground() {
    val ctx = getApplication<Application>()
    val granted = RhythmNotifications.hasNotificationPermission(ctx)
    _catalog.update { it.copy(notificationsGranted = granted) }
    if (granted && (prefs.appUpdateNotificationsEnabled || prefs.trendingMoodNotificationsEnabled)) {
      RhythmNotifications.schedulePeriodicWork(ctx, forceReschedule = false)
      RhythmNotifications.triggerDueWorkNow(ctx, force = false)
    }
  }

  override fun onCleared() {
    progressTickerJob?.cancel()
    homeRotationJob?.cancel()
    sleepTimerJob?.cancel()
    partyHeartbeatJob?.cancel()
    partyPollJob?.cancel()
    clockCalibrationJob?.cancel()
    voiceSearchJob?.cancel()
    themeJob?.cancel()
    lyricsJob?.cancel()
    insightsJob?.cancel()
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
