package com.rhythmx.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rhythmx.app.BuildConfig
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.ui.PartySlice
import com.rhythmx.app.ui.components.EchoScreenTopBar
import com.rhythmx.app.ui.components.EchoSettingsGroup
import com.rhythmx.app.ui.components.EchoSettingsItem
import com.rhythmx.app.ui.components.EchoSwitch
import com.rhythmx.app.ui.components.PulsingEqBars
import com.rhythmx.app.ui.components.RhythmArtwork
import com.rhythmx.app.ui.theme.DynamicThemeColors
import com.rhythmx.app.ui.theme.RhythmBackdrop
import com.rhythmx.app.ui.theme.RhythmTheme

private data class EchoRoomMember(
  val username: String,
  val isHost: Boolean,
  val isYou: Boolean,
)

/**
 * Listen Together screen patterned after Echo-Music's Material 3 Expressive UX
 * (RoomStatusCard, ConnectedUsersSection with UserAvatars, segmented Join/Create card,
 * SettingsLinkCard -> Listen Together settings dialog, and How It Works guide),
 * powered seamlessly by RhythmX's real-time Pusher + HTTP party sync engine.
 */
@Composable
fun ListenTogetherEchoScreen(
  party: PartySlice,
  currentSong: SongDto?,
  isPlaying: Boolean,
  themeColors: DynamicThemeColors,
  smartResyncEnabled: Boolean,
  autoApproveEnabled: Boolean,
  resolveUrl: (String?) -> String,
  onBackHome: () -> Unit,
  onUsernameChange: (String) -> Unit,
  onCreateParty: () -> Unit,
  onJoinParty: (String) -> Unit,
  onLeaveOrEndParty: () -> Unit,
  onSendReaction: (String) -> Unit,
  onSendChat: (String) -> Unit,
  onAdjustOffsetMs: (Int) -> Unit,
  onToggleSmartResync: (Boolean) -> Unit,
  onToggleAutoApprove: (Boolean) -> Unit,
  onShowToast: (String) -> Unit,
) {
  val ctx = LocalContext.current
  var roomInput by rememberSaveable { mutableStateOf("") }
  var chatInput by remember { mutableStateOf("") }
  var showSettingsDialog by rememberSaveable { mutableStateOf(false) }

  val isInRoom = party.roomId != null
  val localName = party.username.trim().ifBlank { if (party.isHost) "Host" else "Listener" }

  val members = remember(party.roomId, party.isHost, localName, party.chatMessages) {
    if (party.roomId == null) {
      emptyList()
    } else {
      val list = mutableListOf(EchoRoomMember(localName, isHost = party.isHost, isYou = true))
      if (!party.isHost) {
        list.add(0, EchoRoomMember("Room Host", isHost = true, isYou = false))
      }
      party.chatMessages
        .map { it.author.trim() }
        .filter { it.isNotBlank() && !it.equals(localName, ignoreCase = true) && !it.equals("Host", true) && !it.equals("Room Host", true) }
        .distinctBy { it.lowercase() }
        .forEach { friend ->
          list += EchoRoomMember(friend, isHost = false, isYou = false)
        }
      list
    }
  }

  val palette = RhythmTheme
  val accentColor = if (palette.isDefaultCrimsonDark) themeColors.accent else palette.accent
  val onAccentColor = if (palette.isDefaultCrimsonDark) themeColors.onAccent else palette.onAccent

  RhythmBackdrop {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 180.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item(key = "echo-lt-topbar") {
        EchoScreenTopBar(
          title = "Listen Together",
          onBack = onBackHome,
          actions = {
            if (isInRoom) {
              Surface(
                shape = CircleShape,
                color = if (party.isConnected) Color(0xFF10B981).copy(alpha = 0.2f) else accentColor.copy(alpha = 0.2f),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                  Box(
                    modifier = Modifier
                      .size(8.dp)
                      .clip(CircleShape)
                      .background(if (party.isConnected) Color(0xFF34D399) else accentColor),
                  )
                  Text(
                    text = if (party.isConnected) "Realtime WS" else "HTTP Sync",
                    color = palette.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            } else {
              TextButton(onClick = { showSettingsDialog = true }) {
                Text("Settings", color = accentColor, fontWeight = FontWeight.SemiBold)
              }
            }
          },
        )
      }

      if (!isInRoom) {
        item(key = "echo-lt-note") {
          Text(
            text = "Keep playback synced across friends' phones with automatic drift protection.",
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
          )
        }

        item(key = "echo-lt-join-create") {
          EchoJoinCreateRoomCard(
            username = party.username,
            onUsernameChange = onUsernameChange,
            roomCodeInput = roomInput,
            onRoomCodeChange = { roomInput = it },
            currentSongTitle = currentSong?.cleanTitle,
            accentColor = themeColors.accent,
            onAccentColor = themeColors.onAccent,
            onCreateRoom = onCreateParty,
            onJoinRoom = { onJoinParty(roomInput) },
            onShowToast = onShowToast,
          )
        }
      } else {
        val roomCode = party.roomId.orEmpty()
        item(key = "echo-lt-room-status") {
          EchoRoomStatusCard(
            roomCode = roomCode,
            isHost = party.isHost,
            currentSong = currentSong,
            isPlaying = isPlaying,
            themeColors = themeColors,
            resolveUrl = resolveUrl,
            onCopyCode = {
              val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
              cm.setPrimaryClip(ClipData.newPlainText("ListenTogetherRoom", roomCode))
              onShowToast("Copied room code to clipboard")
            },
            onCopyShareLink = {
              val base = BuildConfig.API_BASE_URL.trimEnd('/')
              val inviteUrl = "$base/party/$roomCode"
              val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
              cm.setPrimaryClip(ClipData.newPlainText("Listen Together Link", inviteUrl))
              runCatching {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_SUBJECT, "Listen together on RhythmX")
                  putExtra(Intent.EXTRA_TEXT, "Listen together on RhythmX\n$inviteUrl")
                }
                ctx.startActivity(Intent.createChooser(shareIntent, "Invite Friends"))
              }.onFailure {
                onShowToast("Invite link copied to clipboard")
              }
            },
          )
        }

        item(key = "echo-lt-users") {
          EchoConnectedUsersCard(
            members = members,
            accentColor = accentColor,
            onAccentColor = onAccentColor,
          )
        }

        item(key = "echo-lt-reactions-chat") {
          EchoRoomReactionsAndChatCard(
            party = party,
            chatInput = chatInput,
            onChatInputChange = { chatInput = it },
            accentColor = accentColor,
            onSendReaction = onSendReaction,
            onSendChat = {
              onSendChat(chatInput)
              chatInput = ""
            },
          )
        }

        item(key = "echo-lt-leave-btn") {
          Button(
            onClick = onLeaveOrEndParty,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48), contentColor = Color.White),
            shape = RoundedCornerShape(16.dp),
          ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
              text = if (party.isHost) "End Room" else "Leave Room",
              fontWeight = FontWeight.SemiBold,
              fontSize = 15.sp,
            )
          }
        }
      }

      // Echo-Music SettingsLinkCard
      item(key = "echo-lt-settings-link") {
        EchoSettingsGroup(
          accentColor = accentColor,
          items = listOf(
            EchoSettingsItem(
              icon = Icons.Rounded.Settings,
              title = "Listen Together Settings",
              description = "Audio delay offset (${party.syncOffsetMs} ms), smart resync & room options",
              onClick = { showSettingsDialog = true },
            ),
          ),
        )
      }

      if (!isInRoom) {
        item(key = "echo-lt-how-it-works") {
          EchoHowItWorksCard()
        }
      }
    }
  }

  if (showSettingsDialog) {
    EchoListenTogetherSettingsDialog(
      party = party,
      smartResyncEnabled = smartResyncEnabled,
      autoApproveEnabled = autoApproveEnabled,
      accentColor = accentColor,
      onUsernameChange = onUsernameChange,
      onAdjustOffsetMs = onAdjustOffsetMs,
      onToggleSmartResync = onToggleSmartResync,
      onToggleAutoApprove = onToggleAutoApprove,
      onDismiss = { showSettingsDialog = false },
    )
  }
}

