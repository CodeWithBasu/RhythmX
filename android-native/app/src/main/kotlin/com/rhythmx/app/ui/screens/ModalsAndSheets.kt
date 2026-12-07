package com.rhythmx.app.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rhythmx.app.BuildConfig
import com.rhythmx.app.data.AuthManager
import com.rhythmx.app.data.AuthUserSnapshot
import com.rhythmx.app.data.RhythmXApi
import com.rhythmx.app.data.StreamingQuality
import com.rhythmx.app.model.DynamicPaletteMode
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.model.VisualizerTheme
import com.rhythmx.app.ui.AppModalsSlice
import com.rhythmx.app.ui.CatalogSlice
import com.rhythmx.app.ui.PartySlice
import com.rhythmx.app.ui.PlaybackSlice
import com.rhythmx.app.ui.RhythmXViewModel
import com.rhythmx.app.ui.components.RhythmArtwork
import com.rhythmx.app.ui.theme.RhythmSurface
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
) {
  if (modals.showPartySheet) {
    ModalBottomSheet(
      onDismissRequest = { vm.updateModals { it.copy(showPartySheet = false) } },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = RhythmSurface,
      contentColor = Color.White,
    ) {
      PartySyncSheetContent(vm = vm, party = party, accentColor = accentColor)
    }
  }

  if (modals.showAuthSheet) {
    ModalBottomSheet(
      onDismissRequest = { vm.updateModals { it.copy(showAuthSheet = false) } },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = RhythmSurface,
      contentColor = Color.White,
    ) {
      AuthSheetContent(
        authManager = vm.authManager,
        authUser = authUser,
        accentColor = accentColor,
        onToast = vm::showToast,
        onClose = { vm.updateModals { it.copy(showAuthSheet = false) } },
      )
    }
  }

  if (modals.showSettingsSheet) {
    ModalBottomSheet(
      onDismissRequest = { vm.updateModals { it.copy(showSettingsSheet = false) } },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = RhythmSurface,
      contentColor = Color.White,
    ) {
      SettingsSheetContent(
        vm = vm,
        catalog = catalog,
        authUser = authUser,
        accentColor = accentColor,
        onOpenSupport = { vm.updateModals { it.copy(showSettingsSheet = false, showSupportSheet = true) } },
        onOpenAuth = { vm.updateModals { it.copy(showSettingsSheet = false, showAuthSheet = true) } },
      )
    }
  }

  if (modals.showSupportSheet) {
    ModalBottomSheet(
      onDismissRequest = { vm.updateModals { it.copy(showSupportSheet = false) } },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = RhythmSurface,
      contentColor = Color.White,
    ) {
      SupportSheetContent(
        api = vm.api,
        authUser = authUser,
        accentColor = accentColor,
        onToast = vm::showToast,
        onClose = { vm.updateModals { it.copy(showSupportSheet = false) } },
      )
    }
  }

  if (modals.showQueueSheet) {
    ModalBottomSheet(
      onDismissRequest = { vm.updateModals { it.copy(showQueueSheet = false) } },
      containerColor = RhythmSurface,
      contentColor = Color.White,
    ) {
      QueueSheetContent(
        playback = playback,
        accentColor = accentColor,
        resolveUrl = vm.api::resolveUrl,
        onClearQueue = vm::clearQueue,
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
      containerColor = RhythmSurface,
      contentColor = Color.White,
    ) {
      AudioControlsSheetContent(
        speed = playback.playbackSpeed,
        is8D = playback.is8DEnabled,
        isMuted = playback.isMuted,
        paletteMode = catalog.paletteMode,
        visualizerTheme = catalog.visualizerTheme,
        accentColor = accentColor,
        onSetSpeed = vm::setPlaybackSpeed,
        onToggle8D = vm::toggle8DMode,
        onToggleMute = vm::toggleMute,
        onSelectPalette = vm::setPaletteMode,
        onSelectVisualizerTheme = vm::setVisualizerTheme,
      )
    }
  }

  if (modals.showSleepSheet) {
    ModalBottomSheet(
      onDismissRequest = { vm.updateModals { it.copy(showSleepSheet = false) } },
      containerColor = RhythmSurface,
      contentColor = Color.White,
    ) {
      SleepTimerSheetContent(
        remainingSec = playback.sleepRemainingSec,
        accentColor = accentColor,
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
      accentColor = accentColor,
      onDismiss = { vm.updateModals { it.copy(editingSong = null) } },
      onSave = { t, a, l, m, img -> vm.saveEditedSong(song, t, a, l, m, img) },
    )
  }

  modals.deletingSong?.let { song ->
    AlertDialog(
      onDismissRequest = { vm.updateModals { it.copy(deletingSong = null) } },
      title = { Text("Delete Track?") },
      text = { Text("Remove \"${song.cleanTitle}\" permanently?") },
      confirmButton = {
        Button(
          onClick = { vm.confirmDeleteSong(song) },
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
        ) {
          Text("Delete", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { vm.updateModals { it.copy(deletingSong = null) } }) {
          Text("Cancel")
        }
      },
    )
  }
}

@Composable
private fun PartySyncSheetContent(
  vm: RhythmXViewModel,
  party: PartySlice,
  accentColor: Color,
) {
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
    Text("Party Sync Room", fontSize = 22.sp, fontWeight = FontWeight.Black)

    if (party.roomId == null) {
      Text(
        "Listen in real-time synchronization with friends across Web & Android via Pusher.",
        color = Color.White.copy(alpha = 0.7f),
        fontSize = 13.sp,
      )
      Button(
        onClick = { vm.createPartySession() },
        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF0A0A0D)),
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
          .background(Color.White.copy(alpha = 0.08f))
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
            color = Color.White,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          party.statusMessage?.let {
            Text(it, color = Color.White.copy(alpha = 0.58f), fontSize = 11.sp)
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
        Text("Sync Trim: ${party.syncOffsetMs} ms", fontSize = 13.sp, color = Color.White.copy(alpha = 0.8f))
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
              .background(Color.White.copy(alpha = 0.1f))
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
          .background(Color.Black.copy(alpha = 0.3f))
          .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        items(party.chatMessages, key = { it.id }) { msg ->
          Text(
            text = "${msg.author}: ${msg.text}",
            color = if (msg.sender == "user") accentColor else Color.White,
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
          Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = Color(0xFF0A0A0D))
        }
      }

      Button(
        onClick = { vm.leaveOrEndParty() },
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF991B1B)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(if (party.isHost) "End Party for All" else "Leave Party", color = Color.White, fontWeight = FontWeight.Bold)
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
  val activity = LocalContext.current as? Activity
  var isSignUp by remember { mutableStateOf(false) }
  var name by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp, vertical = 10.dp)
      .padding(bottom = 26.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (authUser != null) {
      Text("Account", fontSize = 22.sp, fontWeight = FontWeight.Black)
      Text(authUser.displayName, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = accentColor)
      Text(authUser.email, fontSize = 13.sp, color = Color.White.copy(alpha = 0.7f))
      Spacer(Modifier.height(6.dp))
      Button(
        onClick = {
          scope.launch {
            authManager.signOut()
            onToast("Signed out")
            onClose()
          }
        },
        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = Color.White)
        Spacer(Modifier.width(8.dp))
        Text("Sign Out", color = Color.White, fontWeight = FontWeight.Bold)
      }
      return
    }

    Text(if (isSignUp) "Create RhythmX Account" else "Sign In to RhythmX", fontSize = 22.sp, fontWeight = FontWeight.Black)

    if (activity != null) {
      Button(
        onClick = {
          scope.launch {
            busy = true
            runCatching { authManager.signInWithGoogle(activity) }
              .onSuccess {
                onToast("Welcome ${it.displayName}!")
                onClose()
              }
              .onFailure { onToast(it.message ?: "Google Sign-In cancelled") }
            busy = false
          }
        },
        enabled = !busy,
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0A0A0D)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Text("Continue with Google", fontWeight = FontWeight.Black)
      }
    }

    if (isSignUp) {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Display Name") },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      )
    }
    OutlinedTextField(
      value = email,
      onValueChange = { email = it },
      label = { Text("Email") },
      singleLine = true,
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = password,
      onValueChange = { password = it },
      label = { Text("Password") },
      visualTransformation = PasswordVisualTransformation(),
      singleLine = true,
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier.fillMaxWidth(),
    )

    Button(
      onClick = {
        scope.launch {
          busy = true
          runCatching {
            if (isSignUp) authManager.signUpWithEmail(email, password, name)
            else authManager.signInWithEmail(email, password)
          }.onSuccess {
            onToast("Signed in as ${it.displayName}")
            onClose()
          }.onFailure {
            onToast(it.message ?: "Authentication error")
          }
          busy = false
        }
      },
      enabled = !busy && email.isNotBlank() && password.length >= 6,
      colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF0A0A0D)),
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier.fillMaxWidth().height(48.dp),
    ) {
      Text(if (isSignUp) "Create Account" else "Sign In with Email", fontWeight = FontWeight.Black)
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      TextButton(onClick = { isSignUp = !isSignUp }) {
        Text(if (isSignUp) "Already have an account? Sign In" else "Need an account? Sign Up", color = accentColor)
      }
      if (!isSignUp && email.isNotBlank()) {
        TextButton(onClick = {
          scope.launch {
            runCatching { authManager.sendPasswordReset(email) }
              .onSuccess { onToast("Reset link sent to $email") }
              .onFailure { onToast(it.message ?: "Reset failed") }
          }
        }) {
          Text("Reset Password", color = Color.White.copy(alpha = 0.75f))
        }
      }
    }
  }
}

