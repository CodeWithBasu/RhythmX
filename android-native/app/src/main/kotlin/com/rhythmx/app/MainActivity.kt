package com.rhythmx.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rhythmx.app.model.AppAppearanceMode
import com.rhythmx.app.model.AppTab
import com.rhythmx.app.model.HomeCategory
import com.rhythmx.app.model.LibraryFilter
import com.rhythmx.app.ui.RhythmXViewModel
import com.rhythmx.app.ui.components.BottomChromesDock
import com.rhythmx.app.ui.components.GlassEffectConfig
import com.rhythmx.app.ui.components.LocalGlassEffectConfig
import com.rhythmx.app.ui.components.RhythmPullToRefreshBox
import com.rhythmx.app.ui.screens.ArtistProfileScreen
import com.rhythmx.app.ui.screens.CreateStudioScreen
import com.rhythmx.app.ui.screens.DownloadsScreen
import com.rhythmx.app.ui.screens.EchoSettingsHostScreen
import com.rhythmx.app.ui.screens.ExpandedPlayerOverlay
import com.rhythmx.app.ui.screens.HomeScreen
import com.rhythmx.app.ui.screens.LibraryScreen
import com.rhythmx.app.ui.screens.LikedScreen
import com.rhythmx.app.ui.screens.ListenTogetherEchoScreen
import com.rhythmx.app.ui.screens.LoadingPulseScreen
import com.rhythmx.app.ui.screens.MusicFlowScreen
import com.rhythmx.app.ui.screens.RhythmXModalsHost
import com.rhythmx.app.ui.screens.SearchScreen
import com.rhythmx.app.ui.theme.DynamicThemeColors
import com.rhythmx.app.ui.theme.LocalHazeState
import com.rhythmx.app.ui.theme.RhythmTheme
import com.rhythmx.app.ui.theme.RhythmXTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

