package com.rhythmx.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rhythmx.app.data.AuthUserSnapshot
import com.rhythmx.app.model.HomeCategory
import com.rhythmx.app.model.LibraryFilter
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.ui.components.HeroMoodCarousel
import com.rhythmx.app.ui.components.PulsingEqBars
import com.rhythmx.app.ui.components.RhythmArtwork
import com.rhythmx.app.ui.theme.DynamicThemeColors
import com.rhythmx.app.ui.theme.RhythmCoralTitle
import com.rhythmx.app.ui.theme.RhythmCrimsonBackdrop
import com.rhythmx.app.ui.theme.RhythmHeart
import com.rhythmx.app.ui.theme.RhythmRed
import com.rhythmx.app.ui.theme.RhythmRose

// ---- Shared Glass Pill Track Card (1:1 with music-visualizer.tsx L186 & L3003) ----

@Composable
fun TrackPillRowCard(
  song: SongDto,
  isActive: Boolean,
  isPlaying: Boolean,
  isLiked: Boolean,
  likeCount: Int,
  canManage: Boolean,
  showLikePill: Boolean = false,
  accentColor: Color,
  artUrl: String?,
  onPlay: () -> Unit,
  onToggleLike: () -> Unit,
  onAddToQueue: () -> Unit = {},
  onEdit: (() -> Unit)? = null,
  onDelete: (() -> Unit)? = null,
) {
  var menuOpen by remember { mutableStateOf(false) }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 18.dp, vertical = 5.dp)
      .clip(RoundedCornerShape(24.dp))
      .background(if (isActive) Color.White.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.08f))
      .border(
        width = 1.dp,
        color = if (isActive) RhythmRose.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.1f),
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
          color = if (isActive) RhythmRose.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.08f),
          shape = CircleShape,
        ),
    ) {
      RhythmArtwork(
        imageUrl = artUrl,
        title = song.cleanTitle,
        accentColor = accentColor,
        modifier = Modifier.fillMaxSize(),
      )
    }

    Spacer(Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = song.cleanTitle,
          color = if (isActive) RhythmCoralTitle else Color.White,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (isActive && isPlaying) {
          PulsingEqBars()
        }
      }
      Spacer(Modifier.height(2.dp))
      Text(
        text = song.subtitle,
        color = Color.White.copy(alpha = 0.6f),
        fontSize = 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (showLikePill && !song.isLocal) {
      Row(
        modifier = Modifier
          .clip(CircleShape)
          .background(Color.White.copy(alpha = 0.08f))
          .clickable(onClick = onToggleLike)
          .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(
          imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
          contentDescription = "Like",
          tint = if (isLiked) RhythmHeart else Color.White.copy(alpha = 0.72f),
          modifier = Modifier.size(14.dp),
        )
        if (likeCount > 0) {
          Text(likeCount.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
      }
      Spacer(Modifier.width(6.dp))
    }

    if (canManage && (onEdit != null || onDelete != null)) {
      Box {
        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(30.dp)) {
          Icon(Icons.Rounded.Edit, contentDescription = "Options", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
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
        .background(if (isActive) RhythmRed else Color.White.copy(alpha = 0.1f))
        .border(
          1.dp,
          if (isActive) RhythmRose.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.2f),
          CircleShape,
        )
        .clickable(onClick = onPlay),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = if (isActive && isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        contentDescription = if (isActive && isPlaying) "Pause" else "Play",
        tint = Color.White,
        modifier = Modifier.size(17.dp),
      )
    }
  }
}

@Composable
private fun SongSectionBlock(
  title: String,
  songs: List<SongDto>,
  activeSongKey: String?,
  isPlaying: Boolean,
  likedIds: Set<String>,
  likeCounts: Map<String, Int>,
  currentUserId: String?,
  accentColor: Color,
  resolveUrl: (String?) -> String,
  onPlaySong: (SongDto, List<SongDto>) -> Unit,
  onToggleLike: (SongDto) -> Unit,
  onAddToQueue: (SongDto) -> Unit,
  onEditSong: (SongDto) -> Unit,
  onDeleteSong: (SongDto) -> Unit,
) {
  if (songs.isEmpty()) return
  var expanded by remember(title) { mutableStateOf(false) }
  val visibleSongs = if (expanded) songs else songs.take(5)

  Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 18.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
      if (songs.size > 5) {
        Text(
          text = if (expanded) "Show less" else "View all (${songs.size})",
          color = Color.White.copy(alpha = 0.62f),
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
          modifier = Modifier
            .clip(CircleShape)
            .clickable { expanded = !expanded }
            .padding(horizontal = 8.dp, vertical = 3.dp),
        )
      }
    }

    visibleSongs.forEach { song ->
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
}

// ---- Home Screen (1:1 with music-visualizer.tsx L3430-3770 + final_step_183.png) ----

@Composable
fun HomeScreen(
  songs: List<SongDto>,
  recentSongs: List<SongDto>,
  likedIds: Set<String>,
  likeCounts: Map<String, Int>,
  activeCategory: HomeCategory,
  currentSongKey: String?,
  isPlaying: Boolean,
  currentUserId: String?,
  authUser: AuthUserSnapshot?,
  isPartyActive: Boolean,
  catalogError: String? = null,
  themeColors: DynamicThemeColors,
  resolveUrl: (String?) -> String,
  onSelectCategory: (HomeCategory) -> Unit,
  onRetryCatalog: () -> Unit = {},
  onOpenLibraryTab: () -> Unit = {},
  onPlaySong: (SongDto, List<SongDto>) -> Unit,
  onToggleLike: (SongDto) -> Unit,
  onAddToQueue: (SongDto) -> Unit,
  onEditSong: (SongDto) -> Unit,
  onDeleteSong: (SongDto) -> Unit,
  onOpenLikedTab: () -> Unit,
  onOpenParty: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenAuth: () -> Unit,
) {
  var showActivityBox by remember { mutableStateOf(false) }

  val flightSongs = remember(songs) {
    songs.filter {
      it.mood?.contains("flight", true) == true ||
        it.mood?.contains("chill", true) == true ||
        it.mood?.contains("ambient", true) == true ||
        it.mood?.contains("upbeat", true) == true
    }
  }
  val sadSongs = remember(songs) {
    songs.filter { it.mood?.contains("sad", true) == true || it.mood?.contains("melancholy", true) == true }
  }
  val romanticSongs = remember(songs) {
    songs.filter { it.mood?.contains("romantic", true) == true || it.mood?.contains("love", true) == true }
  }
  val hindiSongs = remember(songs) {
    songs.filter { it.language.contains("hindi", true) || it.language.contains("punjabi", true) }
  }
  val englishSongs = remember(songs) {
    songs.filter { it.language.contains("english", true) }
  }

  val activePool = when (activeCategory) {
    HomeCategory.ALL -> songs
    HomeCategory.FLIGHT -> flightSongs.ifEmpty { songs }
    HomeCategory.SAD -> sadSongs.ifEmpty { songs }
    HomeCategory.ROMANTIC -> romanticSongs.ifEmpty { songs }
  }

  RhythmCrimsonBackdrop {
    LazyColumn(
      modifier = Modifier.fillMaxSize().statusBarsPadding(),
      contentPadding = PaddingValues(top = 66.dp, bottom = 176.dp),
    ) {
      // Top Profile Strip + Liked Heart Badge + Notification Bell + Settings
      item(key = "home-profile-strip") {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(if (authUser != null) RhythmRed.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.08f))
                  .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                  .clickable(onClick = onOpenAuth),
                contentAlignment = Alignment.Center,
              ) {
                if (authUser != null) {
                  Text(
                    text = authUser.displayName.firstOrNull()?.uppercase() ?: "R",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                  )
                } else {
                  Icon(Icons.Rounded.Person, contentDescription = "Profile", tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp))
                }
              }

              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (authUser != null) "WELCOME BACK" else "RHYTHMX STUDIO",
                  color = Color.White.copy(alpha = 0.6f),
                  fontSize = 10.sp,
                  fontWeight = FontWeight.SemiBold,
                  letterSpacing = 0.8.sp,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(
                    text = authUser?.displayName ?: "Guest Listener",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (authUser == null) {
                    Box(
                      modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.1f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                        .clickable(onClick = onOpenAuth)
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    ) {
                      Text("Sign In", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                  }
                }
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              // Liked Heart Circle with counter pill
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.1f))
                  .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                  .clickable(onClick = onOpenLikedTab),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Favorite,
                  contentDescription = "Liked songs",
                  tint = if (likedIds.isNotEmpty()) RhythmHeart else Color.White,
                  modifier = Modifier.size(18.dp),
                )
                if (likedIds.isNotEmpty()) {
                  Box(
                    modifier = Modifier
                      .align(Alignment.TopEnd)
                      .padding(2.dp)
                      .clip(CircleShape)
                      .background(RhythmRed)
                      .padding(horizontal = 4.dp, vertical = 0.5.dp),
                  ) {
                    Text(likedIds.size.toString(), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                  }
                }
              }

              // Activity Bell Circle
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.1f))
                  .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                  .clickable { showActivityBox = !showActivityBox },
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Rounded.Notifications, contentDescription = "Activity", tint = Color.White, modifier = Modifier.size(18.dp))
                Box(
                  modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(RhythmRose),
                )
              }

              // Settings Gear Circle
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.1f))
                  .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                  .clickable(onClick = onOpenSettings),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = Color.White, modifier = Modifier.size(18.dp))
              }
            }
          }

          AnimatedVisibility(visible = showActivityBox, enter = fadeIn(), exit = fadeOut()) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xEB180207))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(20.dp))
                .padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text("ACTIVITY & FRESH DROPS", color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
              if (isPartyActive) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(RhythmRed.copy(alpha = 0.22f))
                    .clickable { showActivityBox = false; onOpenParty() }
                    .padding(10.dp),
                ) {
                  Text("Live Party Active • Tap to open chat & sync", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
              }
              songs.takeLast(3).reversed().forEach { s ->
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .clickable { showActivityBox = false; onPlaySong(s, songs) }
                    .padding(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  RhythmArtwork(
                    imageUrl = resolveUrl(s.imageUrl).takeIf { it.isNotBlank() },
                    title = s.cleanTitle,
                    accentColor = themeColors.accent,
                    modifier = Modifier.size(34.dp).clip(CircleShape),
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(s.cleanTitle, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Available • ${s.subtitle}", color = Color.White.copy(alpha = 0.58f), fontSize = 10.sp, maxLines = 1)
                  }
                }
              }
            }
          }
        }
      }

      // Mood Category Strip (`All Hits | Flight | Sad | Romantic | Party`)
      item(key = "home-mood-strip") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
          HomeCategory.entries.forEach { cat ->
            val selected = cat == activeCategory
            val bg = if (selected) {
              Brush.horizontalGradient(listOf(RhythmRed, RhythmRose))
            } else {
              Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.08f)))
            }
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(bg)
                .border(
                  width = 1.dp,
                  color = if (selected) Color(0x80FB7185) else Color.White.copy(alpha = 0.12f),
                  shape = RoundedCornerShape(14.dp),
                )
                .clickable { onSelectCategory(cat) }
                .padding(horizontal = 16.dp, vertical = 9.dp),
            ) {
              Text(
                text = cat.label,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }

          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(14.dp))
              .background(if (isPartyActive) Color(0x3310B981) else Color.White.copy(alpha = 0.08f))
              .border(
                width = 1.dp,
                color = if (isPartyActive) Color(0x6634D399) else Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp),
              )
              .clickable(onClick = onOpenParty)
              .padding(horizontal = 15.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Rounded.Radio, contentDescription = null, tint = Color(0xFFFB7185), modifier = Modifier.size(15.dp))
            Text(
              text = if (isPartyActive) "Live Party" else "Party",
              color = Color.White.copy(alpha = 0.9f),
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      // Peek-Next Portrait Hero Carousel
      item(key = "home-hero-pager") {
        HeroMoodCarousel(
          songs = activePool,
          currentSongKey = currentSongKey,
          accentColor = themeColors.accent,
          resolveUrl = resolveUrl,
          onPlaySong = onPlaySong,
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
              .background(Color.White.copy(alpha = 0.06f))
              .border(1.dp, RhythmRose.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
              .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = if (catalogError != null) "Unable to load songs" else "No songs loaded yet",
              color = Color.White,
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = catalogError ?: "Pull or tap Retry to fetch tracks, or open your Offline Library.",
              color = Color.White.copy(alpha = 0.65f),
              fontSize = 12.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(Brush.horizontalGradient(listOf(RhythmRed, RhythmRose)))
                  .clickable(onClick = onRetryCatalog)
                  .padding(horizontal = 18.dp, vertical = 9.dp),
              ) {
                Text("Retry", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.1f))
                  .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                  .clickable(onClick = onOpenLibraryTab)
                  .padding(horizontal = 16.dp, vertical = 9.dp),
              ) {
                Text("Offline Studio", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
      }

      if (activeCategory == HomeCategory.ALL) {
        item(key = "sec-biggest-hits") {
          SongSectionBlock(
            title = "Today's biggest hits",
            songs = songs,
            activeSongKey = currentSongKey,
            isPlaying = isPlaying,
            likedIds = likedIds,
            likeCounts = likeCounts,
            currentUserId = currentUserId,
            accentColor = themeColors.accent,
            resolveUrl = resolveUrl,
            onPlaySong = onPlaySong,
            onToggleLike = onToggleLike,
            onAddToQueue = onAddToQueue,
            onEditSong = onEditSong,
            onDeleteSong = onDeleteSong,
          )
        }
        item(key = "sec-recent") {
          SongSectionBlock(
            title = "Recently Played",
            songs = recentSongs,
            activeSongKey = currentSongKey,
            isPlaying = isPlaying,
            likedIds = likedIds,
            likeCounts = likeCounts,
            currentUserId = currentUserId,
            accentColor = themeColors.accent,
            resolveUrl = resolveUrl,
            onPlaySong = onPlaySong,
            onToggleLike = onToggleLike,
            onAddToQueue = onAddToQueue,
            onEditSong = onEditSong,
            onDeleteSong = onDeleteSong,
          )
        }
        item(key = "sec-flight") {
          SongSectionBlock(
            title = "Flight Mode",
            songs = flightSongs,
            activeSongKey = currentSongKey,
            isPlaying = isPlaying,
            likedIds = likedIds,
            likeCounts = likeCounts,
            currentUserId = currentUserId,
            accentColor = themeColors.accent,
            resolveUrl = resolveUrl,
            onPlaySong = onPlaySong,
            onToggleLike = onToggleLike,
            onAddToQueue = onAddToQueue,
            onEditSong = onEditSong,
            onDeleteSong = onDeleteSong,
          )
        }
        item(key = "sec-sad") {
          SongSectionBlock(
            title = "Sad Songs",
            songs = sadSongs,
            activeSongKey = currentSongKey,
            isPlaying = isPlaying,
            likedIds = likedIds,
            likeCounts = likeCounts,
            currentUserId = currentUserId,
            accentColor = themeColors.accent,
            resolveUrl = resolveUrl,
            onPlaySong = onPlaySong,
            onToggleLike = onToggleLike,
            onAddToQueue = onAddToQueue,
            onEditSong = onEditSong,
            onDeleteSong = onDeleteSong,
          )
        }
        item(key = "sec-romantic") {
          SongSectionBlock(
            title = "Romantic Vibes",
            songs = romanticSongs,
            activeSongKey = currentSongKey,
            isPlaying = isPlaying,
            likedIds = likedIds,
            likeCounts = likeCounts,
            currentUserId = currentUserId,
            accentColor = themeColors.accent,
            resolveUrl = resolveUrl,
            onPlaySong = onPlaySong,
            onToggleLike = onToggleLike,
            onAddToQueue = onAddToQueue,
            onEditSong = onEditSong,
            onDeleteSong = onDeleteSong,
          )
        }
        item(key = "sec-hindi") {
          SongSectionBlock(
            title = "India's Best",
            songs = hindiSongs,
            activeSongKey = currentSongKey,
            isPlaying = isPlaying,
            likedIds = likedIds,
            likeCounts = likeCounts,
            currentUserId = currentUserId,
            accentColor = themeColors.accent,
            resolveUrl = resolveUrl,
            onPlaySong = onPlaySong,
            onToggleLike = onToggleLike,
            onAddToQueue = onAddToQueue,
            onEditSong = onEditSong,
            onDeleteSong = onDeleteSong,
          )
        }
        item(key = "sec-english") {
          SongSectionBlock(
            title = "International Hits",
            songs = englishSongs,
            activeSongKey = currentSongKey,
            isPlaying = isPlaying,
            likedIds = likedIds,
            likeCounts = likeCounts,
            currentUserId = currentUserId,
            accentColor = themeColors.accent,
            resolveUrl = resolveUrl,
            onPlaySong = onPlaySong,
            onToggleLike = onToggleLike,
            onAddToQueue = onAddToQueue,
            onEditSong = onEditSong,
            onDeleteSong = onDeleteSong,
          )
        }
      } else {
        item(key = "cat-header") {
          Text(
            text = "${activeCategory.label} Waves (${activePool.size})",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 6.dp),
          )
        }
        items(activePool, key = { "cat-${it.songKey}" }) { song ->
          val key = song.songKey
          TrackPillRowCard(
            song = song,
            isActive = currentSongKey == key,
            isPlaying = isPlaying,
            isLiked = key in likedIds,
            likeCount = likeCounts[key] ?: song.likesCount,
            canManage = !currentUserId.isNullOrBlank() && song.uploadedBy == currentUserId,
            accentColor = themeColors.accent,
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

// ---- Search Screen (1:1 with music-visualizer.tsx L3866-4080) ----

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
  allSongs: List<SongDto>,
  recentSearches: List<String>,
  likedIds: Set<String>,
  likeCounts: Map<String, Int>,
  currentSongKey: String?,
  isPlaying: Boolean,
  themeColors: DynamicThemeColors,
  resolveUrl: (String?) -> String,
  onPlaySong: (SongDto, List<SongDto>) -> Unit,
  onToggleLike: (SongDto) -> Unit,
  onRecordSearch: (String) -> Unit,
  onRemoveSearch: (String) -> Unit,
  onClearSearches: () -> Unit,
) {
  var query by remember { mutableStateOf("") }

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

  RhythmCrimsonBackdrop {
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
            Text("Discover & Search", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("Find tracks by title, artist, language, or mood", color = Color.White.copy(alpha = 0.58f), fontSize = 12.sp)
          }
          if (allSongs.isNotEmpty()) {
            Row(
              modifier = Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.09f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                .clickable { onPlaySong(allSongs.random(), allSongs) }
                .padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = Color(0xFFFDA4AF), modifier = Modifier.size(15.dp))
              Text("Surprise Mix", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }

      item(key = "search-input") {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text("Search songs, artists, moods...", color = Color.White.copy(alpha = 0.55f)) },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.7f)) },
          trailingIcon = {
            if (query.isNotEmpty()) {
              IconButton(onClick = { query = "" }) {
                Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = Color.White)
              }
            }
          },
          singleLine = true,
          shape = CircleShape,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = RhythmRose,
            unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
            focusedContainerColor = Color(0xB3160208),
            unfocusedContainerColor = Color(0xB3160208),
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
          ),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
        )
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
                Brush.horizontalGradient(listOf(RhythmRed, RhythmRose))
              } else {
                Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.08f)))
              }
              Row(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(bg)
                  .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                  .clickable {
                    if (active) query = "" else { query = label; onRecordSearch(label) }
                  }
                  .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(count.toString(), color = Color.White.copy(alpha = 0.68f), fontSize = 10.sp)
              }
            }
          }
        }
      }

      if (query.isBlank() && recentSearches.isNotEmpty()) {
        item(key = "recent-searches") {
          Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("RECENT SEARCHES", color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
              Text(
                text = "Clear all",
                color = Color.White.copy(alpha = 0.52f),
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
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                    .clickable { query = term }
                    .padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(term, color = Color.White, fontSize = 12.sp)
                  Icon(
                    Icons.Rounded.Clear,
                    contentDescription = "Remove",
                    tint = Color.White.copy(alpha = 0.55f),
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
            Text("SUGGESTED ARTISTS", color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              topArtists.forEach { (artist, count) ->
                Row(
                  modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                    .clickable { query = artist; onRecordSearch(artist) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(artist, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                  Text("$count", color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp)
                }
              }
            }
          }
        }
      }

      item(key = "search-list-title") {
        Text(
          text = if (query.isBlank()) "Suggested for you" else "Results (${filtered.size})",
          color = Color.White,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp),
        )
      }

      items(filtered, key = { "sr-${it.songKey}" }) { song ->
        val key = song.songKey
        TrackPillRowCard(
          song = song,
          isActive = currentSongKey == key,
          isPlaying = isPlaying,
          isLiked = key in likedIds,
          likeCount = likeCounts[key] ?: song.likesCount,
          canManage = false,
          showLikePill = true,
          accentColor = themeColors.accent,
          artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
          onPlay = {
            if (query.isNotBlank()) onRecordSearch(query)
            onPlaySong(song, filtered)
          },
          onToggleLike = { onToggleLike(song) },
        )
      }
    }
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

  RhythmCrimsonBackdrop {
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
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                .clickable(onClick = onBackHome),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Back", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
              Text("Your Library", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
              Text("Favorites, offline studio, uploads & followed artists", color = Color.White.copy(alpha = 0.58f), fontSize = 12.sp)
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.09f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                .clickable {
                  val pool = allPersonal.ifEmpty { songs }
                  if (pool.isNotEmpty()) onPlaySong(pool.random(), pool)
                }
                .padding(horizontal = 14.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = Color(0xFFFDA4AF), modifier = Modifier.size(16.dp))
              Text("Shuffle Studio", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            Row(
              modifier = Modifier
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(RhythmRed, RhythmRose)))
                .clickable(onClick = onOpenCreate)
                .padding(horizontal = 16.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Rounded.AddCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
              Text("Add Song", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      // 2x2 Bento Collection Grid matching `music-visualizer.tsx` L4192
      item(key = "lib-bento") {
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
              iconTint = RhythmHeart,
              selected = activeFilter == LibraryFilter.LIKED,
              gradient = listOf(Color(0x55E11D48), Color(0x664C0519)),
              onClick = { onSelectFilter(LibraryFilter.LIKED) },
              modifier = Modifier.weight(1f),
            )
            LibraryBentoCard(
              title = "Cloud Uploads",
              subtitle = "${uploads.size} uploaded",
              badge = if (currentUserId != null) "Cloud" else "Sign In",
              icon = Icons.Rounded.Storage,
              iconTint = Color(0xFFFCA5A5),
              selected = activeFilter == LibraryFilter.UPLOADS,
              gradient = listOf(Color(0x45DC2626), Color(0x40180207)),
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
              iconTint = Color(0xFFFCD34D),
              selected = activeFilter == LibraryFilter.LOCAL,
              gradient = listOf(Color(0x3DF59E0B), Color(0x45180207)),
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
              iconTint = Color(0xFFFECDD3),
              selected = activeFilter == LibraryFilter.RECENT,
              gradient = listOf(Color(0x38F43F5E), Color(0x45180207)),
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
            .background(Color.White.copy(alpha = 0.05f)),
        ) {
          Canvas(modifier = Modifier.matchParentSize()) {
            drawRoundRect(
              color = Color.White.copy(alpha = 0.25f),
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
                  .background(RhythmRed.copy(alpha = 0.22f))
                  .border(1.dp, RhythmRose.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = Color(0xFFFDA4AF))
              }
              Column {
                Text("Instant Offline Audio Studio", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Import MP3, WAV, or FLAC files right into 8D & EQ engine", color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp)
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.1f))
                  .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                  .clickable { picker.launch(arrayOf("audio/*")) }
                  .padding(horizontal = 14.dp, vertical = 8.dp),
              ) {
                Text("Browse Device", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
              }
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(Brush.horizontalGradient(listOf(RhythmRed, RhythmRose)))
                  .clickable(onClick = onOpenCreate)
                  .padding(horizontal = 14.dp, vertical = 8.dp),
              ) {
                Text("Save to Cloud", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }

      if (followedArtists.isNotEmpty()) {
        item(key = "lib-followed") {
          Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Rounded.Headphones, contentDescription = null, tint = Color(0xFFFDA4AF), modifier = Modifier.size(16.dp))
              Text("FOLLOWING (${followedArtists.size})", color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              followedArtists.forEach { artist ->
                Box(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.09f))
                    .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                  Text(artist, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
              Brush.horizontalGradient(listOf(RhythmRed, RhythmRose))
            } else {
              Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.08f)))
            }
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                .clickable { onSelectFilter(filter) }
                .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
              Text(filter.label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      items(displayed, key = { "lib-${activeFilter.id}-${it.songKey}" }) { song ->
        val key = song.songKey
        TrackPillRowCard(
          song = song,
          isActive = currentSongKey == key,
          isPlaying = isPlaying,
          isLiked = key in likedIds,
          likeCount = likeCounts[key] ?: song.likesCount,
          canManage = song.isLocal || (!currentUserId.isNullOrBlank() && song.uploadedBy == currentUserId),
          showLikePill = true,
          accentColor = themeColors.accent,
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
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(24.dp))
      .background(Brush.linearGradient(gradient))
      .border(
        width = 1.dp,
        color = if (selected) RhythmRose.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f),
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
          .background(Color.White.copy(alpha = 0.12f))
          .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(19.dp))
      }
      if (badge != null) {
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
          Text(badge, color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
      }
    }
    Spacer(Modifier.height(12.dp))
    Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    Text(subtitle, color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp)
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
  val likedSongs = remember(songs, likedIds) { songs.filter { it.songKey in likedIds } }

  RhythmCrimsonBackdrop {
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
            Text("Liked Songs", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
            Text("${likedSongs.size} favorite tracks", color = Color.White.copy(alpha = 0.66f), fontSize = 12.sp)
          }
          if (likedSongs.isNotEmpty()) {
            Row(
              modifier = Modifier
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(RhythmRed, RhythmRose)))
                .clickable { onPlaySong(likedSongs.random(), likedSongs) }
                .padding(horizontal = 16.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
              Text("Shuffle Play", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
              .background(Color.White.copy(alpha = 0.06f))
              .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp))
              .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = RhythmHeart, modifier = Modifier.size(42.dp))
            Spacer(Modifier.height(10.dp))
            Text("You haven't liked any songs yet.", color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp)
            Spacer(Modifier.height(14.dp))
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(RhythmRed, RhythmRose)))
                .clickable(onClick = onDiscoverHome)
                .padding(horizontal = 18.dp, vertical = 9.dp),
            ) {
              Text("Discover Music", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      items(likedSongs, key = { "liked-${it.songKey}" }) { song ->
        val key = song.songKey
        TrackPillRowCard(
          song = song,
          isActive = currentSongKey == key,
          isPlaying = isPlaying,
          isLiked = true,
          likeCount = likeCounts[key] ?: song.likesCount,
          canManage = false,
          showLikePill = true,
          accentColor = themeColors.accent,
          artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
          onPlay = { onPlaySong(song, likedSongs) },
          onToggleLike = { onToggleLike(song) },
        )
      }
    }
  }
}
