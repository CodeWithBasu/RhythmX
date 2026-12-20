package com.rhythmx.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rhythmx.app.BuildConfig
import com.rhythmx.app.data.AuthUserSnapshot
import com.rhythmx.app.model.ArtistSummaryDto
import com.rhythmx.app.model.HomeCategory
import com.rhythmx.app.model.HomeMixRotation
import com.rhythmx.app.model.LibraryFilter
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.model.categorizeSongs
import com.rhythmx.app.model.formatCompactCount
import com.rhythmx.app.ui.HomeShelvesSlice
import com.rhythmx.app.ui.LyricsInsightsSlice
import com.rhythmx.app.ui.PartySlice
import com.rhythmx.app.ui.components.HeroMoodCarousel
import com.rhythmx.app.ui.components.PulsingEqBars
import com.rhythmx.app.ui.components.RhythmArtwork
import com.rhythmx.app.ui.theme.DynamicThemeColors
import com.rhythmx.app.ui.theme.GlowMeshBackground
import com.rhythmx.app.ui.theme.RhythmBackdrop
import com.rhythmx.app.ui.theme.RhythmHeart
import com.rhythmx.app.ui.theme.RhythmTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

// ---- Shared Glass Pill Track Card (1:1 with music-visualizer.tsx L186 & L3003) ----

private val WORLD_DISCOVER_CATEGORIES = listOf(
  "trending" to "Trending",
  "odia" to "Odia",
  "hindi90s" to "90s Hindi",
  "punjabi" to "Punjabi",
  "english" to "English",
  "instrumental" to "Instrumental",
)

private fun isDiscoverSongSaved(
  song: SongDto,
  savedUrlSet: Set<String>,
  savedTitleSet: Set<String>,
): Boolean {
  if (!song.isExternal) return true
  val u = song.url.trim().lowercase()
  val t = song.cleanTitle.trim().lowercase()
  return (u.isNotBlank() && u in savedUrlSet) || (t.isNotBlank() && t in savedTitleSet)
}