class MainActivity : ComponentActivity() {
  private val vm: RhythmXViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
    )
    super.onCreate(savedInstanceState)
    preferHighestDisplayRefreshRate(true)
    vm.handleDeepLinkIntent(intent)
    setContent {
      RhythmXRootApp(
        vm = vm,
        onRefreshRatePreferenceChanged = ::preferHighestDisplayRefreshRate,
      )
    }
  }

  @Suppress("DEPRECATION")
  private fun preferHighestDisplayRefreshRate(highRefreshEnabled: Boolean) {
    runCatching {
      val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else windowManager.defaultDisplay
      val targetModeId = if (highRefreshEnabled) {
        currentDisplay?.supportedModes?.maxByOrNull { it.refreshRate }?.modeId ?: 0
      } else {
        0
      }
      window.attributes = window.attributes.apply {
        preferredDisplayModeId = targetModeId
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    vm.handleDeepLinkIntent(intent)
  }

  override fun onResume() {
    super.onResume()
    vm.checkDueNotificationsOnForeground()
  }
}

@Composable
private fun RhythmXRootApp(
  vm: RhythmXViewModel,
  onRefreshRatePreferenceChanged: (Boolean) -> Unit = {},
) {
  val playback by vm.playback.collectAsState()
  val catalog by vm.catalog.collectAsState()
  val party by vm.party.collectAsState()
  val upload by vm.upload.collectAsState()
  val audioSettings by vm.audioSettings.collectAsState()
  val artistState by vm.artistState.collectAsState()
  val latestRelease by vm.latestReleaseInfo.collectAsState()
  val authUser by vm.authUser.collectAsState()
  val rawTheme by vm.dynamicTheme.collectAsState()

  val context = LocalContext.current
  val hostActivity = context as? Activity
  LaunchedEffect(audioSettings.highRefreshRateEnabled) {
    onRefreshRatePreferenceChanged(audioSettings.highRefreshRateEnabled)
  }
  LaunchedEffect(audioSettings.disableScreenshots) {
    val win = hostActivity?.window ?: return@LaunchedEffect
    if (audioSettings.disableScreenshots) {
      win.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    } else {
      win.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
  }
  LaunchedEffect(audioSettings.keepScreenOn, playback.isPlayerExpanded) {
    val win = hostActivity?.window ?: return@LaunchedEffect
    if (audioSettings.keepScreenOn && playback.isPlayerExpanded) {
      win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
      win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
  }
  val notifLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) { granted ->
    vm.onSystemNotificationPermissionResult(granted)
  }

  val requestNotificationPermission: () -> Unit = {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (granted) {
        vm.onSystemNotificationPermissionResult(true)
      } else {
        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    } else {
      vm.onSystemNotificationPermissionResult(true)
    }
  }

  // Pass rawTheme cleanly without running 7 root-level animateColorAsState loops that would recompose
  // the entire screen hierarchy during song transitions (GlowMesh & Player backdrop animate in DrawScope).
  val themeColors = rawTheme

  var isDockCollapsed by remember { mutableStateOf(false) }
  var lastBackPressAtMs by remember { mutableStateOf(0L) }
  val nestedScroll = remember {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput) {
          if (available.y < -8f) isDockCollapsed = true
          else if (available.y > 8f) isDockCollapsed = false
        }
        return Offset.Zero
      }
    }
  }

  BackHandler(enabled = true) {
    when {
      playback.isPlayerExpanded -> vm.collapsePlayer()
      catalog.activeTab == AppTab.ARTIST -> vm.backFromArtist()
      catalog.activeTab == AppTab.SETTINGS -> vm.backFromSettings()
      catalog.activeTab != AppTab.HOME -> {
        isDockCollapsed = false
        vm.selectTab(AppTab.HOME)
      }
      catalog.homeCategory != HomeCategory.ALL -> {
        vm.selectHomeCategory(HomeCategory.ALL)
      }
      else -> {
        val now = System.currentTimeMillis()
        if (now - lastBackPressAtMs < 2200L) {
          val act = context as? Activity
          if (playback.isPlaying) act?.moveTaskToBack(true) else act?.finish()
        } else {
          lastBackPressAtMs = now
          vm.showToast("Press back again to exit RhythmX")
        }
      }
    }
  }

  val systemIsDark = isSystemInDarkTheme()
  val effectiveIsDark = when (catalog.appearanceMode) {
    AppAppearanceMode.SYSTEM -> systemIsDark
    AppAppearanceMode.DARK, AppAppearanceMode.AMOLED -> true
    AppAppearanceMode.LIGHT -> false
  }

  LaunchedEffect(effectiveIsDark) {
    val act = hostActivity as? ComponentActivity ?: return@LaunchedEffect
    val barStyle = if (effectiveIsDark) {
      SystemBarStyle.dark(AndroidColor.TRANSPARENT)
    } else {
      SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
    }
    act.enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
          true
        }
        vm.onSystemNotificationPermissionResult(granted)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val hazeState = rememberHazeState()

  RhythmXTheme(
    dynamicColors = themeColors,
    isDark = effectiveIsDark,
    appearanceMode = catalog.appearanceMode,
    themePalette = catalog.themePalette,
    glassEnabled = catalog.glassEffectEnabled,
    glassBlurDp = catalog.glassBlurDp,
  ) {
    if (catalog.isLoading && catalog.songs.isEmpty()) {
      LoadingPulseScreen(accentColor = RhythmTheme.accent)
      return@RhythmXTheme
    }

    val liveGlassConfig = remember(
      catalog.glassEffectEnabled,
      catalog.glassBlurDp,
      catalog.glassOpacity,
      catalog.glassVibrancy,
    ) {
      GlassEffectConfig(
        enabled = catalog.glassEffectEnabled,
        blurDp = catalog.glassBlurDp,
        surfaceOpacity = catalog.glassOpacity,
        vibrancy = catalog.glassVibrancy,
      )
    }

    CompositionLocalProvider(
      LocalHazeState provides hazeState,
      LocalGlassEffectConfig provides liveGlassConfig,
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .nestedScroll(nestedScroll),
      ) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .then(if (catalog.glassEffectEnabled) Modifier.hazeSource(hazeState) else Modifier),
        ) {
          RhythmPullToRefreshBox(
            isRefreshing = catalog.isPullRefreshing,
            enabled = catalog.activeTab != AppTab.MUSIC_FLOW &&
              catalog.activeTab != AppTab.ARTIST &&
              catalog.activeTab != AppTab.SETTINGS &&
              !playback.isPlayerExpanded,
            themeColors = themeColors,
            onRefresh = { vm.pullToRefresh(catalog.activeTab) },
            modifier = Modifier.fillMaxSize(),
          ) {
            Crossfade(targetState = catalog.activeTab, animationSpec = tween(160), label = "tabCrossfade") { tab ->
        when (tab) {
          AppTab.HOME -> {
            val homeShelves by vm.homeShelves.collectAsState()
            val savedUrlSet = remember(catalog.songs) { catalog.songs.map { it.url.trim().lowercase() }.toSet() }
            val savedTitleSet = remember(catalog.songs) { catalog.songs.map { it.cleanTitle.trim().lowercase() }.toSet() }
            HomeScreen(
              songs = catalog.songs,
              homeShelvesState = homeShelves,
              homeWorldMix = catalog.homeWorldMix,
              homeWorldCategory = catalog.homeWorldCategory,
              isHomeWorldLoading = catalog.isHomeWorldLoading,
              homeMixSeed = catalog.homeMixSeed,
              savedUrlSet = savedUrlSet,
              savedTitleSet = savedTitleSet,
              savingExternalKeys = catalog.savingExternalKeys,
              recentSongs = catalog.recentSongs,
              likedIds = catalog.likedIds,
              likeCounts = catalog.likeCounts,
              followedArtists = catalog.followedArtists,
              savedArtistTracks = catalog.savedArtistTracks,
              activeCategory = catalog.homeCategory,
              currentSongKey = playback.currentSong?.songKey,
              isPlaying = playback.isPlaying,
              isMuted = playback.isMuted,
              downloadedCount = catalog.downloadedSongs.size,
              currentUserId = authUser?.uid,
              authUser = authUser,
              isPartyActive = party.roomId != null,
              catalogError = catalog.catalogError,
              themeColors = themeColors,
              resolveUrl = vm.api::resolveUrl,
              onSelectCategory = vm::selectHomeCategory,
              onSelectWorldCategory = vm::loadHomeWorldMix,
              onShuffleHomeMix = vm::reshuffleHomeMix,
              onSaveExternalTrack = vm::saveDiscoverTrackToLibrary,
              onRetryCatalog = vm::refreshCatalog,
              onOpenLibraryTab = {
                isDockCollapsed = false
                vm.selectTab(AppTab.LIBRARY)
              },
              onOpenRecent = {
                isDockCollapsed = false
                vm.selectLibraryFilter(LibraryFilter.RECENT)
                vm.selectTab(AppTab.LIBRARY)
              },
              onOpenDownloads = {
                isDockCollapsed = false
                vm.selectTab(AppTab.DOWNLOADS)
              },
              onToggleMute = vm::toggleMute,
              onPlaySong = { song, list -> vm.playSong(song, list, openExpanded = true) },
              onToggleLike = vm::toggleLike,
              onAddToQueue = vm::addToQueue,
              onEditSong = { s -> vm.updateModals { it.copy(editingSong = s) } },
              onDeleteSong = { s -> vm.updateModals { it.copy(deletingSong = s) } },
              onOpenLikedTab = {
                isDockCollapsed = false
                vm.selectTab(AppTab.LIKED)
              },
              onOpenParty = {
                isDockCollapsed = false
                vm.selectTab(AppTab.LISTEN_TOGETHER)
              },
              onOpenSettings = {
                isDockCollapsed = false
                vm.openSettingsTab()
              },
              onOpenAuth = { vm.updateModals { it.copy(showAuthSheet = true) } },
              onOpenFlow = {
                isDockCollapsed = false
                vm.selectTab(AppTab.MUSIC_FLOW)
              },
              onOpenVoiceAssistant = vm::openVoiceAssistantSheet,
              onOpenSongFinder = vm::openSongFinder,
            )
          }

          AppTab.SEARCH -> {
            val savedUrlSet = remember(catalog.songs) { catalog.songs.map { it.url.trim().lowercase() }.toSet() }
            val savedTitleSet = remember(catalog.songs) { catalog.songs.map { it.cleanTitle.trim().lowercase() }.toSet() }
            SearchScreen(
              allSongs = vm.allKnownSongs(),
              discoverResults = catalog.discoverResults,
              discoverCategory = catalog.discoverCategory,
              isDiscoverLoading = catalog.isDiscoverLoading,
              artistSearchResults = catalog.artistSearchResults,
              isSearchingArtists = catalog.isSearchingArtists,
              savedUrlSet = savedUrlSet,
              savedTitleSet = savedTitleSet,
              savingExternalKeys = catalog.savingExternalKeys,
              recentSearches = catalog.recentSearches,
              likedIds = catalog.likedIds,
              likeCounts = catalog.likeCounts,
              currentSongKey = playback.currentSong?.songKey,
              isPlaying = playback.isPlaying,
              themeColors = themeColors,
              resolveUrl = vm.api::resolveUrl,
              onPlaySong = { song, list -> vm.playSong(song, list, openExpanded = true) },
              onToggleLike = vm::toggleLike,
              onQueryUnlimited = vm::searchUnlimitedCatalog,
              onSaveExternalTrack = vm::saveDiscoverTrackToLibrary,
              onOpenArtist = { name, id, avatar ->
                isDockCollapsed = false
                vm.openArtistProfile(name, id, avatar, AppTab.SEARCH)
              },
              onRecordSearch = vm::recordRecentSearch,
              onRemoveSearch = vm::removeRecentSearch,
              onClearSearches = vm::clearRecentSearches,
              onOpenVoiceAssistant = vm::openVoiceAssistantSheet,
              onOpenSongFinder = vm::openSongFinder,
              onStartMix = {
                val pool = vm.allKnownSongs()
                if (pool.isNotEmpty()) vm.startMixSession(pool, "Discover Smart Mix")
              },
            )
          }

          AppTab.LIBRARY -> LibraryScreen(
            songs = catalog.songs,
            localSongs = catalog.localSongs,
            recentSongs = catalog.recentSongs,
            likedIds = catalog.likedIds,
            likeCounts = catalog.likeCounts,
            followedArtists = catalog.followedArtists,
            activeFilter = catalog.libraryFilter,
            currentUserId = authUser?.uid,
            currentSongKey = playback.currentSong?.songKey,
            isPlaying = playback.isPlaying,
            themeColors = themeColors,
            resolveUrl = vm.api::resolveUrl,
            onBackHome = {
              isDockCollapsed = false
              vm.selectTab(AppTab.HOME)
            },
            onOpenCreate = {
              isDockCollapsed = false
              vm.selectTab(AppTab.CREATE)
            },
            downloadedCount = catalog.downloadedSongs.size,
            onOpenDownloads = {
              isDockCollapsed = false
              vm.selectTab(AppTab.DOWNLOADS)
            },
            onOpenArtist = { artistName ->
              isDockCollapsed = false
              vm.openArtistProfile(artistName, fromTab = AppTab.LIBRARY)
            },
            onSelectFilter = vm::selectLibraryFilter,
            onImportLocalUris = vm::importLocalAudioUris,
            onPlaySong = { song, list -> vm.playSong(song, list, openExpanded = true) },
            onToggleLike = vm::toggleLike,
            onAddToQueue = vm::addToQueue,
            onEditSong = { s -> vm.updateModals { it.copy(editingSong = s) } },
            onDeleteSong = { s -> vm.updateModals { it.copy(deletingSong = s) } },
            onOpenParty = {
              isDockCollapsed = false
              vm.selectTab(AppTab.LISTEN_TOGETHER)
            },
            onOpenSettings = {
              isDockCollapsed = false
              vm.openSettingsTab()
            },
            onStartMix = {
              val pool = vm.allKnownSongs()
              if (pool.isNotEmpty()) vm.startMixSession(pool, "Library Fresh Mix")
            },
          )

          AppTab.CREATE -> CreateStudioScreen(
            authUser = authUser,
            uploadState = upload,
            themeColors = themeColors,
            onOpenAuth = { vm.updateModals { it.copy(showAuthSheet = true) } },
            onPublish = vm::publishSongToCloud,
            onPublishBatch = vm::publishBatchToCloud,
          )

          AppTab.LIKED -> LikedScreen(
            songs = vm.allKnownSongs(),
            likedIds = catalog.likedIds,
            likeCounts = catalog.likeCounts,
            currentSongKey = playback.currentSong?.songKey,
            isPlaying = playback.isPlaying,
            themeColors = themeColors,
            resolveUrl = vm.api::resolveUrl,
            onPlaySong = { song, list -> vm.playSong(song, list, openExpanded = true) },
            onToggleLike = vm::toggleLike,
            onDiscoverHome = {
              isDockCollapsed = false
              vm.selectTab(AppTab.HOME)
            },
          )

          AppTab.DOWNLOADS -> DownloadsScreen(
            downloadedSongs = catalog.downloadedSongs,
            downloadingSongKeys = catalog.downloadingSongKeys,
            allSongs = vm.allKnownSongs(),
            likedIds = catalog.likedIds,
            likeCounts = catalog.likeCounts,
            currentSongKey = playback.currentSong?.songKey,
            isPlaying = playback.isPlaying,
            themeColors = themeColors,
            resolveUrl = vm.api::resolveUrl,
            onBrowseHome = {
              isDockCollapsed = false
              vm.selectTab(AppTab.HOME)
            },
            onPlaySong = { song, list -> vm.playSong(song, list, openExpanded = true) },
            onToggleLike = vm::toggleLike,
            onAddToQueue = vm::addToQueue,
            onDeleteDownload = vm::deleteDownloadedTrack,
          )

          AppTab.LISTEN_TOGETHER -> ListenTogetherEchoScreen(
            party = party,
            currentSong = playback.currentSong,
            isPlaying = playback.isPlaying,
            themeColors = themeColors,
            smartResyncEnabled = audioSettings.listenTogetherSmartResync,
            autoApproveEnabled = audioSettings.listenTogetherAutoApprove,
            resolveUrl = vm.api::resolveUrl,
            onBackHome = {
              isDockCollapsed = false
              vm.selectTab(AppTab.HOME)
            },
            onUsernameChange = vm::setPartyUsername,
            onCreateParty = vm::createPartySession,
            onJoinParty = vm::joinPartyByInput,
            onLeaveOrEndParty = vm::leaveOrEndParty,
            onSendReaction = vm::sendPartyReaction,
            onSendChat = vm::sendPartyChat,
            onAdjustOffsetMs = vm::adjustPartySyncOffset,
            onToggleSmartResync = vm::setListenTogetherSmartResync,
            onToggleAutoApprove = vm::setListenTogetherAutoApprove,
            onShowToast = vm::showToast,
          )

          AppTab.MUSIC_FLOW -> {
            val lyricsInsights by vm.lyricsInsights.collectAsState()
            val flowSongs = remember(catalog.flowMixTracks, catalog.songs, catalog.homeWorldMix) {
              catalog.flowMixTracks.ifEmpty {
                (catalog.songs + catalog.homeWorldMix).distinctBy { it.songKey }.shuffled()
              }
            }
            MusicFlowScreen(
              songs = flowSongs,
              currentSongKey = playback.currentSong?.songKey,
              isPlaying = playback.isPlaying,
              lyricsInsights = lyricsInsights,
              likedIds = catalog.likedIds,
              likeCounts = catalog.likeCounts,
              themeColors = themeColors,
              resolveUrl = vm.api::resolveUrl,
              onBackHome = {
                isDockCollapsed = false
                vm.selectTab(AppTab.HOME)
              },
              onSelectTrack = { song, list -> vm.playSong(song, list, openExpanded = false) },
              onTogglePlayPause = vm::togglePlayPause,
              onToggleLike = vm::toggleLike,
              onOpenExpanded = vm::expandPlayer,
              positionMsFlow = vm.positionMs,
              durationMsFlow = vm.durationMs,
              onSeekToMs = vm::seekToMs,
              onOpenArtist = { artist -> vm.openArtistProfile(artist, fromTab = AppTab.MUSIC_FLOW) },
              onOpenLyrics = {
                vm.setPlayerViewMode(com.rhythmx.app.model.PlayerViewMode.LYRICS)
                vm.expandPlayer()
              },
              onShareCard = vm::openSongShareCard,
              onDownloadSong = vm::downloadTrack,
              onAddToQueue = vm::addToQueue,
              onOpenSettings = { vm.openSettingsTab() },
            )
          }

          AppTab.ARTIST -> ArtistProfileScreen(
            artistState = artistState,
            followedArtists = catalog.followedArtists,
            likedIds = catalog.likedIds,
            downloadingSongKeys = catalog.downloadingSongKeys,
            downloadedSongs = catalog.downloadedSongs,
            currentSongKey = playback.currentSong?.songKey,
            isPlaying = playback.isPlaying,
            fallbackTheme = themeColors,
            resolveUrl = vm.api::resolveUrl,
            onBack = vm::backFromArtist,
            onToggleFollow = vm::toggleFollowArtist,
            onPlaySong = { song, list -> vm.playSong(song, list, openExpanded = true) },
            onPlayAll = vm::playArtistAll,
            onToggleLike = vm::toggleLike,
            onAddToQueue = vm::addToQueue,
            onDownloadSong = vm::downloadTrack,
            onOpenCoArtist = { coName -> vm.openArtistProfile(coName, fromTab = artistState.previousTab) },
            onOpenAlbum = vm::openArtistAlbum,
            onCloseAlbum = vm::closeArtistAlbum,
            onLoadMoreSongs = vm::loadMoreArtistSongs,
            onShowToast = vm::showToast,
          )

          AppTab.SETTINGS -> {
            val modals by vm.modals.collectAsState()
            val listeningStats by vm.listeningStats.collectAsState()
            EchoSettingsHostScreen(
              vm = vm,
              catalog = catalog,
              playback = playback,
              audioSettings = audioSettings,
              modals = modals,
              authUser = authUser,
              themeColors = themeColors,
              latestRelease = latestRelease,
              listeningStats = listeningStats,
              onBackFromRoot = vm::backFromSettings,
              onOpenAuth = { vm.updateModals { it.copy(showAuthSheet = true) } },
              onOpenSupport = { vm.updateModals { it.copy(showSupportSheet = true) } },
              onRequestNotificationPermission = requestNotificationPermission,
            )
          }
        }
        }
          }
        }

      // Bottom Mini Player + Collapsible SlideTabs Dock
      val visibleMiniSong = playback.currentSong.takeIf { !playback.isPlayerExpanded && !playback.isMiniDismissed }
      if (!playback.isPlayerExpanded) {
        val miniKey = visibleMiniSong?.songKey
        BottomChromesDock(
          activeTab = catalog.activeTab,
          isDockCollapsed = isDockCollapsed,
          isOffline = !catalog.isOnline,
          currentSong = visibleMiniSong,
          isPlaying = playback.isPlaying,
          isBuffering = playback.isBuffering,
          positionMsFlow = vm.positionMs,
          durationMsFlow = vm.durationMs,
          isLiked = miniKey != null && miniKey in catalog.likedIds,
          likeCount = miniKey?.let { catalog.likeCounts[it] ?: visibleMiniSong.likesCount } ?: 0,
          artUrl = visibleMiniSong?.let { vm.api.resolveUrl(it.imageUrl).takeIf { u -> u.isNotBlank() } },
          onSelectTab = { tab ->
            isDockCollapsed = false
            vm.selectTab(tab)
          },
          onExpandDock = { isDockCollapsed = false },
          onTogglePlay = vm::togglePlayPause,
          onPrev = vm::skipPrevious,
          onNext = vm::skipNext,
          onToggleLike = { visibleMiniSong?.let(vm::toggleLike) },
          onExpandPlayer = vm::expandPlayer,
          onDismissMini = vm::dismissMiniPlayer,
          modifier = Modifier.align(Alignment.BottomCenter),
        )
      }

      // Full-Screen Album-Reactive Expanded Player Overlay (collects lyricsInsights locally)
      ExpandedPlayerOverlaySlot(
        vm = vm,
        playback = playback,
        catalog = catalog,
        reactions = party.reactions,
        isPartyActive = party.roomId != null,
        themeColors = themeColors,
        onOpenParty = {
          vm.collapsePlayer()
          isDockCollapsed = false
          vm.selectTab(AppTab.LISTEN_TOGETHER)
        },
        onOpenArtist = { artistName ->
          isDockCollapsed = false
          vm.openArtistProfile(artistName, fromTab = catalog.activeTab)
        },
      )

      // Modals & Studio Control Bottom Sheets (collects modals locally so progress ticks never recompose root)
      RhythmModalsSlot(
        vm = vm,
        playback = playback,
        catalog = catalog,
        party = party,
        authUser = authUser,
        accentColor = themeColors.accent,
        onRequestNotificationPermission = requestNotificationPermission,
      )

      // Floating Toast pill (collects toast locally)
      RhythmToastOverlay(
        toastFlow = vm.toast,
        modifier = Modifier
          .align(Alignment.TopCenter)
          .statusBarsPadding()
          .padding(top = 18.dp, start = 20.dp, end = 20.dp),
      )
      }
    }
  }
}

