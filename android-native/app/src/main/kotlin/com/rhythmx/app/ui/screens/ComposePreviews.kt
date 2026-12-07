package com.rhythmx.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.rhythmx.app.model.AppTab
import com.rhythmx.app.model.DynamicPaletteMode
import com.rhythmx.app.model.HomeCategory
import com.rhythmx.app.model.PlayerViewMode
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.ui.CatalogSlice
import com.rhythmx.app.ui.LyricsInsightsSlice
import com.rhythmx.app.ui.PlaybackSlice
import com.rhythmx.app.ui.components.BottomChromesDock
import com.rhythmx.app.ui.components.FloatingMenuIsland
import com.rhythmx.app.ui.components.FloatingMenuTileSpec
import com.rhythmx.app.ui.theme.Rgb
import com.rhythmx.app.ui.theme.RhythmXTheme
import com.rhythmx.app.ui.theme.generateDynamicThemeColors

private val PREVIEW_SONGS = listOf(
  SongDto(id = "1", title = "Bom Diggy Diggy", artist = "Sonu Ke Titu Ki Sweety", language = "Hindi", mood = "All Hits", duration = 238.0),
  SongDto(id = "2", title = "Aankh Marey (Simmba)", artist = "Simmba", language = "Hindi", mood = "All Hits", duration = 213.0),
  SongDto(id = "3", title = "Attention", artist = "Charlie Puth", language = "English", mood = "Sad", duration = 211.0),
  SongDto(id = "4", title = "Kala Chashma", artist = "Baar Baar Dekho", language = "Hindi", mood = "Flight", duration = 187.0),
)

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun LoadingScreenPreview() {
  RhythmXTheme(generateDynamicThemeColors(Rgb(225, 29, 72), DynamicPaletteMode.EXPRESSIVE)) {
    LoadingPulseScreen()
  }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun HomeScreenPreview() {
  val theme = generateDynamicThemeColors(Rgb(225, 29, 72), DynamicPaletteMode.EXPRESSIVE)
  RhythmXTheme(theme) {
    Box(modifier = Modifier.fillMaxSize()) {
      HomeScreen(
        songs = PREVIEW_SONGS,
        recentSongs = PREVIEW_SONGS,
        likedIds = setOf("2"),
        likeCounts = mapOf("2" to 2),
        activeCategory = HomeCategory.ALL,
        currentSongKey = "2",
        isPlaying = true,
        currentUserId = null,
        authUser = null,
        isPartyActive = false,
        themeColors = theme,
        resolveUrl = { it.orEmpty() },
        onSelectCategory = {},
        onPlaySong = { _, _ -> },
        onToggleLike = {},
        onAddToQueue = {},
        onEditSong = {},
        onDeleteSong = {},
        onOpenLikedTab = {},
        onOpenParty = {},
        onOpenSettings = {},
        onOpenAuth = {},
      )
      FloatingMenuIsland(
        title = "Menu",
        currentSong = PREVIEW_SONGS[1],
        isPlaying = true,
        artUrl = null,
        items = listOf(FloatingMenuTileSpec("All Songs", true) {}),
        onExpandPlayer = {},
        modifier = Modifier.align(Alignment.TopCenter),
      )
      BottomChromesDock(
        activeTab = AppTab.HOME,
        isDockCollapsed = false,
        isOffline = false,
        currentSong = PREVIEW_SONGS[1],
        isPlaying = true,
        isBuffering = false,
        progress = 0.42f,
        isLiked = true,
        likeCount = 2,
        artUrl = null,
        onSelectTab = {},
        onExpandDock = {},
        onTogglePlay = {},
        onPrev = {},
        onNext = {},
        onToggleLike = {},
        onExpandPlayer = {},
        onDismissMini = {},
        modifier = Modifier.align(Alignment.BottomCenter),
      )
    }
  }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun ExpandedVisualizerPreview() {
  val theme = generateDynamicThemeColors(Rgb(225, 29, 72), DynamicPaletteMode.EXPRESSIVE)
  RhythmXTheme(theme) {
    ExpandedPlayerOverlay(
      visible = true,
      playback = PlaybackSlice(
        currentSong = PREVIEW_SONGS[2],
        queue = PREVIEW_SONGS,
        isPlaying = true,
        positionMs = 42_000L,
        durationMs = 211_000L,
        playerViewMode = PlayerViewMode.VISUALIZER,
      ),
      catalog = CatalogSlice(songs = PREVIEW_SONGS),
      lyricsInsights = LyricsInsightsSlice(),
      reactions = emptyList(),
      isPartyActive = false,
      themeColors = theme,
      resolveUrl = { it.orEmpty() },
      onMinimize = {},
      onSetViewMode = {},
      onSetVisualizerTheme = {},
      onTogglePlayPause = {},
      onSeekToMs = {},
      onSkipPrevious = {},
      onSkipNext = {},
      onToggleShuffle = {},
      onCycleRepeat = {},
      onToggle8D = {},
      onToggleMute = {},
      onCycleSpeed = {},
      onToggleLike = {},
      onToggleFollowArtist = {},
      onDownloadSong = {},
      onShareSong = { _, _ -> },
      onPlaySongFromUpNext = { _, _ -> },
      onOpenQueue = {},
      onOpenSleep = {},
      onOpenControls = {},
      onOpenParty = {},
    )
  }
}
