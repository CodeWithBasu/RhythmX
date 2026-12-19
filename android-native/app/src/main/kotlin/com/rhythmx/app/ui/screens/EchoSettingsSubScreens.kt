package com.rhythmx.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rhythmx.app.BuildConfig
import com.rhythmx.app.R
import com.rhythmx.app.data.AuthUserSnapshot
import com.rhythmx.app.data.RhythmXApi
import com.rhythmx.app.model.AppUpdateChecker
import com.rhythmx.app.model.AppUpdateMetadataDto
import com.rhythmx.app.ui.AppModalsSlice
import com.rhythmx.app.ui.AudioSettingsSlice
import com.rhythmx.app.ui.CatalogSlice
import com.rhythmx.app.ui.RhythmXViewModel
import com.rhythmx.app.ui.components.EchoScreenTopBar
import com.rhythmx.app.ui.components.EchoSettingsGroup
import com.rhythmx.app.ui.components.EchoSettingsItem
import com.rhythmx.app.ui.components.EchoSwitch
import com.rhythmx.app.ui.theme.RhythmTheme
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun folderBytes(dir: File): Long {
  if (!dir.exists()) return 0L
  return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}

private fun formatBytesLabel(bytes: Long): String {
  if (bytes < 1024L) return "$bytes B"
  val kb = bytes / 1024.0
  if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
  val mb = kb / 1024.0
  return if (mb < 1024.0) String.format(Locale.US, "%.1f MB", mb)
  else String.format(Locale.US, "%.2f GB", mb / 1024.0)
}

@Composable
internal fun EchoAccountSettingsPage(
  authUser: AuthUserSnapshot?,
  vm: RhythmXViewModel,
  accentColor: Color,
  onOpenAuth: () -> Unit,
  onOpenListenTogether: () -> Unit,
  onBack: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  val palette = RhythmTheme
  var profileName by remember(authUser?.displayName) { mutableStateOf(authUser?.displayName.orEmpty()) }
  var confirmDeleteAccount by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    EchoScreenTopBar(title = "Account", onBack = onBack)

    EchoSettingsGroup(
      title = "Account",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.Person,
          title = authUser?.displayName ?: "Sign in to RhythmX",
          description = authUser?.email ?: "Sync likes, cloud uploads & playlists across devices",
          onClick = onOpenAuth,
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.Group,
          title = "Listen Together",
          description = "Manage synced room username & join friends",
          onClick = onOpenListenTogether,
        ),
      ),
    )

    if (authUser != null) {
      Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = palette.cardContainer),
        border = BorderStroke(0.75.dp, palette.rowBorder),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Edit Display Name", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = profileName,
              onValueChange = { profileName = it },
              singleLine = true,
              label = { Text("Artist / Listener Name") },
              colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedBorderColor = accentColor,
                unfocusedBorderColor = palette.rowBorder,
                focusedLabelColor = accentColor,
                unfocusedLabelColor = palette.textMuted,
                cursorColor = accentColor,
              ),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f),
            )
            Button(
              onClick = {
                scope.launch {
                  runCatching { vm.authManager.updateProfile(profileName) }
                    .onSuccess { vm.showToast("Profile updated") }
                    .onFailure { vm.showToast(it.message ?: "Failed") }
                }
              },
              colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = palette.onAccent),
            ) { Text("Save", fontWeight = FontWeight.Bold) }
          }
        }
      }

      EchoSettingsGroup(
        title = "Danger Zone",
        accentColor = accentColor,
        items = listOf(
          EchoSettingsItem(
            icon = Icons.Rounded.DeleteForever,
            title = "Delete Account & Data",
            description = "Permanently remove uploaded tracks, cloud profile & likes",
            iconTint = palette.heart,
            onClick = { confirmDeleteAccount = true },
          ),
        ),
      )
    }

    Spacer(Modifier.height(140.dp))
  }

  if (confirmDeleteAccount) {
    AlertDialog(
      onDismissRequest = { confirmDeleteAccount = false },
      containerColor = palette.dialogSurface,
      titleContentColor = palette.textPrimary,
      textContentColor = palette.textPrimary,
      title = { Text("Delete Account Permanently?") },
      text = { Text("Your uploaded tracks, profile, and cloud likes will be permanently removed.") },
      confirmButton = {
        Button(
          onClick = {
            confirmDeleteAccount = false
            scope.launch {
              runCatching { vm.authManager.deleteAccountFromBackendAndFirebase(vm.api) }
                .onSuccess {
                  vm.refreshCatalog()
                  vm.showToast("Account deleted cleanly")
                }
                .onFailure { vm.showToast(it.message ?: "Account deletion requires recent login") }
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = palette.accentStrong, contentColor = palette.onAccent),
        ) { Text("Delete") }
      },
      dismissButton = {
        TextButton(onClick = { confirmDeleteAccount = false }) { Text("Cancel", color = palette.textPrimary) }
      },
    )
  }
}

