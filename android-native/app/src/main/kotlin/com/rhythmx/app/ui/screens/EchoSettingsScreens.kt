package com.rhythmx.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwipeVertical
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rhythmx.app.audio.ProgenitorReverbPreset
import com.rhythmx.app.audio.RhythmEqPresets
import com.rhythmx.app.data.AuthUserSnapshot
import com.rhythmx.app.data.StreamingQuality
import com.rhythmx.app.model.AppTab
import com.rhythmx.app.model.AppUpdateChecker
import com.rhythmx.app.model.AppUpdateMetadataDto
import com.rhythmx.app.model.DynamicPaletteMode
import com.rhythmx.app.model.HomeCategory
import com.rhythmx.app.model.VisualizerTheme
import com.rhythmx.app.model.categorizeSongs
import com.rhythmx.app.notifications.RhythmNotifications
import com.rhythmx.app.ui.AppModalsSlice
import com.rhythmx.app.ui.AudioSettingsSlice
import com.rhythmx.app.ui.CatalogSlice
import com.rhythmx.app.ui.PlaybackSlice
import com.rhythmx.app.ui.RhythmXViewModel
import com.rhythmx.app.ui.components.EchoScreenTopBar
import com.rhythmx.app.ui.components.EchoSettingsGroup
import com.rhythmx.app.ui.components.EchoSettingsItem
import com.rhythmx.app.ui.components.EchoSwitch
import com.rhythmx.app.ui.theme.DynamicThemeColors
import com.rhythmx.app.ui.theme.RhythmCrimsonBackdrop
import kotlin.math.roundToInt

enum class EchoSettingsRoute(val title: String) {
  MAIN("Settings"),
  PLAYER("Player and audio"),
  EQUALIZER("RhythmX Equalizer"),
  AUDIO_LAB("Audio Lab & Signal Path"),
  EXTENSIONS("Extensions & Audio Sources"),
  MUSIC_FLOW("Music Flow"),
  ACCOUNT("Account"),
  LISTENING_SUMMARY("Listening summary"),
  WRAPPED("RhythmX Wrapped"),
  APPEARANCE("Appearance"),
  AI_ALERTS("AI & Smart Alerts"),
  CONTENT("Content"),
  STORAGE("Storage"),
  BACKUP_RESTORE("Backup and restore"),
  PRIVACY("Privacy"),
  UPDATE("System update"),
  ABOUT("About"),
}

private enum class SettingsHubCategory(val label: String) {
  ALL("All"),
  AUDIO("Audio & DSP"),
  ACCOUNT("Account & Sync"),
  PERSONALIZE("Personalize"),
  LIBRARY("Library"),
  SYSTEM("System"),
}

private data class SearchableSettingsEntry(
  val title: String,
  val description: String,
  val category: String,
  val route: EchoSettingsRoute,
)

private val SEARCHABLE_SETTINGS_INDEX = listOf(
  SearchableSettingsEntry("Audio quality", "320 kbps Ultra, Balanced, or Data Saver", "Player and audio", EchoSettingsRoute.PLAYER),
  SearchableSettingsEntry("Crossfade duration", "Smoothly blend track transitions (0–12s)", "Player and audio", EchoSettingsRoute.PLAYER),
  SearchableSettingsEntry("Audio normalization", "Balance volume differences between tracks", "Player and audio", EchoSettingsRoute.PLAYER),
  SearchableSettingsEntry("Skip silence", "Jump silently across long quiet intros/outros", "Player and audio", EchoSettingsRoute.PLAYER),
  SearchableSettingsEntry("Keep screen on", "Prevent display sleep while player is open", "Player and audio", EchoSettingsRoute.PLAYER),
  SearchableSettingsEntry("Auto-load more songs", "Continue queue with similar hits automatically", "Player and audio", EchoSettingsRoute.PLAYER),
  SearchableSettingsEntry("Pause on mute", "Pause music when volume drops to zero", "Player and audio", EchoSettingsRoute.PLAYER),
  SearchableSettingsEntry("Simple & Advanced Equalizer", "10-band curves, Bass/Mid/Treble & Dolby/Dirac presets", "RhythmX Equalizer", EchoSettingsRoute.EQUALIZER),
  SearchableSettingsEntry("Progenitor Studio Reverb", "Intimate, Studio, Concert Hall, Arena & Plate reverb", "Audio Lab", EchoSettingsRoute.AUDIO_LAB),
  SearchableSettingsEntry("Spatial 8D Orbit", "Rotate the stereo soundstage around your headphones", "Audio Lab", EchoSettingsRoute.AUDIO_LAB),
  SearchableSettingsEntry("Stereo Widener", "Expand stereo width before reverb & 8D", "Audio Lab", EchoSettingsRoute.AUDIO_LAB),
  SearchableSettingsEntry("JioSaavn & Live Catalog", "320 kbps AAC streams & infinite catalog search", "Extensions", EchoSettingsRoute.EXTENSIONS),
  SearchableSettingsEntry("Music Flow Autoplay & Lyrics", "Configure vertical swipe discovery feed", "Music Flow", EchoSettingsRoute.MUSIC_FLOW),
  SearchableSettingsEntry("Dynamic Color Palette", "Expressive, Vibrant, Aurora, Glow Mesh, Tonal & Mono", "Appearance", EchoSettingsRoute.APPEARANCE),
  SearchableSettingsEntry("Visualizer Spectrum Theme", "Neon, Synthwave, Matrix & Ocean FFT bars", "Appearance", EchoSettingsRoute.APPEARANCE),
  SearchableSettingsEntry("Auto-open Lyrics", "Automatically display synced LRC/TTML lyrics", "Appearance", EchoSettingsRoute.APPEARANCE),
  SearchableSettingsEntry("Trending & Mood Alerts", "Periodic Hindi & English hit notifications", "AI & Smart Alerts", EchoSettingsRoute.AI_ALERTS),
  SearchableSettingsEntry("App Update Notifications", "Alert when new APK updates drop", "AI & Smart Alerts", EchoSettingsRoute.AI_ALERTS),
  SearchableSettingsEntry("Default content language", "Prioritize All, Hindi, English, Odia, or Punjabi", "Content", EchoSettingsRoute.CONTENT),
  SearchableSettingsEntry("Hide explicit content", "Filter mature tags across feeds & artists", "Content", EchoSettingsRoute.CONTENT),
  SearchableSettingsEntry("Lyrics providers", "LRCLIB, BetterLyrics, YouLyPlus & Unison stack", "Content", EchoSettingsRoute.CONTENT),
  SearchableSettingsEntry("Clear cache & downloads", "Free audio, image & offline storage space", "Storage", EchoSettingsRoute.STORAGE),
  SearchableSettingsEntry("Local JSON Backup", "Export likes, history, EQ & preferences to file", "Backup and restore", EchoSettingsRoute.BACKUP_RESTORE),
  SearchableSettingsEntry("Restore backup", "Import saved RhythmX backup & M3U playlists", "Backup and restore", EchoSettingsRoute.BACKUP_RESTORE),
  SearchableSettingsEntry("Pause listen & search history", "Stop recording recently played or searches", "Privacy", EchoSettingsRoute.PRIVACY),
  SearchableSettingsEntry("Disable screenshots", "Block screen capture inside RhythmX (FLAG_SECURE)", "Privacy", EchoSettingsRoute.PRIVACY),
  SearchableSettingsEntry("Weekly Listening Summary", "Daily listening chart & dominant vibe stats", "Account", EchoSettingsRoute.LISTENING_SUMMARY),
  SearchableSettingsEntry("RhythmX Wrapped 2026", "Top artists, liked & offline milestones", "Account", EchoSettingsRoute.WRAPPED),
  SearchableSettingsEntry("Check for updates & What's New", "Install latest APK build & view changelog", "System", EchoSettingsRoute.UPDATE),
)