@Composable
private fun EchoJoinCreateRoomCard(
  username: String,
  onUsernameChange: (String) -> Unit,
  roomCodeInput: String,
  onRoomCodeChange: (String) -> Unit,
  currentSongTitle: String?,
  accentColor: Color,
  onAccentColor: Color,
  onCreateRoom: () -> Unit,
  onJoinRoom: () -> Unit,
  onShowToast: (String) -> Unit,
) {
  val palette = RhythmTheme
  var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Create, 1 = Join

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .border(0.75.dp, palette.rowBorder, RoundedCornerShape(24.dp)),
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = palette.cardContainer),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(20.dp).animateContentSize(),
      verticalArrangement = Arrangement.spacedBy(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Echo-style 2-button mode switch
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(palette.wellSurface)
          .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        listOf(
          Triple(0, Icons.Rounded.Add, "Create Room"),
          Triple(1, Icons.AutoMirrored.Rounded.Login, "Join Room"),
        ).forEach { (idx, icon, label) ->
          val active = selectedTab == idx
          Button(
            onClick = { selectedTab = idx },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = if (active) palette.playPillBg else Color.Transparent,
              contentColor = if (active) palette.playPillIcon else palette.textSecondary,
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
          ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, fontWeight = FontWeight.SemiBold, maxLines = 1, fontSize = 13.sp)
          }
        }
      }

      if (selectedTab == 0) {
        Text(
          text = if (!currentSongTitle.isNullOrBlank()) {
            "Starts live room with \"$currentSongTitle\" ready for friends"
          } else {
            "Starts live room with the active RhythmX catalog track"
          },
          color = palette.textSecondary,
          fontSize = 12.sp,
          modifier = Modifier.fillMaxWidth(),
        )
      }

      OutlinedTextField(
        value = username,
        onValueChange = onUsernameChange,
        label = { Text("Username") },
        placeholder = { Text("Enter username") },
        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = palette.textPrimary.copy(alpha = 0.85f)) },
        trailingIcon = {
          if (username.isNotBlank()) {
            IconButton(onClick = { onUsernameChange("") }) {
              Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = palette.textSecondary)
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = accentColor,
          unfocusedBorderColor = palette.chipBorder,
          focusedContainerColor = palette.searchFieldBg,
          unfocusedContainerColor = palette.searchFieldBg,
          focusedTextColor = palette.textPrimary,
          unfocusedTextColor = palette.textPrimary,
          focusedLabelColor = accentColor,
          unfocusedLabelColor = palette.textSecondary,
        ),
        modifier = Modifier.fillMaxWidth(),
      )

      AnimatedVisibility(
        visible = selectedTab == 1,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
      ) {
        OutlinedTextField(
          value = roomCodeInput,
          onValueChange = onRoomCodeChange,
          label = { Text("Room code") },
          placeholder = { Text("Paste room code or invite link") },
          leadingIcon = { Icon(Icons.Rounded.Group, contentDescription = null, tint = Color.White.copy(alpha = 0.85f)) },
          trailingIcon = {
            if (roomCodeInput.isNotBlank()) {
              IconButton(onClick = { onRoomCodeChange("") }) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = Color.White.copy(alpha = 0.7f))
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accentColor,
            unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
            focusedContainerColor = Color(0xFF0E0509),
            unfocusedContainerColor = Color(0xFF0E0509),
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedLabelColor = accentColor,
            unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
          ),
          modifier = Modifier.fillMaxWidth(),
        )
      }

      val hasName = username.trim().isNotBlank()
      if (selectedTab == 0) {
        Button(
          onClick = {
            if (!hasName) onShowToast("Enter a username first") else onCreateRoom()
          },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          shape = RoundedCornerShape(16.dp),
          colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
          Spacer(Modifier.width(8.dp))
          Text("Create Room", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
      } else {
        Button(
          onClick = {
            if (!hasName) {
              onShowToast("Enter a username first")
            } else if (roomCodeInput.trim().isBlank()) {
              onShowToast("Paste a room code or invite link")
            } else {
              onJoinRoom()
            }
          },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          shape = RoundedCornerShape(16.dp),
          colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor),
        ) {
          Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(20.dp))
          Spacer(Modifier.width(8.dp))
          Text("Join Room", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
      }
    }
  }
}