@Composable
internal fun EchoListeningSummaryPage(
  catalog: CatalogSlice,
  audioSettings: AudioSettingsSlice,
  accentColor: Color,
  onBack: () -> Unit,
  dailyStats: Map<String, Long> = audioSettings.dailyListeningSeconds,
) {
  val palette = RhythmTheme
  val dailyMap = dailyStats.ifEmpty { audioSettings.dailyListeningSeconds }
  val totalSec = remember(dailyMap) { dailyMap.values.sum() }
  val topMood = remember(catalog.recentSongs, catalog.songs) {
    val pool = catalog.recentSongs.ifEmpty { catalog.songs }
    pool.mapNotNull { it.mood?.takeIf { m -> m.isNotBlank() } }
      .groupingBy { it }
      .eachCount()
      .maxByOrNull { it.value }
      ?.key ?: "Expressive Hits"
  }
  val dayBars = remember(dailyMap) {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val dayFmt = SimpleDateFormat("EEE", Locale.US)
    val cal = java.util.Calendar.getInstance()
    (6 downTo 0).map { back ->
      val c = (cal.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_YEAR, -back) }
      val key = fmt.format(c.time)
      dayFmt.format(c.time) to (dailyMap[key] ?: 0L)
    }
  }
  val maxDaySec = remember(dayBars) { (dayBars.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(60L) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    EchoScreenTopBar(title = "Listening summary", onBack = onBack)

    Card(
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = accentColor.copy(alpha = if (palette.isDark) 0.16f else 0.10f)),
      border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Your Music Vibe This Week", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("$topMood is your signature sound right now!", color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text(
          text = "Based on ${catalog.recentSongs.size} recently played & ${catalog.likedIds.size} liked tracks.",
          color = palette.textSecondary,
          fontSize = 12.sp,
        )
      }
    }

    Card(
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = palette.cardContainer),
      border = BorderStroke(0.75.dp, palette.rowBorder),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val mins = totalSec / 60L
        val hrs = mins / 60L
        val remMins = mins % 60L
        Column {
          Text("Total listened (7 days)", color = palette.textMuted, fontSize = 12.sp)
          Text(
            text = if (hrs > 0) "${hrs}h ${remMins}m" else "${mins}m",
            color = palette.textPrimary,
            fontSize = 30.sp,
            fontWeight = FontWeight.Black,
          )
        }

        // Expressive 7-day bar chart
        Row(
          modifier = Modifier.fillMaxWidth().height(130.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.Bottom,
        ) {
          dayBars.forEach { (label, secs) ->
            val ratio = (secs.toFloat() / maxDaySec.toFloat()).coerceIn(0.08f, 1f)
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Bottom,
              modifier = Modifier.weight(1f),
            ) {
              Text("${secs / 60}m", color = palette.textMuted, fontSize = 9.sp)
              Spacer(Modifier.height(4.dp))
              Box(
                modifier = Modifier
                  .width(22.dp)
                  .height((84f * ratio).dp)
                  .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                  .background(if (secs > 0L) accentColor else palette.wellSurface),
              )
              Spacer(Modifier.height(6.dp))
              Text(label, color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
          }
        }
      }
    }

    Spacer(Modifier.height(140.dp))
  }
}

