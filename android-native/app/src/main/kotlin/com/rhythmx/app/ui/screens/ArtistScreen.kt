package com.rhythmx.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size as CoilSize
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
 * Full-bleed Artist Profile screen matching reference (`Jennie` layout):
 * - Portrait-extracted shadow palette with seamless `BlendMode.DstIn` alpha dissolution mask (zero horizontal seam)
 * - Bold glowing theme-colored Artist Name shadow typography
 * - Centered 3-circle action cluster: Play All / Radio | Larger Accent Shuffle | Follow
 * - In-page Search Bar across artist's catalog + full toast-confirmed track actions (Play, Like, Download, Queue)
 * - Artist Bio & Details card -> Collaborators -> Latest Releases -> Popular (+ More) -> Albums & Singles -> All Songs
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistProfileScreen(
  artistState: ArtistSlice,
  followedArtists: Set<String>,
  likedIds: Set<String>,
  downloadingSongKeys: Map<String, Float> = emptyMap(),
  downloadedSongs: List<SongDto> = emptyList(),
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
  onDownloadSong: (SongDto) -> Unit = {},
  onOpenCoArtist: (String) -> Unit = {},
  onOpenAlbum: (ArtistAlbumDto) -> Unit,
  onCloseAlbum: () -> Unit,
  onLoadMoreSongs: () -> Unit,
  onShowToast: (String) -> Unit = {},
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

  val accent by animateColorAsState(rawArtistTheme.accent, tween(420), label = "artistAccent")
  val heroTop by animateColorAsState(rawArtistTheme.heroTop, tween(420), label = "artistHeroTop")
  val heroMid by animateColorAsState(rawArtistTheme.heroMid, tween(420), label = "artistHeroMid")
  val heroBottom by animateColorAsState(rawArtistTheme.heroBottom, tween(420), label = "artistHeroBot")
  val shadowCol by animateColorAsState(rawArtistTheme.shadowColor, tween(420), label = "artistShadow")

  // Unified obsidian-blended shadow backdrop so the dissolved portrait never meets a hard cutoff line
  val backdropTop = remember(heroMid, heroBottom) { lerp(heroMid, Color(0xFF060306), 0.70f) }
  val backdropDeep = remember(heroBottom) { lerp(heroBottom, Color(0xFF040204), 0.80f) }

  val isFollowed = remember(displayName, followedArtists) {
    followedArtists.any { it.equals(displayName, ignoreCase = true) }
  }
  val downloadedKeySet = remember(downloadedSongs) {
    downloadedSongs.flatMap { listOf(it.songKey, it.songKey.removePrefix("dl-")) }.toSet()
  }

  var showAllPopular by rememberSaveable(displayName) { mutableStateOf(false) }
  var bioExpanded by rememberSaveable(displayName) { mutableStateOf(false) }
  var artistSongQuery by rememberSaveable(displayName) { mutableStateOf("") }

  val filteredSongs = remember(artistState.allSongs, artistSongQuery) {
    val q = artistSongQuery.trim().lowercase()
    if (q.isBlank()) {
      artistState.allSongs
    } else {
      artistState.allSongs.filter { s ->
        s.cleanTitle.lowercase().contains(q) ||
          s.resolvedArtist.lowercase().contains(q) ||
          s.language.lowercase().contains(q) ||
          (s.mood?.lowercase()?.contains(q) == true)
      }
    }
  }
  val popularSongs = remember(artistState.allSongs, showAllPopular) {
    if (showAllPopular) artistState.allSongs.take(15) else artistState.allSongs.take(5)
  }
  val combinedReleases = remember(profile?.topAlbums, profile?.singles) {
    ((profile?.topAlbums ?: emptyList()) + (profile?.singles ?: emptyList())).distinctBy { it.id.ifBlank { it.title } }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(backdropDeep),
  ) {
    // Seamless smoky shadow backdrop across entire screen (no banding / hard horizontal transitions)
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawRect(
        brush = Brush.verticalGradient(
          colorStops = arrayOf(
            0.0f to backdropTop,
            0.42f to lerp(backdropTop, backdropDeep, 0.5f),
            1.0f to backdropDeep,
          ),
        ),
      )
      drawRect(
        brush = Brush.radialGradient(
          colors = listOf(shadowCol.copy(alpha = 0.28f), accent.copy(alpha = 0.08f), Color.Transparent),
          center = Offset(size.width * 0.5f, size.height * 0.30f),
          radius = size.width * 0.95f,
        ),
      )
      drawRect(
        brush = Brush.radialGradient(
          colors = listOf(heroTop.copy(alpha = 0.16f), Color.Transparent),
          center = Offset(size.width * 0.2f, size.height * 0.72f),
          radius = size.width * 0.85f,
        ),
      )
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(bottom = 176.dp),
    ) {
      // Full-bleed Artist Portrait Hero with true DstIn alpha fade + blended theme shadow title
      item(key = "artist-hero") {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(446.dp),
        ) {
          // 1. Portrait dissolved seamlessly into transparency at bottom + edges via BlendMode.DstIn
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(424.dp)
              .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
              .drawWithContent {
                drawContent()
                // Vertical seamless melt into backdrop
                drawRect(
                  brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                      0.0f to Color.White.copy(alpha = 0.96f),
                      0.46f to Color.White,
                      0.70f to Color.White.copy(alpha = 0.62f),
                      0.87f to Color.White.copy(alpha = 0.16f),
                      1.0f to Color.Transparent,
                    ),
                  ),
                  blendMode = BlendMode.DstIn,
                )
              },
          ) {
            if (!portraitUrl.isNullOrBlank()) {
              val heroRequest = remember(portraitUrl) {
                ImageRequest.Builder(ctx)
                  .data(portraitUrl)
                  .size(CoilSize(900, 900))
                  .crossfade(true)
                  .build()
              }
              val heroPlaceholder = remember(backdropTop) { ColorPainter(backdropTop) }
              AsyncImage(
                model = heroRequest,
                contentDescription = displayName,
                placeholder = heroPlaceholder,
                error = heroPlaceholder,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.35f), backdropTop))),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White.copy(alpha = 0.35f), modifier = Modifier.size(96.dp))
              }
            }

            // Atmospheric shadow vignette softening studio backgrounds at top + sides
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    colorStops = arrayOf(
                      0.0f to Color.Black.copy(alpha = 0.52f),
                      0.26f to Color.Transparent,
                      0.65f to lerp(shadowCol, Color.Black, 0.55f).copy(alpha = 0.42f),
                      1.0f to Color.Black.copy(alpha = 0.72f),
                    ),
                  ),
                ),
            )
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(
                  Brush.horizontalGradient(
                    colorStops = arrayOf(
                      0.0f to backdropTop.copy(alpha = 0.58f),
                      0.18f to Color.Transparent,
                      0.82f to Color.Transparent,
                      1.0f to backdropTop.copy(alpha = 0.58f),
                    ),
                  ),
                ),
            )
          }

          // 2. Floating Back + Share circular buttons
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
                .background(accent.copy(alpha = 0.88f))
                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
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
                .background(Color.Black.copy(alpha = 0.44f))
                .border(1.dp, accent.copy(alpha = 0.32f), CircleShape)
                .clickable {
                  val url = profile?.shareUrl?.takeIf { it.isNotBlank() } ?: "https://rhythm-x.vercel.app"
                  val clip = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                  clip?.setPrimaryClip(ClipData.newPlainText("Artist", "$displayName • $url"))
                  val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Listen to $displayName on RhythmX!\n$url")
                  }
                  runCatching { ctx.startActivity(Intent.createChooser(intent, "Share $displayName")) }
                  onShowToast("Artist link copied & ready to share!")
                },
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.Share, contentDescription = "Share artist", tint = Color.White, modifier = Modifier.size(19.dp))
            }
          }

          // 3. Soft theme glow aura + Bold Blended-Shadow Artist Title + Verified & Stats
          Column(
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .fillMaxWidth()
              .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            if (profile?.isVerified == true) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                  .clip(CircleShape)
                  .background(accent.copy(alpha = 0.22f))
                  .border(0.75.dp, accent.copy(alpha = 0.52f), CircleShape)
                  .padding(horizontal = 10.dp, vertical = 3.dp),
              ) {
                Icon(Icons.Rounded.Verified, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                Text("VERIFIED ARTIST", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
              }
              Spacer(Modifier.height(6.dp))
            }

            Box(contentAlignment = Alignment.Center) {
              // Theme-colored shadow bloom halo directly behind the bold artist title
              Box(
                modifier = Modifier
                  .fillMaxWidth(0.84f)
                  .height(48.dp)
                  .background(
                    Brush.radialGradient(
                      colors = listOf(accent.copy(alpha = 0.36f), shadowCol.copy(alpha = 0.18f), Color.Transparent),
                    ),
                  ),
              )

              val titleBrush = remember(accent, shadowCol) {
                Brush.verticalGradient(
                  colors = listOf(
                    Color.White,
                    lerp(Color.White, accent, 0.34f),
                    lerp(accent, Color.White, 0.48f),
                  ),
                )
              }
              Text(
                text = displayName,
                fontSize = 37.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                lineHeight = 41.sp,
                letterSpacing = (-0.8).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                  brush = titleBrush,
                  shadow = Shadow(
                    color = accent.copy(alpha = 0.92f),
                    offset = Offset(0f, 5f),
                    blurRadius = 30f,
                  ),
                ),
              )
            }

            Spacer(Modifier.height(6.dp))

            val statLine = buildList {
              val followers = formatCompactCount(profile?.followerCount)
              if (followers.isNotBlank() && followers != "0") add("$followers followers")
              val listeners = formatCompactCount(profile?.monthlyListeners)
              if (listeners.isNotBlank() && listeners != "0") add("$listeners listeners")
              val tracksLoaded = artistState.allSongs.size
              if (isEmpty() && tracksLoaded > 0) add("$tracksLoaded songs ready")
              val langs = profile?.availableLanguages?.take(2).orEmpty()
              if (isEmpty() && langs.isNotEmpty()) add(langs.joinToString(" • "))
            }.joinToString(" · ")

            if (statLine.isNotBlank()) {
              Text(
                text = statLine,
                color = Color.White.copy(alpha = 0.80f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      }

      // Centered 3-Circle Action Cluster (Radio Play | Larger Accent Shuffle | Follow / Save)
      item(key = "artist-actions") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 18.dp),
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

          // Follow / Save Artist toggle (boosts saved artist first on Home feed + toast!)
          Box(
            modifier = Modifier
              .size(52.dp)
              .clip(CircleShape)
              .background(if (isFollowed) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f))
              .border(1.25.dp, if (isFollowed) accent else Color.White.copy(alpha = 0.24f), CircleShape)
              .clickable { onToggleFollow(displayName) },
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (isFollowed) Icons.Rounded.Check else Icons.Rounded.PersonAddAlt1,
              contentDescription = if (isFollowed) "Saved Artist" else "Save Artist",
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

      // Multi-Artist Collaborator Quick Switcher (when opened from duet / film credit)
      if (artistState.coArtists.size > 1) {
        item(key = "co-artists-row") {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Artists:", color = Color.White.copy(alpha = 0.56f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            artistState.coArtists.forEach { coName ->
              val currentMatch = coName.equals(displayName, ignoreCase = true)
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(if (currentMatch) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f))
                  .border(1.dp, if (currentMatch) accent else Color.White.copy(alpha = 0.16f), CircleShape)
                  .clickable(enabled = !currentMatch) { onOpenCoArtist(coName) }
                  .padding(horizontal = 12.dp, vertical = 6.dp),
              ) {
                Text(
                  text = coName,
                  color = if (currentMatch) Color.White else Color.White.copy(alpha = 0.86f),
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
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

      // In-Page Search Bar inside Artist's Songs
      if (artistState.allSongs.isNotEmpty()) {
        item(key = "artist-song-search") {
          OutlinedTextField(
            value = artistSongQuery,
            onValueChange = { artistSongQuery = it },
            placeholder = {
              Text(
                "Search in $displayName's songs...",
                color = Color.White.copy(alpha = 0.54f),
                fontSize = 13.sp,
              )
            },
            leadingIcon = {
              Icon(Icons.Rounded.Search, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            },
            trailingIcon = {
              if (artistSongQuery.isNotEmpty()) {
                IconButton(onClick = { artistSongQuery = "" }) {
                  Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                }
              }
            },
            singleLine = true,
            shape = CircleShape,
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = accent,
              unfocusedBorderColor = accent.copy(alpha = 0.28f),
              focusedContainerColor = Color.White.copy(alpha = 0.08f),
              unfocusedContainerColor = Color.White.copy(alpha = 0.05f),
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
              cursorColor = accent,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 10.dp),
          )
        }
      }

      // When user is filtering songs via the Artist search bar, highlight matching tracks cleanly at top
      if (artistSongQuery.isNotBlank()) {
        item(key = "artist-filtered-header") {
          ArtistSectionTitle(
            title = "Matching Songs (${filteredSongs.size})",
            modifier = Modifier.padding(top = 6.dp),
          )
        }

        if (filteredSongs.isEmpty()) {
          item(key = "artist-filtered-empty") {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = "No loaded songs matched \"$artistSongQuery\".",
                color = Color.White.copy(alpha = 0.68f),
                fontSize = 13.sp,
              )
              if (profile?.hasMoreSongs == true) {
                OutlinedButton(
                  onClick = onLoadMoreSongs,
                  shape = CircleShape,
                  border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                ) {
                  Text("Load More $displayName Songs", color = accent, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        } else {
          itemsIndexed(filteredSongs, key = { idx, it -> "flt-$idx-${it.songKey}" }, contentType = { _, _ -> "artist-song" }) { idx, song ->
            val rawKey = song.songKey.removePrefix("dl-")
            ArtistTrackRow(
              index = idx + 1,
              song = song,
              isActive = currentSongKey == song.songKey,
              isPlaying = isPlaying,
              isLiked = song.songKey in likedIds,
              isDownloaded = song.songKey in downloadedKeySet || rawKey in downloadedKeySet,
              downloadProgress = downloadingSongKeys[rawKey],
              accentColor = accent,
              artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
              onPlay = { onPlaySong(song, filteredSongs) },
              onToggleLike = { onToggleLike(song) },
              onDownload = { onDownloadSong(song) },
              onAddToQueue = { onAddToQueue(song) },
            )
          }
        }
      } else {
        // Latest Releases Carousel
        val latest = profile?.latestReleases.orEmpty()
        if (latest.isNotEmpty()) {
          item(key = "latest-releases-header") {
            ArtistSectionTitle(title = "Latest Releases", modifier = Modifier.padding(top = 10.dp))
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

          itemsIndexed(popularSongs, key = { idx, it -> "pop-$idx-${it.songKey}" }, contentType = { _, _ -> "artist-song" }) { idx, song ->
            val rawKey = song.songKey.removePrefix("dl-")
            ArtistTrackRow(
              index = idx + 1,
              song = song,
              isActive = currentSongKey == song.songKey,
              isPlaying = isPlaying,
              isLiked = song.songKey in likedIds,
              isDownloaded = song.songKey in downloadedKeySet || rawKey in downloadedKeySet,
              downloadProgress = downloadingSongKeys[rawKey],
              accentColor = accent,
              artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
              onPlay = { onPlaySong(song, artistState.allSongs) },
              onToggleLike = { onToggleLike(song) },
              onDownload = { onDownloadSong(song) },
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

          itemsIndexed(artistState.allSongs, key = { idx, it -> "all-$idx-${it.songKey}" }, contentType = { _, _ -> "artist-song" }) { idx, song ->
            val rawKey = song.songKey.removePrefix("dl-")
            ArtistTrackRow(
              index = idx + 1,
              song = song,
              isActive = currentSongKey == song.songKey,
              isPlaying = isPlaying,
              isLiked = song.songKey in likedIds,
              isDownloaded = song.songKey in downloadedKeySet || rawKey in downloadedKeySet,
              downloadProgress = downloadingSongKeys[rawKey],
              accentColor = accent,
              artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
              onPlay = { onPlaySong(song, artistState.allSongs) },
              onToggleLike = { onToggleLike(song) },
              onDownload = { onDownloadSong(song) },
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
                onClick = {
                  onPlaySong(artistState.selectedAlbumSongs.first(), artistState.selectedAlbumSongs)
                  onShowToast("Playing ${artistState.selectedAlbumTitle}")
                },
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
                val rawKey = s.songKey.removePrefix("dl-")
                ArtistTrackRow(
                  index = i + 1,
                  song = s,
                  isActive = currentSongKey == s.songKey,
                  isPlaying = isPlaying,
                  isLiked = s.songKey in likedIds,
                  isDownloaded = s.songKey in downloadedKeySet || rawKey in downloadedKeySet,
                  downloadProgress = downloadingSongKeys[rawKey],
                  accentColor = accent,
                  artUrl = resolveUrl(s.imageUrl).takeIf { it.isNotBlank() },
                  onPlay = { onPlaySong(s, artistState.selectedAlbumSongs) },
                  onToggleLike = { onToggleLike(s) },
                  onDownload = { onDownloadSong(s) },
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
        decodeSizePx = 380,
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
  isDownloaded: Boolean,
  downloadProgress: Float?,
  accentColor: Color,
  artUrl: String?,
  onPlay: () -> Unit,
  onToggleLike: () -> Unit,
  onDownload: () -> Unit,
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
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    RhythmArtwork(
      imageUrl = artUrl,
      title = song.cleanTitle,
      accentColor = accentColor,
      decodeSizePx = 200,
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
      tint = if (isLiked) Color(0xFFE11D48) else Color.White.copy(alpha = 0.55f),
      modifier = Modifier
        .clip(CircleShape)
        .clickable(onClick = onToggleLike)
        .padding(5.dp)
        .size(18.dp),
    )

    when {
      downloadProgress != null -> Box(modifier = Modifier.padding(5.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
          progress = { downloadProgress.coerceIn(0.05f, 1f) },
          modifier = Modifier.size(17.dp),
          strokeWidth = 2.dp,
          color = accentColor,
        )
      }
      isDownloaded -> Icon(
        imageVector = Icons.Rounded.Check,
        contentDescription = "Downloaded",
        tint = Color(0xFF34D399),
        modifier = Modifier
          .clip(CircleShape)
          .clickable(onClick = onDownload)
          .padding(5.dp)
          .size(18.dp),
      )
      else -> Icon(
        imageVector = Icons.Rounded.Download,
        contentDescription = "Download",
        tint = Color.White.copy(alpha = 0.55f),
        modifier = Modifier
          .clip(CircleShape)
          .clickable(onClick = onDownload)
          .padding(5.dp)
          .size(18.dp),
      )
    }

    Icon(
      imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
      contentDescription = "Add to queue",
      tint = Color.White.copy(alpha = 0.55f),
      modifier = Modifier
        .clip(CircleShape)
        .clickable(onClick = onAddToQueue)
        .padding(5.dp)
        .size(18.dp),
    )
  }
}