@Composable
fun TrackPillRowCard(
  song: SongDto,
  isActive: Boolean,
  isPlaying: Boolean,
  isLiked: Boolean,
  likeCount: Int,
  canManage: Boolean,
  showLikePill: Boolean = false,
  isSavedExternal: Boolean = false,
  isSavingExternal: Boolean = false,
  accentColor: Color,
  artUrl: String?,
  onPlay: () -> Unit,
  onToggleLike: () -> Unit,
  onSaveToLibrary: (() -> Unit)? = null,
  onAddToQueue: () -> Unit = {},
  onEdit: (() -> Unit)? = null,
  onDelete: (() -> Unit)? = null,
) {
  val palette = RhythmTheme
  var menuOpen by remember { mutableStateOf(false) }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 18.dp, vertical = 5.dp)
      .clip(RoundedCornerShape(24.dp))
      .background(if (isActive) palette.rowActiveSurface else palette.rowSurface)
      .border(
        width = 1.dp,
        color = if (isActive) palette.rowActiveBorder else palette.rowBorder,
        shape = RoundedCornerShape(24.dp),
      )
      .clickable(onClick = onPlay)
      .padding(horizontal = 10.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Circular album avatar matching `final_step_218.png`
    Box(
      modifier = Modifier
        .size(48.dp)
        .clip(CircleShape)
        .border(
          width = 1.dp,
          color = if (isActive) palette.rowActiveBorder else palette.rowBorder,
          shape = CircleShape,
        ),
    ) {
      RhythmArtwork(
        imageUrl = artUrl,
        title = song.cleanTitle,
        accentColor = accentColor,
        decodeSizePx = 200,
        modifier = Modifier.fillMaxSize(),
      )
    }

    Spacer(Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = song.cleanTitle,
          color = if (isActive) palette.activeTitle else palette.textPrimary,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (isActive && isPlaying) {
          PulsingEqBars(color = palette.accent, isPlaying = true)
        }
      }
      Spacer(Modifier.height(2.dp))
      Text(
        text = song.subtitle,
        color = palette.textSecondary,
        fontSize = 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!song.matchedLyric.isNullOrBlank()) {
        Spacer(Modifier.height(4.dp))
        Row(
          modifier = Modifier
            .clip(CircleShape)
            .background(palette.softBadgeBg)
            .border(1.dp, palette.softBadgeBorder, CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = palette.accentSoft,
            modifier = Modifier.size(11.dp),
          )
          Text(
            text = "Matched lyrics · \"${song.matchedLyric}\"",
            color = palette.softBadgeText,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    if (song.isExternal && onSaveToLibrary != null) {
      Row(
        modifier = Modifier
          .clip(CircleShape)
          .background(if (isSavedExternal) palette.savedBadgeBg else palette.inactiveButtonFill)
          .border(
            1.dp,
            if (isSavedExternal) palette.savedBadgeText.copy(alpha = 0.35f) else palette.chipBorder,
            CircleShape,
          )
          .clickable(enabled = !isSavedExternal && !isSavingExternal, onClick = onSaveToLibrary)
          .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(
          imageVector = if (isSavedExternal) Icons.Rounded.CheckCircle else Icons.Rounded.Add,
          contentDescription = if (isSavedExternal) "Saved" else "Save",
          tint = if (isSavedExternal) palette.savedBadgeText else palette.accentSoft,
          modifier = Modifier.size(13.dp),
        )
        Text(
          text = when {
            isSavedExternal -> "Saved"
            isSavingExternal -> "..."
            else -> "Save"
          },
          color = if (isSavedExternal) palette.savedBadgeText else palette.textPrimary,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
        )
      }
      Spacer(Modifier.width(6.dp))
    }

    if (showLikePill && !song.isLocal) {
      Row(
        modifier = Modifier
          .clip(CircleShape)
          .background(palette.inactiveButtonFill)
          .clickable(onClick = onToggleLike)
          .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(
          imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
          contentDescription = "Like",
          tint = if (isLiked) palette.heart else palette.textSecondary,
          modifier = Modifier.size(14.dp),
        )
        if (likeCount > 0) {
          Text(likeCount.toString(), color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
      }
      Spacer(Modifier.width(6.dp))
    }

    if (canManage && (onEdit != null || onDelete != null)) {
      Box {
        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(30.dp)) {
          Icon(Icons.Rounded.Edit, contentDescription = "Options", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
          DropdownMenuItem(
            text = { Text("Add to Up Next") },
            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null) },
            onClick = { menuOpen = false; onAddToQueue() },
          )
          if (onEdit != null) {
            DropdownMenuItem(
              text = { Text("Edit details") },
              leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
              onClick = { menuOpen = false; onEdit() },
            )
          }
          if (onDelete != null) {
            DropdownMenuItem(
              text = { Text("Delete track") },
              leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
              onClick = { menuOpen = false; onDelete() },
            )
          }
        }
      }
    }

    Spacer(Modifier.width(4.dp))

    // Circular Right Play / Pause Pill Button (`w-8 h-8 rounded-full`)
    Box(
      modifier = Modifier
        .size(34.dp)
        .clip(CircleShape)
        .background(if (isActive) palette.accentStrong else palette.inactiveButtonFill)
        .border(
          1.dp,
          if (isActive) palette.accent.copy(alpha = 0.6f) else palette.chipBorder,
          CircleShape,
        )
        .clickable(onClick = onPlay),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = if (isActive && isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        contentDescription = if (isActive && isPlaying) "Pause" else "Play",
        tint = if (isActive) palette.onAccent else palette.textPrimary,
        modifier = Modifier.size(17.dp),
      )
    }
  }
}

private fun androidx.compose.foundation.lazy.LazyListScope.renderVirtualizedSongSection(
  secKey: String,
  title: String,
  songs: List<SongDto>,
  expanded: Boolean,
  onToggleExpanded: () -> Unit,
  activeSongKey: String?,
  isPlaying: Boolean,
  likedIds: Set<String>,
  likeCounts: Map<String, Int>,
  currentUserId: String?,
  accentColor: Color,
  textPrimary: Color,
  textSecondary: Color,
  resolveUrl: (String?) -> String,
  onPlaySong: (SongDto, List<SongDto>) -> Unit,
  onToggleLike: (SongDto) -> Unit,
  onAddToQueue: (SongDto) -> Unit,
  onEditSong: (SongDto) -> Unit,
  onDeleteSong: (SongDto) -> Unit,
) {
  if (songs.isEmpty()) return
  val visibleSongs = if (expanded) songs else songs.take(5)

  item(key = "$secKey-hdr", contentType = "section-header") {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(title, color = textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
      if (songs.size > 5) {
        Text(
          text = if (expanded) "Show less" else "View all (${songs.size})",
          color = textSecondary,
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
          modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onToggleExpanded)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        )
      }
    }
  }

  items(
    items = visibleSongs.distinctBy { it.songKey },
    key = { "$secKey-${it.songKey}" },
    contentType = { "song-row" },
  ) { song ->
    val key = song.songKey
    TrackPillRowCard(
      song = song,
      isActive = activeSongKey == key,
      isPlaying = isPlaying,
      isLiked = key in likedIds,
      likeCount = likeCounts[key] ?: song.likesCount,
      canManage = !currentUserId.isNullOrBlank() && song.uploadedBy == currentUserId,
      accentColor = accentColor,
      artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
      onPlay = { onPlaySong(song, songs) },
      onToggleLike = { onToggleLike(song) },
      onAddToQueue = { onAddToQueue(song) },
      onEdit = { onEditSong(song) },
      onDelete = { onDeleteSong(song) },
    )
  }
}

// ---- Home Screen (1:1 with music-visualizer.tsx L3430-3770 + final_step_183.png) ----

@Composable
fun HomeScreen(
  songs: List<SongDto>,
  homeShelvesState: HomeShelvesSlice = HomeShelvesSlice(),
  homeWorldMix: List<SongDto> = emptyList(),
  homeWorldCategory: String = "odia",
  isHomeWorldLoading: Boolean = false,
  homeMixSeed: Long = 1L,
  savedUrlSet: Set<String> = emptySet(),
  savedTitleSet: Set<String> = emptySet(),
  savingExternalKeys: Set<String> = emptySet(),
  recentSongs: List<SongDto>,
  likedIds: Set<String>,
  likeCounts: Map<String, Int>,
  followedArtists: Set<String> = emptySet(),
  savedArtistTracks: List<SongDto> = emptyList(),
  activeCategory: HomeCategory,
  currentSongKey: String?,
  isPlaying: Boolean,
  isMuted: Boolean = false,
  downloadedCount: Int = 0,
  currentUserId: String?,
  authUser: AuthUserSnapshot?,
  isPartyActive: Boolean,
  catalogError: String? = null,
  themeColors: DynamicThemeColors,
  resolveUrl: (String?) -> String,
  onSelectCategory: (HomeCategory) -> Unit,
  onSelectWorldCategory: (String) -> Unit = {},
  onShuffleHomeMix: () -> Unit = {},
  onSaveExternalTrack: (SongDto) -> Unit = {},
  onRetryCatalog: () -> Unit = {},
  onOpenLibraryTab: () -> Unit = {},
  onOpenRecent: () -> Unit = {},
  onOpenDownloads: () -> Unit = {},
  onToggleMute: () -> Unit = {},
  onPlaySong: (SongDto, List<SongDto>) -> Unit,
  onToggleLike: (SongDto) -> Unit,
  onAddToQueue: (SongDto) -> Unit,
  onEditSong: (SongDto) -> Unit,
  onDeleteSong: (SongDto) -> Unit,
  onOpenLikedTab: () -> Unit,
  onOpenParty: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenAuth: () -> Unit,
  onOpenFlow: () -> Unit = {},
  onOpenVoiceAssistant: () -> Unit = {},
  onOpenKaraokeStudio: () -> Unit = {},
  onOpenSongFinder: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val palette = RhythmTheme
  val expandedSections = remember { mutableStateMapOf<String, Boolean>() }

  // Use off-main-thread precomputed HomeShelvesSlice whenever populated; compute category filter cleanly
  val basePool = remember(homeShelvesState.activePool, songs) {
    homeShelvesState.activePool.ifEmpty { songs }
  }
  val activePool = remember(basePool, activeCategory, homeMixSeed, followedArtists) {
    if (activeCategory == HomeCategory.ALL) {
      basePool
    } else {
      val categorized = categorizeSongs(basePool, activeCategory)
      HomeMixRotation.buildSavedArtistFirstMix(categorized, emptyList(), followedArtists, homeMixSeed, "pool:${activeCategory.id}")
    }
  }
  val heroCarouselSongs = remember(homeShelvesState.heroCarouselSongs, activePool, activeCategory) {
    if (activeCategory == HomeCategory.ALL && homeShelvesState.heroCarouselSongs.isNotEmpty()) {
      homeShelvesState.heroCarouselSongs
    } else {
      activePool.take(18)
    }
  }
  val homeShelves = remember(homeShelvesState, recentSongs, songs) {
    if (homeShelvesState.todaysHits.isNotEmpty() || homeShelvesState.activePool.isNotEmpty()) {
      buildList {
        if (homeShelvesState.savedArtistsMix.isNotEmpty()) {
          add(Triple("sec-saved-artists", "Your Saved Artists Mix", homeShelvesState.savedArtistsMix))
        }
        add(Triple("sec-biggest-hits", "Today's biggest hits", homeShelvesState.todaysHits))
        add(Triple("sec-recent", "Recently Played", recentSongs))
        add(Triple("sec-feelgood-relax", "Feel Good & Relax", homeShelvesState.feelGoodRelax))
        add(Triple("sec-romance-relief", "Romance & Relief", homeShelvesState.romanceRelief))
        add(Triple("sec-workout-energized", "Workout & Energized", homeShelvesState.workoutEnergized))
        add(Triple("sec-party-commute", "Party & Commute", homeShelvesState.partyCommute))
        add(Triple("sec-focus-sleep", "Focus & Sleep", homeShelvesState.focusSleep))
        add(Triple("sec-sad", "Sad Songs", homeShelvesState.sadSongs))
        add(Triple("sec-hindi", "India's Best", homeShelvesState.hindiSongs))
        add(Triple("sec-english", "International Hits", homeShelvesState.englishSongs))
      }
    } else {
      listOf(
        Triple("sec-biggest-hits", "Today's biggest hits", songs.take(20)),
        Triple("sec-recent", "Recently Played", recentSongs),
      )
    }
  }

  RhythmBackdrop {
    LazyColumn(
      modifier = Modifier.fillMaxSize().statusBarsPadding(),
      contentPadding = PaddingValues(top = 10.dp, bottom = 176.dp),
    ) {
      // Single-row top header (`RhythmX` left + `History | Listen Together | Downloads | Account | Settings`)
      item(key = "home-top-header") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "RhythmX",
              color = palette.textPrimary,
              fontSize = 23.sp,
              fontWeight = FontWeight.ExtraBold,
            )
            if (authUser != null) {
              Text(
                text = authUser.displayName,
                color = palette.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            HomeTopCircleButton(
              icon = Icons.Rounded.History,
              contentDescription = "Listening History",
              onClick = onOpenRecent,
            )
            HomeTopCircleButton(
              icon = Icons.Rounded.People,
              contentDescription = "Listen Together",
              isActiveHighlight = isPartyActive,
              highlightColor = Color(0xFF34D399),
              showDot = isPartyActive,
              onClick = onOpenParty,
            )
            HomeTopCircleButton(
              icon = Icons.Rounded.Download,
              contentDescription = "Offline Downloads",
              badgeCount = downloadedCount,
              onClick = onOpenDownloads,
            )
            Box(
              modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (authUser != null) palette.accentStrong.copy(alpha = 0.85f) else palette.inactiveButtonFill)
                .border(1.dp, palette.chipBorder, CircleShape)
                .clickable(onClick = onOpenAuth),
              contentAlignment = Alignment.Center,
            ) {
              if (authUser != null) {
                Text(
                  text = authUser.displayName.firstOrNull()?.uppercase() ?: "R",
                  color = palette.onAccent,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Black,
                )
              } else {
                Icon(Icons.Rounded.Person, contentDescription = "Account", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
              }
            }
            HomeTopCircleButton(
              icon = Icons.Rounded.Settings,
              contentDescription = "Settings",
              onClick = onOpenSettings,
            )
          }
        }
      }

      // 11 Mood Category Pills Strip + Flow Discovery Pill
      item(key = "home-mood-strip") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val flowAccent = if (palette.isDefaultCrimsonDark) themeColors.accent else palette.accent
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(14.dp))
              .background(
                Brush.horizontalGradient(
                  listOf(flowAccent.copy(alpha = if (palette.isDark) 0.28f else 0.16f), palette.accent.copy(alpha = if (palette.isDark) 0.28f else 0.14f)),
                ),
              )
              .border(1.dp, flowAccent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
              .clickable(onClick = onOpenFlow)
              .padding(horizontal = 14.dp, vertical = 8.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
              Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = flowAccent, modifier = Modifier.size(14.dp))
              Text(
                text = "Flow",
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
              )
            }
          }

          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(14.dp))
              .background(
                Brush.horizontalGradient(
                  listOf(Color(0xFF9333EA).copy(alpha = if (palette.isDark) 0.28f else 0.14f), palette.accent.copy(alpha = if (palette.isDark) 0.24f else 0.12f)),
                ),
              )
              .border(1.dp, Color(0xFFA855F7).copy(alpha = 0.55f), RoundedCornerShape(14.dp))
              .clickable(onClick = onOpenVoiceAssistant)
              .padding(horizontal = 13.dp, vertical = 8.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
              Icon(Icons.Rounded.Mic, contentDescription = "Voice DJ", tint = if (palette.isDark) palette.accentSoft else Color(0xFF7E22CE), modifier = Modifier.size(14.dp))
              Text(
                text = "Voice DJ",
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
              )
            }
          }

          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(14.dp))
              .background(
                Brush.horizontalGradient(
                  listOf(Color(0xFFF5C451).copy(alpha = if (palette.isDark) 0.30f else 0.22f), Color(0xFFFF2E63).copy(alpha = if (palette.isDark) 0.32f else 0.20f)),
                ),
              )
              .border(1.dp, Brush.horizontalGradient(listOf(Color(0xFFF5C451), Color(0xFFFF2E63))), RoundedCornerShape(14.dp))
              .clickable(onClick = onOpenKaraokeStudio)
              .padding(horizontal = 13.dp, vertical = 8.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
              Icon(Icons.Rounded.Mic, contentDescription = "Sing Along Studio", tint = if (palette.isDark) Color(0xFFFFE082) else Color(0xFFD97706), modifier = Modifier.size(14.dp))
              Text(
                text = "Sing",
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
              )
            }
          }

          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(14.dp))
              .background(
                Brush.horizontalGradient(
                  listOf(Color(0xFF06B6D4).copy(alpha = if (palette.isDark) 0.28f else 0.16f), Color(0xFF3B82F6).copy(alpha = if (palette.isDark) 0.26f else 0.14f)),
                ),
              )
              .border(1.dp, Color(0xFF06B6D4).copy(alpha = 0.60f), RoundedCornerShape(14.dp))
              .clickable(onClick = onOpenSongFinder)
              .padding(horizontal = 13.dp, vertical = 8.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
              Icon(Icons.Rounded.Radio, contentDescription = "Find Song", tint = if (palette.isDark) Color(0xFF67E8F9) else Color(0xFF0284C7), modifier = Modifier.size(14.dp))
              Text(
                text = "Find",
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
              )
            }
          }

          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(14.dp))
              .background(palette.inactiveButtonFill)
              .border(1.dp, palette.chipBorder, RoundedCornerShape(14.dp))
              .clickable(onClick = onShuffleHomeMix)
              .padding(horizontal = 13.dp, vertical = 8.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
              Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = palette.accent, modifier = Modifier.size(14.dp))
              Text(
                text = "Fresh Mix",
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }

          HomeCategory.entries.forEach { cat ->
            val selected = cat == activeCategory
            val bg = if (selected) {
              Brush.horizontalGradient(listOf(palette.accentStrong, palette.accent))
            } else {
              Brush.horizontalGradient(listOf(palette.inactiveButtonFill, palette.inactiveButtonFill))
            }
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(bg)
                .border(
                  width = 1.dp,
                  color = if (selected) palette.accent.copy(alpha = 0.6f) else palette.chipBorder,
                  shape = RoundedCornerShape(14.dp),
                )
                .clickable { onSelectCategory(cat) }
                .padding(horizontal = 15.dp, vertical = 8.dp),
            ) {
              Text(
                text = cat.label,
                color = if (selected) palette.onAccent else palette.textPrimary.copy(alpha = 0.85f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }

      // Peek-Next Portrait Hero Carousel (15-20 rotating trending hits + quick mute toggle)
      item(key = "home-hero-pager") {
        HeroMoodCarousel(
          songs = heroCarouselSongs,
          currentSongKey = currentSongKey,
          isMuted = isMuted,
          accentColor = palette.accent,
          resolveUrl = resolveUrl,
          onPlaySong = onPlaySong,
          onToggleMute = onToggleMute,
          modifier = Modifier.padding(top = 6.dp),
        )
      }

      if (songs.isEmpty()) {
        item(key = "home-empty-error") {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 18.dp)
              .clip(RoundedCornerShape(24.dp))
              .background(palette.cardContainer)
              .border(1.dp, palette.accent.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
              .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = if (catalogError != null) "Unable to load songs" else "No songs loaded yet",
              color = palette.textPrimary,
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = catalogError ?: "Pull or tap Retry to fetch tracks, or open your Offline Library.",
              color = palette.textSecondary,
              fontSize = 12.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(Brush.horizontalGradient(listOf(palette.accentStrong, palette.accent)))
                  .clickable(onClick = onRetryCatalog)
                  .padding(horizontal = 18.dp, vertical = 9.dp),
              ) {
                Text("Retry", color = palette.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(palette.inactiveButtonFill)
                  .border(1.dp, palette.chipBorder, CircleShape)
                  .clickable(onClick = onOpenLibraryTab)
                  .padding(horizontal = 16.dp, vertical = 9.dp),
              ) {
                Text("Offline Studio", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
      }

      if (activeCategory == HomeCategory.ALL) {
        homeShelves.forEach { (secKey, secTitle, secList) ->
          renderVirtualizedSongSection(
            secKey = secKey,
            title = secTitle,
            songs = secList,
            expanded = expandedSections[secKey] == true,
            onToggleExpanded = { expandedSections[secKey] = !(expandedSections[secKey] ?: false) },
            activeSongKey = currentSongKey,
            isPlaying = isPlaying,
            likedIds = likedIds,
            likeCounts = likeCounts,
            currentUserId = currentUserId,
            accentColor = palette.accent,
            textPrimary = palette.textPrimary,
            textSecondary = palette.textSecondary,
            resolveUrl = resolveUrl,
            onPlaySong = onPlaySong,
            onToggleLike = onToggleLike,
            onAddToQueue = onAddToQueue,
            onEditSong = onEditSong,
            onDeleteSong = onDeleteSong,
          )
        }

        // Worldwide Unlimited Mixes on Home (`0 KB` storage, 1-tap + Save to Library)
        item(key = "sec-home-world-header") {
          Column(modifier = Modifier.fillMaxWidth().padding(top = 20.dp, start = 18.dp, end = 18.dp, bottom = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Rounded.Radio, contentDescription = null, tint = palette.accentSoft, modifier = Modifier.size(16.dp))
              Text("Worldwide Unlimited Mixes", color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              WORLD_DISCOVER_CATEGORIES.forEach { (catId, label) ->
                val selected = homeWorldCategory == catId
                Box(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) palette.accentStrong else palette.inactiveButtonFill)
                    .border(1.dp, if (selected) palette.accent else palette.chipBorder, CircleShape)
                    .clickable { onSelectWorldCategory(catId) }
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                ) {
                  Text(label, color = if (selected) palette.onAccent else palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
              }
            }
          }
        }

        if (isHomeWorldLoading && homeWorldMix.isEmpty()) {
          item(key = "sec-home-world-loading") {
            Text(
              "Loading worldwide mix...",
              color = palette.textSecondary,
              fontSize = 12.sp,
              modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            )
          }
        }

        items(homeWorldMix.distinctBy { it.songKey }, key = { "hw-${it.songKey}" }, contentType = { "song-row" }) { song ->
          TrackPillRowCard(
            song = song,
            isActive = currentSongKey == song.songKey,
            isPlaying = isPlaying,
            isLiked = false,
            likeCount = 0,
            canManage = false,
            showLikePill = false,
            isSavedExternal = isDiscoverSongSaved(song, savedUrlSet, savedTitleSet),
            isSavingExternal = song.songKey in savingExternalKeys,
            accentColor = palette.accent,
            artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
            onPlay = { onPlaySong(song, homeWorldMix) },
            onToggleLike = {},
            onSaveToLibrary = { onSaveExternalTrack(song) },
          )
        }
      } else {
        item(key = "cat-header") {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${activeCategory.label} Mix (${activePool.size})",
                color = palette.textPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Curated mood wave",
                color = palette.textSecondary,
                fontSize = 11.sp,
              )
            }
            if (activePool.isNotEmpty()) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(palette.accentStrong, palette.accent)))
                    .clickable { onPlaySong(activePool.first(), activePool) }
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = palette.onAccent, modifier = Modifier.size(15.dp))
                  Text("Play All", color = palette.onAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Row(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.inactiveButtonFill)
                    .border(1.dp, palette.chipBorder, CircleShape)
                    .clickable { onPlaySong(activePool.random(), activePool) }
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(14.dp))
                  Text("Shuffle", color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
              }
            }
          }
        }
        items(activePool.distinctBy { it.songKey }, key = { "cat-${it.songKey}" }, contentType = { "song-row" }) { song ->
          val key = song.songKey
          TrackPillRowCard(
            song = song,
            isActive = currentSongKey == key,
            isPlaying = isPlaying,
            isLiked = key in likedIds,
            likeCount = likeCounts[key] ?: song.likesCount,
            canManage = !currentUserId.isNullOrBlank() && song.uploadedBy == currentUserId,
            accentColor = palette.accent,
            artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
            onPlay = { onPlaySong(song, activePool) },
            onToggleLike = { onToggleLike(song) },
            onAddToQueue = { onAddToQueue(song) },
            onEdit = { onEditSong(song) },
            onDelete = { onDeleteSong(song) },
          )
        }
      }
    }
  }
}

