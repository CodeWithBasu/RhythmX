package com.rhythmx.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rhythmx.app.data.AuthUserSnapshot
import com.rhythmx.app.model.HomeCategory
import com.rhythmx.app.model.LibraryFilter
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.ui.components.HeroMoodCarousel
import com.rhythmx.app.ui.components.RhythmArtwork
import com.rhythmx.app.ui.theme.DynamicThemeColors
import com.rhythmx.app.ui.theme.RhythmBackground
import com.rhythmx.app.ui.theme.RhythmSurfaceElevated

// ---- Shared Reusable Catalog Components ----

@Composable
fun TopAppBarHeader(
  title: String,
  accentColor: Color,
  authUser: AuthUserSnapshot?,
  isPartyActive: Boolean,
  onOpenParty: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenAuth: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .statusBarsPadding()
      .padding(horizontal = 18.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(CircleShape)
          .background(accentColor.copy(alpha = 0.18f))
          .border(1.dp, accentColor.copy(alpha = 0.5f), CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = accentColor, modifier = Modifier.size(19.dp))
      }
      Text(
        text = title,
        color = Color.White,
        fontSize = 22.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = (-0.5).sp,
      )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
      Row(
        modifier = Modifier
          .clip(CircleShape)
          .background(if (isPartyActive) accentColor.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f))
          .border(
            1.dp,
            if (isPartyActive) accentColor else Color.White.copy(alpha = 0.12f),
            CircleShape,
          )
          .clickable(onClick = onOpenParty)
          .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Icon(
          Icons.Rounded.People,
          contentDescription = "Party Sync",
          tint = if (isPartyActive) accentColor else Color.White,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = if (isPartyActive) "Live" else "Party",
          color = if (isPartyActive) accentColor else Color.White,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
        )
      }

      IconButton(
        onClick = onOpenSettings,
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .background(Color.White.copy(alpha = 0.08f)),
      ) {
        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = Color.White, modifier = Modifier.size(18.dp))
      }

      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .background(if (authUser != null) accentColor else Color.White.copy(alpha = 0.08f))
          .clickable(onClick = onOpenAuth),
        contentAlignment = Alignment.Center,
      ) {
        if (authUser != null) {
          Text(
            text = authUser.displayName.firstOrNull()?.uppercase() ?: "R",
            color = Color(0xFF0A0A0D),
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
          )
        } else {
          Icon(Icons.Rounded.Person, contentDescription = "Sign In", tint = Color.White, modifier = Modifier.size(18.dp))
        }
      }
    }
  }
}

@Composable
fun TrackSquareCard(
  song: SongDto,
  isActive: Boolean,
  accentColor: Color,
  artUrl: String?,
  onClick: () -> Unit,
) {
  Column(
    modifier = Modifier
      .width(148.dp)
      .clip(RoundedCornerShape(18.dp))
      .clickable(onClick = onClick)
      .padding(4.dp),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aspectRatio(1f)
        .clip(RoundedCornerShape(18.dp))
        .border(
          width = if (isActive) 2.dp else 0.dp,
          color = if (isActive) accentColor else Color.Transparent,
          shape = RoundedCornerShape(18.dp),
        ),
    ) {
      RhythmArtwork(
        imageUrl = artUrl,
        title = song.cleanTitle,
        accentColor = accentColor,
        modifier = Modifier.fillMaxSize(),
      )
    }
    Spacer(Modifier.height(8.dp))
    Text(
      text = song.cleanTitle,
      color = if (isActive) accentColor else Color.White,
      fontSize = 13.sp,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = song.resolvedArtist,
      color = Color.White.copy(alpha = 0.6f),
      fontSize = 11.sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun TrackRowItem(
  song: SongDto,
  isActive: Boolean,
  isPlaying: Boolean,
  isLiked: Boolean,
  likeCount: Int,
  canManage: Boolean,
  accentColor: Color,
  artUrl: String?,
  onPlay: () -> Unit,
  onToggleLike: () -> Unit,
  onEdit: (() -> Unit)? = null,
  onDelete: (() -> Unit)? = null,
) {
  var menuExpanded by remember { mutableStateOf(false) }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 14.dp, vertical = 4.dp)
      .clip(RoundedCornerShape(16.dp))
      .background(if (isActive) accentColor.copy(alpha = 0.13f) else Color.White.copy(alpha = 0.04f))
      .clickable(onClick = onPlay)
      .padding(horizontal = 10.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    RhythmArtwork(
      imageUrl = artUrl,
      title = song.cleanTitle,
      accentColor = accentColor,
      modifier = Modifier
        .size(52.dp)
        .clip(RoundedCornerShape(12.dp)),
    )

    Spacer(Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
          text = song.cleanTitle,
          color = if (isActive) accentColor else Color.White,
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (isActive && isPlaying) {
          Icon(
            Icons.Rounded.GraphicEq,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(15.dp),
          )
        }
      }
      Spacer(Modifier.height(2.dp))
      Text(
        text = buildString {
          append(song.subtitle)
          if (likeCount > 0) append(" • ♥ $likeCount")
        },
        color = Color.White.copy(alpha = 0.6f),
        fontSize = 12.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    IconButton(onClick = onToggleLike, modifier = Modifier.size(36.dp)) {
      Icon(
        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
        contentDescription = "Toggle Like",
        tint = if (isLiked) Color(0xFFFB7185) else Color.White.copy(alpha = 0.65f),
        modifier = Modifier.size(19.dp),
      )
    }

    if (canManage && (onEdit != null || onDelete != null)) {
      Box {
        IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
          Icon(Icons.Rounded.Edit, contentDescription = "Track Options", tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(17.dp))
        }
        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
          if (onEdit != null) {
            DropdownMenuItem(
              text = { Text("Edit details") },
              leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
              onClick = {
                menuExpanded = false
                onEdit()
              },
            )
          }
          if (onDelete != null) {
            DropdownMenuItem(
              text = { Text("Delete track") },
              leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
              onClick = {
                menuExpanded = false
                onDelete()
              },
            )
          }
        }
      }
    }
  }
}