@Composable
fun EchoSettingsHostScreen(
  vm: RhythmXViewModel,
  catalog: CatalogSlice,
  playback: PlaybackSlice,
  audioSettings: AudioSettingsSlice,
  modals: AppModalsSlice,
  authUser: AuthUserSnapshot?,
  themeColors: DynamicThemeColors,
  latestRelease: AppUpdateMetadataDto?,
  onBackFromRoot: () -> Unit,
  onOpenAuth: () -> Unit,
  onOpenSupport: () -> Unit,
  onRequestNotificationPermission: () -> Unit,
) {
  var route by rememberSaveable { mutableStateOf(EchoSettingsRoute.MAIN) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var selectedCategory by rememberSaveable { mutableStateOf(SettingsHubCategory.ALL) }

  BackHandler(enabled = true) {
    if (route != EchoSettingsRoute.MAIN) {
      route = EchoSettingsRoute.MAIN
    } else {
      onBackFromRoot()
    }
  }

  RhythmCrimsonBackdrop {
    AnimatedContent(targetState = route, label = "echoSettingsNav") { activeRoute ->
      when (activeRoute) {
        EchoSettingsRoute.MAIN -> EchoSettingsRootPage(
          searchQuery = searchQuery,
          onSearchQueryChange = { searchQuery = it },
          selectedCategory = selectedCategory,
          onCategoryChange = { selectedCategory = it },
          isUpdateAvailable = latestRelease != null && AppUpdateChecker.isUpdateAvailable(
            com.rhythmx.app.BuildConfig.VERSION_CODE,
            latestRelease,
          ),
          accentColor = themeColors.accent,
          onNavigate = { target -> route = target },
          onOpenListenTogether = { vm.selectTab(AppTab.LISTEN_TOGETHER) },
          onBack = onBackFromRoot,
        )

        EchoSettingsRoute.PLAYER -> EchoPlayerSettingsPage(
          catalog = catalog,
          audioSettings = audioSettings,
          vm = vm,
          accentColor = themeColors.accent,
          onNavigateEqualizer = { route = EchoSettingsRoute.EQUALIZER },
          onNavigateAudioLab = { route = EchoSettingsRoute.AUDIO_LAB },
          onBack = { route = EchoSettingsRoute.MAIN },
        )

        EchoSettingsRoute.EQUALIZER -> EchoEqualizerPage(
          audioSettings = audioSettings,
          vm = vm,
          accentColor = themeColors.accent,
          onAccentColor = themeColors.onAccent,
          onBack = { route = EchoSettingsRoute.MAIN },
        )

        EchoSettingsRoute.AUDIO_LAB -> EchoAudioLabPage(
          playback = playback,
          audioSettings = audioSettings,
          vm = vm,
          accentColor = themeColors.accent,
          onOpenEqualizer = { route = EchoSettingsRoute.EQUALIZER },
          onBack = { route = EchoSettingsRoute.MAIN },
        )

        EchoSettingsRoute.EXTENSIONS -> EchoExtensionsPage(
          catalog = catalog,
          playback = playback,
          vm = vm,
          accentColor = themeColors.accent,
          onOpenListenTogether = { vm.selectTab(AppTab.LISTEN_TOGETHER) },
          onBack = { route = EchoSettingsRoute.MAIN },
        )

        EchoSettingsRoute.MUSIC_FLOW -> EchoMusicFlowSettingsPage(
          audioSettings = audioSettings,
          vm = vm,
          accentColor = themeColors.accent,
          onBack = { route = EchoSettingsRoute.MAIN },
        )

        EchoSettingsRoute.APPEARANCE -> EchoAppearancePage(
          catalog = catalog,
          vm = vm,
          accentColor = themeColors.accent,
          onAccentColor = themeColors.onAccent,
          onBack = { route = EchoSettingsRoute.MAIN },
        )

        EchoSettingsRoute.AI_ALERTS -> EchoAiAndAlertsPage(
          catalog = catalog,
          playback = playback,
          vm = vm,
          accentColor = themeColors.accent,
          onAccentColor = themeColors.onAccent,
          onRequestNotificationPermission = onRequestNotificationPermission,
          onBack = { route = EchoSettingsRoute.MAIN },
        )

        EchoSettingsRoute.ACCOUNT -> EchoAccountSettingsPage(
          authUser = authUser,
          vm = vm,
          accentColor = themeColors.accent,
          onOpenAuth = onOpenAuth,
          onOpenListenTogether = { vm.selectTab(AppTab.LISTEN_TOGETHER) },
          onBack = { route = EchoSettingsRoute.MAIN },
        )

        EchoSettingsRoute.LISTENING_SUMMARY -> EchoListeningSummaryPage(
          catalog = catalog,
          audioSettings = audioSettings,
          accentColor = themeColors.accent,
          onBack = { route = EchoSettingsRoute.MAIN },
        )

        EchoSettingsRoute.WRAPPED -> EchoWrappedSettingsPage(
          catalog = catalog,
          vm = vm,
          accentColor = themeColors.accent,
          onAccentColor = themeColors.onAccent,
          onBack = { route = EchoSettingsRoute.MAIN },
        )

        EchoSettingsRoute.CONTENT -> EchoContentSettingsPage(
          audioSettings = audioSettings,
          vm = vm,
          accentColor = themeColors.accent,
          onBack = { route = EchoSettingsRoute.MAIN },
        )

        EchoSettingsRoute.STORAGE -> EchoStorageSettingsPage(
          catalog = catalog,
          vm = vm,
          accentColor = themeColors.accent,
          onBack = { route = EchoSettingsRoute.MAIN },
        )

        EchoSettingsRoute.BACKUP_RESTORE -> EchoBackupRestorePage(
          vm = vm,
          accentColor = themeColors.accent,
          onBack = { route = EchoSettingsRoute.MAIN },
        )

        EchoSettingsRoute.PRIVACY -> EchoPrivacySettingsPage(
          audioSettings = audioSettings,
          vm = vm,
          accentColor = themeColors.accent,
          onBack = { route = EchoSettingsRoute.MAIN },
        )

        EchoSettingsRoute.UPDATE -> EchoSystemUpdatePage(
          latestRelease = latestRelease,
          modals = modals,
          vm = vm,
          accentColor = themeColors.accent,
          onAccentColor = themeColors.onAccent,
          onBack = { route = EchoSettingsRoute.MAIN },
        )

        EchoSettingsRoute.ABOUT -> EchoAboutPage(
          accentColor = themeColors.accent,
          onOpenSupport = onOpenSupport,
          onBack = { route = EchoSettingsRoute.MAIN },
        )
      }
    }
  }
}

@Composable
private fun EchoSettingsRootPage(
  searchQuery: String,
  onSearchQueryChange: (String) -> Unit,
  selectedCategory: SettingsHubCategory,
  onCategoryChange: (SettingsHubCategory) -> Unit,
  isUpdateAvailable: Boolean,
  accentColor: Color,
  onNavigate: (EchoSettingsRoute) -> Unit,
  onOpenListenTogether: () -> Unit,
  onBack: () -> Unit,
) {
  val ctx = LocalContext.current
  val qLower = searchQuery.trim().lowercase()
  fun matches(vararg terms: String) = qLower.isBlank() || terms.any { it.lowercase().contains(qLower) }

  val audioItems = buildList {
    if (matches("Player and audio", "playback", "quality", "crossfade", "normalization", "skip silence")) {
      add(EchoSettingsItem(Icons.Rounded.PlayArrow, null, "Player and audio", "Playback, quality, and equalizer", onClick = { onNavigate(EchoSettingsRoute.PLAYER) }))
    }
    if (matches("RhythmX Equalizer", "eq", "autoeq", "bass", "dolby", "dirac")) {
      add(EchoSettingsItem(Icons.Rounded.Equalizer, null, "RhythmX Equalizer", "Customize sound profiles, presets & AutoEQ", onClick = { onNavigate(EchoSettingsRoute.EQUALIZER) }))
    }
    if (matches("Audio Lab & Signal Path", "reverb", "8d", "spatial", "dsp")) {
      add(EchoSettingsItem(Icons.Rounded.GraphicEq, null, "Audio Lab & Signal Path", "Progenitor studio reverb, Spatial 8D orbit & live DSP chain", onClick = { onNavigate(EchoSettingsRoute.AUDIO_LAB) }))
    }
    if (matches("Extensions & Audio Sources", "jiosaavn", "audius", "catalog")) {
      add(EchoSettingsItem(Icons.Rounded.Extension, null, "Extensions & Audio Sources", "Manage audio addons, JioSaavn 320kbps & live catalogs", onClick = { onNavigate(EchoSettingsRoute.EXTENSIONS) }))
    }
    if (matches("Music Flow", "swipe", "for you")) {
      add(EchoSettingsItem(Icons.Rounded.SwipeVertical, null, "Music Flow", "Configure vertical discovery swipe feed", onClick = { onNavigate(EchoSettingsRoute.MUSIC_FLOW) }))
    }
  }

  val accountItems = buildList {
    if (matches("Account", "login", "sync", "profile")) {
      add(EchoSettingsItem(Icons.Rounded.Person, null, "Account", "Manage login and integrations", onClick = { onNavigate(EchoSettingsRoute.ACCOUNT) }))
    }
    if (matches("Listen Together", "party", "room", "friends")) {
      add(EchoSettingsItem(Icons.Rounded.Group, null, "Listen Together", "Sync playback with friends", onClick = onOpenListenTogether))
    }
    if (matches("Listening summary", "stats", "history", "chart")) {
      add(EchoSettingsItem(Icons.Rounded.BarChart, null, "Listening summary", "Your stats & weekly listening breakdown", onClick = { onNavigate(EchoSettingsRoute.LISTENING_SUMMARY) }))
    }
    if (matches("RhythmX Wrapped", "wrapped", "replay")) {
      add(EchoSettingsItem(Icons.Rounded.AutoAwesome, null, "RhythmX Wrapped", "Your year in sound & personal music recap", onClick = { onNavigate(EchoSettingsRoute.WRAPPED) }))
    }
  }

  val personalizeItems = buildList {
    if (matches("Appearance", "theme", "colors", "visualizer", "lyrics")) {
      add(EchoSettingsItem(Icons.Rounded.Palette, null, "Appearance", "Themes, colors, and UI layout", onClick = { onNavigate(EchoSettingsRoute.APPEARANCE) }))
    }
    if (matches("AI & Smart Alerts", "notifications", "mood", "hindi", "english", "ai")) {
      add(
        EchoSettingsItem(
          customIcon = {
            Text("Ai", fontSize = 18.sp, fontWeight = FontWeight.Black, color = accentColor)
          },
          title = "AI & Smart Alerts",
          description = "Periodic trending notifications, mood mixes & smart sync",
          onClick = { onNavigate(EchoSettingsRoute.AI_ALERTS) },
        ),
      )
    }
  }

  val libraryItems = buildList {
    if (matches("Content", "language", "explicit", "lyrics providers")) {
      add(EchoSettingsItem(Icons.Rounded.Language, null, "Content", "Language, region, and providers", onClick = { onNavigate(EchoSettingsRoute.CONTENT) }))
    }
    if (matches("Storage", "cache", "downloads", "space")) {
      add(EchoSettingsItem(Icons.Rounded.Storage, null, "Storage", "Cache and downloads", onClick = { onNavigate(EchoSettingsRoute.STORAGE) }))
    }
    if (matches("Backup and restore", "export", "import", "m3u")) {
      add(EchoSettingsItem(Icons.Rounded.Backup, null, "Backup and restore", "Export and import data", onClick = { onNavigate(EchoSettingsRoute.BACKUP_RESTORE) }))
    }
    if (matches("Privacy", "history", "screenshot")) {
      add(EchoSettingsItem(Icons.Rounded.Security, null, "Privacy", "History and tracking", onClick = { onNavigate(EchoSettingsRoute.PRIVACY) }))
    }
  }

  val systemItems = buildList {
    if (matches("System update", "version", "apk", "changelog")) {
      add(
        EchoSettingsItem(
          icon = Icons.Rounded.SystemUpdate,
          title = "System update",
          description = if (isUpdateAvailable) "New update is available" else "Check for new versions",
          descriptionColor = if (isUpdateAvailable) Color(0xFFFB7185) else null,
          showBadge = isUpdateAvailable,
          onClick = { onNavigate(EchoSettingsRoute.UPDATE) },
        ),
      )
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && matches("Supported links", "app linking", "open links")) {
      add(
        EchoSettingsItem(
          icon = Icons.Rounded.Link,
          title = "Supported Links",
          description = "App linking settings",
          onClick = {
            runCatching {
              val intent = Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, Uri.parse("package:${ctx.packageName}"))
              intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
              ctx.startActivity(intent)
            }.onFailure { err ->
              if (err is ActivityNotFoundException || err is SecurityException) {
                // fallback silently to app info
                runCatching {
                  ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
              }
            }
          },
        ),
      )
    }
    if (matches("About", "info", "support", "feedback")) {
      add(EchoSettingsItem(Icons.Rounded.Info, null, "About", "App info and support", onClick = { onNavigate(EchoSettingsRoute.ABOUT) }))
    }
  }

  val scrollState = rememberScrollState()
  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .verticalScroll(scrollState)
      .padding(horizontal = 16.dp),
  ) {
    Spacer(Modifier.height(6.dp))
    EchoScreenTopBar(title = "Settings", onBack = onBack)
    Spacer(Modifier.height(10.dp))

    // Echo-Music Rounded Search Bar
    TextField(
      value = searchQuery,
      onValueChange = onSearchQueryChange,
      placeholder = { Text("Search settings...", color = Color.White.copy(alpha = 0.52f)) },
      leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search", tint = Color.White.copy(alpha = 0.72f)) },
      trailingIcon = {
        if (searchQuery.isNotEmpty()) {
          IconButton(onClick = { onSearchQueryChange("") }) {
            Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = Color.White)
          }
        }
      },
      singleLine = true,
      shape = RoundedCornerShape(28.dp),
      colors = TextFieldDefaults.colors(
        focusedContainerColor = Color(0xCC1B0A11),
        unfocusedContainerColor = Color(0xCC1B0A11),
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
      ),
      modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
    )

    if (searchQuery.isEmpty()) {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SettingsHubCategory.entries.forEach { cat ->
          val selected = selectedCategory == cat
          FilterChip(
            selected = selected,
            onClick = { onCategoryChange(cat) },
            label = { Text(cat.label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = accentColor,
              selectedLabelColor = Color(0xFF0A0508),
              containerColor = Color(0xCC1A0B12),
              labelColor = Color.White.copy(alpha = 0.85f),
            ),
            border = FilterChipDefaults.filterChipBorder(
              enabled = true,
              selected = selected,
              borderColor = Color.White.copy(alpha = 0.14f),
              selectedBorderColor = Color.Transparent,
            ),
          )
        }
      }
    }

    if (searchQuery.isNotEmpty()) {
      val subMatches = SEARCHABLE_SETTINGS_INDEX.filter {
        it.title.lowercase().contains(qLower) || it.description.lowercase().contains(qLower)
      }.map { entry ->
        EchoSettingsItem(
          icon = Icons.Rounded.Search,
          title = entry.title,
          description = "${entry.category} • ${entry.description}",
          onClick = { onNavigate(entry.route) },
        )
      }
      val allMerged = audioItems + accountItems + personalizeItems + libraryItems + systemItems + subMatches
      if (allMerged.isEmpty()) {
        Text(
          text = "No settings found for \"$searchQuery\"",
          color = Color.White.copy(alpha = 0.56f),
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
        )
      } else {
        EchoSettingsGroup("Search Results (${allMerged.size})", accentColor, allMerged)
      }
    } else {
      if ((selectedCategory == SettingsHubCategory.ALL || selectedCategory == SettingsHubCategory.AUDIO) && audioItems.isNotEmpty()) {
        EchoSettingsGroup("Audio & Playback", accentColor, audioItems)
        Spacer(Modifier.height(14.dp))
      }
      if ((selectedCategory == SettingsHubCategory.ALL || selectedCategory == SettingsHubCategory.ACCOUNT) && accountItems.isNotEmpty()) {
        EchoSettingsGroup("Account & Sync", accentColor, accountItems)
        Spacer(Modifier.height(14.dp))
      }
      if ((selectedCategory == SettingsHubCategory.ALL || selectedCategory == SettingsHubCategory.PERSONALIZE) && personalizeItems.isNotEmpty()) {
        EchoSettingsGroup("Personalization & AI", accentColor, personalizeItems)
        Spacer(Modifier.height(14.dp))
      }
      if ((selectedCategory == SettingsHubCategory.ALL || selectedCategory == SettingsHubCategory.LIBRARY) && libraryItems.isNotEmpty()) {
        EchoSettingsGroup("Library & Data", accentColor, libraryItems)
        Spacer(Modifier.height(14.dp))
      }
      if ((selectedCategory == SettingsHubCategory.ALL || selectedCategory == SettingsHubCategory.SYSTEM) && systemItems.isNotEmpty()) {
        EchoSettingsGroup("System & About", accentColor, systemItems)
      }
    }

    Spacer(Modifier.height(160.dp))
  }
}