@Composable
private fun ExpandedPlayerOverlaySlot(
  vm: RhythmXViewModel,
  playback: com.rhythmx.app.ui.PlaybackSlice,
  catalog: com.rhythmx.app.ui.CatalogSlice,
  reactions: List<com.rhythmx.app.model.FloatingReaction>,
  isPartyActive: Boolean,
  themeColors: DynamicThemeColors,
  onOpenParty: () -> Unit,
  onOpenArtist: (String) -> Unit,
) {
  val lyricsInsights by vm.lyricsInsights.collectAsState()
  ExpandedPlayerOverlay(
    visible = playback.isPlayerExpanded,
    playback = playback,
    positionMsFlow = vm.positionMs,
    durationMsFlow = vm.durationMs,
    catalog = catalog,
    lyricsInsights = lyricsInsights,
    reactions = reactions,
    isPartyActive = isPartyActive,
    themeColors = themeColors,
    resolveUrl = vm.api::resolveUrl,
    onMinimize = vm::collapsePlayer,
    onSetViewMode = vm::setPlayerViewMode,
    onSetVisualizerTheme = vm::setVisualizerTheme,
    onTogglePlayPause = vm::togglePlayPause,
    onSeekToMs = vm::seekToMs,
    onSkipPrevious = vm::skipPrevious,
    onSkipNext = vm::skipNext,
    onToggleShuffle = vm::toggleShuffle,
    onCycleRepeat = vm::cycleRepeatMode,
    onToggle8D = vm::toggle8DMode,
    onToggleMute = vm::toggleMute,
    onCycleSpeed = vm::cyclePlaybackSpeed,
    onToggleLike = vm::toggleLike,
    onToggleFollowArtist = vm::toggleFollowArtist,
    onDownloadSong = vm::downloadTrack,
    onShareSong = vm::shareSong,
    onOpenShareCard = vm::openSongShareCard,
    onPlaySongFromUpNext = { s, list -> vm.playSong(s, list, openExpanded = false) },
    onOpenQueue = { vm.updateModals { it.copy(showQueueSheet = true) } },
    onOpenSleep = { vm.updateModals { it.copy(showSleepSheet = true) } },
    onOpenControls = { vm.updateModals { it.copy(showControlsSheet = true) } },
    onOpenParty = onOpenParty,
    onOpenSongDna = vm::openSongDnaSheet,
    onOpenArtist = onOpenArtist,
    onAdjustLyricOffset = vm::adjustLyricOffset,
    onResyncLyrics = vm::resyncLyrics,
    onJumpToBestPart = vm::jumpToBestPart,
    onTranslateLyrics = { vm.translateActiveLyrics() },
    onClearTranslatedLyrics = vm::clearTranslatedLyrics,
    onToast = vm::showToast,
  )
}

