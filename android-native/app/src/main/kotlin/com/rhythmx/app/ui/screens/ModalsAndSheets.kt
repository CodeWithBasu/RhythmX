package com.rhythmx.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.rhythmx.app.BuildConfig
import com.rhythmx.app.data.AuthManager
import com.rhythmx.app.data.AuthUserSnapshot
import com.rhythmx.app.data.RhythmXApi
import com.rhythmx.app.data.StreamingQuality
import com.rhythmx.app.model.AppTab
import com.rhythmx.app.model.AppUpdateChecker
import com.rhythmx.app.model.AppUpdateMetadataDto
import com.rhythmx.app.model.DynamicPaletteMode
import com.rhythmx.app.model.HomeCategory
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.model.VisualizerTheme
import com.rhythmx.app.model.categorizeSongs
import com.rhythmx.app.ui.AppModalsSlice
import com.rhythmx.app.ui.CatalogSlice
import com.rhythmx.app.ui.LyricsInsightsSlice
import com.rhythmx.app.ui.PartySlice
import com.rhythmx.app.ui.PlaybackSlice
import com.rhythmx.app.ui.RhythmXViewModel
import com.rhythmx.app.ui.components.RhythmArtwork
import com.rhythmx.app.ui.components.SongShareCardSheetContent
import com.rhythmx.app.ui.theme.RhythmRed
import com.rhythmx.app.ui.theme.RhythmRose
import com.rhythmx.app.ui.theme.RhythmSurface
import com.rhythmx.app.ui.theme.RhythmTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RhythmXModalsHost(
  vm: RhythmXViewModel,
  modals: AppModalsSlice,
  playback: PlaybackSlice,
  catalog: CatalogSlice,
  party: PartySlice,
  authUser: AuthUserSnapshot?,
  accentColor: Color,
  onStartMix: () -> Unit = {},
  onRequestNotificationPermission: () -> Unit = {},
) {
  val palette = RhythmTheme
  val effectiveAccent = if (palette.isDefaultCrimsonDark) accentColor else palette.accent
  if (modals.showPartySheet) {
    ModalBottomSheet(
      onDismissRequest = { vm.updateModals { it.copy(showPartySheet = false) } },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = palette.modalSurface,
      contentColor = palette.textPrimary,
    ) {
      PartySyncSheetContent(vm = vm, party = party, accentColor = effectiveAccent)
    }
  }

  if (modals.showAuthSheet) {
    Dialog(
      onDismissRequest = { vm.updateModals { it.copy(showAuthSheet = false) } },
      properties = DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
    ) {
      AuthSheetContent(
        authManager = vm.authManager,
        authUser = authUser,
        accentColor = effectiveAccent,
        onToast = vm::showToast,
        onClose = { vm.updateModals { it.copy(showAuthSheet = false) } },
      )
    }
  }

  if (modals.showSettingsSheet) {
    ModalBottomSheet(
      onDismissRequest = { vm.updateModals { it.copy(showSettingsSheet = false) } },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = palette.modalSurface,
      contentColor = palette.textPrimary,
    ) {
      SettingsSheetContent(
        vm = vm,
        playback = playback,
        catalog = catalog,
        authUser = authUser,
        accentColor = effectiveAccent,
        onOpenSupport = { vm.updateModals { it.copy(showSettingsSheet = false, showSupportSheet = true) } },
        onOpenAuth = { vm.updateModals { it.copy(showSettingsSheet = false, showAuthSheet = true) } },
        onRequestNotificationPermission = onRequestNotificationPermission,
      )
    }
  }

  if (modals.showSupportSheet) {
    ModalBottomSheet(
      onDismissRequest = { vm.updateModals { it.copy(showSupportSheet = false) } },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = palette.modalSurface,
      contentColor = palette.textPrimary,
    ) {
      SupportSheetContent(
        api = vm.api,
        authUser = authUser,
        accentColor = effectiveAccent,
        onToast = vm::showToast,
        onClose = { vm.updateModals { it.copy(showSupportSheet = false) } },
      )
    }
  }

  if (modals.showQueueSheet) {
    ModalBottomSheet(
      onDismissRequest = { vm.updateModals { it.copy(showQueueSheet = false) } },
      containerColor = palette.modalSurface,
      contentColor = palette.textPrimary,
    ) {
      QueueSheetContent(
        playback = playback,
        accentColor = effectiveAccent,
        resolveUrl = vm.api::resolveUrl,
        onClearQueue = vm::clearQueue,
        onStartMix = {
          onStartMix()
          vm.updateModals { it.copy(showQueueSheet = false) }
        },
        onSelectTrack = { s ->
          vm.playSong(s, playback.queue, openExpanded = false)
          vm.updateModals { it.copy(showQueueSheet = false) }
        },
      )
    }
  }

  if (modals.showControlsSheet) {
    ModalBottomSheet(
      onDismissRequest = { vm.updateModals { it.copy(showControlsSheet = false) } },
      containerColor = palette.modalSurface,
      contentColor = palette.textPrimary,
    ) {
      AudioControlsSheetContent(
        speed = playback.playbackSpeed,
        is8D = playback.is8DEnabled,
        isMuted = playback.isMuted,
        paletteMode = catalog.paletteMode,
        visualizerTheme = catalog.visualizerTheme,
        accentColor = effectiveAccent,
        onSetSpeed = vm::setPlaybackSpeed,
        onToggle8D = vm::toggle8DMode,
        onToggleMute = vm::toggleMute,
        onSelectPalette = vm::setPaletteMode,
        onSelectVisualizerTheme = vm::setVisualizerTheme,
        onOpenSongDna = {
          vm.updateModals { it.copy(showControlsSheet = false) }
          vm.openSongDnaSheet()
        },
      )
    }
  }

  if (modals.showSongDnaSheet && playback.currentSong != null) {
    val lyricsInsights by vm.lyricsInsights.collectAsState()
    ModalBottomSheet(
      onDismissRequest = vm::closeSongDnaSheet,
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = palette.modalSurface,
      contentColor = palette.textPrimary,
    ) {
      SongDnaSheetContent(
        song = playback.currentSong,
        lyricsInsights = lyricsInsights,
        crossfadeSeconds = catalog.crossfadeSeconds,
        is8DEnabled = playback.is8DEnabled,
        isFollowed = playback.currentSong.resolvedArtist in catalog.followedArtists,
        accentColor = effectiveAccent,
        resolveUrl = vm.api::resolveUrl,
        onToggleFollow = { vm.toggleFollowArtist(playback.currentSong.resolvedArtist) },
        onClose = vm::closeSongDnaSheet,
      )
    }
  }

  if (modals.showSleepSheet) {
    ModalBottomSheet(
      onDismissRequest = { vm.updateModals { it.copy(showSleepSheet = false) } },
      containerColor = palette.modalSurface,
      contentColor = palette.textPrimary,
    ) {
      SleepTimerSheetContent(
        remainingSec = playback.sleepRemainingSec,
        accentColor = effectiveAccent,
        onSelectMinutes = { mins ->
          vm.setSleepTimerMinutes(mins)
          vm.updateModals { it.copy(showSleepSheet = false) }
        },
      )
    }
  }

  modals.editingSong?.let { song ->
    EditSongDialog(
      song = song,
      accentColor = effectiveAccent,
      onDismiss = { vm.updateModals { it.copy(editingSong = null) } },
      onSave = { t, a, l, m, img -> vm.saveEditedSong(song, t, a, l, m, img) },
    )
  }

  modals.deletingSong?.let { song ->
    AlertDialog(
      onDismissRequest = { vm.updateModals { it.copy(deletingSong = null) } },
      containerColor = palette.dialogSurface,
      titleContentColor = palette.textPrimary,
      textContentColor = palette.textPrimary,
      title = { Text("Delete Track?") },
      text = { Text("Remove \"${song.cleanTitle}\" permanently?") },
      confirmButton = {
        Button(
          onClick = { vm.confirmDeleteSong(song) },
          colors = ButtonDefaults.buttonColors(containerColor = palette.accentStrong, contentColor = palette.onAccent),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { vm.updateModals { it.copy(deletingSong = null) } }) {
          Text("Cancel", color = palette.textPrimary)
        }
      },
    )
  }

  if (modals.showNotificationConsentDialog) {
    NotificationConsentDialog(
      accentColor = effectiveAccent,
      onNotNow = vm::dismissNotificationConsentDialog,
      onAllow = onRequestNotificationPermission,
    )
  }

  if (modals.showVoiceAssistantSheet) {
    ModalBottomSheet(
      onDismissRequest = vm::closeVoiceAssistantSheet,
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = palette.modalSurface,
      contentColor = palette.textPrimary,
    ) {
      VoiceAssistantSheetContent(
        accentColor = effectiveAccent,
        onExecuteCommand = { spoken ->
          vm.closeVoiceAssistantSheet()
          vm.executeVoiceCommand(spoken)
        },
        onClose = vm::closeVoiceAssistantSheet,
      )
    }
  }

  modals.availableAppUpdate?.let { updateInfo ->
    val ctx = LocalContext.current
    AppUpdateAvailableDialog(
      info = updateInfo,
      downloadProgress = modals.appUpdateDownloadProgress,
      downloadedBytes = modals.appUpdateDownloadedBytes,
      totalBytes = modals.appUpdateTotalBytes,
      isApkDownloaded = !modals.downloadedApkPath.isNullOrBlank(),
      mandatory = AppUpdateChecker.isMandatoryUpdate(BuildConfig.VERSION_CODE, updateInfo),
      onDismiss = vm::dismissAppUpdateDialog,
      onUpdateClick = { vm.startOrInstallAppUpdate(ctx) },
      onBrowserFallback = {
        vm.openUpdateInBrowser(ctx, updateInfo.apkUrl.ifBlank { "${vm.api.baseUrl}/downloads/RhythmX.apk" })
      },
    )
  }

  modals.shareCardSong?.let { song ->
    ModalBottomSheet(
      onDismissRequest = vm::closeSongShareCard,
      containerColor = palette.modalSurface,
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      SongShareCardSheetContent(
        song = song,
        artworkUrl = vm.api.resolveUrl(song.imageUrl).takeIf { it.isNotBlank() },
        accentColor = effectiveAccent,
        onToast = vm::showToast,
        onClose = vm::closeSongShareCard,
      )
    }
  }

  if (modals.showWrappedStory) {
    val listeningStats by vm.listeningStats.collectAsState()
    Dialog(
      onDismissRequest = vm::closeWrappedStory,
      properties = DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
    ) {
      WrappedScreen(
        catalog = catalog,
        dailyListeningSeconds = listeningStats,
        resolveUrl = vm.api::resolveUrl,
        onPlaySample = { sample ->
          vm.closeWrappedStory()
          vm.playSong(sample, catalog.songs, openExpanded = false)
        },
        onToast = vm::showToast,
        onDismiss = vm::closeWrappedStory,
      )
    }
  }

  if (modals.showSongFinderSheet) {
    ModalBottomSheet(
      onDismissRequest = vm::closeSongFinder,
      containerColor = palette.modalSurface,
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      SongFinderSheetContent(
        results = modals.songFinderResults,
        isSearching = modals.isSongFinderSearching,
        lastQuery = modals.songFinderQuery,
        accentColor = effectiveAccent,
        resolveUrl = vm.api::resolveUrl,
        onSearchQuery = vm::findSongsByHeardLyrics,
        onPlayMatch = { track ->
          vm.closeSongFinder()
          vm.playSong(track, listOf(track) + catalog.songs, openExpanded = true)
        },
        onQueueMatch = { track ->
          vm.addToQueue(track)
        },
        onClose = vm::closeSongFinder,
      )
    }
  }
}