@Composable
internal fun EchoWrappedSettingsPage(
  catalog: CatalogSlice,
  vm: RhythmXViewModel,
  accentColor: Color,
  onAccentColor: Color,
  onBack: () -> Unit,
) {
  val palette = RhythmTheme
  val pool = remember(catalog.recentSongs, catalog.songs) { catalog.recentSongs.ifEmpty { catalog.songs } }
  val topArtists = remember(pool) {
    pool.groupingBy { it.resolvedArtist }.eachCount().entries.sortedByDescending { it.value }.take(5)
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    EchoScreenTopBar(title = "RhythmX Wrapped 2026", onBack = onBack)

    Surface(
      shape = RoundedCornerShape(24.dp),
      color = Color.Transparent,
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(24.dp))
        .background(
          Brush.linearGradient(listOf(Color(0xFF312E81), Color(0xFF0E7490))),
        )
        .clickable { vm.openWrappedStory() },
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text("Launch Full Wrapped Story", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
          Text("7 interactive slides · Artist card · Receipt · 9:16 export", color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp)
        }
        Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.2f)) {
          Icon(Icons.Rounded.PlayArrow, contentDescription = "Launch Wrapped", tint = Color.White, modifier = Modifier.padding(8.dp).size(20.dp))
        }
      }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      listOf(
        "Played" to catalog.recentSongs.size.toString(),
        "Liked" to catalog.likedIds.size.toString(),
        "Offline" to catalog.downloadedSongs.size.toString(),
      ).forEach { (label, valStr) ->
        Column(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(20.dp))
            .background(palette.cardContainer)
            .border(0.75.dp, palette.rowBorder, RoundedCornerShape(20.dp))
            .padding(14.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(valStr, color = accentColor, fontSize = 22.sp, fontWeight = FontWeight.Black)
          Text(label, color = palette.textSecondary, fontSize = 11.sp)
        }
      }
    }

    Card(
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = palette.cardContainer),
      border = BorderStroke(0.75.dp, palette.rowBorder),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Top Artists in Your Orbit", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        if (topArtists.isEmpty()) {
          Text("Play tracks across RhythmX to populate your Wrapped stats.", color = palette.textMuted, fontSize = 12.sp)
        } else {
          topArtists.forEachIndexed { idx, entry ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.wellSurface)
                .clickable { vm.openArtistProfile(artistName = entry.key) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("${idx + 1}. ${entry.key}", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
              Text("${entry.value} tracks", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }

    if (pool.isNotEmpty()) {
      Button(
        onClick = {
          vm.playSong(pool.first(), pool, openExpanded = true)
          vm.collapsePlayer() // Keep player visible cleanly
          vm.expandPlayer()
        },
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor),
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Text("Replay Your #1 Track", fontWeight = FontWeight.Bold)
      }
    }

    Spacer(Modifier.height(140.dp))
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EchoContentSettingsPage(
  audioSettings: AudioSettingsSlice,
  vm: RhythmXViewModel,
  accentColor: Color,
  onBack: () -> Unit,
) {
  val palette = RhythmTheme
  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    EchoScreenTopBar(title = "Content", onBack = onBack)

    Card(
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = palette.cardContainer),
      border = BorderStroke(0.75.dp, palette.rowBorder),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Default Content Language", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text("Prioritizes discovery mixes matching your language preference", color = palette.textMuted, fontSize = 12.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("all" to "All Languages", "hindi" to "Hindi", "english" to "English", "odia" to "Odia", "punjabi" to "Punjabi").forEach { (id, label) ->
            val selected = audioSettings.contentLanguageFilter.equals(id, true)
            FilterChip(
              selected = selected,
              onClick = { vm.setContentLanguageFilter(id) },
              label = { Text(label, fontSize = 12.sp) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = accentColor,
                selectedLabelColor = palette.onAccent,
                containerColor = palette.chipContainer,
                labelColor = palette.textPrimary,
              ),
            )
          }
        }
      }
    }

    EchoSettingsGroup(
      title = "Content Filters & Lyrics",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.Block,
          title = "Hide explicit content",
          description = "Filter explicit-tagged songs from discovery and playlists",
          trailingContent = { EchoSwitch(audioSettings.hideExplicitContent, accentColor, onCheckedChange = vm::setHideExplicitContent) },
          onClick = { vm.setHideExplicitContent(!audioSettings.hideExplicitContent) },
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.Lyrics,
          title = "Lyrics Provider Stack",
          description = "LRCLIB → BetterLyrics (Apple/TTML) → YouLyPlus → Unison",
          trailingContent = {
            Text(
              "4 Active",
              color = if (palette.isDark) Color(0xFF34D399) else Color(0xFF059669),
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
            )
          },
        ),
      ),
    )

    Spacer(Modifier.height(140.dp))
  }
}