@Composable
private fun EchoRoomStatusCard(
  roomCode: String,
  isHost: Boolean,
  currentSong: SongDto?,
  isPlaying: Boolean,
  themeColors: DynamicThemeColors,
  resolveUrl: (String?) -> String,
  onCopyCode: () -> Unit,
  onCopyShareLink: () -> Unit,
) {
  val palette = RhythmTheme
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .border(0.75.dp, palette.rowBorder, RoundedCornerShape(24.dp)),
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = palette.cardContainer),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(22.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = "ROOM CODE",
        style = MaterialTheme.typography.labelLarge,
        color = palette.textSecondary,
        letterSpacing = 1.2.sp,
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = roomCode,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp,
        color = palette.textPrimary,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(4.dp))
      Text(
        text = if (isHost) "You are the host • Sharing live playback" else "Synced with host in real time",
        color = palette.accent,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
      )

      if (currentSong != null) {
        Spacer(Modifier.height(14.dp))
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.wellSurface)
            .padding(10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          RhythmArtwork(
            imageUrl = resolveUrl(currentSong.imageUrl).takeIf { it.isNotBlank() },
            title = currentSong.cleanTitle,
            accentColor = palette.accent,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = currentSong.cleanTitle,
              color = palette.textPrimary,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "${currentSong.resolvedArtist} • ${if (isPlaying) "Playing" else "Paused"}",
              color = palette.textSecondary,
              fontSize = 11.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (isPlaying) PulsingEqBars(color = palette.accent)
        }
      }

      Spacer(Modifier.height(16.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        modifier = Modifier.fillMaxWidth(),
      ) {
        FilledTonalButton(
          onClick = onCopyShareLink,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Share Link", maxLines = 1)
        }
        FilledTonalButton(
          onClick = onCopyCode,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Copy Code", maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun EchoConnectedUsersCard(
  members: List<EchoRoomMember>,
  accentColor: Color,
  onAccentColor: Color,
) {
  val palette = RhythmTheme
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .border(0.75.dp, palette.rowBorder, RoundedCornerShape(24.dp)),
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = palette.cardContainer),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Text(
        text = "Connected Users (${members.size})",
        color = palette.textPrimary,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
      )
      Spacer(Modifier.height(12.dp))
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        members.forEach { member ->
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(72.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Surface(
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
                color = when {
                  member.isHost -> accentColor
                  member.isYou -> palette.inactiveButtonFill
                  else -> palette.wellSurface
                },
              ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                  Text(
                    text = member.username.take(1).uppercase(),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (member.isHost) onAccentColor else palette.textPrimary,
                  )
                }
              }
              if (member.isHost || member.isYou) {
                Surface(
                  modifier = Modifier.align(Alignment.BottomEnd).offset(x = 3.dp, y = 3.dp).size(20.dp),
                  shape = CircleShape,
                  color = palette.playPillBg,
                ) {
                  Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                      imageVector = if (member.isHost) Icons.Rounded.Star else Icons.Rounded.Person,
                      contentDescription = null,
                      tint = palette.playPillIcon,
                      modifier = Modifier.size(12.dp),
                    )
                  }
                }
              }
            }
            Spacer(Modifier.height(8.dp))
            Text(
              text = member.username,
              color = palette.textPrimary,
              fontSize = 12.sp,
              fontWeight = if (member.isYou) FontWeight.Bold else FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              textAlign = TextAlign.Center,
            )
            Text(
              text = when {
                member.isHost -> "Host"
                member.isYou -> "You"
                else -> "Synced"
              },
              color = if (member.isHost) accentColor else palette.textSecondary,
              fontSize = 10.sp,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun EchoRoomReactionsAndChatCard(
  party: PartySlice,
  chatInput: String,
  onChatInputChange: (String) -> Unit,
  accentColor: Color,
  onSendReaction: (String) -> Unit,
  onSendChat: () -> Unit,
) {
  val palette = RhythmTheme
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .border(0.75.dp, palette.rowBorder, RoundedCornerShape(24.dp)),
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = palette.cardContainer),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text("Live Reactions & Chat", color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf("🔥", "❤️", "🤩", "🤯", "💃", "🪩").forEach { emoji ->
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(palette.inactiveButtonFill)
              .clickable { onSendReaction(emoji) }
              .padding(horizontal = 10.dp, vertical = 7.dp),
          ) {
            Text(emoji, fontSize = 18.sp)
          }
        }
      }
      if (party.chatMessages.isEmpty()) {
        Text(
          text = "Chat stays live with everyone in the session.",
          color = palette.textSecondary,
          fontSize = 12.sp,
        )
      } else {
        party.chatMessages.takeLast(12).forEach { msg ->
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(if (msg.sender == "user") accentColor.copy(alpha = 0.16f) else palette.wellSurface)
              .padding(horizontal = 10.dp, vertical = 7.dp),
          ) {
            Text("${msg.author} • ${msg.time}", color = palette.textSecondary, fontSize = 10.sp)
            Text(msg.text, color = palette.textPrimary, fontSize = 13.sp)
          }
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = chatInput,
          onValueChange = onChatInputChange,
          placeholder = { Text("Say something...", color = palette.textMuted) },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accentColor,
            unfocusedBorderColor = palette.chipBorder,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
          ),
        )
        FilledTonalIconButton(onClick = onSendChat) {
          Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = accentColor)
        }
      }
    }
  }
}

