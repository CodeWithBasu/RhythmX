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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.rhythmx.app.ui.RhythmXViewModel
import com.rhythmx.app.ui.components.AutoCollapsingBottomDock
import com.rhythmx.app.ui.components.MiniPlayerBar
import com.rhythmx.app.ui.screens.CreateStudioScreen
import com.rhythmx.app.ui.screens.ExpandedPlayerOverlay
import com.rhythmx.app.ui.screens.HomeScreen
import com.rhythmx.app.ui.screens.LibraryScreen
import com.rhythmx.app.ui.screens.LikedScreen
import com.rhythmx.app.ui.screens.LoadingPulseScreen
import com.rhythmx.app.ui.screens.RhythmXModalsHost
import com.rhythmx.app.ui.screens.SearchScreen
import com.rhythmx.app.ui.theme.DynamicThemeColors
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

  // Smoothly interpolate artwork-derived colors across track changes at display cadence.
  val animAccent by animateColorAsState(rawTheme.accent, tween(450), label = "accent")
  val animMuted by animateColorAsState(rawTheme.accentMuted, tween(450), label = "muted")
  val animTint by animateColorAsState(rawTheme.surfaceTint, tween(450), label = "tint")
  val animHeroTop by animateColorAsState(rawTheme.heroTop, tween(450), label = "heroTop")
  val animHeroBottom by animateColorAsState(rawTheme.heroBottom, tween(450), label = "heroBot")
  val themeColors = DynamicThemeColors(
    accent = animAccent,
    accentMuted = animMuted,
    surfaceTint = animTint,
    heroTop = animHeroTop,
    heroBottom = animHeroBottom,
    onAccent = rawTheme.onAccent,
  )

  var isDockVisible by remember { mutableStateOf(true) }
  val nestedScroll = remember {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (available.y < -12f) isDockVisible = false
        else if (available.y > 12f) isDockVisible = true
        return Offset.Zero
      }
    }
  }

  // Unified predictive back hierarchy: Expanded Player -> Non-Home Tab.
  BackHandler(enabled = playback.isPlayerExpanded || catalog.activeTab != AppTab.HOME) {
    when {
      playback.isPlayerExpanded -> vm.collapsePlayer()
      catalog.activeTab != AppTab.HOME -> {
        isDockVisible = true
        vm.selectTab(AppTab.HOME)
      }
    }
  }

  RhythmXTheme(dynamicColors = themeColors) {
    if (catalog.isLoading && catalog.songs.isEmpty()) {
      LoadingPulseScreen(accentColor = themeColors.accent)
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
            themeColors = themeColors,
            resolveUrl = vm.api::resolveUrl,
            onSelectCategory = vm::selectHomeCategory,
            onPlaySong = { song, list -> vm.playSong(song, list, openExpanded = true) },
            onToggleLike = vm::toggleLike,
            onEditSong = { s -> vm.updateModals { it.copy(editingSong = s) } },
            onDeleteSong = { s -> vm.updateModals { it.copy(deletingSong = s) } },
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
          )

          AppTab.LIBRARY -> LibraryScreen(
            songs = catalog.songs,
            localSongs = catalog.localSongs,
            recentSongs = catalog.recentSongs,
            likedIds = catalog.likedIds,
            likeCounts = catalog.likeCounts,
            activeFilter = catalog.libraryFilter,
            currentUserId = authUser?.uid,
            currentSongKey = playback.currentSong?.songKey,
            isPlaying = playback.isPlaying,
            themeColors = themeColors,
            resolveUrl = vm.api::resolveUrl,
            onSelectFilter = vm::selectLibraryFilter,
            onImportLocalUris = vm::importLocalAudioUris,
            onPlaySong = { song, list -> vm.playSong(song, list, openExpanded = true) },
            onToggleLike = vm::toggleLike,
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
          )
        }
      }

      // Floating Mini Player + Auto-Collapsing Bottom Dock
      Column(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth(),
      ) {
        val miniSong = playback.currentSong
        AnimatedVisibility(
          visible = miniSong != null && !playback.isPlayerExpanded && !playback.isMiniDismissed,
          enter = slideInVertically { it } + fadeIn(),
          exit = slideOutVertically { it } + fadeOut(),
        ) {
          if (miniSong != null) {
            val dur = playback.durationMs.coerceAtLeast(1L)
            val progress = (playback.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            MiniPlayerBar(
              song = miniSong,
              isPlaying = playback.isPlaying,
              progress = progress,
              accentColor = themeColors.accent,
              isLiked = miniSong.songKey in catalog.likedIds,
              artUrl = vm.api.resolveUrl(miniSong.imageUrl).takeIf { it.isNotBlank() },
              onTogglePlay = vm::togglePlayPause,
              onToggleLike = { vm.toggleLike(miniSong) },
              onExpand = vm::expandPlayer,
              onDismiss = vm::dismissMiniPlayer,
            )
          }
        }

        AutoCollapsingBottomDock(
          activeTab = catalog.activeTab,
          likedCount = catalog.likedIds.size,
          isVisible = isDockVisible || !catalog.isOnline,
          isOffline = !catalog.isOnline,
          accentColor = themeColors.accent,
          onSelectTab = { tab ->
            isDockVisible = true
            vm.selectTab(tab)
          },
        )
      }

      // Opaque GPU-accelerated Expanded Player sheet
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

      // Modals, Settings, Auth, Party Sync & Edit/Delete dialogs
      RhythmXModalsHost(
        vm = vm,
        modals = modals,
        playback = playback,
        catalog = catalog,
        party = party,
        authUser = authUser,
        accentColor = themeColors.accent,
      )

      // Floating Toast feedback pill
      AnimatedVisibility(
        visible = !toastMessage.isNullOrBlank(),
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = Modifier
          .align(Alignment.TopCenter)
          .statusBarsPadding()
          .padding(top = 12.dp, start = 20.dp, end = 20.dp),
      ) {
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(Color(0xF0181820))
            .border(1.dp, themeColors.accent.copy(alpha = 0.5f), CircleShape)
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