@Composable
private fun HomeTopCircleButton(
  icon: ImageVector,
  contentDescription: String,
  badgeCount: Int = 0,
  isActiveHighlight: Boolean = false,
  highlightColor: Color = RhythmTheme.accent,
  showDot: Boolean = false,
  onClick: () -> Unit,
) {
  val palette = RhythmTheme
  Box(
    modifier = Modifier
      .size(38.dp)
      .clip(CircleShape)
      .background(if (isActiveHighlight) highlightColor.copy(alpha = 0.22f) else palette.inactiveButtonFill)
      .border(
        width = 1.dp,
        color = if (isActiveHighlight) highlightColor.copy(alpha = 0.72f) else palette.chipBorder,
        shape = CircleShape,
      )
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = if (isActiveHighlight) highlightColor else palette.textPrimary,
      modifier = Modifier.size(18.dp),
    )
    if (badgeCount > 0) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(1.5.dp)
          .clip(CircleShape)
          .background(palette.accentStrong)
          .padding(horizontal = 4.dp, vertical = 0.5.dp),
      ) {
        Text(
          text = if (badgeCount > 99) "99" else badgeCount.toString(),
          color = palette.onAccent,
          fontSize = 8.sp,
          fontWeight = FontWeight.Bold,
        )
      }
    } else if (showDot) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(6.dp)
          .size(7.dp)
          .clip(CircleShape)
          .background(highlightColor),
      )
    }
  }
}

// ---- Search Screen (1:1 with music-visualizer.tsx L3866-4080) ----

private data class DiscoverBentoCategory(
  val title: String,
  val subtitle: String,
  val worldCategoryId: String?,
  val searchQuery: String,
  val startHex: Long,
  val endHex: Long,
)