@Composable
private fun PartySyncSheetContent(
  vm: RhythmXViewModel,
  party: PartySlice,
  accentColor: Color,
) {
  val palette = RhythmTheme
  var joinInput by remember { mutableStateOf("") }
  var chatDraft by remember { mutableStateOf("") }
  val ctx = LocalContext.current

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp, vertical = 10.dp)
      .padding(bottom = 26.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text("Party Sync Room", color = palette.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Black)

    if (party.roomId == null) {
      Text(
        "Listen in real-time synchronization with friends across Web & Android via Pusher.",
        color = palette.textSecondary,
        fontSize = 13.sp,
      )
      Button(
        onClick = { vm.createPartySession() },
        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = palette.onAccent),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Text("Host Live Party Now", fontWeight = FontWeight.Black)
      }

      OutlinedTextField(
        value = joinInput,
        onValueChange = { joinInput = it },
        label = { Text("Paste Party ID or Link") },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedButton(
        onClick = { vm.joinPartyByInput(joinInput) },
        enabled = joinInput.isNotBlank(),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().height(46.dp),
      ) {
        Text("Join Existing Party", fontWeight = FontWeight.Bold)
      }
    } else {
      val shareUrl = "${BuildConfig.API_BASE_URL.trimEnd('/')}/player?party=${party.roomId}"
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(palette.wellSurface)
          .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (party.isHost) "HOSTING LIVE PARTY" else "JOINED PARTY",
            color = accentColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
          )
          Text(
            text = party.roomId,
            color = palette.textPrimary,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          party.statusMessage?.let {
            Text(it, color = palette.textMuted, fontSize = 11.sp)
          }
        }
        TextButton(onClick = {
          val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
          cm.setPrimaryClip(ClipData.newPlainText("RhythmX Party", shareUrl))
          vm.showToast("Party invite link copied")
        }) {
          Text("Copy Link", color = accentColor, fontWeight = FontWeight.Bold)
        }
      }

      // Latency trim offset
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Sync Trim: ${party.syncOffsetMs} ms", fontSize = 13.sp, color = palette.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = { vm.adjustPartySyncOffset(-100) }) { Text("-100ms") }
          OutlinedButton(onClick = { vm.adjustPartySyncOffset(100) }) { Text("+100ms") }
        }
      }

      // Live emoji reactions
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
      ) {
        listOf("🔥", "❤️", "✨", "🎧", "🙌").forEach { emoji ->
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(palette.wellSurface)
              .clickable { vm.sendPartyReaction(emoji) }
              .padding(horizontal = 14.dp, vertical = 8.dp),
          ) {
            Text(emoji, fontSize = 20.sp)
          }
        }
      }

      // Live Room Chat
      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 80.dp, max = 160.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(palette.wellSurface)
          .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        itemsIndexed(party.chatMessages, key = { idx, msg -> "chat-$idx-${msg.id}" }, contentType = { _, _ -> "chat-msg" }) { _, msg ->
          Text(
            text = "${msg.author}: ${msg.text}",
            color = if (msg.sender == "user") accentColor else palette.textPrimary,
            fontSize = 13.sp,
          )
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = chatDraft,
          onValueChange = { chatDraft = it },
          placeholder = { Text("Send message...") },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = {
            if (chatDraft.isNotBlank()) {
              vm.sendPartyChat(chatDraft)
              chatDraft = ""
            }
          },
          modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(accentColor),
        ) {
          Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = palette.onAccent)
        }
      }

      Button(
        onClick = { vm.leaveOrEndParty() },
        colors = ButtonDefaults.buttonColors(containerColor = palette.accentStrong, contentColor = palette.onAccent),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(if (party.isHost) "End Party for All" else "Leave Party", fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun AuthSheetContent(
  authManager: AuthManager,
  authUser: AuthUserSnapshot?,
  accentColor: Color,
  onToast: (String) -> Unit,
  onClose: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  val palette = RhythmTheme
  val activity = LocalContext.current as? Activity
  var isSignUp by remember { mutableStateOf(false) }
  var name by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }
  var busy by remember { mutableStateOf(false) }
  var inlineError by remember { mutableStateOf<String?>(null) }

  val transition = rememberInfiniteTransition(label = "authAurora")
  val orbPhase by transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(7200), RepeatMode.Reverse),
    label = "orbPhase",
  )
  val eqBreath by transition.animateFloat(
    initialValue = 0.65f,
    targetValue = 1.0f,
    animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
    label = "eqBreath",
  )

  val bgBase = if (palette.isDark) Color(0xFF07050A) else Color(0xFFF6F5F8)
  val cardBg = if (palette.isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.88f)
  val cardBorder = if (palette.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
  val fieldBg = if (palette.isDark) Color.Black.copy(alpha = 0.34f) else Color(0xFFF1F1F5)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(bgBase),
  ) {
    // Breathing multi-layered aurora backdrop
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      drawRect(
        brush = Brush.radialGradient(
          colors = listOf(
            accentColor.copy(alpha = if (palette.isDark) 0.42f else 0.18f),
            Color.Transparent,
          ),
          center = Offset(w * (0.20f + 0.18f * orbPhase), h * (0.14f + 0.08f * orbPhase)),
          radius = w * 0.95f,
        ),
      )
      drawRect(
        brush = Brush.radialGradient(
          colors = listOf(
            palette.accentSoft.copy(alpha = if (palette.isDark) 0.24f else 0.12f),
            Color.Transparent,
          ),
          center = Offset(w * (0.86f - 0.16f * orbPhase), h * (0.78f - 0.10f * orbPhase)),
          radius = w * 0.90f,
        ),
      )
      // Subtle acoustic concentric rings behind the brand badge
      val ringCenter = Offset(w * 0.5f, h * 0.20f)
      for (i in 1..3) {
        drawCircle(
          color = accentColor.copy(alpha = (if (palette.isDark) 0.10f else 0.07f) / i),
          radius = (72f + i * 54f) * (0.94f + 0.06f * orbPhase),
          center = ringCenter,
          style = Stroke(width = 1.5f),
        )
      }
    }

    // Top-right close button
    IconButton(
      onClick = onClose,
      modifier = Modifier
        .align(Alignment.TopEnd)
        .statusBarsPadding()
        .padding(top = 8.dp, end = 12.dp)
        .size(40.dp)
        .clip(CircleShape)
        .background(if (palette.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)),
    ) {
      Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      // Glowing RhythmX brand emblem
      Box(
        modifier = Modifier
          .size(76.dp)
          .graphicsLayer {
            val s = 0.97f + 0.04f * eqBreath
            scaleX = s
            scaleY = s
          }
          .clip(RoundedCornerShape(24.dp))
          .background(
            Brush.linearGradient(
              listOf(palette.accentStrong, accentColor, Color(0xFFFF758F)),
            ),
          )
          .border(1.2.dp, Color.White.copy(alpha = 0.36f), RoundedCornerShape(24.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.GraphicEq,
          contentDescription = "RhythmX",
          tint = Color.White,
          modifier = Modifier.size(38.dp),
        )
      }

      Spacer(Modifier.height(16.dp))

      Text(
        text = "RhythmX",
        color = palette.textPrimary,
        fontSize = 32.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = (-0.5).sp,
      )
      Text(
        text = if (authUser != null) "Your cloud studio is synced" else "Feel every beat. Sync every moment.",
        color = palette.textSecondary,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
      )

      Spacer(Modifier.height(26.dp))

      // Glassmorphic auth card
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(28.dp))
          .background(cardBg)
          .border(1.dp, cardBorder, RoundedCornerShape(28.dp))
          .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp),
      ) {
        if (authUser != null) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Box(
              modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(palette.accentStrong, accentColor))),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = authUser.displayName.firstOrNull()?.uppercase() ?: "R",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(authUser.displayName, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
              Text(authUser.email, fontSize = 13.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
              Spacer(Modifier.height(4.dp))
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(14.dp))
                Text("Cloud Sync Active", color = Color(0xFF34D399), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
              }
            }
          }

          Spacer(Modifier.height(6.dp))

          Button(
            onClick = {
              scope.launch {
                authManager.signOut()
                onToast("Signed out")
                onClose()
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = fieldBg, contentColor = palette.textPrimary),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).border(0.75.dp, cardBorder, RoundedCornerShape(16.dp)),
          ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Text("Sign Out", color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
          }
        } else {
          // Segmented Sign In / Sign Up switcher
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .height(44.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(fieldBg)
              .padding(4.dp),
          ) {
            listOf(false to "Sign In", true to "Create Account").forEach { (tabIsSignUp, label) ->
              val active = isSignUp == tabIsSignUp
              Box(
                modifier = Modifier
                  .weight(1f)
                  .fillMaxSize()
                  .clip(RoundedCornerShape(10.dp))
                  .background(if (active) accentColor else Color.Transparent)
                  .clickable {
                    isSignUp = tabIsSignUp
                    inlineError = null
                  },
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  label,
                  color = if (active) palette.onAccent else palette.textSecondary,
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }

          // Prominent Google Sign-In pill
          if (activity != null) {
            Button(
              onClick = {
                scope.launch {
                  busy = true
                  inlineError = null
                  runCatching { authManager.signInWithGoogle(activity) }
                    .onSuccess {
                      onToast("Welcome ${it.displayName}!")
                      onClose()
                    }
                    .onFailure {
                      inlineError = it.message ?: "Google Sign-In cancelled"
                    }
                  busy = false
                }
              },
              enabled = !busy,
              colors = ButtonDefaults.buttonColors(
                containerColor = if (palette.isDark) Color.White else palette.textPrimary,
                contentColor = if (palette.isDark) Color(0xFF0A0A0D) else Color.White,
              ),
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(22.dp)
                  .clip(CircleShape)
                  .background(if (palette.isDark) Color(0xFFF3F4F6) else Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
              ) {
                Text("G", color = Color(0xFFEA4335), fontSize = 13.sp, fontWeight = FontWeight.Black)
              }
              Spacer(Modifier.width(10.dp))
              Text("Continue with Google", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
          }

          // Subtle OR divider
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = cardBorder)
            Text("OR", color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            HorizontalDivider(modifier = Modifier.weight(1f), color = cardBorder)
          }

          val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = fieldBg,
            unfocusedContainerColor = fieldBg,
            focusedBorderColor = accentColor,
            unfocusedBorderColor = cardBorder,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            focusedLabelColor = accentColor,
            unfocusedLabelColor = palette.textSecondary,
            cursorColor = accentColor,
          )

          AnimatedVisibility(visible = isSignUp) {
            OutlinedTextField(
              value = name,
              onValueChange = { name = it; inlineError = null },
              label = { Text("Display Name") },
              leadingIcon = { Icon(Icons.Rounded.Person, null, tint = palette.textSecondary) },
              singleLine = true,
              shape = RoundedCornerShape(16.dp),
              colors = fieldColors,
              modifier = Modifier.fillMaxWidth(),
            )
          }

          OutlinedTextField(
            value = email,
            onValueChange = { email = it; inlineError = null },
            label = { Text("Email address") },
            leadingIcon = { Icon(Icons.Rounded.Email, null, tint = palette.textSecondary) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
          )

          OutlinedTextField(
            value = password,
            onValueChange = { password = it; inlineError = null },
            label = { Text("Password") },
            leadingIcon = { Icon(Icons.Rounded.Lock, null, tint = palette.textSecondary) },
            trailingIcon = {
              IconButton(onClick = { showPassword = !showPassword }) {
                Icon(
                  imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                  contentDescription = if (showPassword) "Hide password" else "Show password",
                  tint = palette.textSecondary,
                )
              }
            },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
          )

          AnimatedVisibility(visible = !inlineError.isNullOrBlank()) {
            Text(
              text = inlineError.orEmpty(),
              color = Color(0xFFFF6B81),
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Medium,
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFE11D48).copy(alpha = 0.16f))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            )
          }

          val submitEnabled = !busy && email.isNotBlank() && password.length >= 6
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(
                if (submitEnabled) {
                  Brush.horizontalGradient(listOf(palette.accentStrong, accentColor))
                } else {
                  Brush.horizontalGradient(listOf(fieldBg, fieldBg))
                },
              )
              .clickable(enabled = submitEnabled) {
                scope.launch {
                  busy = true
                  inlineError = null
                  runCatching {
                    if (isSignUp) authManager.signUpWithEmail(email, password, name)
                    else authManager.signInWithEmail(email, password)
                  }.onSuccess {
                    onToast("Signed in as ${it.displayName}")
                    onClose()
                  }.onFailure {
                    inlineError = it.message ?: "Authentication error"
                  }
                  busy = false
                }
              },
            contentAlignment = Alignment.Center,
          ) {
            if (busy) {
              CircularProgressIndicator(color = palette.onAccent, strokeWidth = 2.4.dp, modifier = Modifier.size(22.dp))
            } else {
              Text(
                if (isSignUp) "Create Account" else "Sign In",
                color = if (submitEnabled) palette.onAccent else palette.textSecondary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Black,
              )
            }
          }

          if (!isSignUp) {
            TextButton(
              onClick = {
                if (email.isBlank()) {
                  inlineError = "Enter your email address first to receive a reset link."
                  return@TextButton
                }
                scope.launch {
                  inlineError = null
                  runCatching { authManager.sendPasswordReset(email) }
                    .onSuccess { onToast("Reset link sent to $email") }
                    .onFailure { inlineError = it.message ?: "Reset failed" }
                }
              },
              modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
              Text("Forgot password?", color = palette.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
          }
        }
      }

      Spacer(Modifier.height(18.dp))

      Text(
        text = "Encrypted sync for likes, library & Listen Together rooms",
        color = palette.textSecondary.copy(alpha = 0.78f),
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
      )
    }
  }
}