@Composable
private fun EchoPlayerSettingsPage(
  catalog: CatalogSlice,
  audioSettings: AudioSettingsSlice,
  vm: RhythmXViewModel,
  accentColor: Color,
  onNavigateEqualizer: () -> Unit,
  onNavigateAudioLab: () -> Unit,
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
    EchoScreenTopBar(title = "Player and audio", onBack = onBack)

    EchoSettingsGroup(
      title = "Audio Quality",
      accentColor = accentColor,
      items = StreamingQuality.entries.map { q ->
        val selected = catalog.streamingQuality == q
        EchoSettingsItem(
          icon = Icons.Rounded.GraphicEq,
          title = q.label,
          description = when (q) {
            StreamingQuality.HIGH -> "Lossless feel • 320 kbps AAC"
            StreamingQuality.BALANCED -> "Crisp adaptive stream • 160 kbps"
            StreamingQuality.DATA_SAVER -> "Mobile data saver • 96 kbps"
          },
          isHighlighted = selected,
          trailingContent = {
            if (selected) Text("Active", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          },
          onClick = { vm.setStreamingQuality(q) },
        )
      },
    )

    EchoSettingsGroup(
      title = "Audio Effects & DSP",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.Equalizer,
          title = "Parametric Equalizer",
          description = if (audioSettings.equalizerEnabled) {
            "Active preset: ${RhythmEqPresets.findById(audioSettings.equalizerPresetId)?.title ?: "Custom"}"
          } else "Tap to customize Bass, Mid, Treble & 15 presets",
          onClick = onNavigateEqualizer,
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.SpatialAudio,
          title = "Audio Lab & Signal Path",
          description = "Studio Reverb, Spatial 8D Orbit & Stereo Widener",
          onClick = onNavigateAudioLab,
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.Tune,
          title = "Audio normalization",
          description = "Keep loudness consistent across tracks (+2.8 dB gentle gain)",
          trailingContent = {
            EchoSwitch(audioSettings.audioNormalizationEnabled, accentColor, onCheckedChange = vm::setAudioNormalization)
          },
          onClick = { vm.setAudioNormalization(!audioSettings.audioNormalizationEnabled) },
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.Speed,
          title = "Skip silence",
          description = "Automatically trim quiet gaps in audio streams",
          trailingContent = {
            EchoSwitch(audioSettings.skipSilenceEnabled, accentColor, onCheckedChange = vm::setSkipSilence)
          },
          onClick = { vm.setSkipSilence(!audioSettings.skipSilenceEnabled) },
        ),
      ),
    )

    // Crossfade Envelope Slider Card
    Card(
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = Color(0xD91A0B12)),
      border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("Crossfade Duration", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
          Text("${catalog.crossfadeSeconds}s", color = accentColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Text("Blend song endings into the next track smoothly", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
        Slider(
          value = catalog.crossfadeSeconds.toFloat(),
          onValueChange = { vm.setCrossfadeSeconds(it.toInt()) },
          valueRange = 0f..12f,
          steps = 11,
          colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor),
        )
      }
    }

    EchoSettingsGroup(
      title = "Playback Behavior",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.PlayArrow,
          title = "Auto-load more songs",
          description = "Automatically queue similar hits when the current playlist ends",
          trailingContent = { EchoSwitch(audioSettings.autoLoadMore, accentColor, onCheckedChange = vm::setAutoLoadMore) },
          onClick = { vm.setAutoLoadMore(!audioSettings.autoLoadMore) },
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.GraphicEq,
          title = "Keep screen on in Player",
          description = "Keep screen awake for lyrics & visualizer mode",
          trailingContent = { EchoSwitch(audioSettings.keepScreenOn, accentColor, onCheckedChange = vm::setKeepScreenOn) },
          onClick = { vm.setKeepScreenOn(!audioSettings.keepScreenOn) },
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.Tune,
          title = "Pause on mute",
          description = "Automatically pause playback if muted in controls",
          trailingContent = { EchoSwitch(audioSettings.pauseOnMute, accentColor, onCheckedChange = vm::setPauseOnMute) },
          onClick = { vm.setPauseOnMute(!audioSettings.pauseOnMute) },
        ),
      ),
    )

    Spacer(Modifier.height(140.dp))
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EchoEqualizerPage(
  audioSettings: AudioSettingsSlice,
  vm: RhythmXViewModel,
  accentColor: Color,
  onAccentColor: Color,
  onBack: () -> Unit,
) {
  val bands = audioSettings.equalizerBandGains
  val bass = remember(bands) { (bands[1] / 50f).coerceIn(-12f, 12f) }
  val mid = remember(bands) { (((bands[4] + bands[5]) / 2f) / 50f).coerceIn(-12f, 12f) }
  val treble = remember(bands) { (bands[8] / 50f).coerceIn(-12f, 12f) }

  fun updateTone(b: Float, m: Float, t: Float) {
    val bv = (b * 50f).coerceIn(-600f, 600f)
    val mv = (m * 50f).coerceIn(-600f, 600f)
    val tv = (t * 50f).coerceIn(-600f, 600f)
    vm.setEqualizerCustomBands(
      listOf(
        bv * 1.1f, bv, bv * 0.7f + mv * 0.3f, bv * 0.2f + mv * 0.8f, mv,
        mv, mv * 0.8f + tv * 0.2f, mv * 0.3f + tv * 0.7f, tv, tv * 1.15f,
      ),
    )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    EchoScreenTopBar(
      title = "RhythmX Equalizer",
      onBack = onBack,
      actions = {
        TextButton(onClick = { vm.selectEqPreset(RhythmEqPresets.ALL.first().id) }) {
          Text("Reset", color = accentColor, fontWeight = FontWeight.SemiBold)
        }
      },
    )

    EchoSettingsGroup(
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.Equalizer,
          title = "Enable Equalizer",
          description = "Apply real-time hardware EQ & Bass Boost to ExoPlayer output",
          trailingContent = {
            EchoSwitch(audioSettings.equalizerEnabled, accentColor, onCheckedChange = vm::setEqualizerEnabled)
          },
          onClick = { vm.setEqualizerEnabled(!audioSettings.equalizerEnabled) },
        ),
      ),
    )

    // Simple vs Advanced mode segmented bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(Color(0xD91A0B12))
        .padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      listOf(true to "Simple", false to "Advanced (10-Band)").forEach { (simple, label) ->
        val selected = audioSettings.equalizerSimpleMode == simple
        Button(
          onClick = { vm.setEqualizerSimpleMode(simple) },
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) accentColor else Color.Transparent,
            contentColor = if (selected) onAccentColor else Color.White.copy(alpha = 0.74f),
          ),
          elevation = ButtonDefaults.buttonElevation(0.dp),
        ) { Text(label, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
      }
    }

    if (audioSettings.equalizerSimpleMode) {
      Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xD91A0B12)),
        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Tone Balance", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
          ToneSliderRow("Bass", bass, accentColor, audioSettings.equalizerEnabled) { updateTone(it, mid, treble) }
          ToneSliderRow("Mid / Vocals", mid, accentColor, audioSettings.equalizerEnabled) { updateTone(bass, it, treble) }
          ToneSliderRow("Treble / Clarity", treble, accentColor, audioSettings.equalizerEnabled) { updateTone(bass, mid, it) }
        }
      }

      // Echo, Dolby & Dirac Preset Chips
      listOf("Echo", "Dolby", "Dirac").forEach { groupName ->
        val groupPresets = RhythmEqPresets.ALL.filter { it.group == groupName }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = when (groupName) {
              "Dolby" -> "DOLBY ATMOS CURVES"
              "Dirac" -> "DIRAC TUNING"
              else -> "ECHO & RHYTHMX SIGNATURES"
            },
            color = accentColor.copy(alpha = 0.85f),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp,
            modifier = Modifier.padding(start = 6.dp),
          )
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            groupPresets.forEach { preset ->
              val selected = audioSettings.equalizerPresetId == preset.id
              FilterChip(
                selected = selected,
                onClick = { vm.selectEqPreset(preset.id) },
                label = { Text(preset.title, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = accentColor,
                  selectedLabelColor = onAccentColor,
                  containerColor = Color(0xD91A0B12),
                  labelColor = Color.White,
                ),
                border = FilterChipDefaults.filterChipBorder(
                  enabled = true,
                  selected = selected,
                  borderColor = Color.White.copy(alpha = 0.14f),
                  selectedBorderColor = Color.Transparent,
                ),
              )
            }
          }
        }
      }
    } else {
      // 10-Band Precision Parametric EQ Sliders
      Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xD91A0B12)),
        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("10-Band Precision EQ (-6 to +6 dB)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
          RhythmEqPresets.BAND_LABELS.forEachIndexed { idx, freq ->
            val dbVal = (bands.getOrElse(idx) { 0f } / 100f)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(freq, color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp, modifier = Modifier.width(44.dp))
              Slider(
                value = bands.getOrElse(idx) { 0f },
                onValueChange = { nextGain ->
                  val updated = bands.toMutableList()
                  updated[idx] = nextGain
                  vm.setEqualizerCustomBands(updated)
                },
                enabled = audioSettings.equalizerEnabled,
                valueRange = -600f..600f,
                colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor),
                modifier = Modifier.weight(1f),
              )
              Text(
                text = String.format(java.util.Locale.US, "%+.1f", dbVal),
                color = accentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(38.dp),
                textAlign = TextAlign.End,
              )
            }
          }
        }
      }
    }

    Spacer(Modifier.height(140.dp))
  }
}

