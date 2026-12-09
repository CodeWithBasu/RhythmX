package com.rhythmx.app.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.rhythmx.app.model.ArtistAlbumDto
import com.rhythmx.app.model.DynamicPaletteMode
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.model.formatCompactCount
import com.rhythmx.app.ui.ArtistSlice
import com.rhythmx.app.ui.components.PulsingEqBars
import com.rhythmx.app.ui.components.RhythmArtwork
import com.rhythmx.app.ui.theme.DynamicThemeColors
import com.rhythmx.app.ui.theme.deriveSeededRgb
import com.rhythmx.app.ui.theme.extractArtworkPalette
import com.rhythmx.app.ui.theme.generateDynamicThemeColors

/**
 * Full-bleed Artist Profile screen styled after Echo-Music / uploaded reference (`Jennie` layout):
 * - Portrait-extracted shadow & atmospheric backdrop (unique per searched artist)
 * - Circular back & share buttons over full-bleed artwork fade
 * - Bold overlaid artist title + subscriber & listener stats
 * - Centered 3-circle action cluster: Play All / Radio | Larger Accent Shuffle | Follow
 * - Artist Bio & Details card -> Latest Releases -> Popular (+ More) -> Albums & Singles -> All Songs
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistProfileScreen(
  artistState: ArtistSlice,
  followedArtists: Set<String>,
  likedIds: Set<String>,
  currentSongKey: String?,
  isPlaying: Boolean,
  fallbackTheme: DynamicThemeColors,
  resolveUrl: (String?) -> String,
  onBack: () -> Unit,
  onToggleFollow: (String) -> Unit,
  onPlaySong: (SongDto, List<SongDto>) -> Unit,
  onPlayAll: (Boolean) -> Unit,
  onToggleLike: (SongDto) -> Unit,
  onAddToQueue: (SongDto) -> Unit,
  onOpenAlbum: (ArtistAlbumDto) -> Unit,
  onCloseAlbum: () -> Unit,
  onLoadMoreSongs: () -> Unit,
) {
  val ctx = LocalContext.current
  val profile = artistState.profile
  val displayName = profile?.name?.takeIf { it.isNotBlank() } ?: artistState.artistName.ifBlank { "Artist" }
  val portraitUrl = remember(profile?.imageUrl, artistState.avatarHint, artistState.allSongs) {
    resolveUrl(
      profile?.imageUrl?.takeIf { it.isNotBlank() }
        ?: artistState.avatarHint?.takeIf { it.isNotBlank() }
        ?: artistState.allSongs.firstOrNull { !it.imageUrl.isNullOrBlank() }?.imageUrl,
    ).takeIf { it.isNotBlank() }
  }

  var rawArtistTheme by remember(displayName) {
    val seeded = deriveSeededRgb(displayName)
    mutableStateOf(generateDynamicThemeColors(seeded, DynamicPaletteMode.EXPRESSIVE, listOf(seeded)))
  }

  LaunchedEffect(portraitUrl, displayName) {
    val palette = extractArtworkPalette(ctx, portraitUrl, displayName)
    val primary = palette.firstOrNull() ?: deriveSeededRgb(displayName)
    rawArtistTheme = generateDynamicThemeColors(primary, DynamicPaletteMode.EXPRESSIVE, palette)
  }

  val accent by animateColorAsState(rawArtistTheme.accent, tween(450), label = "artistAccent")
  val heroTop by animateColorAsState(rawArtistTheme.heroTop, tween(450), label = "artistHeroTop")
  val heroMid by animateColorAsState(rawArtistTheme.heroMid, tween(450), label = "artistHeroMid")
  val heroBottom by animateColorAsState(rawArtistTheme.heroBottom, tween(450), label = "artistHeroBot")
  val shadowCol by animateColorAsState(rawArtistTheme.shadowColor, tween(450), label = "artistShadow")

  val isFollowed = remember(displayName, followedArtists) {
    followedArtists.any { it.equals(displayName, ignoreCase = true) }
  }
  var showAllPopular by rememberSaveable(displayName) { mutableStateOf(false) }
  var bioExpanded by rememberSaveable(displayName) { mutableStateOf(false) }

  val popularSongs = remember(artistState.allSongs, showAllPopular) {
    if (showAllPopular) artistState.allSongs.take(15) else artistState.allSongs.take(5)
  }
  val combinedReleases = remember(profile?.topAlbums, profile?.singles) {
    ((profile?.topAlbums ?: emptyList()) + (profile?.singles ?: emptyList())).distinctBy { it.id.ifBlank { it.title } }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(heroBottom),
  ) {
    // Portrait-derived atmospheric radial & vertical glow backdrop matching shadow reference
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawRect(
        brush = Brush.verticalGradient(
          colors = listOf(heroTop.copy(alpha = 0.85f), heroMid.copy(alpha = 0.65f), heroBottom),
        ),
      )
      drawRect(
        brush = Brush.radialGradient(
          colors = listOf(shadowCol.copy(alpha = 0.34f), Color.Transparent),
          center = Offset(size.width * 0.5f, size.height * 0.28f),
          radius = size.width * 0.92f,
        ),
      )
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(bottom = 176.dp),
    ) {
      // Full-bleed Artist Portrait Hero with Shadow Fade + Back/Share + Title & Stats
      item(key = "artist-hero") {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(418.dp),
        ) {
          if (!portraitUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
              model = ImageRequest.Builder(ctx)
                .data(portraitUrl)
                .crossfade(true)
                .build(),
              contentDescription = displayName,
              contentScale = ContentScale.Crop,
              alignment = Alignment.TopCenter,
              modifier = Modifier.fillMaxSize(),
              loading = {
                Box(
                  modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(heroTop, heroMid, heroBottom))),
                )
              },
              error = {
                Box(
                  modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(heroTop, heroMid, heroBottom))),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White.copy(alpha = 0.35f), modifier = Modifier.size(96.dp))
                }
              },
            )
          } else {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(heroTop, heroMid, heroBottom))),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White.copy(alpha = 0.35f), modifier = Modifier.size(96.dp))
            }
          }

          // Top status-bar scrim for clean visibility of back/share buttons
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(120.dp)
              .background(
                Brush.verticalGradient(
                  listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
                ),
              ),
          )

          // Deep atmospheric shadow fade into artist backdrop
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(
                Brush.verticalGradient(
                  colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.38f to heroMid.copy(alpha = 0.16f),
                    0.68f to heroMid.copy(alpha = 0.72f),
                    0.88f to heroBottom.copy(alpha = 0.94f),
                    1.0f to heroBottom,
                  ),
                ),
              ),
          )

          // Floating Back + Share circular buttons
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .statusBarsPadding()
              .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.85f))
                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                .clickable(onClick = onBack),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "Back",
                tint = Color.White,
                modifier = Modifier.size(26.dp),
              )
            }

            Box(
              modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.42f))
                .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                .clickable {
                  val url = profile?.shareUrl?.takeIf { it.isNotBlank() }
                    ?: "https://rhythm-x.vercel.app"
                  val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Listen to $displayName on RhythmX!\n$url")
                  }
                  runCatching { ctx.startActivity(Intent.createChooser(intent, "Share $displayName")) }
                },
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.Share, contentDescription = "Share artist", tint = Color.White, modifier = Modifier.size(19.dp))
            }
          }

          // Overlaid Artist Name + Subscriber / Listener Stats
          Column(
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .fillMaxWidth()
              .padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            if (profile?.isVerified == true) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                  .clip(CircleShape)
                  .background(accent.copy(alpha = 0.22f))
                  .border(0.75.dp, accent.copy(alpha = 0.45f), CircleShape)
                  .padding(horizontal = 10.dp, vertical = 3.dp),
              ) {
                Icon(Icons.Rounded.Verified, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                Text("VERIFIED ARTIST", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
              }
              Spacer(Modifier.height(6.dp))
            }

            Text(
              text = displayName,
              color = Color.White,
              fontSize = 34.sp,
              fontWeight = FontWeight.Black,
              textAlign = TextAlign.Center,
              lineHeight = 38.sp,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              style = TextStyle(
                shadow = Shadow(
                  color = accent.copy(alpha = 0.55f),
                  offset = Offset(0f, 3f),
                  blurRadius = 18f,
                ),
              ),
            )

            Spacer(Modifier.height(6.dp))

            val statLine = buildList {
              val followers = formatCompactCount(profile?.followerCount)
              if (followers.isNotBlank()) add("$followers followers")
              val listeners = formatCompactCount(profile?.monthlyListeners)
              if (listeners.isNotBlank()) add("$listeners listeners")
              val tracksLoaded = artistState.allSongs.size
              if (isEmpty() && tracksLoaded > 0) add("$tracksLoaded songs ready")
              val langs = profile?.availableLanguages?.take(2).orEmpty()
              if (isEmpty() && langs.isNotEmpty()) add(langs.joinToString(" • "))
            }.joinToString(" · ")

            if (statLine.isNotBlank()) {
              Text(
                text = statLine,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      }

      // Centered 3-Circle Action Cluster (Radio Play | Larger Accent Shuffle | Follow)
      item(key = "artist-actions") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 18.dp),
          horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // Radio / Play All
          Box(
            modifier = Modifier
              .size(52.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.08f))
              .border(1.25.dp, accent.copy(alpha = 0.45f), CircleShape)
              .clickable { onPlayAll(false) },
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Rounded.Podcasts, contentDescription = "Artist Radio", tint = accent, modifier = Modifier.size(23.dp))
          }

          // Larger Centered Shuffle Play
          Box(
            modifier = Modifier
              .size(66.dp)
              .clip(CircleShape)
              .background(accent)
              .border(1.5.dp, Color.White.copy(alpha = 0.25f), CircleShape)
              .clickable { onPlayAll(true) },
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle Artist", tint = rawArtistTheme.onAccent, modifier = Modifier.size(28.dp))
          }

          // Follow / Following toggle
          Box(
            modifier = Modifier
              .size(52.dp)
              .clip(CircleShape)
              .background(if (isFollowed) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f))
              .border(1.25.dp, if (isFollowed) accent else Color.White.copy(alpha = 0.24f), CircleShape)
              .clickable { onToggleFollow(displayName) },
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (isFollowed) Icons.Rounded.Check else Icons.Rounded.PersonAddAlt1,
              contentDescription = if (isFollowed) "Following" else "Follow Artist",
              tint = if (isFollowed) accent else Color.White.copy(alpha = 0.9f),
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }

      if (artistState.isLoading && artistState.allSongs.isEmpty()) {
        item(key = "artist-loading") {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp, color = accent)
            Spacer(Modifier.width(12.dp))
            Text("Loading $displayName's discography...", color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp)
          }
        }
      }

      // Artist Details / Bio Card
      val bioText = profile?.bio?.trim().orEmpty()
      val dobText = profile?.dob?.trim().orEmpty()
      val langSummary = profile?.availableLanguages?.take(4)?.joinToString(" • ").orEmpty()
      if (bioText.isNotBlank() || dobText.isNotBlank() || langSummary.isNotBlank()) {
        item(key = "artist-details") {
          Card(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 6.dp)
              .clickable { bioExpanded = !bioExpanded },
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.06f)),
            border = BorderStroke(0.75.dp, accent.copy(alpha = 0.24f)),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Artist Details", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                if (langSummary.isNotBlank()) {
                  Text(langSummary, color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
              }
              if (dobText.isNotBlank()) {
                Text("Born: $dobText", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
              }
              if (bioText.isNotBlank()) {
                Text(
                  text = bioText,
                  color = Color.White.copy(alpha = 0.78f),
                  fontSize = 12.sp,
                  lineHeight = 18.sp,
                  maxLines = if (bioExpanded) 20 else 3,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }

      // Latest Releases Carousel
      val latest = profile?.latestReleases.orEmpty()
      if (latest.isNotEmpty()) {
        item(key = "latest-releases-header") {
          ArtistSectionTitle(title = "Latest Releases", modifier = Modifier.padding(top = 14.dp))
        }
        item(key = "latest-releases-row") {
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            items(latest, key = { "lr-${it.id}-${it.title}" }) { album ->
              ArtistAlbumCard(album = album, accentColor = accent, onClick = { onOpenAlbum(album) })
            }
          }
        }
      }

      // Popular Section + "More" action
      if (popularSongs.isNotEmpty()) {
        item(key = "popular-header") {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Popular", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (artistState.allSongs.size > 5) {
              Text(
                text = if (showAllPopular) "Less" else "More",
                color = accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                  .clip(CircleShape)
                  .clickable { showAllPopular = !showAllPopular }
                  .padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
        }

        itemsIndexed(popularSongs, key = { idx, it -> "pop-$idx-${it.songKey}" }) { idx, song ->
          ArtistTrackRow(
            index = idx + 1,
            song = song,
            isActive = currentSongKey == song.songKey,
            isPlaying = isPlaying,
            isLiked = song.songKey in likedIds,
            accentColor = accent,
            artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
            onPlay = { onPlaySong(song, artistState.allSongs) },
            onToggleLike = { onToggleLike(song) },
            onAddToQueue = { onAddToQueue(song) },
          )
        }
      }

      // Albums & Singles
      if (combinedReleases.isNotEmpty()) {
        item(key = "albums-header") {
          ArtistSectionTitle(title = "Albums & Singles", modifier = Modifier.padding(top = 20.dp))
        }
        item(key = "albums-row") {
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            items(combinedReleases, key = { "alb-${it.id}-${it.title}" }) { album ->
              ArtistAlbumCard(album = album, accentColor = accent, onClick = { onOpenAlbum(album) })
            }
          }
        }
      }

      // Complete Catalog / All Songs
      if (artistState.allSongs.isNotEmpty()) {
        item(key = "all-songs-header") {
          ArtistSectionTitle(
            title = "All Songs (${artistState.allSongs.size})",
            modifier = Modifier.padding(top = 22.dp),
          )
        }

        itemsIndexed(artistState.allSongs, key = { idx, it -> "all-$idx-${it.songKey}" }) { idx, song ->
          ArtistTrackRow(
            index = idx + 1,
            song = song,
            isActive = currentSongKey == song.songKey,
            isPlaying = isPlaying,
            isLiked = song.songKey in likedIds,
            accentColor = accent,
            artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
            onPlay = { onPlaySong(song, artistState.allSongs) },
            onToggleLike = { onToggleLike(song) },
            onAddToQueue = { onAddToQueue(song) },
          )
        }

        if (profile?.hasMoreSongs == true) {
          item(key = "load-more-songs") {
            Box(
              modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
              contentAlignment = Alignment.Center,
            ) {
              OutlinedButton(
                onClick = onLoadMoreSongs,
                enabled = !artistState.isLoadingMore,
                shape = CircleShape,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
              ) {
                if (artistState.isLoadingMore) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                  Spacer(Modifier.width(8.dp))
                  Text("Loading more...", color = Color.White)
                } else {
                  Text("Load All More Songs", color = accent, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }
    }

    // Album / Single Tracklist Bottom Sheet
    if (artistState.selectedAlbumTitle != null) {
      ModalBottomSheet(
        onDismissRequest = onCloseAlbum,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF16080E),
        contentColor = Color.White,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            RhythmArtwork(
              imageUrl = resolveUrl(artistState.selectedAlbumArtUrl).takeIf { it.isNotBlank() },
              title = artistState.selectedAlbumTitle,
              accentColor = accent,
              modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(14.dp)),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(artistState.selectedAlbumTitle, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
              Text(displayName, color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            if (artistState.selectedAlbumSongs.isNotEmpty()) {
              Button(
                onClick = { onPlaySong(artistState.selectedAlbumSongs.first(), artistState.selectedAlbumSongs) },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = rawArtistTheme.onAccent),
                shape = CircleShape,
              ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Play", fontWeight = FontWeight.Bold)
              }
            }
          }

          if (artistState.isLoadingAlbum) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = accent)
              Spacer(Modifier.width(10.dp))
              Text("Loading tracks...", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxWidth().height(340.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              itemsIndexed(artistState.selectedAlbumSongs, key = { i, s -> "as-$i-${s.songKey}" }) { i, s ->
                ArtistTrackRow(
                  index = i + 1,
                  song = s,
                  isActive = currentSongKey == s.songKey,
                  isPlaying = isPlaying,
                  isLiked = s.songKey in likedIds,
                  accentColor = accent,
                  artUrl = resolveUrl(s.imageUrl).takeIf { it.isNotBlank() },
                  onPlay = { onPlaySong(s, artistState.selectedAlbumSongs) },
                  onToggleLike = { onToggleLike(s) },
                  onAddToQueue = { onAddToQueue(s) },
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ArtistSectionTitle(title: String, modifier: Modifier = Modifier) {
  Text(
    text = title,
    color = Color.White,
    fontSize = 20.sp,
    fontWeight = FontWeight.Bold,
    modifier = modifier.padding(horizontal = 18.dp, vertical = 8.dp),
  )
}

@Composable
private fun ArtistAlbumCard(
  album: ArtistAlbumDto,
  accentColor: Color,
  onClick: () -> Unit,
) {
  Column(
    modifier = Modifier
      .width(136.dp)
      .clip(RoundedCornerShape(16.dp))
      .background(Color.White.copy(alpha = 0.05f))
      .border(0.75.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(16.dp))
      .clickable(onClick = onClick)
      .padding(8.dp),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(120.dp)
        .clip(RoundedCornerShape(12.dp)),
    ) {
      RhythmArtwork(
        imageUrl = album.imageUrl?.takeIf { it.isNotBlank() },
        title = album.title,
        accentColor = accentColor,
        modifier = Modifier.fillMaxSize(),
      )
      if (album.year.isNotBlank()) {
        Surface(
          shape = CircleShape,
          color = Color.Black.copy(alpha = 0.72f),
          modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
        ) {
          Text(
            text = album.year,
            color = Color.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }
    }
    Spacer(Modifier.height(7.dp))
    Text(album.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    val sub = album.subtitle.ifBlank { if (album.isSingle) "Single" else "Album" }
    Text(sub, color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}

@Composable
private fun ArtistTrackRow(
  index: Int,
  song: SongDto,
  isActive: Boolean,
  isPlaying: Boolean,
  isLiked: Boolean,
  accentColor: Color,
  artUrl: String?,
  onPlay: () -> Unit,
  onToggleLike: () -> Unit,
  onAddToQueue: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 14.dp, vertical = 4.dp)
      .clip(RoundedCornerShape(16.dp))
      .background(if (isActive) accentColor.copy(alpha = 0.16f) else Color.Transparent)
      .clickable(onClick = onPlay)
      .padding(horizontal = 8.dp, vertical = 7.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    RhythmArtwork(
      imageUrl = artUrl,
      title = song.cleanTitle,
      accentColor = accentColor,
      modifier = Modifier
        .size(52.dp)
        .clip(RoundedCornerShape(12.dp)),
    )

    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = song.cleanTitle,
          color = if (isActive) accentColor else Color.White,
          fontSize = 15.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (isActive && isPlaying) {
          PulsingEqBars(color = accentColor)
        }
      }
      Spacer(Modifier.height(2.dp))
      Text(
        text = buildList {
          add(song.resolvedArtist)
          if (song.language.isNotBlank() && !song.language.equals("Unknown", true)) add(song.language)
        }.joinToString(" • "),
        color = Color.White.copy(alpha = 0.62f),
        fontSize = 12.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Icon(
      imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
      contentDescription = "Like",
      tint = if (isLiked) Color(0xFFE11D48) else Color.White.copy(alpha = 0.5f),
      modifier = Modifier
        .clip(CircleShape)
        .clickable(onClick = onToggleLike)
        .padding(6.dp)
        .size(18.dp),
    )

    Icon(
      imageVector = Icons.Rounded.Album,
      contentDescription = "Add to queue",
      tint = Color.White.copy(alpha = 0.55f),
      modifier = Modifier
        .clip(CircleShape)
        .clickable(onClick = onAddToQueue)
        .padding(6.dp)
        .size(18.dp),
    )
  }
}