@Composable
private fun RhythmModalsSlot(
  vm: RhythmXViewModel,
  playback: com.rhythmx.app.ui.PlaybackSlice,
  catalog: com.rhythmx.app.ui.CatalogSlice,
  party: com.rhythmx.app.ui.PartySlice,
  authUser: com.rhythmx.app.data.AuthUserSnapshot?,
  accentColor: Color,
  onRequestNotificationPermission: () -> Unit,
) {
  val modals by vm.modals.collectAsState()
  RhythmXModalsHost(
    vm = vm,
    modals = modals,
    playback = playback,
    catalog = catalog,
    party = party,
    authUser = authUser,
    accentColor = accentColor,
    onStartMix = {
      val pool = vm.allKnownSongs()
      if (pool.isNotEmpty()) {
        vm.startMixSession(pool, "Queue Smart Mix")
      }
    },
    onRequestNotificationPermission = onRequestNotificationPermission,
  )
}

@Composable
private fun RhythmToastOverlay(
  toastFlow: kotlinx.coroutines.flow.StateFlow<String?>,
  modifier: Modifier = Modifier,
) {
  val toastMessage by toastFlow.collectAsState()
  val palette = RhythmTheme
  AnimatedVisibility(
    visible = !toastMessage.isNullOrBlank(),
    enter = slideInVertically { -it } + fadeIn(),
    exit = slideOutVertically { -it } + fadeOut(),
    modifier = modifier,
  ) {
    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(22.dp))
        .background(palette.toastBg)
        .border(1.dp, palette.toastBorder, RoundedCornerShape(22.dp))
        .padding(horizontal = 18.dp, vertical = 11.dp),
    ) {
      Text(
        text = toastMessage.orEmpty(),
        color = palette.textPrimary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        lineHeight = 18.sp,
      )
    }
  }
}