private val DISCOVER_CATEGORY_CARDS = listOf(
  DiscoverBentoCategory("Trending Charts", "Global & viral right now", "trending", "", 0xFFE11D48, 0xFF9F1239),
  DiscoverBentoCategory("India & 90s Hindi", "Evergreen & Bollywood", "hindi90s", "", 0xFFF59E0B, 0xFFB45309),
  DiscoverBentoCategory("Punjabi Bangers", "High-energy bass drops", "punjabi", "", 0xFF3B82F6, 0xFF1D4ED8),
  DiscoverBentoCategory("Odia Classics", "Regional favorites", "odia", "", 0xFF10B981, 0xFF047857),
  DiscoverBentoCategory("International Hits", "Billboard & Pop radar", "english", "", 0xFF8B5CF6, 0xFF6D28D9),
  DiscoverBentoCategory("Lo-Fi & Chill", "Focus & late-night vibe", "instrumental", "", 0xFF06B6D4, 0xFF0E7490),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
  allSongs: List<SongDto>,
  discoverResults: List<SongDto> = emptyList(),
  discoverCategory: String = "trending",
  isDiscoverLoading: Boolean = false,
  artistSearchResults: List<ArtistSummaryDto> = emptyList(),
  isSearchingArtists: Boolean = false,
  savedUrlSet: Set<String> = emptySet(),
  savedTitleSet: Set<String> = emptySet(),
  savingExternalKeys: Set<String> = emptySet(),
  recentSearches: List<String>,
  likedIds: Set<String>,
  likeCounts: Map<String, Int>,
  currentSongKey: String?,
  isPlaying: Boolean,
  themeColors: DynamicThemeColors,
  resolveUrl: (String?) -> String,
  onPlaySong: (SongDto, List<SongDto>) -> Unit,
  onToggleLike: (SongDto) -> Unit,
  onQueryUnlimited: (String, String) -> Unit = { _, _ -> },
  onSaveExternalTrack: (SongDto) -> Unit = {},
  onOpenArtist: (String, String?, String?) -> Unit = { _, _, _ -> },
  onRecordSearch: (String) -> Unit,
  onRemoveSearch: (String) -> Unit,
  onClearSearches: () -> Unit,
  onOpenVoiceAssistant: () -> Unit = {},
  onStartMix: () -> Unit = {},
) {
  val palette = RhythmTheme
  var query by rememberSaveable { mutableStateOf("") }

  LaunchedEffect(query, discoverCategory) {
    if (query.isBlank() && discoverResults.isNotEmpty() && discoverCategory == "trending") return@LaunchedEffect
    onQueryUnlimited(query, discoverCategory)
  }

  val suggestionChips = remember(allSongs) {
    val buckets = linkedMapOf<String, Int>()
    allSongs.forEach { s ->
      if (s.language.isNotBlank() && !s.language.equals("Unknown", true)) {
        buckets[s.language] = (buckets[s.language] ?: 0) + 1
      }
      if (!s.mood.isNullOrBlank()) {
        buckets[s.mood] = (buckets[s.mood] ?: 0) + 1
      }
    }
    buckets.entries.sortedByDescending { it.value }.take(8)
  }

  val topArtists = remember(allSongs) {
    allSongs.groupBy { it.resolvedArtist }
      .entries
      .sortedByDescending { it.value.size }
      .take(8)
      .map { it.key to it.value.size }
  }

  val filtered = remember(allSongs, query) {
    val q = query.trim().lowercase()
    if (q.isBlank()) {
      allSongs.take(15)
    } else {
      allSongs.filter { s ->
        s.cleanTitle.lowercase().contains(q) ||
          s.resolvedArtist.lowercase().contains(q) ||
          s.language.lowercase().contains(q) ||
          (s.mood?.lowercase()?.contains(q) == true)
      }
    }
  }

  val localDedupeKeys = remember(filtered) {
    filtered.map { "${it.cleanTitle.lowercase()}::${it.resolvedArtist.lowercase()}" }.toSet()
  }
  val externalMatches = remember(discoverResults, localDedupeKeys) {
    discoverResults.filter { "${it.cleanTitle.lowercase()}::${it.resolvedArtist.lowercase()}" !in localDedupeKeys }
  }

  RhythmBackdrop {
    LazyColumn(
      modifier = Modifier.fillMaxSize().statusBarsPadding(),
      contentPadding = PaddingValues(top = 66.dp, bottom = 176.dp),
    ) {
      item(key = "search-header") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Discover & Search", color = palette.textPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("Find tracks by title, artist, language, or mood", color = palette.textSecondary, fontSize = 12.sp)
          }
          if (allSongs.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              Row(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(Brush.horizontalGradient(listOf(palette.accentStrong, palette.accent)))
                  .clickable(onClick = onStartMix)
                  .padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(Icons.Rounded.Bolt, contentDescription = "Instant Mix", tint = palette.onAccent, modifier = Modifier.size(14.dp))
                Text("Mix", color = palette.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
              Row(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(palette.inactiveButtonFill)
                  .border(1.dp, palette.chipBorder, CircleShape)
                  .clickable { onPlaySong(allSongs.random(), allSongs) }
                  .padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = palette.accent, modifier = Modifier.size(14.dp))
                Text("Surprise", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
      }

      item(key = "search-input") {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text("Search songs, artists, or any lyric line...", color = palette.textSecondary) },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textSecondary) },
          trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }) {
                  Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = palette.textPrimary)
                }
              }
              IconButton(onClick = onOpenVoiceAssistant) {
                Icon(Icons.Rounded.Mic, contentDescription = "Voice Search", tint = palette.accent)
              }
            }
          },
          singleLine = true,
          shape = CircleShape,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.accent,
            unfocusedBorderColor = palette.chipBorder,
            focusedContainerColor = palette.searchFieldBg,
            unfocusedContainerColor = palette.searchFieldBg,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
          ),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
        )
      }

      if (query.isBlank()) {
        item(key = "discover-bento-grid") {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text("BROWSE MOODS & CHARTS", color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
            DISCOVER_CATEGORY_CARDS.chunked(2).forEach { pair ->
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { card ->
                  val selected = card.worldCategoryId != null && discoverCategory == card.worldCategoryId
                  Box(
                    modifier = Modifier
                      .weight(1f)
                      .clip(RoundedCornerShape(18.dp))
                      .background(
                        Brush.linearGradient(
                          listOf(
                            Color(card.startHex).copy(alpha = if (palette.isDark) 0.34f else 0.16f),
                            Color(card.endHex).copy(alpha = if (palette.isDark) 0.56f else 0.08f),
                          ),
                        ),
                      )
                      .border(
                        width = if (selected) 1.4.dp else 1.dp,
                        color = if (selected) palette.accent else palette.rowBorder,
                        shape = RoundedCornerShape(18.dp),
                      )
                      .clickable {
                        if (card.worldCategoryId != null) {
                          onQueryUnlimited("", card.worldCategoryId)
                        } else {
                          query = card.searchQuery
                        }
                      }
                      .padding(horizontal = 13.dp, vertical = 11.dp),
                  ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                      Text(card.title, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      Text(card.subtitle, color = palette.textSecondary, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                  }
                }
              }
            }
          }
        }
      }

      if (suggestionChips.isNotEmpty()) {
        item(key = "search-chips") {
          FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            suggestionChips.forEach { (label, count) ->
              val active = query.trim().equals(label, true)
              val bg = if (active) {
                Brush.horizontalGradient(listOf(palette.accentStrong, palette.accent))
              } else {
                Brush.horizontalGradient(listOf(palette.inactiveButtonFill, palette.inactiveButtonFill))
              }
              Row(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(bg)
                  .border(1.dp, if (active) palette.accent else palette.chipBorder, CircleShape)
                  .clickable {
                    if (active) query = "" else { query = label; onRecordSearch(label) }
                  }
                  .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(label, color = if (active) palette.onAccent else palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(count.toString(), color = if (active) palette.onAccent.copy(alpha = 0.78f) else palette.textSecondary, fontSize = 10.sp)
              }
            }
          }
        }
      }

      if (query.isBlank() && recentSearches.isNotEmpty()) {
        item(key = "recent-searches") {
          Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("RECENT SEARCHES", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              Text(
                text = "Clear all",
                color = palette.textMuted,
                fontSize = 12.sp,
                modifier = Modifier.clickable(onClick = onClearSearches),
              )
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              recentSearches.forEach { term ->
                Row(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.inactiveButtonFill)
                    .border(1.dp, palette.chipBorder, CircleShape)
                    .clickable { query = term }
                    .padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(term, color = palette.textPrimary, fontSize = 12.sp)
                  Icon(
                    Icons.Rounded.Clear,
                    contentDescription = "Remove",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(15.dp).clickable { onRemoveSearch(term) },
                  )
                }
              }
            }
          }
        }
      }

      if (query.isBlank() && topArtists.isNotEmpty()) {
        item(key = "top-artists") {
          Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
            Text("SUGGESTED ARTISTS", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              topArtists.forEach { (artist, count) ->
                Row(
                  modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.rowSurface)
                    .border(1.dp, palette.rowBorder, RoundedCornerShape(16.dp))
                    .clickable {
                      onRecordSearch(artist)
                      onOpenArtist(artist, null, null)
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(artist, color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                  Text("$count", color = palette.textSecondary, fontSize = 11.sp)
                }
              }
            }
          }
        }
      }

      if (query.trim().length >= 2 && (artistSearchResults.isNotEmpty() || isSearchingArtists)) {
        item(key = "artist-search-header") {
          Row(
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "ARTISTS",
              color = palette.textSecondary,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.8.sp,
            )
            if (isSearchingArtists) {
              Text("Matching...", color = palette.textMuted, fontSize = 11.sp)
            }
          }
        }

        items(artistSearchResults.distinctBy { "${it.id}-${it.name}" }, key = { a -> "art-${a.id}-${a.name}" }, contentType = { "artist-row" }) { artist ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 5.dp)
              .clip(RoundedCornerShape(18.dp))
              .background(palette.accent.copy(alpha = if (palette.isDark) 0.10f else 0.08f))
              .border(0.75.dp, palette.accent.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
              .clickable {
                onRecordSearch(artist.name)
                onOpenArtist(artist.name, artist.id, artist.imageUrl)
              }
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            RhythmArtwork(
              imageUrl = artist.imageUrl?.takeIf { it.isNotBlank() },
              title = artist.name,
              accentColor = palette.accent,
              decodeSizePx = 220,
              modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .border(1.dp, palette.accent.copy(alpha = 0.45f), CircleShape),
            )
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(artist.name, color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (artist.isVerified) {
                  Icon(Icons.Rounded.Verified, contentDescription = "Verified", tint = palette.accent, modifier = Modifier.size(15.dp))
                }
              }
              val meta = buildList {
                val fol = formatCompactCount(artist.followerCount)
                if (fol.isNotBlank()) add("$fol followers")
                val lst = formatCompactCount(artist.monthlyListeners)
                if (lst.isNotBlank()) add("$lst listeners")
                if (isEmpty()) add(artist.subtitle.ifBlank { "Artist" })
              }.joinToString(" · ")
              Text(meta, color = palette.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Open artist", tint = palette.accent)
          }
        }
      }

      if (query.isBlank()) {
        item(key = "world-mix-header") {
          Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Rounded.Radio, contentDescription = null, tint = palette.accentSoft, modifier = Modifier.size(16.dp))
              Text("Unlimited Worldwide Catalog", color = palette.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              WORLD_DISCOVER_CATEGORIES.forEach { (catId, label) ->
                val selected = discoverCategory == catId
                Box(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) palette.accentStrong else palette.inactiveButtonFill)
                    .border(1.dp, if (selected) palette.accent else palette.chipBorder, CircleShape)
                    .clickable { onQueryUnlimited("", catId) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                  Text(label, color = if (selected) palette.onAccent else palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
              }
            }
          }
        }

        if (isDiscoverLoading && discoverResults.isEmpty()) {
          item(key = "world-loading") {
            Text(
              "Loading worldwide tracks...",
              color = palette.textSecondary,
              fontSize = 12.sp,
              modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            )
          }
        }

        items(discoverResults.distinctBy { it.songKey }, key = { "wd-${it.songKey}" }, contentType = { "song-row" }) { song ->
          TrackPillRowCard(
            song = song,
            isActive = currentSongKey == song.songKey,
            isPlaying = isPlaying,
            isLiked = false,
            likeCount = 0,
            canManage = false,
            showLikePill = false,
            isSavedExternal = isDiscoverSongSaved(song, savedUrlSet, savedTitleSet),
            isSavingExternal = song.songKey in savingExternalKeys,
            accentColor = palette.accent,
            artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
            onPlay = { onPlaySong(song, discoverResults) },
            onToggleLike = {},
            onSaveToLibrary = { onSaveExternalTrack(song) },
          )
        }
      }

      val hasLyricWorldHits = query.isNotBlank() && externalMatches.any { !it.matchedLyric.isNullOrBlank() }

      if (hasLyricWorldHits) {
        renderWorldwideSearchSection(
          headerText = "Top Lyric & Worldwide Matches (${externalMatches.size})",
          topPaddingDp = 14,
          searchingLabel = "Searching lyrics...",
          isDiscoverLoading = isDiscoverLoading,
          externalMatches = externalMatches,
          currentSongKey = currentSongKey,
          isPlaying = isPlaying,
          savedUrlSet = savedUrlSet,
          savedTitleSet = savedTitleSet,
          savingExternalKeys = savingExternalKeys,
          accentColor = palette.accent,
          resolveUrl = resolveUrl,
          onPlaySong = { song ->
            onRecordSearch(query)
            onPlaySong(song, externalMatches)
          },
          onSaveExternalTrack = onSaveExternalTrack,
        )
      }

      if (query.isBlank() || filtered.isNotEmpty() || !hasLyricWorldHits) {
        item(key = "search-list-title") {
          val totalMatches = if (query.isBlank()) filtered.size else filtered.size + externalMatches.size
          Text(
            text = if (query.isBlank()) "Suggested from Library" else "Library Matches (${filtered.size}) • Worldwide ($totalMatches)",
            color = palette.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp),
          )
        }

        items(filtered.distinctBy { it.songKey }, key = { "sr-${it.songKey}" }, contentType = { "song-row" }) { song ->
          val key = song.songKey
          TrackPillRowCard(
            song = song,
            isActive = currentSongKey == key,
            isPlaying = isPlaying,
            isLiked = key in likedIds,
            likeCount = likeCounts[key] ?: song.likesCount,
            canManage = false,
            showLikePill = !song.isExternal,
            accentColor = palette.accent,
            artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
            onPlay = {
              if (query.isNotBlank()) onRecordSearch(query)
              onPlaySong(song, filtered)
            },
            onToggleLike = { onToggleLike(song) },
          )
        }
      }

      if (query.isNotBlank() && !hasLyricWorldHits && (externalMatches.isNotEmpty() || isDiscoverLoading)) {
        renderWorldwideSearchSection(
          headerText = "Unlimited Worldwide Results (${externalMatches.size})",
          topPaddingDp = 16,
          searchingLabel = "Searching songs & lyrics...",
          isDiscoverLoading = isDiscoverLoading,
          externalMatches = externalMatches,
          currentSongKey = currentSongKey,
          isPlaying = isPlaying,
          savedUrlSet = savedUrlSet,
          savedTitleSet = savedTitleSet,
          savingExternalKeys = savingExternalKeys,
          accentColor = palette.accent,
          resolveUrl = resolveUrl,
          onPlaySong = { song ->
            onRecordSearch(query)
            onPlaySong(song, externalMatches)
          },
          onSaveExternalTrack = onSaveExternalTrack,
        )
      }
    }
  }
}

private fun androidx.compose.foundation.lazy.LazyListScope.renderWorldwideSearchSection(
  headerText: String,
  topPaddingDp: Int,
  searchingLabel: String,
  isDiscoverLoading: Boolean,
  externalMatches: List<SongDto>,
  currentSongKey: String?,
  isPlaying: Boolean,
  savedUrlSet: Set<String>,
  savedTitleSet: Set<String>,
  savingExternalKeys: Set<String>,
  accentColor: Color,
  resolveUrl: (String?) -> String,
  onPlaySong: (SongDto) -> Unit,
  onSaveExternalTrack: (SongDto) -> Unit,
) {
  item(key = "world-search-header") {
    val palette = RhythmTheme
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = topPaddingDp.dp, bottom = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        headerText,
        color = palette.accentSoft,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
      )
      if (isDiscoverLoading) {
        Text(searchingLabel, color = palette.textSecondary, fontSize = 11.sp)
      }
    }
  }

  items(externalMatches.distinctBy { it.songKey }, key = { "ws-${it.songKey}" }, contentType = { "song-row" }) { song ->
    TrackPillRowCard(
      song = song,
      isActive = currentSongKey == song.songKey,
      isPlaying = isPlaying,
      isLiked = false,
      likeCount = 0,
      canManage = false,
      showLikePill = false,
      isSavedExternal = isDiscoverSongSaved(song, savedUrlSet, savedTitleSet),
      isSavingExternal = song.songKey in savingExternalKeys,
      accentColor = accentColor,
      artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
      onPlay = { onPlaySong(song) },
      onToggleLike = {},
      onSaveToLibrary = { onSaveExternalTrack(song) },
    )
  }
}