@Composable
internal fun EchoStorageSettingsPage(
  catalog: CatalogSlice,
  vm: RhythmXViewModel,
  accentColor: Color,
  onBack: () -> Unit,
) {
  val ctx = LocalContext.current
  var cacheBytes by remember { mutableLongStateOf(0L) }
  var downloadsBytes by remember { mutableLongStateOf(0L) }
  var confirmClearCache by remember { mutableStateOf(false) }

  LaunchedEffect(catalog.downloadedSongs.size) {
    withContext(Dispatchers.IO) {
      cacheBytes = folderBytes(ctx.cacheDir)
      downloadsBytes = folderBytes(File(ctx.filesDir, "rhythmx_downloads"))
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    EchoScreenTopBar(title = "Storage", onBack = onBack)

    EchoSettingsGroup(
      title = "Storage",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.DownloadDone,
          title = "Downloaded songs (${catalog.downloadedSongs.size})",
          description = formatBytesLabel(downloadsBytes) + " saved for offline playback",
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.Wifi,
          title = "Download over Wi-Fi only",
          description = "Only cache new offline tracks when connected to Wi-Fi",
          onClick = { vm.setDownloadWifiOnly(!vm.audioSettings.value.downloadWifiOnly) },
        ),
      ),
    )

    EchoSettingsGroup(
      title = "Song & Image Cache",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.Cached,
          title = "Clear song & artwork cache",
          description = "${formatBytesLabel(cacheBytes)} used in temporary caches",
          onClick = { confirmClearCache = true },
        ),
      ),
    )

    Spacer(Modifier.height(140.dp))
  }

  if (confirmClearCache) {
    val palette = RhythmTheme
    AlertDialog(
      onDismissRequest = { confirmClearCache = false },
      containerColor = palette.dialogSurface,
      titleContentColor = palette.textPrimary,
      textContentColor = palette.textPrimary,
      title = { Text("Clear Audio & Artwork Cache?") },
      text = { Text("Temporary artwork & cached metadata (${formatBytesLabel(cacheBytes)}) will be freed. Downloaded tracks remain safe.") },
      confirmButton = {
        Button(
          onClick = {
            confirmClearCache = false
            vm.clearLocalCache()
            cacheBytes = 0L
          },
          colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = palette.onAccent),
        ) { Text("Clear Cache", fontWeight = FontWeight.Bold) }
      },
      dismissButton = {
        TextButton(onClick = { confirmClearCache = false }) { Text("Cancel", color = palette.textPrimary) }
      },
    )
  }
}

@Composable
internal fun EchoBackupRestorePage(
  vm: RhythmXViewModel,
  accentColor: Color,
  onBack: () -> Unit,
) {
  val ctx = LocalContext.current
  val backupLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("application/json"),
  ) { uri ->
    if (uri != null) vm.exportBackupToUri(ctx, uri)
  }
  val restoreLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) vm.importBackupFromUri(ctx, uri)
  }
  val playlistLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) vm.importPlaylistFromUri(ctx, uri)
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    EchoScreenTopBar(title = "Backup and restore", onBack = onBack)

    EchoSettingsGroup(
      title = "Local Backup",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.Backup,
          title = "Local Backup",
          description = "Export your likes, followed artists, history, EQ & preferences to JSON",
          onClick = {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            backupLauncher.launch("RhythmX_Backup_$stamp.json")
          },
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.Restore,
          title = "Restore from local file",
          description = "Restore saved likes, artists, EQ curves & settings from backup",
          onClick = { restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
        ),
      ),
    )

    EchoSettingsGroup(
      title = "Playlist Import",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.PlaylistAdd,
          title = "Import M3U / CSV Playlist",
          description = "Auto-match tracks from M3U, M3U8, or Spotify-style CSV exports into RhythmX Flow",
          onClick = {
            playlistLauncher.launch(
              arrayOf("audio/x-mpegurl", "application/vnd.apple.mpegurl", "text/csv", "text/comma-separated-values", "text/plain", "*/*"),
            )
          },
        ),
      ),
    )

    Spacer(Modifier.height(140.dp))
  }
}