@Composable
private fun SettingsSheetContent(
  vm: RhythmXViewModel,
  catalog: CatalogSlice,
  authUser: AuthUserSnapshot?,
  accentColor: Color,
  onOpenSupport: () -> Unit,
  onOpenAuth: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  var profileName by remember(authUser?.displayName) { mutableStateOf(authUser?.displayName.orEmpty()) }
  var confirmDeleteAccount by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp, vertical = 10.dp)
      .padding(bottom = 30.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text("Audio & Visual Preferences", fontSize = 22.sp, fontWeight = FontWeight.Black)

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
    } else {
      OutlinedButton(onClick = onOpenAuth, modifier = Modifier.fillMaxWidth()) {
        Text("Sign In / Manage Account")
      }
    }

    Text("Dynamic Palette Style", fontWeight = FontWeight.Bold, fontSize = 14.sp)
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      DynamicPaletteMode.entries.forEach { mode ->
        val selected = catalog.paletteMode == mode
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) accentColor else Color.White.copy(alpha = 0.08f))
            .clickable { vm.setPaletteMode(mode) }
            .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
          Text(mode.label, color = if (selected) Color(0xFF0A0A0D) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
      }
    }

    Text("Visualizer Spectrum Palette", fontWeight = FontWeight.Bold, fontSize = 14.sp)
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      VisualizerTheme.entries.forEach { t ->
        val selected = catalog.visualizerTheme == t
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) accentColor else Color.White.copy(alpha = 0.08f))
            .clickable { vm.setVisualizerTheme(t) }
            .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
          Text(t.label, color = if (selected) Color(0xFF0A0A0D) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
      }
    }

    Text("Streaming Audio Quality", fontWeight = FontWeight.Bold, fontSize = 14.sp)
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      StreamingQuality.entries.forEach { q ->
        val selected = catalog.streamingQuality == q
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) accentColor else Color.White.copy(alpha = 0.08f))
            .clickable { vm.setStreamingQuality(q) }
            .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
          Text(q.label, color = if (selected) Color(0xFF0A0A0D) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
      }
    }

    Column {
      Text("Crossfade Envelope: ${catalog.crossfadeSeconds}s", fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
      Text("Auto-open Lyrics view on play", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
      Switch(checked = catalog.autoShowLyrics, onCheckedChange = { vm.setAutoShowLyrics(it) })
    }

    OutlinedButton(
      onClick = onOpenSupport,
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null)
      Spacer(Modifier.width(8.dp))
      Text("Support Hub & Feedback")
    }

    if (authUser != null) {
      TextButton(
        onClick = { confirmDeleteAccount = true },
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text("Delete Account & Data", color = Color(0xFFFB7185), fontWeight = FontWeight.Bold)
      }
    }

    Text(
      text = "RhythmX Native 2.0.0 • Jetpack Compose + Media3",
      color = Color.White.copy(alpha = 0.45f),
      fontSize = 11.sp,
    )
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
private fun SupportSheetContent(
  api: RhythmXApi,
  authUser: AuthUserSnapshot?,
  accentColor: Color,
  onToast: (String) -> Unit,
  onClose: () -> Unit,
) {
  val scope = rememberCoroutineScope()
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
    Text("RhythmX Support Hub", fontSize = 22.sp, fontWeight = FontWeight.Black)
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
      colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF0A0A0D)),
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
  onSelectTrack: (SongDto) -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 18.dp, vertical = 8.dp)
      .padding(bottom = 26.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Text("Up Next (${playback.queue.size})", fontSize = 20.sp, fontWeight = FontWeight.Black)
      if (playback.queue.size > 1) {
        TextButton(onClick = onClearQueue) { Text("Clear Queue", color = accentColor) }
      }
    }
    Spacer(Modifier.height(10.dp))
    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
      items(playback.queue, key = { "q-${it.songKey}" }) { s ->
        val active = playback.currentSong?.songKey == s.songKey
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) accentColor.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f))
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
            Text(s.cleanTitle, color = if (active) accentColor else Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(s.resolvedArtist, color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp, maxLines = 1)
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
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp, vertical = 10.dp)
      .padding(bottom = 26.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text("Studio Controls", fontSize = 20.sp, fontWeight = FontWeight.Black)

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Box(
        modifier = Modifier
          .weight(1f)
          .clip(RoundedCornerShape(14.dp))
          .background(if (isMuted) Color(0xCCDC2626) else Color.White.copy(alpha = 0.08f))
          .clickable(onClick = onToggleMute)
          .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(if (isMuted) "Muted" else "Sound On", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
      }
      Box(
        modifier = Modifier
          .weight(1f)
          .clip(RoundedCornerShape(14.dp))
          .background(if (is8D) accentColor else Color.White.copy(alpha = 0.08f))
          .clickable(onClick = onToggle8D)
          .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (is8D) "8D ON" else "8D OFF",
          color = if (is8D) Color(0xFF120408) else Color.White,
          fontWeight = FontWeight.Bold,
          fontSize = 12.sp,
        )
      }
    }

    Text("Dynamic Palette", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White.copy(alpha = 0.7f))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      DynamicPaletteMode.entries.forEach { mode ->
        val selected = paletteMode == mode
        Box(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color.White else Color.White.copy(alpha = 0.07f))
            .clickable { onSelectPalette(mode) }
            .padding(vertical = 7.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(mode.label.uppercase(), color = if (selected) Color(0xFF120408) else Color.White.copy(alpha = 0.72f), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
      }
    }

    Text("Visualizer Theme", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White.copy(alpha = 0.7f))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      VisualizerTheme.entries.forEach { t ->
        val selected = visualizerTheme == t
        Box(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color.White else Color.White.copy(alpha = 0.07f))
            .clickable { onSelectVisualizerTheme(t) }
            .padding(vertical = 7.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(t.label.uppercase(), color = if (selected) Color(0xFF120408) else Color.White.copy(alpha = 0.72f), fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
      }
    }

    Text("Playback Speed", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White.copy(alpha = 0.7f))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { sp ->
        val selected = speed == sp
        Box(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accentColor else Color.White.copy(alpha = 0.08f))
            .clickable { onSetSpeed(sp) }
            .padding(vertical = 10.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text("${sp}x", color = if (selected) Color(0xFF120408) else Color.White, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun SleepTimerSheetContent(
  remainingSec: Int,
  accentColor: Color,
  onSelectMinutes: (Int) -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp, vertical = 10.dp)
      .padding(bottom = 26.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = if (remainingSec > 0) "Sleep Timer (${remainingSec / 60}m ${remainingSec % 60}s left)" else "Sleep Timer",
      fontSize = 20.sp,
      fontWeight = FontWeight.Black,
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      listOf(0 to "Off", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "60m").forEach { (mins, label) ->
        Box(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.09f))
            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .clickable { onSelectMinutes(mins) }
            .padding(vertical = 12.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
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
  var title by remember { mutableStateOf(song.cleanTitle) }
  var artist by remember { mutableStateOf(song.artist) }
  var language by remember { mutableStateOf(song.language) }
  var mood by remember { mutableStateOf(song.mood.orEmpty()) }
  var imageUrl by remember { mutableStateOf(song.imageUrl.orEmpty()) }

  AlertDialog(
    onDismissRequest = onDismiss,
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
        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF0A0A0D)),
      ) {
        Text("Save Changes", fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