// ---- Library Screen with 4-Card Bento Grid & Offline Drop Box (1:1 with L4128-4360) ----

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
  songs: List<SongDto>,
  localSongs: List<SongDto>,
  recentSongs: List<SongDto>,
  likedIds: Set<String>,
  likeCounts: Map<String, Int>,
  followedArtists: Set<String>,
  activeFilter: LibraryFilter,
  currentUserId: String?,
  currentSongKey: String?,
  isPlaying: Boolean,
  themeColors: DynamicThemeColors,
  resolveUrl: (String?) -> String,
  onBackHome: () -> Unit,
  onOpenCreate: () -> Unit,
  downloadedCount: Int = 0,
  onOpenDownloads: () -> Unit = {},
  onOpenArtist: (String) -> Unit = {},
  onSelectFilter: (LibraryFilter) -> Unit,
  onImportLocalUris: (List<Uri>) -> Unit,
  onPlaySong: (SongDto, List<SongDto>) -> Unit,
  onToggleLike: (SongDto) -> Unit,
  onAddToQueue: (SongDto) -> Unit,
  onEditSong: (SongDto) -> Unit,
  onDeleteSong: (SongDto) -> Unit,
) {
  val picker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenMultipleDocuments(),
    onResult = onImportLocalUris,
  )

  val uploads = remember(songs, currentUserId) {
    songs.filter { !currentUserId.isNullOrBlank() && it.uploadedBy == currentUserId }
  }
  val likedList = remember(songs, likedIds) { songs.filter { it.songKey in likedIds } }
  val allPersonal = remember(localSongs, uploads, likedList, recentSongs) {
    (localSongs + uploads + likedList + recentSongs).distinctBy { it.songKey }
  }
  val displayed = remember(activeFilter, allPersonal, likedList, uploads, recentSongs, localSongs, songs) {
    when (activeFilter) {
      LibraryFilter.ALL -> allPersonal.ifEmpty { songs.take(8) }
      LibraryFilter.LIKED -> likedList
      LibraryFilter.UPLOADS -> uploads
      LibraryFilter.RECENT -> recentSongs
      LibraryFilter.LOCAL -> localSongs
    }
  }

  val palette = RhythmTheme
  RhythmBackdrop {
    LazyColumn(
      modifier = Modifier.fillMaxSize().statusBarsPadding(),
      contentPadding = PaddingValues(top = 66.dp, bottom = 176.dp),
    ) {
      item(key = "lib-header") {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
              modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(palette.inactiveButtonFill)
                .border(1.dp, palette.chipBorder, CircleShape)
                .clickable(onClick = onBackHome),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Back", tint = palette.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
              Text("Your Library", color = palette.textPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
              Text("Favorites, offline studio, uploads & followed artists", color = palette.textSecondary, fontSize = 12.sp)
            }
          }

          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier
                .clip(CircleShape)
                .background(palette.inactiveButtonFill)
                .border(1.dp, palette.chipBorder, CircleShape)
                .clickable {
                  val pool = allPersonal.ifEmpty { songs }
                  if (pool.isNotEmpty()) onPlaySong(pool.random(), pool)
                }
                .padding(horizontal = 14.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = palette.accentSoft, modifier = Modifier.size(16.dp))
              Text("Shuffle Studio", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            Row(
              modifier = Modifier
                .clip(CircleShape)
                .background(palette.inactiveButtonFill)
                .border(1.dp, palette.chipBorder, CircleShape)
                .clickable(onClick = onOpenDownloads)
                .padding(horizontal = 14.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Rounded.Download, contentDescription = null, tint = palette.accentSoft, modifier = Modifier.size(16.dp))
              Text(
                text = if (downloadedCount > 0) "Downloads ($downloadedCount)" else "Downloads",
                color = palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }

            Row(
              modifier = Modifier
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(palette.accentStrong, palette.accent)))
                .clickable(onClick = onOpenCreate)
                .padding(horizontal = 16.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Rounded.AddCircle, contentDescription = null, tint = palette.onAccent, modifier = Modifier.size(16.dp))
              Text("Add Song", color = palette.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      // 2x2 Bento Collection Grid powered by RhythmTheme.bentoPalettes
      item(key = "lib-bento") {
        val b0 = palette.bentoPalettes[0]
        val b1 = palette.bentoPalettes[1]
        val b2 = palette.bentoPalettes[2]
        val b3 = palette.bentoPalettes[3]
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            LibraryBentoCard(
              title = "Liked Favorites",
              subtitle = "${likedList.size} saved",
              badge = null,
              icon = Icons.Rounded.Favorite,
              iconTint = b0.iconTint,
              selected = activeFilter == LibraryFilter.LIKED,
              gradient = listOf(b0.startBg, b0.endBg),
              defaultBorder = b0.border,
              onClick = { onSelectFilter(LibraryFilter.LIKED) },
              modifier = Modifier.weight(1f),
            )
            LibraryBentoCard(
              title = "Cloud Uploads",
              subtitle = "${uploads.size} uploaded",
              badge = if (currentUserId != null) "Cloud" else "Sign In",
              icon = Icons.Rounded.Storage,
              iconTint = b1.iconTint,
              selected = activeFilter == LibraryFilter.UPLOADS,
              gradient = listOf(b1.startBg, b1.endBg),
              defaultBorder = b1.border,
              onClick = { onSelectFilter(LibraryFilter.UPLOADS) },
              modifier = Modifier.weight(1f),
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            LibraryBentoCard(
              title = "Local Studio",
              subtitle = "${localSongs.size} offline",
              badge = "Offline",
              icon = Icons.Rounded.Album,
              iconTint = b2.iconTint,
              selected = activeFilter == LibraryFilter.LOCAL,
              gradient = listOf(b2.startBg, b2.endBg),
              defaultBorder = b2.border,
              onClick = {
                if (localSongs.isEmpty()) picker.launch(arrayOf("audio/*")) else onSelectFilter(LibraryFilter.LOCAL)
              },
              modifier = Modifier.weight(1f),
            )
            LibraryBentoCard(
              title = "Recent Queue",
              subtitle = "${recentSongs.size} played",
              badge = "History",
              icon = Icons.Rounded.History,
              iconTint = b3.iconTint,
              selected = activeFilter == LibraryFilter.RECENT,
              gradient = listOf(b3.startBg, b3.endBg),
              defaultBorder = b3.border,
              onClick = { onSelectFilter(LibraryFilter.RECENT) },
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      // Dashed-Border Instant Offline Audio Studio Banner
      item(key = "lib-offline-box") {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(palette.rowSurface),
        ) {
          Canvas(modifier = Modifier.matchParentSize()) {
            drawRoundRect(
              color = palette.textPrimary.copy(alpha = 0.25f),
              style = Stroke(
                width = 1.4.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
              ),
              cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
            )
          }
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Box(
                modifier = Modifier
                  .size(42.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(palette.softBadgeBg)
                  .border(1.dp, palette.softBadgeBorder, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = palette.accentSoft)
              }
              Column {
                Text("Instant Offline Audio Studio", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Import MP3, WAV, or FLAC files right into 8D & EQ engine", color = palette.textSecondary, fontSize = 11.sp)
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(palette.inactiveButtonFill)
                  .border(1.dp, palette.chipBorder, CircleShape)
                  .clickable { picker.launch(arrayOf("audio/*")) }
                  .padding(horizontal = 14.dp, vertical = 8.dp),
              ) {
                Text("Browse Device", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
              }
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(Brush.horizontalGradient(listOf(palette.accentStrong, palette.accent)))
                  .clickable(onClick = onOpenCreate)
                  .padding(horizontal = 14.dp, vertical = 8.dp),
              ) {
                Text("Save to Cloud", color = palette.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }

      if (followedArtists.isNotEmpty()) {
        item(key = "lib-followed") {
          Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Rounded.Headphones, contentDescription = null, tint = palette.accentSoft, modifier = Modifier.size(16.dp))
              Text("FOLLOWING (${followedArtists.size})", color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              followedArtists.forEach { artist ->
                Box(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.inactiveButtonFill)
                    .border(1.dp, palette.chipBorder, CircleShape)
                    .clickable { onOpenArtist(artist) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                  Text(artist, color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
              }
            }
          }
        }
      }

      item(key = "lib-filters") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          LibraryFilter.entries.forEach { filter ->
            val active = filter == activeFilter
            val bg = if (active) {
              Brush.horizontalGradient(listOf(palette.accentStrong, palette.accent))
            } else {
              Brush.horizontalGradient(listOf(palette.inactiveButtonFill, palette.inactiveButtonFill))
            }
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, if (active) palette.accent else palette.chipBorder, CircleShape)
                .clickable { onSelectFilter(filter) }
                .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
              Text(filter.label, color = if (active) palette.onAccent else palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      items(displayed.distinctBy { it.songKey }, key = { "lib-${activeFilter.id}-${it.songKey}" }, contentType = { "song-row" }) { song ->
        val key = song.songKey
        TrackPillRowCard(
          song = song,
          isActive = currentSongKey == key,
          isPlaying = isPlaying,
          isLiked = key in likedIds,
          likeCount = likeCounts[key] ?: song.likesCount,
          canManage = song.isLocal || (!currentUserId.isNullOrBlank() && song.uploadedBy == currentUserId),
          showLikePill = true,
          accentColor = palette.accent,
          artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
          onPlay = { onPlaySong(song, displayed) },
          onToggleLike = { onToggleLike(song) },
          onAddToQueue = { onAddToQueue(song) },
          onEdit = if (song.isLocal) null else ({ onEditSong(song) }),
          onDelete = { onDeleteSong(song) },
        )
      }
    }
  }
}

@Composable
private fun LibraryBentoCard(
  title: String,
  subtitle: String,
  badge: String?,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  iconTint: Color,
  selected: Boolean,
  gradient: List<Color>,
  defaultBorder: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = RhythmTheme
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(24.dp))
      .background(Brush.linearGradient(gradient))
      .border(
        width = if (selected) 1.3.dp else 1.dp,
        color = if (selected) palette.accent.copy(alpha = 0.72f) else defaultBorder,
        shape = RoundedCornerShape(24.dp),
      )
      .clickable(onClick = onClick)
      .padding(14.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Box(
        modifier = Modifier
          .size(38.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(palette.inactiveButtonFill)
          .border(1.dp, palette.chipBorder, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(19.dp))
      }
      if (badge != null) {
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(palette.inactiveButtonFill)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
          Text(badge, color = palette.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
      }
    }
    Spacer(Modifier.height(12.dp))
    Text(title, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    Text(subtitle, color = palette.textSecondary, fontSize = 11.sp)
  }
}

// ---- Liked Collection Screen (1:1 with L3820-3864) ----

@Composable
fun LikedScreen(
  songs: List<SongDto>,
  likedIds: Set<String>,
  likeCounts: Map<String, Int>,
  currentSongKey: String?,
  isPlaying: Boolean,
  themeColors: DynamicThemeColors,
  resolveUrl: (String?) -> String,
  onPlaySong: (SongDto, List<SongDto>) -> Unit,
  onToggleLike: (SongDto) -> Unit,
  onDiscoverHome: () -> Unit,
) {
  val palette = RhythmTheme
  val likedSongs = remember(songs, likedIds) { songs.filter { it.songKey in likedIds } }

  RhythmBackdrop {
    LazyColumn(
      modifier = Modifier.fillMaxSize().statusBarsPadding(),
      contentPadding = PaddingValues(top = 66.dp, bottom = 176.dp),
    ) {
      item(key = "liked-header") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text("Liked Songs", color = palette.textPrimary, fontSize = 28.sp, fontWeight = FontWeight.Black)
            Text("${likedSongs.size} favorite tracks", color = palette.textSecondary, fontSize = 12.sp)
          }
          if (likedSongs.isNotEmpty()) {
            Row(
              modifier = Modifier
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(palette.accentStrong, palette.accent)))
                .clickable { onPlaySong(likedSongs.random(), likedSongs) }
                .padding(horizontal = 16.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = palette.onAccent, modifier = Modifier.size(16.dp))
              Text("Shuffle Play", color = palette.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      if (likedSongs.isEmpty()) {
        item(key = "liked-empty") {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 20.dp)
              .clip(RoundedCornerShape(24.dp))
              .background(palette.cardContainer)
              .border(1.dp, palette.rowBorder, RoundedCornerShape(24.dp))
              .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = palette.heart, modifier = Modifier.size(42.dp))
            Spacer(Modifier.height(10.dp))
            Text("You haven't liked any songs yet.", color = palette.textSecondary, fontSize = 14.sp)
            Spacer(Modifier.height(14.dp))
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(palette.accentStrong, palette.accent)))
                .clickable(onClick = onDiscoverHome)
                .padding(horizontal = 18.dp, vertical = 9.dp),
            ) {
              Text("Discover Music", color = palette.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      items(likedSongs.distinctBy { it.songKey }, key = { "liked-${it.songKey}" }, contentType = { "song-row" }) { song ->
        val key = song.songKey
        TrackPillRowCard(
          song = song,
          isActive = currentSongKey == key,
          isPlaying = isPlaying,
          isLiked = true,
          likeCount = likeCounts[key] ?: song.likesCount,
          canManage = false,
          showLikePill = true,
          accentColor = palette.accent,
          artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
          onPlay = { onPlaySong(song, likedSongs) },
          onToggleLike = { onToggleLike(song) },
        )
      }
    }
  }
}

/**
 * In-app Offline Downloads hub matching the user's Downloads layout (`No downloads yet` + `Browse Home`
 * empty state with top subtle warm glow, plus real offline playback and active download progress cards).
 */
@Composable
fun DownloadsScreen(
  downloadedSongs: List<SongDto>,
  downloadingSongKeys: Map<String, Float>,
  allSongs: List<SongDto>,
  likedIds: Set<String>,
  likeCounts: Map<String, Int>,
  currentSongKey: String?,
  isPlaying: Boolean,
  themeColors: DynamicThemeColors,
  resolveUrl: (String?) -> String,
  onBrowseHome: () -> Unit,
  onPlaySong: (SongDto, List<SongDto>) -> Unit,
  onToggleLike: (SongDto) -> Unit,
  onAddToQueue: (SongDto) -> Unit,
  onDeleteDownload: (SongDto) -> Unit,
) {
  val palette = RhythmTheme
  val dlBgColors = if (palette.isDefaultCrimsonDark) {
    listOf(Color(0xFF281B18), Color(0xFF141112), Color(0xFF0E0E10))
  } else {
    listOf(palette.backdropRadialTop, palette.backdropRadialMid, palette.backdropBase)
  }
  val downloadingList = remember(downloadingSongKeys) { downloadingSongKeys.entries.toList() }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(colors = dlBgColors))
      .statusBarsPadding(),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Top Header matching screenshot (`<` + `Downloads`)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 18.dp, end = 18.dp, top = 66.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier = Modifier
              .size(38.dp)
              .clip(CircleShape)
              .background(palette.inactiveButtonFill)
              .border(1.dp, palette.chipBorder, CircleShape)
              .clickable(onClick = onBrowseHome),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Back", tint = palette.textPrimary)
          }
          Text(
            text = "Downloads",
            color = palette.textPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
          )
        }

        if (downloadedSongs.isNotEmpty()) {
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(palette.inactiveButtonFill)
              .border(1.dp, palette.chipBorder, CircleShape)
              .padding(horizontal = 12.dp, vertical = 5.dp),
          ) {
            Text(
              text = "${downloadedSongs.size} offline",
              color = palette.textPrimary.copy(alpha = 0.85f),
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      if (downloadedSongs.isEmpty() && downloadingSongKeys.isEmpty()) {
        // Empty State matching reference screenshot
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp)
            .padding(bottom = 140.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(palette.inactiveButtonFill)
                .border(1.dp, palette.chipBorder, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = "Downloads",
                tint = palette.textPrimary.copy(alpha = 0.9f),
                modifier = Modifier.size(26.dp),
              )
            }

            Spacer(Modifier.height(2.dp))

            Text(
              text = "No downloads yet",
              color = palette.textPrimary,
              fontSize = 20.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Download songs, albums and playlists to play them offline.",
              color = palette.textSecondary,
              fontSize = 13.sp,
              textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(4.dp))

            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(palette.inactiveButtonFill)
                .border(1.dp, palette.chipBorder, CircleShape)
                .clickable(onClick = onBrowseHome)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
              Text(
                text = "Browse Home",
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(bottom = 176.dp),
        ) {
          if (downloadingList.isNotEmpty()) {
            items(downloadingList, key = { "dl-prog-${it.key}" }, contentType = { "dl-progress" }) { (key, pct) ->
              val matched = allSongs.firstOrNull { it.songKey == key }
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 18.dp, vertical = 4.dp)
                  .clip(RoundedCornerShape(18.dp))
                  .background(palette.cardContainer)
                  .border(1.dp, palette.rowBorder, RoundedCornerShape(18.dp))
                  .padding(14.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = matched?.cleanTitle ?: "Downloading track",
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  Text(
                    text = "${(pct * 100).toInt()}%",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                  progress = { pct.coerceIn(0.03f, 1f) },
                  color = palette.accent,
                  trackColor = palette.wellSurface,
                  modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                )
              }
            }
          }

          if (downloadedSongs.isNotEmpty()) {
            item(key = "dl-actions") {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(palette.accentStrong, palette.accent)))
                    .clickable { onPlaySong(downloadedSongs.first(), downloadedSongs) }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = palette.onAccent, modifier = Modifier.size(16.dp))
                  Text("Play All", color = palette.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Row(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.inactiveButtonFill)
                    .border(1.dp, palette.chipBorder, CircleShape)
                    .clickable { onPlaySong(downloadedSongs.random(), downloadedSongs) }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(15.dp))
                  Text("Shuffle", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
              }
            }

            items(downloadedSongs.distinctBy { it.songKey }, key = { "dl-${it.songKey}" }, contentType = { "song-row" }) { song ->
              val rawKey = song.songKey.removePrefix("dl-")
              TrackPillRowCard(
                song = song,
                isActive = currentSongKey == song.songKey || currentSongKey == rawKey,
                isPlaying = isPlaying,
                isLiked = rawKey in likedIds || song.songKey in likedIds,
                likeCount = likeCounts[rawKey] ?: likeCounts[song.songKey] ?: song.likesCount,
                canManage = true,
                showLikePill = true,
                accentColor = palette.accent,
                artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
                onPlay = { onPlaySong(song, downloadedSongs) },
                onToggleLike = { onToggleLike(song) },
                onAddToQueue = { onAddToQueue(song) },
                onEdit = null,
                onDelete = { onDeleteDownload(song) },
              )
            }
          }
        }
      }
    }
  }
}

// ---- Full-Screen Listen Together (matched to Echo_Music 00:15..00:22) ----

@Composable
fun ListenTogetherScreen(
  party: PartySlice,
  currentSong: SongDto?,
  isPlaying: Boolean,
  themeColors: DynamicThemeColors,
  resolveUrl: (String?) -> String,
  onBackHome: () -> Unit,
  onUsernameChange: (String) -> Unit,
  onCreateParty: () -> Unit,
  onJoinParty: (String) -> Unit,
  onLeaveOrEndParty: () -> Unit,
  onSendReaction: (String) -> Unit,
  onSendChat: (String) -> Unit,
  onAdjustOffsetMs: (Int) -> Unit,
  onShowToast: (String) -> Unit,
) {
  val ctx = LocalContext.current
  val palette = RhythmTheme
  var selectedTab by remember { mutableIntStateOf(0) } // 0 = Create, 1 = Join
  var roomInput by remember { mutableStateOf("") }
  var chatInput by remember { mutableStateOf("") }
  var showSyncSettings by remember { mutableStateOf(false) }

  RhythmBackdrop {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding(),
      contentPadding = PaddingValues(top = 8.dp, bottom = 180.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Top Header (`← Listen Together` + `Disconnect`)
      item(key = "lt-header") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(onClick = onBackHome) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "Back",
                tint = Color.White,
                modifier = Modifier.size(26.dp),
              )
            }
            Column {
              Text(
                text = "Listen Together",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = when {
                  party.roomId != null && party.isHost -> "Host • Live Sync Active"
                  party.roomId != null -> "Synced Listener • Real-Time"
                  else -> "Zero-jitter synchronized playback"
                },
                color = if (party.roomId != null) Color(0xFF34D399) else Color.White.copy(alpha = 0.56f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }

          if (party.roomId != null) {
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(Color(0x2EF43F5E))
                .border(1.dp, Color(0x66FB7185), CircleShape)
                .clickable(onClick = onLeaveOrEndParty)
                .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
              Text(
                text = if (party.isHost) "End Room" else "Disconnect",
                color = Color(0xFFFDA4AF),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
      }

      if (party.roomId == null) {
        // Sliding `+ Create` / `→ Join` Tab Capsule (`00:16`)
        item(key = "lt-mode-tabs") {
          BoxWithConstraints(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp)
              .clip(RoundedCornerShape(18.dp))
              .background(Color.White.copy(alpha = 0.08f))
              .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
              .padding(4.dp),
          ) {
            val density = LocalDensity.current
            val halfWidthPx = with(density) { (maxWidth / 2f).toPx() }
            val pillX by animateFloatAsState(
              targetValue = if (selectedTab == 0) 0f else halfWidthPx,
              animationSpec = spring(dampingRatio = 0.86f, stiffness = 280f),
              label = "ltTabSlide",
            )
            Box(
              modifier = Modifier
                .offset { IntOffset(pillX.toInt(), 0) }
                .width(maxWidth / 2f)
                .height(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.horizontalGradient(listOf(palette.accentStrong, palette.accent))),
            )
            Row(modifier = Modifier.fillMaxWidth()) {
              listOf(
                Triple(0, Icons.Rounded.Add, "Create"),
                Triple(1, Icons.AutoMirrored.Rounded.ArrowForward, "Join"),
              ).forEach { (idx, icon, label) ->
                val active = selectedTab == idx
                Row(
                  modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { selectedTab = idx },
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center,
                ) {
                  Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) Color.White else Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(Modifier.width(6.dp))
                  Text(
                    text = label,
                    color = if (active) Color.White else Color.White.copy(alpha = 0.7f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
          }
        }

        // Create / Join Form Card (`00:16..00:18`)
        item(key = "lt-form-card") {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp)
              .clip(RoundedCornerShape(24.dp))
              .background(Color.White.copy(alpha = 0.06f))
              .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
              .padding(18.dp)
              .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = if (selectedTab == 0) "Start a Listening Room" else "Join with Room Code",
              color = Color.White,
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = if (selectedTab == 0) {
                if (currentSong != null) "Host queue seeded with \"${currentSong.cleanTitle}\""
                else "Starts with the featured catalog track if nothing is queued yet"
              } else {
                "Paste the 24-character Room Code or invite link from the host"
              },
              color = Color.White.copy(alpha = 0.64f),
              fontSize = 12.sp,
            )

            OutlinedTextField(
              value = party.username,
              onValueChange = onUsernameChange,
              label = { Text("Username") },
              placeholder = { Text("Enter display name") },
              singleLine = true,
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.fillMaxWidth(),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = themeColors.accent,
                unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedLabelColor = themeColors.accent,
                unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
              ),
            )

            if (selectedTab == 1) {
              OutlinedTextField(
                value = roomInput,
                onValueChange = { roomInput = it },
                label = { Text("Room code") },
                placeholder = { Text("Paste 24-character room code or invite link") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = themeColors.accent,
                  unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
                  focusedTextColor = Color.White,
                  unfocusedTextColor = Color.White,
                  focusedLabelColor = themeColors.accent,
                  unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
                ),
              )
            }

            Button(
              onClick = { if (selectedTab == 0) onCreateParty() else onJoinParty(roomInput) },
              shape = CircleShape,
              colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent, contentColor = themeColors.onAccent),
              modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
              Text(
                text = if (selectedTab == 0) "Create Room" else "Join Room",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
              )
            }
          }
        }
      } else {
        // Active Live Room Card (`00:18..00:22`)
        item(key = "lt-active-room") {
          val roomId = party.roomId
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp)
              .clip(RoundedCornerShape(24.dp))
              .background(Color(0x2210B981))
              .border(1.dp, Color(0x5534D399), RoundedCornerShape(24.dp))
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(18.dp))
                Text(
                  text = if (party.isHost) "Hosting Live Room" else "Joined Room",
                  color = Color.White,
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Bold,
                )
              }
              Text(
                text = if (party.isConnected) "Realtime WS" else "REST Sync",
                color = Color(0xFFA7F3D0),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
              )
            }

            if (currentSong != null) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
                  .background(Color.Black.copy(alpha = 0.25f))
                  .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                RhythmArtwork(
                  imageUrl = resolveUrl(currentSong.imageUrl).takeIf { it.isNotBlank() },
                  title = currentSong.cleanTitle,
                  accentColor = themeColors.accent,
                  modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = currentSong.cleanTitle,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${currentSong.resolvedArtist} • ${if (isPlaying) "Playing" else "Paused"}",
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 11.sp,
                    maxLines = 1,
                  )
                }
                if (isPlaying) PulsingEqBars()
              }
            }

            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black.copy(alpha = 0.28f))
                .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text("ROOM CODE (SHARE WITH FRIENDS)", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
              Text(roomId, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(
                onClick = {
                  val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                  cm.setPrimaryClip(ClipData.newPlainText("RhythmX Room Code", roomId))
                  onShowToast("Room code copied")
                },
                modifier = Modifier.weight(1f),
                shape = CircleShape,
              ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy Code", fontSize = 12.sp)
              }
              OutlinedButton(
                onClick = {
                  runCatching {
                    val base = BuildConfig.API_BASE_URL.trimEnd('/')
                    val webLink = "$base/player?party=$roomId"
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                      type = "text/plain"
                      putExtra(Intent.EXTRA_SUBJECT, "Join my RhythmX Listen Together room")
                      putExtra(
                        Intent.EXTRA_TEXT,
                        "Join my RhythmX Listen Together room!\n$webLink\n\nRoom code: $roomId",
                      )
                    }
                    ctx.startActivity(Intent.createChooser(shareIntent, "Invite to Listen Together"))
                  }.onFailure { onShowToast("Unable to open share chooser") }
                },
                modifier = Modifier.weight(1f),
                shape = CircleShape,
              ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share Link", fontSize = 12.sp)
              }
            }

            // Live Reaction Bar
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
              listOf("🔥", "❤️", "🤩", "🤯", "💃", "🪩").forEach { emoji ->
                Box(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable { onSendReaction(emoji) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                  Text(emoji, fontSize = 18.sp)
                }
              }
            }
          }
        }

        // Room Live Chat
        item(key = "lt-chat-box") {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp)
              .clip(RoundedCornerShape(22.dp))
              .background(Color.White.copy(alpha = 0.05f))
              .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
              .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text("Live Room Chat", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (party.chatMessages.isEmpty()) {
              Text(
                text = "Messages stay live while listening together.",
                color = Color.White.copy(alpha = 0.52f),
                fontSize = 12.sp,
              )
            } else {
              party.chatMessages.takeLast(12).forEach { msg ->
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (msg.sender == "user") themeColors.accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                  Text("${msg.author} • ${msg.time}", color = Color.White.copy(alpha = 0.58f), fontSize = 10.sp)
                  Text(msg.text, color = Color.White, fontSize = 13.sp)
                }
              }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = chatInput,
                onValueChange = { chatInput = it },
                placeholder = { Text("Say something...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = themeColors.accent,
                  unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
                  focusedTextColor = Color.White,
                  unfocusedTextColor = Color.White,
                ),
              )
              IconButton(
                onClick = {
                  if (chatInput.isNotBlank()) {
                    onSendChat(chatInput)
                    chatInput = ""
                  }
                },
              ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = themeColors.accent)
              }
            }
          }
        }
      }

      // Expandable Inline Sync Settings Card (`00:21`)
      item(key = "lt-settings-card") {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
            .animateContentSize()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { showSyncSettings = !showSyncSettings },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Icon(Icons.Rounded.Tune, contentDescription = null, tint = themeColors.accent, modifier = Modifier.size(20.dp))
              Column {
                Text("Settings", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Audio delay offset & anti-jitter protection", color = Color.White.copy(alpha = 0.58f), fontSize = 11.sp)
              }
            }
            Icon(
              imageVector = if (showSyncSettings) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
              contentDescription = null,
              tint = Color.White.copy(alpha = 0.72f),
            )
          }

          AnimatedVisibility(visible = showSyncSettings) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Manual Audio Offset", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("${party.syncOffsetMs} ms", color = themeColors.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                listOf(-250 to "-250ms", -50 to "-50ms", 50 to "+50ms", 250 to "+250ms").forEach { (delta, lbl) ->
                  Box(
                    modifier = Modifier
                      .weight(1f)
                      .clip(CircleShape)
                      .background(Color.White.copy(alpha = 0.08f))
                      .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                      .clickable { onAdjustOffsetMs(delta) }
                      .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(lbl, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                  }
                }
              }
              Text(
                text = "Server-clock NTP calibration (~25ms lock) + pitch-safe speed glide keep all devices on the exact same beat with zero audio stutter.",
                color = Color.White.copy(alpha = 0.56f),
                fontSize = 11.sp,
                lineHeight = 16.sp,
              )
            }
          }
        }
      }

      // How It Works Card (`00:22`)
      item(key = "lt-how-it-works") {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(22.dp))
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text("How It Works", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
          listOf(
            "1" to ("Create or Join a Room" to "Start hosting from any song or enter a 24-character Room Code from a friend."),
            "2" to ("Zero-Jitter Audio Sync" to "Play, pause, seeks, and track changes stay locked with half-RTT drift compensation and fallback REST sync."),
            "3" to ("React & Chat Live" to "Send instant emoji reactions and room chat messages while the beat stays uninterrupted."),
          ).forEach { (num, copy) ->
            Row(
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(26.dp)
                  .clip(CircleShape)
                  .background(themeColors.accent.copy(alpha = 0.2f))
                  .border(1.dp, themeColors.accent.copy(alpha = 0.48f), CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                Text(num, color = themeColors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(copy.first, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(copy.second, color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, lineHeight = 15.sp)
              }
            }
          }
        }
      }
    }
  }
}