private enum class SettingsHubSection {
  HUB,
  AI_HUB,
  EXTENSIONS,
  WRAPPED,
  PREFERENCES,
  ABOUT,
}

@Composable
private fun SettingsSheetContent(
  vm: RhythmXViewModel,
  playback: PlaybackSlice,
  catalog: CatalogSlice,
  authUser: AuthUserSnapshot?,
  accentColor: Color,
  onOpenSupport: () -> Unit,
  onOpenAuth: () -> Unit,
  onRequestNotificationPermission: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  var section by remember { mutableStateOf(SettingsHubSection.HUB) }
  var showWhatsNewBanner by remember { mutableStateOf(true) }
  var showChangelogDetail by remember { mutableStateOf(false) }
  var profileName by remember(authUser?.displayName) { mutableStateOf(authUser?.displayName.orEmpty()) }
  var confirmDeleteAccount by remember { mutableStateOf(false) }

  AnimatedContent(targetState = section, label = "settingsHubNav") { activeSection ->
    when (activeSection) {
      SettingsHubSection.HUB -> {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Text("Settings", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White)

          AnimatedVisibility(visible = showWhatsNewBanner) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                  Brush.horizontalGradient(
                    listOf(accentColor.copy(alpha = 0.28f), Color(0x33EC4899)),
                  ),
                )
                .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                .clickable { showChangelogDetail = !showChangelogDetail }
                .padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                  Text("What's New in RhythmX 2.0", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                IconButton(
                  onClick = { showWhatsNewBanner = false },
                  modifier = Modifier.size(26.dp),
                ) {
                  Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                }
              }
              Text(
                text = "Listen Together zero-jitter sync, 11 curated mood waves, animated rosette play pill & 4096-pt visualizer.",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 12.sp,
                lineHeight = 16.sp,
              )
              if (showChangelogDetail) {
                Text(
                  text = "• Tap Listen Together on Home for real-time synced rooms\n• Browse Workout, Feel Good, Focus, Sleep & more pills\n• Full offline downloads hub built in",
                  color = Color.White.copy(alpha = 0.9f),
                  fontSize = 11.sp,
                  lineHeight = 16.sp,
                )
              }
            }
          }

          Text(
            text = "ACCOUNT",
            color = Color.White.copy(alpha = 0.52f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
          )

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(20.dp))
              .background(Color.White.copy(alpha = 0.06f))
              .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
              .clickable(onClick = onOpenAuth)
              .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (authUser != null) accentColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.1f)),
              contentAlignment = Alignment.Center,
            ) {
              if (authUser != null) {
                Text(
                  text = authUser.displayName.firstOrNull()?.uppercase() ?: "R",
                  color = Color.White,
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Black,
                )
              } else {
                Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = authUser?.displayName ?: "Sign in to sync",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = authUser?.email ?: "Sync cloud tracks, liked playlists & rooms",
                color = Color.White.copy(alpha = 0.58f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = Color.White.copy(alpha = 0.55f))
          }

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(22.dp))
              .background(Color.White.copy(alpha = 0.06f))
              .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp)),
          ) {
            SettingsHubRow(
              icon = Icons.Rounded.AutoAwesome,
              title = "AI Hub",
              subtitle = "Smart mood waves & live lyrics automation",
              accentColor = accentColor,
              onClick = { section = SettingsHubSection.AI_HUB },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.06f)))
            SettingsHubRow(
              icon = Icons.Rounded.Extension,
              title = "Extensions",
              subtitle = "8D Spatial Orbit, FFT Visualizer & Listen Together",
              accentColor = Color(0xFF38BDF8),
              onClick = { section = SettingsHubSection.EXTENSIONS },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.06f)))
            SettingsHubRow(
              icon = Icons.Rounded.GraphicEq,
              title = "RhythmX Wrapped 2026",
              subtitle = "${catalog.recentSongs.size} played • ${catalog.likedIds.size} liked • ${catalog.downloadedSongs.size} offline",
              accentColor = Color(0xFFF472B6),
              onClick = { section = SettingsHubSection.WRAPPED },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.06f)))
            SettingsHubRow(
              icon = Icons.Rounded.Settings,
              title = "Settings",
              subtitle = "Audio quality, crossfade, theme & cache",
              accentColor = Color.White,
              onClick = { section = SettingsHubSection.PREFERENCES },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.06f)))
            SettingsHubRow(
              icon = Icons.Rounded.Info,
              title = "About",
              subtitle = "Engine info, Support Hub & release notes",
              trailingText = "v${BuildConfig.VERSION_NAME}",
              accentColor = Color(0xFFA7F3D0),
              onClick = { section = SettingsHubSection.ABOUT },
            )
          }

          Text(
            text = "Crafted for Pure Rhythm • v${BuildConfig.VERSION_NAME}",
            color = Color.White.copy(alpha = 0.44f),
            fontSize = 11.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp),
          )
        }
      }

      SettingsHubSection.AI_HUB -> {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          SettingsSubHeader(title = "AI Hub", onBack = { section = SettingsHubSection.HUB })
          Text(
            text = "Instant Smart Mood Mixes & Flow",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
          )
          Button(
            onClick = {
              vm.updateModals { it.copy(showSettingsSheet = false) }
              vm.collapsePlayer()
              vm.selectTab(AppTab.MUSIC_FLOW)
            },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF120408)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Launch Music Flow (For You)", fontWeight = FontWeight.Bold)
          }
          Text(
            text = "Launch a curated mood queue tuned from the catalog metadata.",
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 12.sp,
          )
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(
              HomeCategory.WORKOUT,
              HomeCategory.FEEL_GOOD,
              HomeCategory.ENERGIZED,
              HomeCategory.RELAX,
              HomeCategory.FOCUS,
              HomeCategory.SLEEP,
            ).forEach { moodCat ->
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(accentColor.copy(alpha = 0.18f))
                  .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape)
                  .clickable {
                    val pool = categorizeSongs(catalog.songs, moodCat)
                    vm.selectHomeCategory(moodCat)
                    vm.selectTab(AppTab.HOME)
                    if (pool.isNotEmpty()) vm.playSong(pool.first(), pool, openExpanded = false)
                    vm.updateModals { it.copy(showSettingsSheet = false) }
                    vm.showToast("Loaded ${moodCat.label} Smart Mix")
                  }
                  .padding(horizontal = 14.dp, vertical = 8.dp),
              ) {
                Text("${moodCat.label} Mix", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Auto-open Lyrics on play", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
              Text("Fetches synced LRC lyrics automatically", color = Color.White.copy(alpha = 0.56f), fontSize = 11.sp)
            }
            Switch(checked = catalog.autoShowLyrics, onCheckedChange = { vm.setAutoShowLyrics(it) })
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("8D Spatial Orbit Audio", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
              Text("Real-time headphone pan DSP circuit", color = Color.White.copy(alpha = 0.56f), fontSize = 11.sp)
            }
            Switch(checked = playback.is8DEnabled, onCheckedChange = { vm.toggle8DMode() })
          }
        }
      }

      SettingsHubSection.EXTENSIONS -> {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          SettingsSubHeader(title = "Extensions", onBack = { section = SettingsHubSection.HUB })

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("8D Spatial Panning DSP", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
              Text("Stereo spatial rotation active in ExoPlayer pipeline", color = Color.White.copy(alpha = 0.56f), fontSize = 11.sp)
            }
            Switch(checked = playback.is8DEnabled, onCheckedChange = { vm.toggle8DMode() })
          }

          SettingsOptionChips(
            title = "Visualizer Spectrum Palette",
            options = VisualizerTheme.entries.map { it to it.label },
            selected = catalog.visualizerTheme,
            accentColor = accentColor,
            onSelect = vm::setVisualizerTheme,
          )

          SettingsOptionChips(
            title = "Dynamic UI Palette Style",
            options = DynamicPaletteMode.entries.map { it to it.label },
            selected = catalog.paletteMode,
            accentColor = accentColor,
            onSelect = vm::setPaletteMode,
          )

          Button(
            onClick = {
              vm.updateModals { it.copy(showSettingsSheet = false) }
              vm.collapsePlayer()
              vm.selectTab(AppTab.LISTEN_TOGETHER)
            },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF0A0A0D)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Open Listen Together Sync", fontWeight = FontWeight.Bold)
          }
        }
      }

      SettingsHubSection.WRAPPED -> {
        val samplePool = remember(catalog.recentSongs, catalog.songs) {
          catalog.recentSongs.ifEmpty { catalog.songs }
        }
        val topArtists = remember(samplePool) {
          samplePool.groupingBy { it.resolvedArtist }.eachCount().entries.sortedByDescending { it.value }.take(4)
        }
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          SettingsSubHeader(title = "RhythmX Wrapped 2026", onBack = { section = SettingsHubSection.HUB })

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
              "Recent" to catalog.recentSongs.size.toString(),
              "Liked" to catalog.likedIds.size.toString(),
              "Offline" to catalog.downloadedSongs.size.toString(),
            ).forEach { (lbl, valStr) ->
              Column(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(18.dp))
                  .background(Color.White.copy(alpha = 0.06f))
                  .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
                  .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Text(valStr, color = accentColor, fontSize = 20.sp, fontWeight = FontWeight.Black)
                Text(lbl, color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
              }
            }
          }

          Text("Top Artists in Your Orbit", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
          if (topArtists.isEmpty()) {
            Text("Play a few tracks to build your live Wrapped profile.", color = Color.White.copy(alpha = 0.56f), fontSize = 12.sp)
          } else {
            topArtists.forEachIndexed { idx, entry ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(Color.White.copy(alpha = 0.05f))
                  .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("${idx + 1}. ${entry.key}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("${entry.value} tracks", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            }
          }

          if (samplePool.isNotEmpty()) {
            Button(
              onClick = {
                vm.playSong(samplePool.first(), samplePool, openExpanded = true)
                vm.updateModals { it.copy(showSettingsSheet = false) }
              },
              shape = CircleShape,
              colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF0A0A0D)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Replay Your #1 Track", fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      SettingsHubSection.PREFERENCES -> {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          SettingsSubHeader(title = "Audio & Visual Preferences", onBack = { section = SettingsHubSection.HUB })

          if (authUser != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = profileName,
                onValueChange = { profileName = it },
                label = { Text("Artist / Listener Name") },
                singleLine = true,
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
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF0A0A0D)),
              ) { Text("Save") }
            }
          }

          SettingsOptionChips(
            title = "Dynamic Palette Style",
            options = DynamicPaletteMode.entries.map { it to it.label },
            selected = catalog.paletteMode,
            accentColor = accentColor,
            onSelect = vm::setPaletteMode,
          )

          SettingsOptionChips(
            title = "Visualizer Spectrum Palette",
            options = VisualizerTheme.entries.map { it to it.label },
            selected = catalog.visualizerTheme,
            accentColor = accentColor,
            onSelect = vm::setVisualizerTheme,
          )

          SettingsOptionChips(
            title = "Streaming Audio Quality",
            options = StreamingQuality.entries.map { it to it.label },
            selected = catalog.streamingQuality,
            accentColor = accentColor,
            onSelect = vm::setStreamingQuality,
          )

          Column {
            Text("Crossfade Envelope: ${catalog.crossfadeSeconds}s", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
            Slider(
              value = catalog.crossfadeSeconds.toFloat(),
              onValueChange = { vm.setCrossfadeSeconds(it.toInt()) },
              valueRange = 0f..12f,
              steps = 11,
              colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Auto-open Lyrics view on play", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            Switch(checked = catalog.autoShowLyrics, onCheckedChange = { vm.setAutoShowLyrics(it) })
          }

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(18.dp))
              .background(Color.White.copy(alpha = 0.05f))
              .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(18.dp))
              .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "NOTIFICATIONS & MOOD ALERTS",
              color = accentColor,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.7.sp,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("App Update Alerts", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text("Notify when a new RhythmX update drops", fontSize = 11.sp, color = Color.White.copy(alpha = 0.56f))
              }
              Switch(
                checked = catalog.appUpdateNotificationsEnabled,
                onCheckedChange = vm::setAppUpdateNotificationsEnabled,
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Trending & Mood Picks (Hindi/Eng)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text("Periodic new songs & feel-good mood reminders", fontSize = 11.sp, color = Color.White.copy(alpha = 0.56f))
              }
              Switch(
                checked = catalog.trendingMoodNotificationsEnabled,
                onCheckedChange = vm::setTrendingMoodNotificationsEnabled,
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (!catalog.notificationsGranted) {
                Button(
                  onClick = onRequestNotificationPermission,
                  shape = CircleShape,
                  colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF0A0A0D)),
                  modifier = Modifier.weight(1f),
                ) {
                  Text("Allow Alerts", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
              } else {
                OutlinedButton(
                  onClick = vm::triggerTestBilingualNotification,
                  shape = CircleShape,
                  modifier = Modifier.weight(1f),
                ) {
                  Text("Test Mood/Trend", fontSize = 11.sp)
                }
                OutlinedButton(
                  onClick = vm::triggerTestUpdateNotification,
                  shape = CircleShape,
                  modifier = Modifier.weight(1f),
                ) {
                  Text("Test Update Alert", fontSize = 11.sp)
                }
              }
            }
            if (catalog.notificationsGranted) {
              OutlinedButton(
                onClick = vm::triggerTestPlayLaunchNotification,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text("Preview Feb 11 Launch Countdown", fontSize = 11.sp, color = accentColor)
              }
            }
          }

          OutlinedButton(
            onClick = vm::clearLocalCache,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Clear Audio & Artwork Cache")
          }

          if (authUser != null) {
            TextButton(
              onClick = { confirmDeleteAccount = true },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Delete Account & Data", color = Color(0xFFFB7185), fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      SettingsHubSection.ABOUT -> {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          SettingsSubHeader(title = "About RhythmX", onBack = { section = SettingsHubSection.HUB })

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(20.dp))
              .background(Color.White.copy(alpha = 0.06f))
              .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text("RhythmX Native Android", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("Version ${BuildConfig.VERSION_NAME}", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(
              text = "Built purely with Kotlin, Jetpack Compose, Haze Liquid Glass, ExoPlayer Media3, 4096-pt FFT DSP, and Pusher WebSockets.",
              color = Color.White.copy(alpha = 0.65f),
              fontSize = 12.sp,
              lineHeight = 17.sp,
            )
          }

          OutlinedButton(
            onClick = { vm.checkForAppUpdate(manual = true) },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Check for App Updates")
          }

          OutlinedButton(
            onClick = onOpenSupport,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Open Support Hub & Feedback")
          }
        }
      }
    }
  }

  if (confirmDeleteAccount) {
    AlertDialog(
      onDismissRequest = { confirmDeleteAccount = false },
      title = { Text("Delete Account Permanently?") },
      text = { Text("Your uploaded tracks, profile, and cloud likes will be deleted.") },
      confirmButton = {
        Button(
          onClick = {
            confirmDeleteAccount = false
            scope.launch {
              runCatching { vm.authManager.deleteAccountFromBackendAndFirebase(vm.api) }
                .onSuccess {
                  vm.updateModals { it.copy(showSettingsSheet = false) }
                  vm.refreshCatalog()
                  vm.showToast("Account deleted cleanly")
                }
                .onFailure { vm.showToast(it.message ?: "Account deletion requires recent login") }
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
        ) { Text("Delete Everything", color = Color.White) }
      },
      dismissButton = {
        TextButton(onClick = { confirmDeleteAccount = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun SettingsSubHeader(
  title: String,
  onBack: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
      Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Back", tint = Color.White)
    }
    Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
  }
}

@Composable
private fun SettingsHubRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  accentColor: Color,
  trailingText: String? = null,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier = Modifier
        .size(36.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(accentColor.copy(alpha = 0.16f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(19.dp))
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
      Text(subtitle, color = Color.White.copy(alpha = 0.56f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    if (!trailingText.isNullOrBlank()) {
      Text(trailingText, color = Color.White.copy(alpha = 0.56f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = Color.White.copy(alpha = 0.5f))
  }
}

@Composable
private fun <T> SettingsOptionChips(
  title: String,
  options: List<Pair<T, String>>,
  selected: T,
  accentColor: Color,
  onSelect: (T) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
    Row(
      modifier = Modifier.horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      options.forEach { (item, label) ->
        val isSelected = selected == item
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(if (isSelected) accentColor else Color.White.copy(alpha = 0.08f))
            .clickable { onSelect(item) }
            .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
          Text(
            text = label,
            color = if (isSelected) Color(0xFF0A0A0D) else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

@Composable
private fun SupportSheetContent(
  api: RhythmXApi,
  authUser: AuthUserSnapshot?,
  accentColor: Color,
  onToast: (String) -> Unit,
  onClose: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  val palette = RhythmTheme
  var name by remember { mutableStateOf(authUser?.displayName.orEmpty()) }
  var email by remember { mutableStateOf(authUser?.email.orEmpty()) }
  var message by remember { mutableStateOf("") }
  var sending by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp, vertical = 10.dp)
      .padding(bottom = 26.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text("RhythmX Support Hub", color = palette.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Black)
    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("How can we help?") }, minLines = 3, modifier = Modifier.fillMaxWidth())
    Button(
      onClick = {
        scope.launch {
          sending = true
          runCatching { api.submitSupportMessage(name, email, message) }
            .onSuccess {
              onToast("Message sent to RhythmX team!")
              onClose()
            }
            .onFailure { onToast(it.message ?: "Could not send message") }
          sending = false
        }
      },
      enabled = !sending && name.isNotBlank() && email.contains('@') && message.isNotBlank(),
      colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = palette.onAccent),
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier.fillMaxWidth().height(48.dp),
    ) {
      Text("Send Support Ticket", fontWeight = FontWeight.Black)
    }
  }
}

@Composable
private fun QueueSheetContent(
  playback: PlaybackSlice,
  accentColor: Color,
  resolveUrl: (String?) -> String,
  onClearQueue: () -> Unit,
  onStartMix: () -> Unit = {},
  onSelectTrack: (SongDto) -> Unit,
) {
  val palette = RhythmTheme
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 18.dp, vertical = 8.dp)
      .padding(bottom = 26.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Text("Up Next (${playback.queue.size})", color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Black)
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = onStartMix) { Text("Smart Mix", color = accentColor, fontWeight = FontWeight.Bold) }
        if (playback.queue.size > 1) {
          TextButton(onClick = onClearQueue) { Text("Clear", color = palette.textSecondary) }
        }
      }
    }
    Spacer(Modifier.height(10.dp))
    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
      itemsIndexed(playback.queue, key = { idx, s -> "q-$idx-${s.songKey}" }, contentType = { _, _ -> "queue-row" }) { _, s ->
        val active = playback.currentSong?.songKey == s.songKey
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) palette.rowActiveSurface else palette.rowSurface)
            .border(0.75.dp, if (active) palette.rowActiveBorder else palette.rowBorder, RoundedCornerShape(14.dp))
            .clickable { onSelectTrack(s) }
            .padding(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          RhythmArtwork(
            imageUrl = resolveUrl(s.imageUrl).takeIf { it.isNotBlank() },
            title = s.cleanTitle,
            accentColor = accentColor,
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)),
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(s.cleanTitle, color = if (active) palette.activeTitle else palette.textPrimary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(s.resolvedArtist, color = palette.textSecondary, fontSize = 12.sp, maxLines = 1)
          }
        }
      }
    }
  }
}

@Composable
private fun AudioControlsSheetContent(
  speed: Float,
  is8D: Boolean,
  isMuted: Boolean,
  paletteMode: DynamicPaletteMode,
  visualizerTheme: VisualizerTheme,
  accentColor: Color,
  onSetSpeed: (Float) -> Unit,
  onToggle8D: () -> Unit,
  onToggleMute: () -> Unit,
  onSelectPalette: (DynamicPaletteMode) -> Unit,
  onSelectVisualizerTheme: (VisualizerTheme) -> Unit,
  onOpenSongDna: () -> Unit = {},
) {
  val palette = RhythmTheme
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp, vertical = 10.dp)
      .padding(bottom = 26.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text("Studio Controls", color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Black)

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Box(
        modifier = Modifier
          .weight(1f)
          .clip(RoundedCornerShape(14.dp))
          .background(if (isMuted) palette.accentStrong else palette.wellSurface)
          .clickable(onClick = onToggleMute)
          .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (isMuted) "Muted" else "Sound On",
          color = if (isMuted) palette.onAccent else palette.textPrimary,
          fontWeight = FontWeight.Bold,
          fontSize = 12.sp,
        )
      }
      Box(
        modifier = Modifier
          .weight(1f)
          .clip(RoundedCornerShape(14.dp))
          .background(if (is8D) accentColor else palette.wellSurface)
          .clickable(onClick = onToggle8D)
          .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (is8D) "8D ON" else "8D OFF",
          color = if (is8D) palette.onAccent else palette.textPrimary,
          fontWeight = FontWeight.Bold,
          fontSize = 12.sp,
        )
      }
    }

    Text("Dynamic Palette", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.textSecondary)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      DynamicPaletteMode.entries.chunked(3).forEach { rowModes ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          rowModes.forEach { mode ->
            val selected = paletteMode == mode
            Box(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) accentColor else palette.chipContainer)
                .clickable { onSelectPalette(mode) }
                .padding(vertical = 8.dp, horizontal = 4.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = mode.label.uppercase(),
                color = if (selected) palette.onAccent else palette.textSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }

    Text("Visualizer Theme", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.textSecondary)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      VisualizerTheme.entries.forEach { t ->
        val selected = visualizerTheme == t
        Box(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accentColor else palette.chipContainer)
            .clickable { onSelectVisualizerTheme(t) }
            .padding(vertical = 7.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(t.label.uppercase(), color = if (selected) palette.onAccent else palette.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
      }
    }

    Text("Playback Speed", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.textSecondary)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { sp ->
        val selected = speed == sp
        Box(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accentColor else palette.wellSurface)
            .clickable { onSetSpeed(sp) }
            .padding(vertical = 10.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text("${sp}x", color = if (selected) palette.onAccent else palette.textPrimary, fontWeight = FontWeight.Bold)
        }
      }
    }

    Button(
      onClick = onOpenSongDna,
      shape = CircleShape,
      colors = ButtonDefaults.buttonColors(containerColor = palette.wellSurface, contentColor = palette.textPrimary),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(8.dp))
      Text("Inspect Song DNA & Credits", fontWeight = FontWeight.Bold)
    }
  }
}