@Composable
private fun EchoHowItWorksCard() {
  val palette = RhythmTheme
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .border(0.75.dp, palette.rowBorder, RoundedCornerShape(24.dp)),
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = palette.cardContainer),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      Text("How it Works", color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
      listOf(
        "1. Create a Room" to "Start a session and share the unique room code or invite link with your friends.",
        "2. Join a Friend" to "Enter their room code to join their session instantly.",
        "3. Sync Playback" to "The host controls the music. Everyone listens together in real-time lock!",
      ).forEach { (title, desc) ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(title, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
          Text(desc, color = palette.textSecondary, fontSize = 12.sp, lineHeight = 17.sp)
        }
      }
    }
  }
}

@Composable
private fun EchoListenTogetherSettingsDialog(
  party: PartySlice,
  smartResyncEnabled: Boolean,
  autoApproveEnabled: Boolean,
  accentColor: Color,
  onUsernameChange: (String) -> Unit,
  onAdjustOffsetMs: (Int) -> Unit,
  onToggleSmartResync: (Boolean) -> Unit,
  onToggleAutoApprove: (Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val palette = RhythmTheme
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = palette.dialogSurface,
    titleContentColor = palette.textPrimary,
    textContentColor = palette.textSecondary,
    icon = { Icon(Icons.Rounded.Tune, contentDescription = null, tint = accentColor) },
    title = { Text("Listen Together Settings", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OutlinedTextField(
          value = party.username,
          onValueChange = onUsernameChange,
          label = { Text("Display Username") },
          leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = palette.textSecondary) },
          enabled = party.roomId == null,
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Smart Network Resync", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            Text("Automatically catch up with the host after drops", fontSize = 11.sp, color = palette.textSecondary)
          }
          EchoSwitch(checked = smartResyncEnabled, accentColor = accentColor, onCheckedChange = onToggleSmartResync)
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Auto-accept Guests", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            Text("Allow friends with the link to sync right away", fontSize = 11.sp, color = palette.textSecondary)
          }
          EchoSwitch(checked = autoApproveEnabled, accentColor = accentColor, onCheckedChange = onToggleAutoApprove)
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Manual Audio Delay", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            Text("${party.syncOffsetMs} ms", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accentColor)
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(-250 to "-250", -50 to "-50", 50 to "+50", 250 to "+250").forEach { (delta, lbl) ->
              OutlinedButton(
                onClick = { onAdjustOffsetMs(delta) },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f),
              ) {
                Text("${lbl}ms", fontSize = 11.sp, color = palette.textPrimary)
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onDismiss,
        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = palette.onAccent),
      ) {
        Text("Done", fontWeight = FontWeight.Bold)
      }
    },
  )
}