@Composable
internal fun EchoPrivacySettingsPage(
  audioSettings: AudioSettingsSlice,
  vm: RhythmXViewModel,
  accentColor: Color,
  onBack: () -> Unit,
) {
  var confirmClearListen by remember { mutableStateOf(false) }
  var confirmClearSearch by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    EchoScreenTopBar(title = "Privacy", onBack = onBack)

    EchoSettingsGroup(
      title = "Listen History",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.History,
          title = "Pause listen history",
          description = "Don't record newly played songs into Recent History",
          trailingContent = { EchoSwitch(audioSettings.pauseListenHistory, accentColor, onCheckedChange = vm::setPauseListenHistory) },
          onClick = { vm.setPauseListenHistory(!audioSettings.pauseListenHistory) },
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.DeleteSweep,
          title = "Clear listen history",
          description = "Clear recent songs & 7-day listening summary chart",
          onClick = { confirmClearListen = true },
        ),
      ),
    )

    EchoSettingsGroup(
      title = "Search History",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.SearchOff,
          title = "Pause search history",
          description = "Don't save new search queries locally",
          trailingContent = { EchoSwitch(audioSettings.pauseSearchHistory, accentColor, onCheckedChange = vm::setPauseSearchHistory) },
          onClick = { vm.setPauseSearchHistory(!audioSettings.pauseSearchHistory) },
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.ClearAll,
          title = "Clear search history",
          description = "Remove all recent search terms",
          onClick = { confirmClearSearch = true },
        ),
      ),
    )

    EchoSettingsGroup(
      title = "Misc",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.Screenshot,
          title = "Disable screenshots",
          description = "Block screen capture & preview thumbnails in Recents (FLAG_SECURE)",
          trailingContent = { EchoSwitch(audioSettings.disableScreenshots, accentColor, onCheckedChange = vm::setDisableScreenshots) },
          onClick = { vm.setDisableScreenshots(!audioSettings.disableScreenshots) },
        ),
      ),
    )

    Spacer(Modifier.height(140.dp))
  }

  if (confirmClearListen) {
    val palette = RhythmTheme
    AlertDialog(
      onDismissRequest = { confirmClearListen = false },
      containerColor = palette.dialogSurface,
      titleContentColor = palette.textPrimary,
      textContentColor = palette.textPrimary,
      title = { Text("Clear Listen History?") },
      text = { Text("All recently played songs and weekly stats will be cleared.") },
      confirmButton = {
        Button(onClick = { confirmClearListen = false; vm.clearListenHistory() }, colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = palette.onAccent)) {
          Text("Clear", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = { TextButton(onClick = { confirmClearListen = false }) { Text("Cancel", color = palette.textPrimary) } },
    )
  }

  if (confirmClearSearch) {
    val palette = RhythmTheme
    AlertDialog(
      onDismissRequest = { confirmClearSearch = false },
      containerColor = palette.dialogSurface,
      titleContentColor = palette.textPrimary,
      textContentColor = palette.textPrimary,
      title = { Text("Clear Search History?") },
      text = { Text("All saved search suggestions will be deleted.") },
      confirmButton = {
        Button(onClick = { confirmClearSearch = false; vm.clearSearchHistory() }, colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = palette.onAccent)) {
          Text("Clear", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = { TextButton(onClick = { confirmClearSearch = false }) { Text("Cancel", color = palette.textPrimary) } },
    )
  }
}

@Composable
internal fun EchoSystemUpdatePage(
  latestRelease: AppUpdateMetadataDto?,
  modals: AppModalsSlice,
  vm: RhythmXViewModel,
  accentColor: Color,
  onAccentColor: Color,
  onBack: () -> Unit,
) {
  val palette = RhythmTheme
  val hasUpdate = latestRelease != null && AppUpdateChecker.isUpdateAvailable(BuildConfig.VERSION_CODE, latestRelease)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    EchoScreenTopBar(title = "System update", onBack = onBack)

    val uriHandler = LocalUriHandler.current
    EchoSettingsGroup(
      title = "App Updates",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.Refresh,
          title = if (BuildConfig.ALLOW_SELF_UPDATE_APK && hasUpdate && latestRelease != null) {
            "Version v${latestRelease.latestVersionName} available"
          } else {
            "RhythmX v${BuildConfig.VERSION_NAME}"
          },
          description = when {
            !BuildConfig.ALLOW_SELF_UPDATE_APK -> "Managed via Google Play Store — tap to open listing"
            modals.isCheckingAppUpdate -> "Checking release server..."
            hasUpdate -> "Tap to download & install update APK"
            else -> "Tap to check for newer releases"
          },
          descriptionColor = if (BuildConfig.ALLOW_SELF_UPDATE_APK && hasUpdate) palette.heart else null,
          onClick = {
            if (!BuildConfig.ALLOW_SELF_UPDATE_APK) {
              runCatching {
                uriHandler.openUri("https://play.google.com/store/apps/details?id=${BuildConfig.APPLICATION_ID}")
              }
            } else {
              vm.checkForAppUpdate(manual = true)
            }
          },
        ),
      ),
    )

    if (latestRelease != null && latestRelease.sections.isNotEmpty()) {
      Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = palette.cardContainer),
        border = BorderStroke(0.75.dp, palette.rowBorder),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("What's New (v${latestRelease.latestVersionName})", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
          latestRelease.sections.forEach { sec ->
            Text(sec.title, color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            sec.items.forEach { line ->
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("•", color = accentColor, fontWeight = FontWeight.Bold)
                Text(line, color = palette.textSecondary, fontSize = 12.sp, lineHeight = 17.sp)
              }
            }
          }
        }
      }
    } else {
      Button(
        onClick = { vm.checkForAppUpdate(manual = true) },
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor),
        modifier = Modifier.fillMaxWidth(),
      ) { Text("Check & Load Release Notes", fontWeight = FontWeight.Bold) }
    }

    Spacer(Modifier.height(140.dp))
  }
}