/**
 * Echo Music `MusicFlowEntryCard`: flat translucent card (`surfaceVariant.copy(alpha = 0.3f)`,
 * `24.dp` corners, `0.dp` elevation) with an inverted circular icon.
 */
@Composable
fun MusicFlowEntryCard(
  title: String = "Music Flow",
  subtitle: String = "Swipe vertically to discover tracks with live lyrics",
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = RhythmTheme
  Row(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(24.dp))
      .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Box(
      modifier = Modifier
        .size(44.dp)
        .clip(CircleShape)
        .background(palette.textPrimary),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.AutoAwesome,
        contentDescription = null,
        tint = palette.surface,
        modifier = Modifier.size(22.dp),
      )
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(title, color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
      Text(subtitle, color = palette.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
      contentDescription = "Open $title",
      tint = palette.textSecondary,
    )
  }
}

/**
 * Echo-Music Music Flow ("For You" Vertical Swipe Discovery):
 * Black base, full-bleed blurred artwork (80dp on API 31+), sharp centered square
 * (24dp padding/corners), top/bottom scrims, lyrics-first 2-line animated advance
 * (280ms slide/fade, 50ms sampling), metadata with outlined "View artist" pill,
 * icon-only 48dp action row (no counts), 56dp paused play glyph (72dp target),
 * 2dp progress bar with 8dp white thumb, double-tap like, long-press menu, and overflow.
 */
