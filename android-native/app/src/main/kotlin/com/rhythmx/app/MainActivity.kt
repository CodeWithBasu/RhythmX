package com.rhythmx.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.rhythmx.app.model.AppTab
import com.rhythmx.app.model.HomeCategory
import com.rhythmx.app.ui.RhythmXViewModel
import com.rhythmx.app.ui.components.BottomChromesDock
import com.rhythmx.app.ui.components.FloatingMenuIsland
import com.rhythmx.app.ui.components.FloatingMenuTileSpec
import com.rhythmx.app.ui.screens.CreateStudioScreen
import com.rhythmx.app.ui.screens.ExpandedPlayerOverlay
import com.rhythmx.app.ui.screens.HomeScreen
import com.rhythmx.app.ui.screens.LibraryScreen
import com.rhythmx.app.ui.screens.LikedScreen
import com.rhythmx.app.ui.screens.LoadingPulseScreen
import com.rhythmx.app.ui.screens.RhythmXModalsHost
import com.rhythmx.app.ui.screens.SearchScreen
import com.rhythmx.app.ui.theme.DynamicThemeColors
import com.rhythmx.app.ui.theme.RhythmRose
import com.rhythmx.app.ui.theme.RhythmXTheme

class MainActivity : ComponentActivity() {
  private val vm: RhythmXViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
    )
    super.onCreate(savedInstanceState)
    vm.handleDeepLinkIntent(intent)
    setContent {
      RhythmXRootApp(vm)
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    vm.handleDeepLinkIntent(intent)
  }
}