@Composable
internal fun EchoAboutPage(
  accentColor: Color,
  onOpenSupport: () -> Unit,
  onBack: () -> Unit,
) {
  val palette = RhythmTheme
  var flipped by remember { mutableStateOf(false) }
  val rot by animateFloatAsState(
    targetValue = if (flipped) 180f else 0f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
    label = "aboutLogoFlip",
  )

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    EchoScreenTopBar(title = "About", onBack = onBack)

    // Echo-Music interactive AboutAppCard
    Column(
      modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier
          .size(96.dp)
          .graphicsLayer {
            rotationY = rot
            cameraDistance = 12f * density
          }
          .clip(CircleShape)
          .background(accentColor.copy(alpha = 0.16f))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { flipped = !flipped },
          ),
        contentAlignment = Alignment.Center,
      ) {
        Image(
          painter = painterResource(R.mipmap.ic_launcher_foreground),
          contentDescription = "RhythmX Logo",
          modifier = Modifier.size(84.dp),
        )
      }

      Text(
        text = if (rot <= 90f) "RhythmX" else "Built by Basudev",
        color = palette.textPrimary,
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
      )

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = RoundedCornerShape(8.dp), color = accentColor.copy(alpha = if (palette.isDark) 0.18f else 0.12f)) {
          Text(
            text = "v${BuildConfig.VERSION_NAME}",
            color = accentColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
        Surface(shape = RoundedCornerShape(8.dp), color = palette.wellSurface) {
          Text(
            text = "4096-PT FFT + PUSHER WS",
            color = palette.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }
    }

    val uriHandler = LocalUriHandler.current
    val baseWebUrl = BuildConfig.API_BASE_URL.trimEnd('/')
    EchoSettingsGroup(
      title = "Developer & Support",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.AutoMirrored.Rounded.HelpOutline,
          title = "Support Hub & Feedback",
          description = "Report bugs, request features & view help",
          onClick = onOpenSupport,
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.Language,
          title = "Official Web Player",
          description = "rhythm-x.vercel.app — Stream & Sync on iPhone/Desktop",
          onClick = { runCatching { uriHandler.openUri("$baseWebUrl/player") } },
        ),
      ),
    )

    EchoSettingsGroup(
      title = "Legal & Play Store Data Safety",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.Lyrics,
          title = "Privacy Policy",
          description = "Data collection, security & Play Data Safety summary",
          onClick = { runCatching { uriHandler.openUri("$baseWebUrl/privacy") } },
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.PlaylistAdd,
          title = "Terms & Conditions",
          description = "Acceptable use, content licensing & rules",
          onClick = { runCatching { uriHandler.openUri("$baseWebUrl/terms") } },
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.Block,
          title = "Copyright & DMCA Takedown",
          description = "Submit copyright ownership claims or content reports",
          onClick = { runCatching { uriHandler.openUri("$baseWebUrl/dmca") } },
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.DeleteForever,
          title = "Account & Data Deletion",
          description = "Permanently remove Firebase account & cloud data",
          onClick = { runCatching { uriHandler.openUri("$baseWebUrl/account-deletion") } },
        ),
      ),
    )

    Spacer(Modifier.height(140.dp))
  }
}