// ---- Home Screen ----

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
  themeColors: DynamicThemeColors,
  resolveUrl: (String?) -> String,
  onSelectCategory: (HomeCategory) -> Unit,
  onPlaySong: (SongDto, List<SongDto>) -> Unit,
  onToggleLike: (SongDto) -> Unit,
  onEditSong: (SongDto) -> Unit,
  onDeleteSong: (SongDto) -> Unit,
  onOpenParty: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenAuth: () -> Unit,
) {
  val categorySongs = remember(songs, activeCategory) {
    when (activeCategory) {
      HomeCategory.ALL -> songs
      HomeCategory.FLIGHT -> songs.filter {
        it.mood?.contains("flight", true) == true ||
          it.mood?.contains("chill", true) == true ||
          it.mood?.contains("ambient", true) == true
      }.ifEmpty { songs }

      HomeCategory.SAD -> songs.filter {
        it.mood?.contains("sad", true) == true || it.mood?.contains("melancholy", true) == true
      }.ifEmpty { songs }

      HomeCategory.ROMANTIC -> songs.filter {
        it.mood?.contains("romantic", true) == true || it.mood?.contains("love", true) == true
      }.ifEmpty { songs }
    }
  }

  val trendingSongs = remember(songs, likeCounts) {
    songs.sortedByDescending { likeCounts[it.songKey] ?: it.likesCount }.take(10)
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(themeColors.heroTop, RhythmBackground, RhythmBackground),
        ),
      ),
    contentPadding = PaddingValues(bottom = 170.dp),
  ) {
    item(key = "home-header") {
      TopAppBarHeader(
        title = "RhythmX",
        accentColor = themeColors.accent,
        authUser = authUser,
        isPartyActive = isPartyActive,
        onOpenParty = onOpenParty,
        onOpenSettings = onOpenSettings,
        onOpenAuth = onOpenAuth,
      )
    }

    item(key = "hero-carousel") {
      HeroMoodCarousel(
        songs = categorySongs,
        activeCategory = activeCategory,
        currentSongKey = currentSongKey,
        isPlaying = isPlaying,
        accentColor = themeColors.accent,
        resolveUrl = resolveUrl,
        onSelectCategory = onSelectCategory,
        onPlaySong = onPlaySong,
      )
    }

    if (recentSongs.isNotEmpty()) {
      item(key = "recent-section") {
        Column(modifier = Modifier.padding(top = 20.dp)) {
          Text(
            text = "Jump Back In",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
          )
          LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(recentSongs.take(10), key = { "recent-${it.songKey}" }) { item ->
              TrackSquareCard(
                song = item,
                isActive = currentSongKey == item.songKey,
                accentColor = themeColors.accent,
                artUrl = resolveUrl(item.imageUrl).takeIf { it.isNotBlank() },
                onClick = { onPlaySong(item, recentSongs) },
              )
            }
          }
        }
      }
    }

    item(key = "trending-section") {
      Column(modifier = Modifier.padding(top = 18.dp)) {
        Text(
          text = "Most Loved Waves",
          color = Color.White,
          fontSize = 18.sp,
          fontWeight = FontWeight.ExtraBold,
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
        )
        LazyRow(
          contentPadding = PaddingValues(horizontal = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(trendingSongs, key = { "trend-${it.songKey}" }) { item ->
            TrackSquareCard(
              song = item,
              isActive = currentSongKey == item.songKey,
              accentColor = themeColors.accent,
              artUrl = resolveUrl(item.imageUrl).takeIf { it.isNotBlank() },
              onClick = { onPlaySong(item, trendingSongs) },
            )
          }
        }
      }
    }

    item(key = "catalog-title") {
      Text(
        text = if (activeCategory == HomeCategory.ALL) "Fresh Releases" else "${activeCategory.label} Selection",
        color = Color.White,
        fontSize = 18.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 8.dp),
      )
    }

    items(categorySongs, key = { "home-${it.songKey}" }) { song ->
      val key = song.songKey
      TrackRowItem(
        song = song,
        isActive = currentSongKey == key,
        isPlaying = isPlaying,
        isLiked = key in likedIds,
        likeCount = likeCounts[key] ?: song.likesCount,
        canManage = !currentUserId.isNullOrBlank() && song.uploadedBy == currentUserId,
        accentColor = themeColors.accent,
        artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
        onPlay = { onPlaySong(song, categorySongs) },
        onToggleLike = { onToggleLike(song) },
        onEdit = { onEditSong(song) },
        onDelete = { onDeleteSong(song) },
      )
    }
  }
}

