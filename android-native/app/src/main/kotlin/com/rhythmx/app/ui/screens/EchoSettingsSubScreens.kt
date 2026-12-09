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
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
        colors = CardDefaults.cardColors(containerColor = Color(0xD91A0B12)),
        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Edit Display Name", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = profileName,
              onValueChange = { profileName = it },
              singleLine = true,
              label = { Text("Artist / Listener Name") },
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
              colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF0A0508)),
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
            iconTint = Color(0xFFFB7185),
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
      containerColor = Color(0xFF1A0B12),
      titleContentColor = Color.White,
      textContentColor = Color.White,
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
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
        ) { Text("Delete", color = Color.White) }
      },
      dismissButton = {
        TextButton(onClick = { confirmDeleteAccount = false }) { Text("Cancel", color = Color.White) }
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
) {
  val dailyMap = audioSettings.dailyListeningSeconds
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
      colors = CardDefaults.cardColors(containerColor = accentColor.copy(alpha = 0.16f)),
      border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Your Music Vibe This Week", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("$topMood is your signature sound right now!", color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text(
          text = "Based on ${catalog.recentSongs.size} recently played & ${catalog.likedIds.size} liked tracks.",
          color = Color.White.copy(alpha = 0.68f),
          fontSize = 12.sp,
        )
      }
    }

    Card(
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = Color(0xD91A0B12)),
      border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val mins = totalSec / 60L
        val hrs = mins / 60L
        val remMins = mins % 60L
        Column {
          Text("Total listened (7 days)", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
          Text(
            text = if (hrs > 0) "${hrs}h ${remMins}m" else "${mins}m",
            color = Color.White,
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
              Text("${secs / 60}m", color = Color.White.copy(alpha = 0.55f), fontSize = 9.sp)
              Spacer(Modifier.height(4.dp))
              Box(
                modifier = Modifier
                  .width(22.dp)
                  .height((84f * ratio).dp)
                  .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                  .background(if (secs > 0L) accentColor else Color.White.copy(alpha = 0.14f)),
              )
              Spacer(Modifier.height(6.dp))
              Text(label, color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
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
            .background(Color(0xD91A0B12))
            .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
            .padding(14.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(valStr, color = accentColor, fontSize = 22.sp, fontWeight = FontWeight.Black)
          Text(label, color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
        }
      }
    }

    Card(
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = Color(0xD91A0B12)),
      border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Top Artists in Your Orbit", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        if (topArtists.isEmpty()) {
          Text("Play tracks across RhythmX to populate your Wrapped stats.", color = Color.White.copy(alpha = 0.56f), fontSize = 12.sp)
        } else {
          topArtists.forEachIndexed { idx, entry ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .clickable { vm.openArtistProfile(artistName = entry.key) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("${idx + 1}. ${entry.key}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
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
      colors = CardDefaults.cardColors(containerColor = Color(0xD91A0B12)),
      border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Default Content Language", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text("Prioritizes discovery mixes matching your language preference", color = Color.White.copy(alpha = 0.58f), fontSize = 12.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("all" to "All Languages", "hindi" to "Hindi", "english" to "English", "odia" to "Odia", "punjabi" to "Punjabi").forEach { (id, label) ->
            val selected = audioSettings.contentLanguageFilter.equals(id, true)
            FilterChip(
              selected = selected,
              onClick = { vm.setContentLanguageFilter(id) },
              label = { Text(label, fontSize = 12.sp) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = accentColor,
                selectedLabelColor = Color(0xFF0A0508),
                containerColor = Color.White.copy(alpha = 0.07f),
                labelColor = Color.White,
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
          trailingContent = { Text("4 Active", color = Color(0xFF34D399), fontSize = 11.sp, fontWeight = FontWeight.Bold) },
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
    AlertDialog(
      onDismissRequest = { confirmClearCache = false },
      containerColor = Color(0xFF1A0B12),
      titleContentColor = Color.White,
      textContentColor = Color.White,
      title = { Text("Clear Audio & Artwork Cache?") },
      text = { Text("Temporary artwork & cached metadata (${formatBytesLabel(cacheBytes)}) will be freed. Downloaded tracks remain safe.") },
      confirmButton = {
        Button(
          onClick = {
            confirmClearCache = false
            vm.clearLocalCache()
            cacheBytes = 0L
          },
          colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF0A0508)),
        ) { Text("Clear Cache", fontWeight = FontWeight.Bold) }
      },
      dismissButton = {
        TextButton(onClick = { confirmClearCache = false }) { Text("Cancel", color = Color.White) }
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
    AlertDialog(
      onDismissRequest = { confirmClearListen = false },
      containerColor = Color(0xFF1A0B12),
      titleContentColor = Color.White,
      textContentColor = Color.White,
      title = { Text("Clear Listen History?") },
      text = { Text("All recently played songs and weekly stats will be cleared.") },
      confirmButton = {
        Button(onClick = { confirmClearListen = false; vm.clearListenHistory() }, colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF0A0508))) {
          Text("Clear", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = { TextButton(onClick = { confirmClearListen = false }) { Text("Cancel", color = Color.White) } },
    )
  }

  if (confirmClearSearch) {
    AlertDialog(
      onDismissRequest = { confirmClearSearch = false },
      containerColor = Color(0xFF1A0B12),
      titleContentColor = Color.White,
      textContentColor = Color.White,
      title = { Text("Clear Search History?") },
      text = { Text("All saved search suggestions will be deleted.") },
      confirmButton = {
        Button(onClick = { confirmClearSearch = false; vm.clearSearchHistory() }, colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF0A0508))) {
          Text("Clear", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = { TextButton(onClick = { confirmClearSearch = false }) { Text("Cancel", color = Color.White) } },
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
          descriptionColor = if (BuildConfig.ALLOW_SELF_UPDATE_APK && hasUpdate) Color(0xFFFB7185) else null,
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
        colors = CardDefaults.cardColors(containerColor = Color(0xD91A0B12)),
        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("What's New (v${latestRelease.latestVersionName})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
          latestRelease.sections.forEach { sec ->
            Text(sec.title, color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            sec.items.forEach { line ->
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("•", color = accentColor, fontWeight = FontWeight.Bold)
                Text(line, color = Color.White.copy(alpha = 0.74f), fontSize = 12.sp, lineHeight = 17.sp)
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
        color = Color.White,
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
      )

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = RoundedCornerShape(8.dp), color = accentColor.copy(alpha = 0.18f)) {
          Text(
            text = "v${BuildConfig.VERSION_NAME}",
            color = accentColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
        Surface(shape = RoundedCornerShape(8.dp), color = Color.White.copy(alpha = 0.1f)) {
          Text(
            text = "4096-PT FFT + PUSHER WS",
            color = Color.White.copy(alpha = 0.78f),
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