@Composable
private fun ToneSliderRow(
  label: String,
  value: Float,
  accentColor: Color,
  enabled: Boolean,
  onChange: (Float) -> Unit,
) {
  Column {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
      Text(String.format(java.util.Locale.US, "%+.1f dB", value / 2f), color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
    Slider(
      value = value,
      onValueChange = onChange,
      enabled = enabled,
      valueRange = -12f..12f,
      colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EchoAudioLabPage(
  playback: PlaybackSlice,
  audioSettings: AudioSettingsSlice,
  vm: RhythmXViewModel,
  accentColor: Color,
  onOpenEqualizer: () -> Unit,
  onBack: () -> Unit,
) {
  val activeReverb = remember(audioSettings.reverbPreset) {
    ProgenitorReverbPreset.fromName(audioSettings.reverbPreset)
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    EchoScreenTopBar(title = "Audio Lab & Signal Path", onBack = onBack)

    // Connected Signal Path Card matching Echo-Music's SignalPathCard
    val stages = listOf(
      Triple("Source Decoder", "Media3 / ExoPlayer PCM", true),
      Triple("Parametric Equalizer", if (audioSettings.equalizerEnabled) (RhythmEqPresets.findById(audioSettings.equalizerPresetId)?.title ?: "Custom") else "Bypassed", audioSettings.equalizerEnabled),
      Triple("Stereo Widener", if (audioSettings.stereoWidenerEnabled) "1.35× Wide" else "Bypassed", audioSettings.stereoWidenerEnabled),
      Triple("Progenitor Reverb", if (activeReverb == ProgenitorReverbPreset.OFF) "Bypassed" else activeReverb.title, activeReverb != ProgenitorReverbPreset.OFF),
      Triple("Spatial 8D Stage", if (playback.is8DEnabled) "Orbit Active (~9.4s)" else "Bypassed", playback.is8DEnabled),
      Triple("Output Sink", "Android AudioTrack • 4096-pt FFT", true),
    )
    Card(
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = Color(0xD91A0B12)),
      border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
        Text("Audio Signal Path", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("Live ExoPlayer + Hardware DSP processing chain", color = Color.White.copy(alpha = 0.58f), fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        stages.forEachIndexed { idx, (name, detail, on) ->
          Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(24.dp)) {
              Spacer(Modifier.height(5.dp))
              Box(
                modifier = Modifier
                  .size(10.dp)
                  .clip(CircleShape)
                  .background(if (on) accentColor else Color.White.copy(alpha = 0.25f)),
              )
              if (idx != stages.lastIndex) {
                Box(modifier = Modifier.width(2.dp).height(22.dp).background(Color.White.copy(alpha = 0.14f)))
              }
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f).padding(bottom = if (idx == stages.lastIndex) 0.dp else 10.dp)) {
              Text(name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
              Text(detail, color = if (on) accentColor else Color.White.copy(alpha = 0.5f), fontSize = 11.sp)
            }
          }
        }
      }
    }

    // Progenitor Studio Reverb Card
    Card(
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = Color(0xD91A0B12)),
      border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Progenitor Studio Reverb", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(activeReverb.subtitle, color = accentColor, fontSize = 12.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          ProgenitorReverbPreset.entries.forEach { preset ->
            val selected = activeReverb == preset
            FilterChip(
              selected = selected,
              onClick = { vm.setReverbPreset(preset.name) },
              label = { Text(preset.title, fontSize = 12.sp) },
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
      title = "Spatial & Width",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.SpatialAudio,
          title = "Spatial 8D Orbit",
          description = "Rotates the soundstage smoothly around your headphones",
          trailingContent = { EchoSwitch(playback.is8DEnabled, accentColor, onCheckedChange = { vm.toggle8DMode() }) },
          onClick = vm::toggle8DMode,
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.GraphicEq,
          title = "Stereo Widener (1.35×)",
          description = "Widen stereo separation before reverb & 8D",
          trailingContent = { EchoSwitch(audioSettings.stereoWidenerEnabled, accentColor, onCheckedChange = vm::setStereoWidener) },
          onClick = { vm.setStereoWidener(!audioSettings.stereoWidenerEnabled) },
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.Equalizer,
          title = "Parametric Equalizer",
          description = "Open 10-band EQ & Dolby/Echo sound curves",
          onClick = onOpenEqualizer,
        ),
      ),
    )

    Spacer(Modifier.height(140.dp))
  }
}