@Composable
fun MusicFlowScreen(
  songs: List<SongDto>,
  currentSongKey: String?,
  isPlaying: Boolean,
  lyricsInsights: LyricsInsightsSlice,
  likedIds: Set<String>,
  likeCounts: Map<String, Int>,
  themeColors: DynamicThemeColors,
  resolveUrl: (String?) -> String,
  onBackHome: () -> Unit,
  onSelectTrack: (SongDto, List<SongDto>) -> Unit,
  onTogglePlayPause: () -> Unit,
  onToggleLike: (SongDto) -> Unit,
  onOpenExpanded: () -> Unit,
  positionMsFlow: kotlinx.coroutines.flow.StateFlow<Long>? = null,
  durationMsFlow: kotlinx.coroutines.flow.StateFlow<Long>? = null,
  onSeekToMs: ((Long) -> Unit)? = null,
  onOpenArtist: ((String) -> Unit)? = null,
  onOpenLyrics: (() -> Unit)? = null,
  onShareCard: ((SongDto) -> Unit)? = null,
  onDownloadSong: ((SongDto) -> Unit)? = null,
  onAddToQueue: ((SongDto) -> Unit)? = null,
  onOpenSettings: (() -> Unit)? = null,
  statusMessage: String? = null,
) {
  val palette = RhythmTheme
  val ctx = LocalContext.current
  val scope = rememberCoroutineScope()
  val reducedMotion = remember(ctx) {
    runCatching {
      Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
  }

  if (songs.isEmpty()) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black)
        .statusBarsPadding(),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(28.dp),
      ) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = palette.accent, modifier = Modifier.size(36.dp))
        Text("Music Flow is warming up", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text("Load tracks on Home to swipe vertically through songs.", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp, textAlign = TextAlign.Center)
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onBackHome)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
          Text("Browse Home", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
      }
    }
    return
  }

  val startIdx = remember(songs.size) {
    currentSongKey?.let { key -> songs.indexOfFirst { it.songKey == key } }?.takeIf { it >= 0 } ?: 0
  }
  val pagerState = rememberPagerState(initialPage = startIdx, pageCount = { songs.size })
  var overflowOpen by remember { mutableStateOf(false) }

  // 50ms position sampling honoring lyric timing offset for crisp lyrics-first advance
  var sampledPosMs by remember { mutableStateOf(0L) }
  var sampledDurMs by remember { mutableStateOf(0L) }
  LaunchedEffect(positionMsFlow, durationMsFlow) {
    if (positionMsFlow == null && durationMsFlow == null) return@LaunchedEffect
    while (true) {
      sampledPosMs = positionMsFlow?.value ?: 0L
      sampledDurMs = durationMsFlow?.value ?: 0L
      kotlinx.coroutines.delay(50L)
    }
  }

  LaunchedEffect(pagerState, songs) {
    snapshotFlow { pagerState.settledPage }
      .distinctUntilChanged()
      .collect { pageIdx ->
        val candidate = songs.getOrNull(pageIdx) ?: return@collect
        if (candidate.songKey != currentSongKey) {
          onSelectTrack(candidate, songs)
        }
      }
  }

  Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
    VerticalPager(
      state = pagerState,
      key = { idx -> songs.getOrNull(idx)?.songKey ?: "flow_$idx" },
      modifier = Modifier
        .fillMaxSize()
        .semantics {
          customActions = listOfNotNull(
            if (pagerState.currentPage > 0) {
              CustomAccessibilityAction("Previous song") {
                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                true
              }
            } else null,
            if (pagerState.currentPage < songs.lastIndex) {
              CustomAccessibilityAction("Next song") {
                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                true
              }
            } else null,
          )
        },
    ) { page ->
      val song = songs[page]
      val directArtUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() }
      var resolvedFlowArt by remember(song.songKey, directArtUrl) {
        mutableStateOf(
          directArtUrl ?: com.rhythmx.app.data.RhythmXApi.cachedArtworkForTitle(song.cleanTitle, song.resolvedArtist),
        )
      }
      LaunchedEffect(song.songKey, directArtUrl) {
        if (resolvedFlowArt.isNullOrBlank()) {
          resolvedFlowArt = com.rhythmx.app.data.RhythmXApi.lookupArtworkCached(song.cleanTitle, song.resolvedArtist)
        }
      }
      val isActiveTrack = song.songKey == currentSongKey
      val isLiked = song.songKey in likedIds
      val heartAlpha = remember { Animatable(0f) }
      val heartScale = remember { Animatable(0.45f) }

      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black)
          .pointerInput(song.songKey, isLiked, isActiveTrack) {
            detectTapGestures(
              onTap = {
                if (isActiveTrack) onTogglePlayPause() else onSelectTrack(song, songs)
              },
              onDoubleTap = {
                if (!isLiked) onToggleLike(song)
                scope.launch {
                  heartScale.snapTo(0.45f)
                  heartAlpha.snapTo(1f)
                  heartScale.animateTo(1.22f, spring(dampingRatio = 0.52f, stiffness = 420f))
                  heartAlpha.animateTo(0f, tween(340))
                }
              },
              onLongPress = { onOpenExpanded() },
            )
          },
      ) {
        // Full-bleed blurred artwork backdrop (80dp blur on API 31+)
        RhythmArtwork(
          imageUrl = resolvedFlowArt,
          title = song.cleanTitle,
          artistHint = song.resolvedArtist,
          accentColor = themeColors.accent,
          modifier = Modifier
            .fillMaxSize()
            .then(
              if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                Modifier.blur(80.dp)
              } else {
                Modifier.graphicsLayer { alpha = 0.35f }
              },
            ),
        )

        // Page-wide top (0.45) and bottom (0.80 -> 0.95) contrast scrim
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.45f),
                0.45f to Color.Black.copy(alpha = 0.25f),
                0.78f to Color.Black.copy(alpha = 0.80f),
                1f to Color.Black.copy(alpha = 0.95f),
              ),
            ),
        )

        Column(
          modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 62.dp, bottom = 16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          // Lyrics first: current ExtraBold white + next at 45% white, 280ms slide/fade
          val syncedList = if (isActiveTrack) lyricsInsights.lyrics else emptyList()
          val hasSynced = syncedList.any { it.timeSec >= 0.0 }
          val offsetSec = if (isActiveTrack) lyricsInsights.lyricOffsetMs / 1000.0 else 0.0
          val effectiveSec = (sampledPosMs / 1000.0) + offsetSec
          val activeLyricIdx = remember(effectiveSec, syncedList, lyricsInsights.activeLyricIndex) {
            if (!hasSynced) -1
            else if (positionMsFlow != null) {
              syncedList.indexOfLast { it.timeSec >= 0.0 && it.timeSec <= effectiveSec }
            } else {
              lyricsInsights.activeLyricIndex
            }
          }

          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 24.dp)
              .heightIn(min = 76.dp)
              .animateContentSize(),
            contentAlignment = Alignment.TopStart,
          ) {
            if (isActiveTrack && hasSynced) {
              AnimatedContent(
                targetState = activeLyricIdx,
                transitionSpec = {
                  if (reducedMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                  } else {
                    val forward = targetState >= initialState
                    (slideInVertically(tween(280)) { if (forward) 48 else -48 } + fadeIn(tween(280))) togetherWith
                      (slideOutVertically(tween(180)) { if (forward) -24 else 24 } + fadeOut(tween(180)))
                  }
                },
                label = "flow_lyric_pair",
              ) { idx ->
                val intro = idx < 0
                val primary = if (intro) syncedList.firstOrNull()?.text.orEmpty() else syncedList.getOrNull(idx)?.text.orEmpty()
                val next = if (intro) syncedList.getOrNull(1)?.text.orEmpty() else syncedList.getOrNull(idx + 1)?.text.orEmpty()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  if (primary.isNotBlank()) {
                    Text(
                      text = primary,
                      color = Color.White.copy(alpha = if (intro) 0.45f else 1f),
                      fontSize = 24.sp,
                      lineHeight = 30.sp,
                      fontWeight = FontWeight.ExtraBold,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  if (next.isNotBlank()) {
                    Text(
                      text = next,
                      color = Color.White.copy(alpha = 0.45f),
                      fontSize = 18.sp,
                      lineHeight = 24.sp,
                      fontWeight = FontWeight.Medium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }

          // Centered sharp artwork square (24dp side padding, 24dp corners) + paused-only 56dp glyph
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 24.dp)
              .aspectRatio(1f)
              .clip(RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center,
          ) {
            RhythmArtwork(
              imageUrl = resolvedFlowArt,
              title = song.cleanTitle,
              artistHint = song.resolvedArtist,
              accentColor = themeColors.accent,
              modifier = Modifier.fillMaxSize(),
            )
            if (isActiveTrack && !isPlaying) {
              Box(
                modifier = Modifier
                  .size(72.dp)
                  .clickable(interactionSource = null, indication = null, onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.PlayArrow,
                  contentDescription = "Play",
                  tint = Color.White.copy(alpha = 0.65f),
                  modifier = Modifier.size(56.dp),
                )
              }
            }
          }

          // Bottom metadata + outlined "View artist" pill + icon-only 48dp action row + 2dp progress bar
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (!statusMessage.isNullOrBlank()) {
              Surface(shape = RoundedCornerShape(24.dp), color = Color.White.copy(alpha = 0.14f)) {
                Text(statusMessage, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = song.cleanTitle,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text = song.resolvedArtist,
                  color = Color.White.copy(alpha = 0.75f),
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Medium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.40f), RoundedCornerShape(24.dp))
                    .clickable {
                      if (onOpenArtist != null && song.resolvedArtist.isNotBlank()) {
                        onOpenArtist(song.resolvedArtist)
                      }
                    }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                  Text("View artist", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
              }
            }

            // Icon-only 48dp touch targets (NO counts!): Like, Lyrics, Share left; Download, Queue, More right
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onToggleLike(song) }, modifier = Modifier.size(48.dp)) {
                  Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isLiked) "Unlike song" else "Like song",
                    tint = if (isLiked) RhythmHeart else Color.White,
                    modifier = Modifier.size(24.dp),
                  )
                }
                IconButton(
                  onClick = { (onOpenLyrics ?: onOpenExpanded)() },
                  enabled = isActiveTrack,
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(
                    Icons.Rounded.Lyrics,
                    contentDescription = "Lyrics",
                    tint = Color.White.copy(alpha = if (isActiveTrack) 1f else 0.35f),
                    modifier = Modifier.size(23.dp),
                  )
                }
                IconButton(
                  onClick = { onShareCard?.invoke(song) },
                  enabled = onShareCard != null,
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(
                    Icons.Rounded.Share,
                    contentDescription = "Share as card",
                    tint = Color.White.copy(alpha = if (onShareCard != null) 1f else 0.35f),
                    modifier = Modifier.size(22.dp),
                  )
                }
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                  onClick = { onDownloadSong?.invoke(song) },
                  enabled = onDownloadSong != null && !song.isLocal,
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(
                    Icons.Rounded.Download,
                    contentDescription = "Download",
                    tint = Color.White.copy(alpha = if (onDownloadSong != null && !song.isLocal) 1f else 0.35f),
                    modifier = Modifier.size(23.dp),
                  )
                }
                IconButton(
                  onClick = { onAddToQueue?.invoke(song) },
                  enabled = onAddToQueue != null,
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(
                    Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = "Add to queue",
                    tint = Color.White.copy(alpha = if (onAddToQueue != null) 1f else 0.35f),
                    modifier = Modifier.size(23.dp),
                  )
                }
                IconButton(onClick = onOpenExpanded, modifier = Modifier.size(48.dp)) {
                  Icon(Icons.Rounded.MoreVert, contentDescription = "More actions", tint = Color.White, modifier = Modifier.size(23.dp))
                }
              }
            }

            // 2dp progress line with 8dp white thumb
            val frac = if (isActiveTrack && sampledDurMs > 0L) {
              (sampledPosMs.toFloat() / sampledDurMs.toFloat()).coerceIn(0f, 1f)
            } else {
              0f
            }
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .pointerInput(isActiveTrack, sampledDurMs) {
                  detectTapGestures { offset ->
                    if (isActiveTrack && sampledDurMs > 0L && onSeekToMs != null) {
                      val ratio = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                      onSeekToMs((ratio * sampledDurMs).toLong())
                    }
                  }
                },
              contentAlignment = Alignment.Center,
            ) {
              Canvas(modifier = Modifier.fillMaxWidth().height(10.dp)) {
                val cy = size.height / 2f
                val trackH = 2.dp.toPx()
                val thumbR = 4.dp.toPx()
                val tx = frac * size.width
                drawLine(Color.White.copy(alpha = 0.28f), Offset(0f, cy), Offset(size.width, cy), trackH)
                drawLine(Color.White, Offset(0f, cy), Offset(tx, cy), trackH)
                drawCircle(Color.White, radius = thumbR, center = Offset(tx, cy))
              }
            }
          }
        }

        if (heartAlpha.value > 0.01f) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Favorite,
              contentDescription = null,
              tint = Color(0xFFFF3864).copy(alpha = heartAlpha.value),
              modifier = Modifier
                .size(86.dp)
                .graphicsLayer {
                  scaleX = heartScale.value
                  scaleY = heartScale.value
                },
            )
          }
        }
      }
    }

    // Minimal Top Bar: Back, "Music Flow", Overflow menu (Prev/Next/Open player/Settings)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBackHome) {
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(28.dp))
      }
      Text("Music Flow", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
      Box {
        IconButton(onClick = { overflowOpen = true }) {
          Icon(Icons.Rounded.MoreVert, contentDescription = "Music Flow options", tint = Color.White)
        }
        DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
          DropdownMenuItem(
            text = { Text("Previous song") },
            enabled = pagerState.currentPage > 0,
            onClick = {
              overflowOpen = false
              scope.launch { pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0)) }
            },
          )
          DropdownMenuItem(
            text = { Text("Next song") },
            enabled = pagerState.currentPage < songs.lastIndex,
            onClick = {
              overflowOpen = false
              scope.launch { pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(songs.lastIndex)) }
            },
          )
          DropdownMenuItem(
            text = { Text("Open player") },
            onClick = {
              overflowOpen = false
              onOpenExpanded()
            },
          )
          if (onOpenSettings != null) {
            DropdownMenuItem(
              text = { Text("Settings") },
              onClick = {
                overflowOpen = false
                onOpenSettings()
              },
            )
          }
        }
      }
    }
  }
}
