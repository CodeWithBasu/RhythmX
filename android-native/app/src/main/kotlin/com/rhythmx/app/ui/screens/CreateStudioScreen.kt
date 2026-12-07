package com.rhythmx.app.ui.screens

import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.rhythmx.app.data.AuthUserSnapshot
import com.rhythmx.app.ui.StudioUploadSlice
import com.rhythmx.app.ui.theme.DynamicThemeColors
import com.rhythmx.app.ui.theme.RhythmCrimsonBackdrop
import com.rhythmx.app.ui.theme.RhythmRed
import com.rhythmx.app.ui.theme.RhythmRose

@Composable
fun CreateStudioScreen(
  authUser: AuthUserSnapshot?,
  uploadState: StudioUploadSlice,
  themeColors: DynamicThemeColors,
  onOpenAuth: () -> Unit,
  onPublish: (
    title: String,
    artist: String,
    language: String,
    mood: String,
    audioUri: Uri,
    coverUri: Uri?,
    durationSec: Double,
    onDone: () -> Unit,
  ) -> Unit,
) {
  val context = LocalContext.current
  var audioUri by remember { mutableStateOf<Uri?>(null) }
  var coverUri by remember { mutableStateOf<Uri?>(null) }
  var title by remember { mutableStateOf("") }
  var artist by remember { mutableStateOf("") }
  var language by remember { mutableStateOf("Hindi") }
  var mood by remember { mutableStateOf("All Hits") }
  var durationSec by remember { mutableDoubleStateOf(0.0) }

  val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
    if (uri != null) {
      audioUri = uri
      val mmr = MediaMetadataRetriever()
      runCatching {
        mmr.setDataSource(context, uri)
        val t = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
        val a = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
        val d = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        if (title.isBlank() && !t.isNullOrBlank()) title = t
        if (artist.isBlank() && !a.isNullOrBlank()) artist = a
        durationSec = d / 1000.0
      }
      runCatching { mmr.release() }
    }
  }

  val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
    if (uri != null) coverUri = uri
  }

  val fieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RhythmRose,
    unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
    focusedContainerColor = Color(0x99160208),
    unfocusedContainerColor = Color(0x80160208),
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedLabelColor = Color(0xFFFDA4AF),
    unfocusedLabelColor = Color.White.copy(alpha = 0.65f),
  )

  RhythmCrimsonBackdrop {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(top = 74.dp, start = 18.dp, end = 18.dp, bottom = 176.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text("Create Studio", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
      Text(
        "Upload mastered audio & artwork directly from your phone to RhythmX Cloud.",
        color = Color.White.copy(alpha = 0.68f),
        fontSize = 13.sp,
      )

      if (authUser == null) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, RhythmRose.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
            .clickable(onClick = onOpenAuth)
            .padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(Icons.Rounded.Person, contentDescription = null, tint = Color(0xFFFDA4AF))
          Column(modifier = Modifier.weight(1f)) {
            Text("Sign in required to publish", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("Tap to sign in with Google or Email", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Box(
          modifier = Modifier
            .size(104.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp))
            .clickable(enabled = !uploadState.isUploading) { coverPicker.launch("image/*") },
          contentAlignment = Alignment.Center,
        ) {
          if (coverUri != null) {
            AsyncImage(model = coverUri, contentDescription = "Cover", modifier = Modifier.fillMaxSize())
          } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color(0xFFFDA4AF))
              Spacer(Modifier.height(4.dp))
              Text("Cover Art", color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
          }
        }

        Column(
          modifier = Modifier
            .weight(1f)
            .height(104.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(
              1.dp,
              if (audioUri != null) RhythmRose else Color.White.copy(alpha = 0.16f),
              RoundedCornerShape(24.dp),
            )
            .clickable(enabled = !uploadState.isUploading) { audioPicker.launch("audio/*") }
            .padding(14.dp),
          verticalArrangement = Arrangement.Center,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = Color(0xFFFDA4AF))
            Text(
              text = if (audioUri != null) "Audio Selected" else "Select Audio",
              color = Color.White,
              fontWeight = FontWeight.Bold,
              fontSize = 14.sp,
            )
          }
          Spacer(Modifier.height(4.dp))
          Text(
            text = if (durationSec > 0.0) {
              "Duration ${durationSec.toInt() / 60}:${(durationSec.toInt() % 60).toString().padStart(2, '0')}"
            } else {
              "MP3, FLAC, WAV, AAC supported"
            },
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 12.sp,
          )
        }
      }

      OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text("Track Title *") },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        colors = fieldColors,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = artist,
        onValueChange = { artist = it },
        label = { Text("Artist Name") },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        colors = fieldColors,
        modifier = Modifier.fillMaxWidth(),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
          value = language,
          onValueChange = { language = it },
          label = { Text("Language") },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          colors = fieldColors,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = mood,
          onValueChange = { mood = it },
          label = { Text("Mood / Vibe") },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          colors = fieldColors,
          modifier = Modifier.weight(1f),
        )
      }

      if (uploadState.isUploading) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(14.dp),
        ) {
          Text(uploadState.stage, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(8.dp))
          LinearProgressIndicator(
            progress = { uploadState.progress.coerceIn(0f, 1f) },
            color = RhythmRose,
            trackColor = Color.White.copy(alpha = 0.14f),
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
          )
        }
      }

      val canSubmit = !uploadState.isUploading && audioUri != null && title.isNotBlank()
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .clip(CircleShape)
          .background(
            if (canSubmit) Brush.horizontalGradient(listOf(RhythmRed, RhythmRose))
            else Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.12f))),
          )
          .clickable(enabled = canSubmit) {
            val selected = audioUri ?: return@clickable
            onPublish(title, artist, language, mood, selected, coverUri, durationSec) {
              audioUri = null
              coverUri = null
              title = ""
              artist = ""
              durationSec = 0.0
            }
          },
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "Publish to RhythmX",
          color = if (canSubmit) Color.White else Color.White.copy(alpha = 0.45f),
          fontWeight = FontWeight.Black,
          fontSize = 15.sp,
        )
      }
    }
  }
}