// ---- Search Screen ----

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
) {
  var query by remember { mutableStateOf("") }
  var selectedMood by remember { mutableStateOf<String?>(null) }

  val filtered = remember(allSongs, query, selectedMood) {
    val q = query.trim().lowercase()
    allSongs.filter { s ->
      val moodMatch = selectedMood == null ||
        s.mood?.contains(selectedMood!!, true) == true ||
        s.language.contains(selectedMood!!, true)
      val textMatch = q.isBlank() ||
        s.cleanTitle.lowercase().contains(q) ||
        s.resolvedArtist.lowercase().contains(q) ||
        s.language.lowercase().contains(q) ||
        (s.mood?.lowercase()?.contains(q) == true)
      moodMatch && textMatch
    }
  }

  val browseCards = listOf("Hindi", "English", "Flight", "Sad", "Romantic", "Lo-fi", "Punjabi", "Synth")

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(RhythmBackground)
      .statusBarsPadding(),
    contentPadding = PaddingValues(bottom = 170.dp),
  ) {
    item(key = "search-header") {
      Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
        Text("Search", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text("Songs, artists, moods or languages") },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon = {
            if (query.isNotEmpty()) {
              IconButton(onClick = { query = "" }) {
                Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(20.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = themeColors.accent,
            unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
            focusedContainerColor = RhythmSurfaceElevated,
            unfocusedContainerColor = RhythmSurfaceElevated,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
          ),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    if (query.isBlank() && recentSearches.isNotEmpty()) {
      item(key = "recent-chips") {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
          Text("Recent Searches", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(8.dp))
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            recentSearches.forEach { term ->
              Row(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.08f))
                  .clickable { query = term }
                  .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(term, color = Color.White, fontSize = 13.sp)
                Icon(
                  Icons.Rounded.Clear,
                  contentDescription = "Remove",
                  tint = Color.White.copy(alpha = 0.5f),
                  modifier = Modifier
                    .size(14.dp)
                    .clickable { onRemoveSearch(term) },
                )
              }
            }
          }
        }
      }
    }

    item(key = "browse-tags") {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        browseCards.forEach { tag ->
          val active = selectedMood == tag
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(if (active) themeColors.accent else Color.White.copy(alpha = 0.08f))
              .clickable { selectedMood = if (active) null else tag }
              .padding(horizontal = 14.dp, vertical = 8.dp),
          ) {
            Text(
              text = tag,
              color = if (active) Color(0xFF0A0A0D) else Color.White,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }

    items(filtered, key = { "search-${it.songKey}" }) { song ->
      val key = song.songKey
      TrackRowItem(
        song = song,
        isActive = currentSongKey == key,
        isPlaying = isPlaying,
        isLiked = key in likedIds,
        likeCount = likeCounts[key] ?: song.likesCount,
        canManage = false,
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

// ---- Library Screen (with Native Offline Local Studio) ----

@Composable
fun LibraryScreen(
  songs: List<SongDto>,
  localSongs: List<SongDto>,
  recentSongs: List<SongDto>,
  likedIds: Set<String>,
  likeCounts: Map<String, Int>,
  activeFilter: LibraryFilter,
  currentUserId: String?,
  currentSongKey: String?,
  isPlaying: Boolean,
  themeColors: DynamicThemeColors,
  resolveUrl: (String?) -> String,
  onSelectFilter: (LibraryFilter) -> Unit,
  onImportLocalUris: (List<Uri>) -> Unit,
  onPlaySong: (SongDto, List<SongDto>) -> Unit,
  onToggleLike: (SongDto) -> Unit,
  onEditSong: (SongDto) -> Unit,
  onDeleteSong: (SongDto) -> Unit,
) {
  val picker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenMultipleDocuments(),
    onResult = onImportLocalUris,
  )

  val displayed = remember(songs, localSongs, recentSongs, likedIds, activeFilter, currentUserId) {
    when (activeFilter) {
      LibraryFilter.ALL -> (localSongs + songs).distinctBy { it.songKey }
      LibraryFilter.LIKED -> songs.filter { it.songKey in likedIds }
      LibraryFilter.UPLOADS -> songs.filter { !currentUserId.isNullOrBlank() && it.uploadedBy == currentUserId }
      LibraryFilter.RECENT -> recentSongs
      LibraryFilter.LOCAL -> localSongs
    }
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(RhythmBackground)
      .statusBarsPadding(),
    contentPadding = PaddingValues(bottom = 170.dp),
  ) {
    item(key = "lib-header") {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Your Library", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
        Row(
          modifier = Modifier
            .clip(CircleShape)
            .background(themeColors.accent)
            .clickable { picker.launch(arrayOf("audio/*")) }
            .padding(horizontal = 14.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = Color(0xFF0A0A0D), modifier = Modifier.size(16.dp))
          Text("Import Audio", color = Color(0xFF0A0A0D), fontSize = 12.sp, fontWeight = FontWeight.Black)
        }
      }
    }

    item(key = "lib-filters") {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 18.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        LibraryFilter.entries.forEach { filter ->
          val active = filter == activeFilter
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(if (active) Color.White else Color.White.copy(alpha = 0.08f))
              .clickable { onSelectFilter(filter) }
              .padding(horizontal = 14.dp, vertical = 7.dp),
          ) {
            Text(
              text = filter.label,
              color = if (active) Color(0xFF0A0A0D) else Color.White,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }

    if (displayed.isEmpty()) {
      item(key = "lib-empty") {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Icon(Icons.Rounded.Headphones, contentDescription = null, tint = themeColors.accent, modifier = Modifier.size(44.dp))
          Spacer(Modifier.height(10.dp))
          Text(
            text = if (activeFilter == LibraryFilter.LOCAL) {
              "Tap Import Audio to load MP3, FLAC, or WAV files directly from your phone."
            } else {
              "No tracks in ${activeFilter.label} yet."
            },
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 14.sp,
          )
        }
      }
    }

    items(displayed, key = { "lib-${activeFilter.id}-${it.songKey}" }) { song ->
      val key = song.songKey
      TrackRowItem(
        song = song,
        isActive = currentSongKey == key,
        isPlaying = isPlaying,
        isLiked = key in likedIds,
        likeCount = likeCounts[key] ?: song.likesCount,
        canManage = song.isLocal || (!currentUserId.isNullOrBlank() && song.uploadedBy == currentUserId),
        accentColor = themeColors.accent,
        artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
        onPlay = { onPlaySong(song, displayed) },
        onToggleLike = { onToggleLike(song) },
        onEdit = if (song.isLocal) null else ({ onEditSong(song) }),
        onDelete = { onDeleteSong(song) },
      )
    }
  }
}

// ---- Liked Collection Screen ----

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
) {
  val likedSongs = remember(songs, likedIds) {
    songs.filter { it.songKey in likedIds }
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(Color(0xFF4C0519), RhythmBackground, RhythmBackground),
        ),
      )
      .statusBarsPadding(),
    contentPadding = PaddingValues(bottom = 170.dp),
  ) {
    item(key = "liked-hero") {
      Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp)) {
        Text("Liked Songs", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(4.dp))
        Text("${likedSongs.size} favorite waves", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
        if (likedSongs.isNotEmpty()) {
          Spacer(Modifier.height(14.dp))
          Row(
            modifier = Modifier
              .clip(CircleShape)
              .background(themeColors.accent)
              .clickable { onPlaySong(likedSongs.first(), likedSongs) }
              .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color(0xFF0A0A0D))
            Text("Play All", color = Color(0xFF0A0A0D), fontWeight = FontWeight.Black, fontSize = 14.sp)
          }
        }
      }
    }

    if (likedSongs.isEmpty()) {
      item(key = "liked-empty") {
        Text(
          text = "Tap the heart on any song to save it to your Liked collection.",
          color = Color.White.copy(alpha = 0.6f),
          fontSize = 14.sp,
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 24.dp),
        )
      }
    }

    items(likedSongs, key = { "liked-${it.songKey}" }) { song ->
      val key = song.songKey
      TrackRowItem(
        song = song,
        isActive = currentSongKey == key,
        isPlaying = isPlaying,
        isLiked = true,
        likeCount = likeCounts[key] ?: song.likesCount,
        canManage = false,
        accentColor = themeColors.accent,
        artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
        onPlay = { onPlaySong(song, likedSongs) },
        onToggleLike = { onToggleLike(song) },
      )
    }
  }
}