/**
 * Echo-Music Song DNA Slide-Up Sheet: artwork hero, performers/writers, release metadata,
 * sound engine telemetry, Behind-the-Track story, and Wikipedia artist bio.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SongDnaSheetContent(
  song: SongDto,
  lyricsInsights: LyricsInsightsSlice,
  crossfadeSeconds: Int,
  is8DEnabled: Boolean,
  isFollowed: Boolean,
  accentColor: Color,
  resolveUrl: (String?) -> String,
  onToggleFollow: () -> Unit,
  onClose: () -> Unit,
) {
  val context = LocalContext.current
  val palette = RhythmTheme
  val insights = lyricsInsights.insights
  val artUrl = resolveUrl(insights?.artworkUrl ?: song.imageUrl).takeIf { it.isNotBlank() }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp, vertical = 10.dp)
      .padding(bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
        Text("Song DNA", fontSize = 22.sp, fontWeight = FontWeight.Black, color = palette.textPrimary)
      }
      IconButton(onClick = onClose) {
        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.textSecondary)
      }
    }

    // Track Hero Card
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(palette.cardContainer)
        .border(1.dp, palette.rowBorder, RoundedCornerShape(20.dp))
        .padding(14.dp),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      RhythmArtwork(
        imageUrl = artUrl,
        title = song.cleanTitle,
        accentColor = accentColor,
        modifier = Modifier.size(72.dp).clip(RoundedCornerShape(14.dp)),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(song.cleanTitle, color = palette.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(insights?.artistName ?: song.resolvedArtist, color = palette.textSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val albumLabel = insights?.albumName ?: song.language
        Text(albumLabel, color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      Box(
        modifier = Modifier
          .clip(CircleShape)
          .background(
            if (isFollowed) Brush.horizontalGradient(listOf(palette.accentStrong, palette.accent))
            else Brush.horizontalGradient(listOf(palette.wellSurface, palette.wellSurface)),
          )
          .clickable(onClick = onToggleFollow)
          .padding(horizontal = 12.dp, vertical = 6.dp),
      ) {
        Text(if (isFollowed) "Following" else "+ Follow", color = if (isFollowed) palette.onAccent else palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
      }
    }

    // Metadata Tags
    val dnaTags = buildList {
      insights?.albumName?.let { add("Album" to it) }
      insights?.genre?.let { add("Genre" to it) }
      insights?.releaseYear?.let { add("Released" to it) }
      insights?.country?.let { add("Origin" to it) }
      add("Language" to song.language)
      if (!song.mood.isNullOrBlank()) add("Mood" to song.mood)
    }
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      dnaTags.forEach { (k, v) ->
        Column(
          modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardContainer)
            .border(1.dp, palette.rowBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
          Text(k.uppercase(), color = palette.textMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
          Text(v, color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
      }
    }

    // Performers & Credits
    val credits = insights?.performers.orEmpty().ifEmpty { listOf(song.resolvedArtist) }
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(palette.wellSurface)
        .border(1.dp, palette.rowBorder, RoundedCornerShape(18.dp))
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Rounded.Album, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
        Text("Performers & Sound Engine", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
      }
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        credits.forEach { person ->
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(palette.softBadgeBg)
              .border(1.dp, palette.softBadgeBorder, CircleShape)
              .padding(horizontal = 10.dp, vertical = 5.dp),
          ) {
            Text(person, color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
          }
        }
      }
      val lyricsBadge = lyricsInsights.lyricsProvider?.uppercase() ?: if (lyricsInsights.lyrics.isNotEmpty()) "LRC" else "Scanning"
      val crossfadeText = if (crossfadeSeconds > 0) "${crossfadeSeconds}s Equal-Power" else "Gapless Direct"
      val dspText = if (is8DEnabled) "8D Orbit Active" else "Stereo Hi-Fi"
      Text(
        text = "DSP: $dspText • Fade: $crossfadeText • Lyrics: $lyricsBadge",
        color = palette.textMuted,
        fontSize = 11.sp,
      )
    }

    // Behind the Track
    val story = insights?.songStory
    if (!story.isNullOrBlank()) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(18.dp))
          .background(palette.wellSurface)
          .border(1.dp, palette.rowBorder, RoundedCornerShape(18.dp))
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text("Behind the Track", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(story, color = palette.textSecondary, fontSize = 12.sp, lineHeight = 18.sp)
      }
    }

    // Artist Bio
    val bio = insights?.artistBio
    if (!bio.isNullOrBlank()) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(18.dp))
          .background(palette.wellSurface)
          .border(1.dp, palette.rowBorder, RoundedCornerShape(18.dp))
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text("Artist Biography", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(bio, color = palette.textSecondary, fontSize = 12.sp, lineHeight = 18.sp)
        val wiki = insights.wikiUrl
        if (!wiki.isNullOrBlank()) {
          Row(
            modifier = Modifier
              .clip(CircleShape)
              .clickable {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(wiki))) }
              }
              .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text("Read full article on Wikipedia", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = accentColor, modifier = Modifier.size(13.dp))
          }
        }
      }
    } else if (lyricsInsights.isLoadingInsights) {
      Text("Resolving deep Song DNA & Wikipedia notes...", color = palette.textMuted, fontSize = 12.sp)
    }
  }
}

@Composable
private fun SleepTimerSheetContent(
  remainingSec: Int,
  accentColor: Color,
  onSelectMinutes: (Int) -> Unit,
) {
  val palette = RhythmTheme
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp, vertical = 10.dp)
      .padding(bottom = 26.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = if (remainingSec > 0) "Sleep Timer (${remainingSec / 60}m ${remainingSec % 60}s left)" else "Sleep Timer",
      color = palette.textPrimary,
      fontSize = 20.sp,
      fontWeight = FontWeight.Black,
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      listOf(0 to "Off", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "60m").forEach { (mins, label) ->
        Box(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.wellSurface)
            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .clickable { onSelectMinutes(mins) }
            .padding(vertical = 12.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(label, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
      }
    }
  }
}

@Composable
private fun EditSongDialog(
  song: SongDto,
  accentColor: Color,
  onDismiss: () -> Unit,
  onSave: (title: String, artist: String, language: String, mood: String, imageUrl: String?) -> Unit,
) {
  val palette = RhythmTheme
  var title by remember { mutableStateOf(song.cleanTitle) }
  var artist by remember { mutableStateOf(song.artist) }
  var language by remember { mutableStateOf(song.language) }
  var mood by remember { mutableStateOf(song.mood.orEmpty()) }
  var imageUrl by remember { mutableStateOf(song.imageUrl.orEmpty()) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = palette.dialogSurface,
    titleContentColor = palette.textPrimary,
    textContentColor = palette.textPrimary,
    title = { Text("Edit Track Details") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
        OutlinedTextField(value = artist, onValueChange = { artist = it }, label = { Text("Artist") }, singleLine = true)
        OutlinedTextField(value = language, onValueChange = { language = it }, label = { Text("Language") }, singleLine = true)
        OutlinedTextField(value = mood, onValueChange = { mood = it }, label = { Text("Mood") }, singleLine = true)
        OutlinedTextField(value = imageUrl, onValueChange = { imageUrl = it }, label = { Text("Cover URL") }, singleLine = true)
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(title, artist, language, mood, imageUrl) },
        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = palette.onAccent),
      ) {
        Text("Save Changes", fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel", color = palette.textPrimary) }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationConsentDialog(
  accentColor: Color,
  onNotNow: () -> Unit,
  onAllow: () -> Unit,
) {
  val palette = RhythmTheme
  BasicAlertDialog(
    onDismissRequest = onNotNow,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .padding(horizontal = 20.dp)
        .fillMaxWidth(),
      shape = RoundedCornerShape(28.dp),
      color = palette.dialogSurface,
      tonalElevation = 8.dp,
    ) {
      Column(
        modifier = Modifier
          .border(1.dp, palette.rowBorder, RoundedCornerShape(28.dp))
          .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = palette.cardContainerAlt,
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = accentColor.copy(alpha = if (palette.isDark) 0.20f else 0.14f),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.NotificationsActive,
                  contentDescription = null,
                  tint = accentColor,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = "Stay in Rhythm",
                  color = accentColor,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
            Text(
              text = "Enable Updates, Trending Hits & Mood Boosts",
              color = palette.textPrimary,
              fontSize = 19.sp,
              fontWeight = FontWeight.Bold,
              lineHeight = 25.sp,
            )
          }
        }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.wellSurface)
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "• App Updates: Get notified as soon as a new RhythmX release is ready before Play Store launch.",
            color = palette.textSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp,
          )
          Text(
            text = "• Trending Songs: New Hindi & English hits straight from Today's Charts.",
            color = palette.textSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp,
          )
          Text(
            text = "• Mood Boosters: Time-to-time bilingual (Hindi + English) feel-good reminders & status-bar Now Playing controls.",
            color = palette.textSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onNotNow, shape = RoundedCornerShape(18.dp)) {
            Text("Not now", color = palette.textSecondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
          }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = onAllow,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = palette.onAccent),
          ) {
            Text("Allow Notifications", fontSize = 14.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppUpdateAvailableDialog(
  info: AppUpdateMetadataDto,
  downloadProgress: Float?,
  downloadedBytes: Long,
  totalBytes: Long,
  isApkDownloaded: Boolean,
  mandatory: Boolean,
  onDismiss: () -> Unit,
  onUpdateClick: () -> Unit,
  onBrowserFallback: () -> Unit,
) {
  val palette = RhythmTheme
  val accentTint = if (palette.isDefaultCrimsonDark) Color(0xFF9EC5FF) else palette.accent
  val badgeBg = if (palette.isDefaultCrimsonDark) Color(0xFF1E4C91) else palette.softBadgeBg
  val badgeFg = if (palette.isDefaultCrimsonDark) Color(0xFFD6E4FF) else palette.softBadgeText
  val pillActionBg = if (palette.isDefaultCrimsonDark) Color(0xFFA8C7FA) else palette.accent
  val pillActionFg = if (palette.isDefaultCrimsonDark) Color(0xFF062E6F) else palette.onAccent

  BasicAlertDialog(
    onDismissRequest = { if (!mandatory) onDismiss() },
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      dismissOnBackPress = !mandatory,
      dismissOnClickOutside = !mandatory,
    ),
  ) {
    Surface(
      modifier = Modifier
        .padding(horizontal = 18.dp)
        .fillMaxWidth(),
      shape = RoundedCornerShape(28.dp),
      color = palette.dialogSurface,
      tonalElevation = 8.dp,
    ) {
      Column(
        modifier = Modifier
          .border(1.dp, palette.rowBorder, RoundedCornerShape(28.dp))
          .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Header Block: Update Badge + Version Heading
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = palette.cardContainerAlt,
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = badgeBg,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Refresh,
                  contentDescription = null,
                  tint = badgeFg,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = "Update available",
                  color = badgeFg,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }

            val verLabel = info.latestVersionName.trim().let {
              if (it.startsWith("v", ignoreCase = true)) it else "v$it"
            }
            Text(
              text = "Version $verLabel is available",
              color = palette.textPrimary,
              fontSize = 21.sp,
              fontWeight = FontWeight.Bold,
              lineHeight = 26.sp,
            )
          }
        }

        // Scrollable Inner Changelog Block matching Echo Material 3 Update Sheet
        if (info.summary.isNotBlank() || info.sections.isNotEmpty()) {
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 120.dp, max = 360.dp),
            shape = RoundedCornerShape(20.dp),
            color = palette.wellSurface,
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = "Changelog",
                color = accentTint,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
              )

              if (info.summary.isNotBlank()) {
                Text(
                  text = info.summary,
                  color = palette.textSecondary,
                  fontSize = 13.sp,
                  lineHeight = 19.sp,
                )
              }

              info.sections.forEach { sec ->
                if (sec.title.isNotBlank()) {
                  Text(
                    text = sec.title,
                    color = accentTint,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp),
                  )
                }
                sec.items.forEach { rawBullet ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Text(
                      text = "•",
                      color = accentTint,
                      fontSize = 14.sp,
                      fontWeight = FontWeight.Bold,
                    )
                    val colonIdx = rawBullet.indexOf(':')
                    val formatted = buildAnnotatedString {
                      if (colonIdx in 1..42) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = palette.textPrimary)) {
                          append(rawBullet.substring(0, colonIdx + 1))
                        }
                        append(rawBullet.substring(colonIdx + 1))
                      } else {
                        append(rawBullet)
                      }
                    }
                    Text(
                      text = formatted,
                      color = palette.textSecondary,
                      fontSize = 13.sp,
                      lineHeight = 19.sp,
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
              }
            }
          }
        }

        // Download Progress / Browser Fallback Bar
        if (downloadProgress != null) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (downloadProgress >= 0f) {
              LinearProgressIndicator(
                progress = { downloadProgress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = pillActionBg,
                trackColor = palette.rowBorder,
              )
            } else {
              LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = pillActionBg,
                trackColor = palette.rowBorder,
              )
            }
            val mbRead = downloadedBytes / (1024f * 1024f)
            val statusStr = if (totalBytes > 0L) {
              val mbTot = totalBytes / (1024f * 1024f)
              val pct = (downloadProgress * 100f).toInt().coerceIn(0, 100)
              String.format("Downloading update • %.1f / %.1f MB (%d%%)", mbRead, mbTot, pct)
            } else {
              String.format("Downloading update • %.1f MB...", mbRead)
            }
            Text(
              text = statusStr,
              color = accentTint,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
        } else {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = if (info.apkSizeLabel.isNotBlank()) "Direct APK • ${info.apkSizeLabel}" else "Direct APK update",
              color = palette.textMuted,
              fontSize = 11.sp,
            )
            Text(
              text = "Open in browser",
              color = accentTint.copy(alpha = 0.9f),
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onBrowserFallback)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }

        // Bottom Action Row: Next time | Update
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (!mandatory) {
            TextButton(
              onClick = onDismiss,
              shape = RoundedCornerShape(18.dp),
            ) {
              Text(
                text = "Next time",
                color = pillActionBg,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
            Spacer(Modifier.width(8.dp))
          }
          Button(
            onClick = onUpdateClick,
            enabled = downloadProgress == null,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = pillActionBg,
              contentColor = pillActionFg,
              disabledContainerColor = pillActionBg.copy(alpha = 0.4f),
              disabledContentColor = pillActionFg.copy(alpha = 0.7f),
            ),
          ) {
            Text(
              text = when {
                downloadProgress != null -> "Downloading..."
                isApkDownloaded -> "Install"
                else -> "Update"
              },
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceAssistantSheetContent(
  accentColor: Color,
  onExecuteCommand: (String) -> Unit,
  onClose: () -> Unit,
) {
  val context = LocalContext.current
  val palette = RhythmTheme
  var isListening by remember { mutableStateOf(false) }
  var partialText by remember { mutableStateOf("") }
  var statusText by remember { mutableStateOf("Tap mic and speak naturally") }
  var rmsLevel by remember { mutableFloatStateOf(0f) }
  var typedCommand by remember { mutableStateOf("") }
  var recognizerRef by remember { mutableStateOf<SpeechRecognizer?>(null) }

  val animRms by animateFloatAsState(
    targetValue = if (isListening) rmsLevel.coerceIn(0.15f, 1f) else 0.08f,
    animationSpec = tween(durationMillis = 110),
    label = "voiceRms",
  )

  val fallbackLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.StartActivityForResult(),
  ) { res ->
    val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
    if (!spoken.isNullOrBlank()) {
      onExecuteCommand(spoken)
    }
  }

  fun startDirectRecognizer() {
    if (!SpeechRecognizer.isRecognitionAvailable(context)) {
      val fallbackIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a song, mood, or RhythmX command")
      }
      runCatching { fallbackLauncher.launch(fallbackIntent) }
        .onFailure { statusText = "Speech service unavailable — use quick commands below" }
      return
    }

    runCatching {
      recognizerRef?.destroy()
      val sr = SpeechRecognizer.createSpeechRecognizer(context)
      recognizerRef = sr
      sr.setRecognitionListener(object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
          isListening = true
          statusText = "Listening…"
        }

        override fun onBeginningOfSpeech() {
          statusText = "Hearing your voice…"
        }

        override fun onRmsChanged(rmsdB: Float) {
          rmsLevel = ((rmsdB + 2f) / 12f).coerceIn(0.1f, 1f)
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
          isListening = false
          statusText = "Processing command…"
        }

        override fun onError(error: Int) {
          isListening = false
          rmsLevel = 0f
          statusText = when (error) {
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT, -> "Didn't catch that — tap mic to try again"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission needed"
            else -> "Tap mic again or type a command below"
          }
        }

        override fun onResults(results: Bundle?) {
          isListening = false
          val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
          if (!text.isNullOrBlank()) {
            onExecuteCommand(text)
          } else {
            statusText = "No speech recognized — tap mic to try again"
          }
        }

        override fun onPartialResults(partialResults: Bundle?) {
          val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
          if (!partial.isNullOrBlank()) {
            partialText = partial
          }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
      })

      val recIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
      }
      isListening = true
      partialText = ""
      sr.startListening(recIntent)
    }.onFailure {
      isListening = false
      statusText = "Tap a quick command or enter song below"
    }
  }

  val permLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) startDirectRecognizer() else statusText = "Allow Microphone to use Voice DJ"
  }

  fun triggerMic() {
    if (isListening) {
      recognizerRef?.stopListening()
      isListening = false
      return
    }
    val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    if (hasMic) {
      startDirectRecognizer()
    } else {
      permLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
  }

  LaunchedEffect(Unit) {
    val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    if (hasMic && SpeechRecognizer.isRecognitionAvailable(context)) {
      startDirectRecognizer()
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      runCatching { recognizerRef?.destroy() }
      recognizerRef = null
    }
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 22.dp, vertical = 14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
        Text("RhythmX Voice AI DJ", color = palette.textPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
      }
      IconButton(onClick = onClose) {
        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.textSecondary)
      }
    }

    Box(
      modifier = Modifier
        .size(136.dp)
        .clickable { triggerMic() },
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.size(136.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseR = size.minDimension * 0.30f
        for (ring in 1..3) {
          val radius = baseR + ring * (14f + animRms * 18f)
          val ringAlpha = (0.36f - ring * 0.09f) * (0.5f + animRms)
          drawCircle(
            color = accentColor.copy(alpha = ringAlpha.coerceIn(0.05f, 0.55f)),
            radius = radius,
            center = center,
            style = Stroke(width = 2.5f),
          )
        }
      }

      Box(
        modifier = Modifier
          .size(68.dp)
          .clip(CircleShape)
          .background(
            Brush.linearGradient(
              listOf(accentColor, palette.accentStrong),
            ),
          )
          .border(1.5.dp, palette.rowBorder, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Mic,
          contentDescription = "Tap to Speak",
          tint = palette.onAccent,
          modifier = Modifier.size(30.dp),
        )
      }
    }

    Text(
      text = if (partialText.isNotBlank()) "\"$partialText\"" else statusText,
      color = if (partialText.isNotBlank()) palette.textPrimary else palette.textSecondary,
      fontSize = 14.sp,
      fontWeight = if (partialText.isNotBlank()) FontWeight.Bold else FontWeight.Medium,
      textAlign = TextAlign.Center,
    )

    OutlinedTextField(
      value = typedCommand,
      onValueChange = { typedCommand = it },
      placeholder = { Text("Or type: \"Play Alfaaz\", \"Turn on 8D\"…", fontSize = 12.sp) },
      singleLine = true,
      trailingIcon = {
        if (typedCommand.isNotBlank()) {
          IconButton(onClick = { onExecuteCommand(typedCommand) }) {
            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Run command", tint = accentColor)
          }
        }
      },
      shape = CircleShape,
      modifier = Modifier.fillMaxWidth(),
    )

    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      listOf("Play Alfaaz", "Turn on 8D Audio", "Play Relax Mix", "Open Visualizer").forEach { chip ->
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(palette.wellSurface)
            .border(1.dp, palette.rowBorder, CircleShape)
            .clickable { onExecuteCommand(chip) }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
          Text(chip, color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
      }
    }

    Spacer(Modifier.height(10.dp))
  }
}