@Composable
private fun RhythmXRootApp(vm: RhythmXViewModel) {
  val playback by vm.playback.collectAsState()
  val catalog by vm.catalog.collectAsState()
  val lyricsInsights by vm.lyricsInsights.collectAsState()
  val party by vm.party.collectAsState()
  val upload by vm.upload.collectAsState()
  val modals by vm.modals.collectAsState()
  val authUser by vm.authUser.collectAsState()
  val rawTheme by vm.dynamicTheme.collectAsState()
  val toastMessage by vm.toast.collectAsState()

  val context = LocalContext.current
  val notifLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) {}

  LaunchedEffect(Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  val animAccent by animateColorAsState(rawTheme.accent, tween(450), label = "accent")
  val animMuted by animateColorAsState(rawTheme.accentMuted, tween(450), label = "muted")
  val animTint by animateColorAsState(rawTheme.surfaceTint, tween(450), label = "tint")
  val animHeroTop by animateColorAsState(rawTheme.heroTop, tween(450), label = "heroTop")
  val animHeroMid by animateColorAsState(rawTheme.heroMid, tween(450), label = "heroMid")
  val animHeroBottom by animateColorAsState(rawTheme.heroBottom, tween(450), label = "heroBot")
  val animShadow by animateColorAsState(rawTheme.shadowColor, tween(450), label = "shadowCol")
  val themeColors = DynamicThemeColors(
    accent = animAccent,
    accentMuted = animMuted,
    surfaceTint = animTint,
    heroTop = animHeroTop,
    heroMid = animHeroMid,
    heroBottom = animHeroBottom,
    shadowColor = animShadow,
    onAccent = rawTheme.onAccent,
  )

  var isDockCollapsed by remember { mutableStateOf(false) }
  val nestedScroll = remember {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (available.y < -14f) isDockCollapsed = true
        else if (available.y > 14f) isDockCollapsed = false
        return Offset.Zero
      }
    }
  }

  BackHandler(enabled = playback.isPlayerExpanded || catalog.activeTab != AppTab.HOME) {
    when {
      playback.isPlayerExpanded -> vm.collapsePlayer()
      catalog.activeTab != AppTab.HOME -> {
        isDockCollapsed = false
        vm.selectTab(AppTab.HOME)
      }
    }
  }

  RhythmXTheme(dynamicColors = themeColors) {
    if (catalog.isLoading && catalog.songs.isEmpty()) {
      LoadingPulseScreen(accentColor = RhythmRose)
      return@RhythmXTheme
    }

    Box(
      modifier = Modifier
        .fillMaxSize()
        .nestedScroll(nestedScroll),
    ) {
      Crossfade(targetState = catalog.activeTab, animationSpec = tween(200), label = "tabCrossfade") { tab ->
        when (tab) {
          AppTab.HOME -> HomeScreen(
            songs = catalog.songs,
            recentSongs = catalog.recentSongs,
            likedIds = catalog.likedIds,
            likeCounts = catalog.likeCounts,
            activeCategory = catalog.homeCategory,
            currentSongKey = playback.currentSong?.songKey,
            isPlaying = playback.isPlaying,
            currentUserId = authUser?.uid,
            authUser = authUser,
            isPartyActive = party.roomId != null,
            catalogError = catalog.catalogError,
            themeColors = themeColors,
            resolveUrl = vm.api::resolveUrl,
            onSelectCategory = vm::selectHomeCategory,
            onRetryCatalog = vm::refreshCatalog,
            onOpenLibraryTab = {
              isDockCollapsed = false
              vm.selectTab(AppTab.LIBRARY)
            },
            onPlaySong = { song, list -> vm.playSong(song, list, openExpanded = true) },
            onToggleLike = vm::toggleLike,
            onAddToQueue = vm::addToQueue,
            onEditSong = { s -> vm.updateModals { it.copy(editingSong = s) } },
            onDeleteSong = { s -> vm.updateModals { it.copy(deletingSong = s) } },
            onOpenLikedTab = {
              isDockCollapsed = false
              vm.selectTab(AppTab.LIKED)
            },
            onOpenParty = { vm.updateModals { it.copy(showPartySheet = true) } },
            onOpenSettings = { vm.updateModals { it.copy(showSettingsSheet = true) } },
            onOpenAuth = { vm.updateModals { it.copy(showAuthSheet = true) } },
          )

          AppTab.SEARCH -> SearchScreen(
            allSongs = vm.allKnownSongs(),
            recentSearches = catalog.recentSearches,
            likedIds = catalog.likedIds,
            likeCounts = catalog.likeCounts,
            currentSongKey = playback.currentSong?.songKey,
            isPlaying = playback.isPlaying,
            themeColors = themeColors,
            resolveUrl = vm.api::resolveUrl,
            onPlaySong = { song, list -> vm.playSong(song, list, openExpanded = true) },
            onToggleLike = vm::toggleLike,
            onRecordSearch = vm::recordRecentSearch,
            onRemoveSearch = vm::removeRecentSearch,
            onClearSearches = vm::clearRecentSearches,
          )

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
            onSelectFilter = vm::selectLibraryFilter,
            onImportLocalUris = vm::importLocalAudioUris,
            onPlaySong = { song, list -> vm.playSong(song, list, openExpanded = true) },
            onToggleLike = vm::toggleLike,
            onAddToQueue = vm::addToQueue,
            onEditSong = { s -> vm.updateModals { it.copy(editingSong = s) } },
            onDeleteSong = { s -> vm.updateModals { it.copy(deletingSong = s) } },
          )

          AppTab.CREATE -> CreateStudioScreen(
            authUser = authUser,
            uploadState = upload,
            themeColors = themeColors,
            onOpenAuth = { vm.updateModals { it.copy(showAuthSheet = true) } },
            onPublish = vm::publishSongToCloud,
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
        }
      }

      // Floating Top Menu / Notch Island (hidden when ExpandedPlayer covers screen)
      AnimatedVisibility(
        visible = !playback.isPlayerExpanded,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.TopCenter),
      ) {
        val activeMenuSong = playback.currentSong.takeIf { !playback.isMiniDismissed }
        val menuItems = listOf(
          FloatingMenuTileSpec(
            label = "All Songs",
            active = catalog.activeTab == AppTab.HOME && catalog.homeCategory == HomeCategory.ALL,
          ) {
            vm.selectTab(AppTab.HOME)
            vm.selectHomeCategory(HomeCategory.ALL)
          },
          FloatingMenuTileSpec(
            label = "Flight",
            active = catalog.activeTab == AppTab.HOME && catalog.homeCategory == HomeCategory.FLIGHT,
          ) {
            vm.selectTab(AppTab.HOME)
            vm.selectHomeCategory(HomeCategory.FLIGHT)
          },
          FloatingMenuTileSpec(
            label = "Party",
            active = modals.showPartySheet || party.roomId != null,
          ) {
            vm.updateModals { it.copy(showPartySheet = true) }
          },
          FloatingMenuTileSpec(
            label = "Sad",
            active = catalog.activeTab == AppTab.HOME && catalog.homeCategory == HomeCategory.SAD,
          ) {
            vm.selectTab(AppTab.HOME)
            vm.selectHomeCategory(HomeCategory.SAD)
          },
          FloatingMenuTileSpec(
            label = "Romantic",
            active = catalog.activeTab == AppTab.HOME && catalog.homeCategory == HomeCategory.ROMANTIC,
          ) {
            vm.selectTab(AppTab.HOME)
            vm.selectHomeCategory(HomeCategory.ROMANTIC)
          },
          FloatingMenuTileSpec(
            label = "Support",
            active = modals.showSupportSheet,
          ) {
            vm.updateModals { it.copy(showSupportSheet = true) }
          },
        )
        FloatingMenuIsland(
          title = if (catalog.homeCategory == HomeCategory.ALL) "Menu" else catalog.homeCategory.label,
          currentSong = activeMenuSong,
          isPlaying = playback.isPlaying,
          artUrl = activeMenuSong?.let { vm.api.resolveUrl(it.imageUrl).takeIf { u -> u.isNotBlank() } },
          items = menuItems,
          onExpandPlayer = vm::expandPlayer,
        )
      }

      // Bottom Mini Player + Collapsible SlideTabs Dock
      val visibleMiniSong = playback.currentSong.takeIf { !playback.isPlayerExpanded && !playback.isMiniDismissed }
      if (!playback.isPlayerExpanded) {
        val miniDur = playback.durationMs.coerceAtLeast(1L)
        val miniProgress = (playback.positionMs.toFloat() / miniDur.toFloat()).coerceIn(0f, 1f)
        val miniKey = visibleMiniSong?.songKey
        BottomChromesDock(
          activeTab = catalog.activeTab,
          isDockCollapsed = isDockCollapsed,
          isOffline = !catalog.isOnline,
          currentSong = visibleMiniSong,
          isPlaying = playback.isPlaying,
          isBuffering = playback.isBuffering,
          progress = miniProgress,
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

      // Full-Screen Album-Reactive Expanded Player Overlay
      ExpandedPlayerOverlay(
        visible = playback.isPlayerExpanded,
        playback = playback,
        catalog = catalog,
        lyricsInsights = lyricsInsights,
        reactions = party.reactions,
        isPartyActive = party.roomId != null,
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
        onPlaySongFromUpNext = { s, list -> vm.playSong(s, list, openExpanded = false) },
        onOpenQueue = { vm.updateModals { it.copy(showQueueSheet = true) } },
        onOpenSleep = { vm.updateModals { it.copy(showSleepSheet = true) } },
        onOpenControls = { vm.updateModals { it.copy(showControlsSheet = true) } },
        onOpenParty = { vm.updateModals { it.copy(showPartySheet = true) } },
      )

      // Modals & Studio Control Bottom Sheets
      RhythmXModalsHost(
        vm = vm,
        modals = modals,
        playback = playback,
        catalog = catalog,
        party = party,
        authUser = authUser,
        accentColor = themeColors.accent,
      )

      // Floating Toast pill
      AnimatedVisibility(
        visible = !toastMessage.isNullOrBlank(),
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = Modifier
          .align(Alignment.TopCenter)
          .statusBarsPadding()
          .padding(top = 64.dp, start = 20.dp, end = 20.dp),
      ) {
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(Color(0xF0180207))
            .border(1.dp, RhythmRose.copy(alpha = 0.55f), CircleShape)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
          Text(
            text = toastMessage.orEmpty(),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}