@Composable
private fun EchoExtensionsPage(
  catalog: CatalogSlice,
  playback: PlaybackSlice,
  vm: RhythmXViewModel,
  accentColor: Color,
  onOpenListenTogether: () -> Unit,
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
    EchoScreenTopBar(title = "Extensions & Audio Sources", onBack = onBack)

    EchoSettingsGroup(
      title = "Built-in Extra Audio Sources",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.Extension,
          title = "JioSaavn (AAC 320 kbps)",
          description = "Full Indian & global Hindi, Odia, Punjabi, English artist catalogs",
          trailingContent = { Text("Active", color = Color(0xFF34D399), fontWeight = FontWeight.Bold, fontSize = 12.sp) },
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.Extension,
          title = "RhythmX Cloud + Audius Engine",
          description = "Curated RhythmX library + lossless-feel indie & instrumental streams",
          trailingContent = { Text("Active", color = Color(0xFF34D399), fontWeight = FontWeight.Bold, fontSize = 12.sp) },
        ),
      ),
    )

    EchoSettingsGroup(
      title = "Playback & Sync Addons",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.SpatialAudio,
          title = "8D Spatial Panning DSP",
          description = "Equal-power 8D rotation inside ExoPlayer audio pipeline",
          trailingContent = { EchoSwitch(playback.is8DEnabled, accentColor, onCheckedChange = { vm.toggle8DMode() }) },
          onClick = vm::toggle8DMode,
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.Group,
          title = "Open Listen Together Sync",
          description = "Real-time multi-device party rooms with automatic drift correction",
          onClick = onOpenListenTogether,
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.GraphicEq,
          title = "Active Visualizer: ${catalog.visualizerTheme.label}",
          description = "4096-pt latency-locked FFT analyzer",
          onClick = {
            val nextIdx = (VisualizerTheme.entries.indexOf(catalog.visualizerTheme) + 1) % VisualizerTheme.entries.size
            vm.setVisualizerTheme(VisualizerTheme.entries[nextIdx])
          },
        ),
      ),
    )

    Spacer(Modifier.height(140.dp))
  }
}