private data class UptimeServiceRow(
  val name: String,
  val endpoint: String,
  val ok: Boolean?,
  val latencyMs: Long,
)

/**
 * Echo-Music-inspired live telemetry & service health monitor.
 */
@Composable
internal fun EchoUptimePage(
  accentColor: Color,
  onAccentColor: Color,
  onBack: () -> Unit,
) {
  val palette = RhythmTheme
  val baseUrl = remember { BuildConfig.API_BASE_URL.trimEnd('/') }
  var checkRun by remember { mutableIntStateOf(0) }
  var isChecking by remember { mutableStateOf(true) }
  var rows by remember {
    mutableStateOf(
      listOf(
        UptimeServiceRow("RhythmX Discovery & Stream Engine", "$baseUrl/api/discover?category=trending&limit=1", null, 0L),
        UptimeServiceRow("Synced Lyrics Stack (LRCLIB / TTML)", "https://lrclib.net/api/get?track_name=Blinding+Lights&artist_name=The+Weeknd", null, 0L),
        UptimeServiceRow("Official Web Player & Deep-Link Host", "$baseUrl/player", null, 0L),
      ),
    )
  }

  LaunchedEffect(checkRun) {
    isChecking = true
    val targets = listOf(
      "RhythmX Discovery & Stream Engine" to "$baseUrl/api/discover?category=trending&limit=1",
      "Synced Lyrics Stack (LRCLIB / TTML)" to "https://lrclib.net/api/get?track_name=Blinding+Lights&artist_name=The+Weeknd",
      "Official Web Player & Deep-Link Host" to "$baseUrl/player",
    )
    rows = kotlinx.coroutines.coroutineScope {
      targets.map { (title, url) ->
        async(Dispatchers.IO) {
          val (ok, ms) = RhythmXApi.pingServiceUptime(url)
          UptimeServiceRow(title, url, ok, ms)
        }
      }.awaitAll()
    }
    isChecking = false
  }

  val okColor = if (palette.isDark) Color(0xFF34D399) else Color(0xFF059669)
  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    EchoScreenTopBar(title = "Service uptime", onBack = onBack)

    Card(
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = palette.cardContainer),
      border = BorderStroke(0.75.dp, palette.rowBorder),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Speed, contentDescription = null, tint = accentColor)
            Text("Live Node Telemetry", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
          }
          if (isChecking) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accentColor)
          }
        }

        rows.forEach { row ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(palette.wellSurface)
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = when (row.ok) {
                true -> Icons.Rounded.CheckCircle
                false -> Icons.Rounded.ErrorOutline
                null -> Icons.Rounded.Wifi
              },
              contentDescription = null,
              tint = when (row.ok) {
                true -> okColor
                false -> palette.heart
                null -> palette.textMuted
              },
              modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(row.name, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
              Text(
                row.endpoint.removePrefix("https://"),
                color = palette.textMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = when (row.ok) {
                true -> okColor.copy(alpha = 0.14f)
                false -> palette.heart.copy(alpha = 0.14f)
                null -> palette.chipContainer
              },
            ) {
              Text(
                text = when (row.ok) {
                  true -> "${row.latencyMs} ms"
                  false -> "Offline"
                  null -> "Checking"
                },
                color = when (row.ok) {
                  true -> okColor
                  false -> palette.heart
                  null -> palette.textMuted
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
        }
      }
    }

    Button(
      onClick = { if (!isChecking) checkRun += 1 },
      shape = CircleShape,
      colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor),
      modifier = Modifier.fillMaxWidth().height(48.dp),
    ) {
      Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(8.dp))
      Text("Run Live Health Check", fontWeight = FontWeight.Bold)
    }

    Spacer(Modifier.height(140.dp))
  }
}