@Composable
private fun EchoMusicFlowSettingsPage(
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
    EchoScreenTopBar(title = "Music Flow", onBack = onBack)

    EchoSettingsGroup(
      title = "Music Flow",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.PlayArrow,
          title = "Autoplay on Music Flow open",
          description = "Start playing immediately when you open vertical swipe feed",
          trailingContent = { EchoSwitch(audioSettings.flowAutoplay, accentColor, onCheckedChange = vm::setFlowAutoplay) },
          onClick = { vm.setFlowAutoplay(!audioSettings.flowAutoplay) },
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.SwipeVertical,
          title = "Auto-advance when track finishes",
          description = "Smoothly advance to the next shuffled Flow track automatically",
          trailingContent = { EchoSwitch(audioSettings.flowAutoNext, accentColor, onCheckedChange = vm::setFlowAutoNext) },
          onClick = { vm.setFlowAutoNext(!audioSettings.flowAutoNext) },
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.History,
          title = "Prioritize fresh unplayed tracks",
          description = "Reduce recently played tracks when building your Flow mix",
          trailingContent = { EchoSwitch(audioSettings.flowHideRecent, accentColor, onCheckedChange = vm::setFlowHideRecent) },
          onClick = { vm.setFlowHideRecent(!audioSettings.flowHideRecent) },
        ),
      ),
    )

    EchoSettingsGroup(
      title = "Visuals",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.GraphicEq,
          title = "Animated reactive background",
          description = "Dynamic full-bleed motion aura synced to track artwork",
          trailingContent = { EchoSwitch(audioSettings.flowAnimatedBackground, accentColor, onCheckedChange = vm::setFlowAnimatedBackground) },
          onClick = { vm.setFlowAnimatedBackground(!audioSettings.flowAnimatedBackground) },
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.AutoAwesome,
          title = "Show live lyrics overlay",
          description = "Display synced lyric lines directly inside Music Flow cards",
          trailingContent = { EchoSwitch(audioSettings.flowShowLyrics, accentColor, onCheckedChange = vm::setFlowShowLyrics) },
          onClick = { vm.setFlowShowLyrics(!audioSettings.flowShowLyrics) },
        ),
      ),
    )

    Spacer(Modifier.height(140.dp))
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EchoAppearancePage(
  catalog: CatalogSlice,
  vm: RhythmXViewModel,
  accentColor: Color,
  onAccentColor: Color,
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
    EchoScreenTopBar(title = "Appearance", onBack = onBack)

    EchoSettingsGroup(
      title = "Theme & Color Palette",
      accentColor = accentColor,
      items = DynamicPaletteMode.entries.map { mode ->
        val selected = catalog.paletteMode == mode
        EchoSettingsItem(
          icon = Icons.Rounded.Palette,
          title = mode.label,
          description = when (mode) {
            DynamicPaletteMode.EXPRESSIVE -> "Rich Material 3 album-reactive gradient & accents"
            DynamicPaletteMode.GLOW -> "6-orb multi-swatch ambient mesh glow"
            DynamicPaletteMode.AURORA -> "Multi-hue prismatic aurora reflections"
            DynamicPaletteMode.VIBRANT -> "High-saturation bold highlights"
            DynamicPaletteMode.TONAL -> "Balanced calm dark obsidian tones"
            DynamicPaletteMode.MONOCHROME -> "Pure high-contrast OLED monochrome"
          },
          isHighlighted = selected,
          trailingContent = {
            if (selected) {
              Surface(shape = CircleShape, color = accentColor) {
                Text("Selected", color = onAccentColor, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
              }
            }
          },
          onClick = { vm.setPaletteMode(mode) },
        )
      },
    )

    Card(
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = Color(0xD91A0B12)),
      border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Visualizer Spectrum Palette", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          VisualizerTheme.entries.forEach { t ->
            val selected = catalog.visualizerTheme == t
            FilterChip(
              selected = selected,
              onClick = { vm.setVisualizerTheme(t) },
              label = { Text(t.label, fontSize = 12.sp) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = accentColor,
                selectedLabelColor = onAccentColor,
                containerColor = Color.White.copy(alpha = 0.07f),
                labelColor = Color.White,
              ),
            )
          }
        }
      }
    }

    EchoSettingsGroup(
      title = "Lyrics & Display",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.AutoAwesome,
          title = "Auto-open Lyrics on play",
          description = "Jump into synced lyrics view when starting songs",
          trailingContent = { EchoSwitch(catalog.autoShowLyrics, accentColor, onCheckedChange = vm::setAutoShowLyrics) },
          onClick = { vm.setAutoShowLyrics(!catalog.autoShowLyrics) },
        ),
      ),
    )

    Spacer(Modifier.height(140.dp))
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EchoAiAndAlertsPage(
  catalog: CatalogSlice,
  playback: PlaybackSlice,
  vm: RhythmXViewModel,
  accentColor: Color,
  onAccentColor: Color,
  onRequestNotificationPermission: () -> Unit,
  onBack: () -> Unit,
) {
  val ctx = LocalContext.current
  val batteryUnrestricted = remember { RhythmNotifications.isBatteryUnrestricted(ctx) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    EchoScreenTopBar(title = "AI & Smart Alerts", onBack = onBack)

    EchoSettingsGroup(
      title = "Time-to-Time Notifications",
      accentColor = accentColor,
      items = listOf(
        EchoSettingsItem(
          icon = Icons.Rounded.SystemUpdate,
          title = "App Update Alerts",
          description = "Notify automatically whenever a new RhythmX APK release drops",
          trailingContent = {
            EchoSwitch(catalog.appUpdateNotificationsEnabled, accentColor, onCheckedChange = vm::setAppUpdateNotificationsEnabled)
          },
          onClick = { vm.setAppUpdateNotificationsEnabled(!catalog.appUpdateNotificationsEnabled) },
        ),
        EchoSettingsItem(
          icon = Icons.Rounded.NotificationsActive,
          title = "Trending & Mood Picks (Hindi / Eng)",
          description = "Receive fresh trending hits & mood-boost alerts via WorkManager + Alarm backup",
          trailingContent = {
            EchoSwitch(catalog.trendingMoodNotificationsEnabled, accentColor, onCheckedChange = vm::setTrendingMoodNotificationsEnabled)
          },
          onClick = { vm.setTrendingMoodNotificationsEnabled(!catalog.trendingMoodNotificationsEnabled) },
        ),
      ),
    )

    // Samsung / Android Background Notification Delivery Card
    Card(
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = Color(0xD91A0B12)),
      border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Alert Delivery & Diagnostics", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(
          text = buildString {
            append(if (catalog.notificationsGranted) "Permission: Granted" else "Permission: Needed")
            append(" • Background Battery: ")
            append(if (batteryUnrestricted) "Unrestricted" else "Optimized (Samsung/OEM may delay alarms)")
          },
          color = Color.White.copy(alpha = 0.68f),
          fontSize = 12.sp,
        )
        Text(
          text = RhythmNotifications.diagnosticScheduleSummary(ctx),
          color = Color.White.copy(alpha = 0.54f),
          fontSize = 11.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          if (!catalog.notificationsGranted) {
            Button(
              onClick = onRequestNotificationPermission,
              colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor),
              modifier = Modifier.weight(1f),
            ) { Text("Allow Notifications", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
          } else {
            OutlinedButton(
              onClick = vm::triggerTestBilingualNotification,
              shape = CircleShape,
              modifier = Modifier.weight(1f),
            ) { Text("Test Mood/Trend", fontSize = 11.sp, color = Color.White) }
            OutlinedButton(
              onClick = vm::triggerTestUpdateNotification,
              shape = CircleShape,
              modifier = Modifier.weight(1f),
            ) { Text("Test Update", fontSize = 11.sp, color = Color.White) }
          }
        }
        if (catalog.notificationsGranted) {
          OutlinedButton(
            onClick = vm::triggerTestPlayLaunchNotification,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
          ) { Text("Preview Feb 11 Launch Countdown", fontSize = 11.sp, color = accentColor) }
        }
        if (!batteryUnrestricted) {
          OutlinedButton(
            onClick = {
              runCatching {
                val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
                ctx.startActivity(i)
              }.onFailure {
                runCatching {
                  ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
              }
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
          ) { Text("Allow Unrestricted Background Delivery", fontSize = 12.sp, color = accentColor) }
        }
      }
    }

    // Instant Smart Mood Waves
    Card(
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = Color(0xD91A0B12)),
      border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Instant Smart Mood Mixes", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text("Launch a mood-matched mix tuned from your catalog", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(
            HomeCategory.WORKOUT,
            HomeCategory.FEEL_GOOD,
            HomeCategory.ENERGIZED,
            HomeCategory.RELAX,
            HomeCategory.ROMANCE,
            HomeCategory.FOCUS,
            HomeCategory.SLEEP,
          ).forEach { mood ->
            FilterChip(
              selected = catalog.homeCategory == mood,
              onClick = {
                val pool = categorizeSongs(catalog.songs, mood)
                vm.selectHomeCategory(mood)
                vm.selectTab(AppTab.HOME)
                if (pool.isNotEmpty()) vm.playSong(pool.first(), pool, openExpanded = false)
                vm.showToast("Playing ${mood.label} Smart Mix")
              },
              label = { Text("${mood.label} Mix", fontSize = 12.sp) },
              colors = FilterChipDefaults.filterChipColors(
                containerColor = accentColor.copy(alpha = 0.16f),
                labelColor = Color.White,
                selectedContainerColor = accentColor,
                selectedLabelColor = onAccentColor,
              ),
            )
          }
        }
      }
    }

    // Voice AI DJ, Google Assistant / Gemini & Samsung Bixby Setup Guide
    Card(
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = Color(0xD91A0B12)),
      border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Mic, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
          Text("Voice AI, Bixby & Gemini Sync", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        Text(
          text = "RhythmX exports Android MEDIA_PLAY_FROM_SEARCH, Media3 MediaLibraryService browse/search, and App Actions shortcuts so external voice assistants and Android Auto can search & play songs.",
          color = Color.White.copy(alpha = 0.68f),
          fontSize = 12.sp,
          lineHeight = 17.sp,
        )
        Text(
          text = "Samsung Bixby Trick: Bixby's \"default service\" list is locked to Spotify/YouTube Music/Samsung Music servers. To make Bixby play RhythmX automatically:\n1. Open Bixby app -> Menu -> Quick commands -> (+)\n2. What you say: \"Play music\" (or \"Play RhythmX\")\n3. What Bixby does: Open app -> RhythmX, or ask Google Assistant/Gemini: \"Play <song> on RhythmX\".",
          color = Color.White.copy(alpha = 0.56f),
          fontSize = 11.sp,
          lineHeight = 16.sp,
        )
        Button(
          onClick = vm::openVoiceAssistantSheet,
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Launch RhythmX Voice DJ", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
      }
    }

    Spacer(Modifier.height(140.dp))
  }
}
