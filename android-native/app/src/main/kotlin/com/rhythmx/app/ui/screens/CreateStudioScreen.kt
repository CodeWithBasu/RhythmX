package com.rhythmx.app.ui.screens

import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.rhythmx.app.data.AuthUserSnapshot
import com.rhythmx.app.model.MetadataCleaner
import com.rhythmx.app.ui.BatchAudioDraft
import com.rhythmx.app.ui.StudioUploadSlice
import com.rhythmx.app.ui.theme.DynamicThemeColors
import com.rhythmx.app.ui.theme.RhythmCrimsonBackdrop
import com.rhythmx.app.ui.theme.RhythmRed
import com.rhythmx.app.ui.theme.RhythmRose
import java.io.File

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
  onPublishBatch: (
    drafts: List<BatchAudioDraft>,
    onDone: () -> Unit,
  ) -> Unit = { _, _ -> },
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var audioUri by remember { mutableStateOf<Uri?>(null) }
  var coverUri by remember { mutableStateOf<Uri?>(null) }
  var title by remember { mutableStateOf("") }
  var artist by remember { mutableStateOf("") }
  var language by remember { mutableStateOf("Hindi") }
  var mood by remember { mutableStateOf("All Hits") }
  var durationSec by remember { mutableDoubleStateOf(0.0) }
  var batchDrafts by remember { mutableStateOf<List<BatchAudioDraft>>(emptyList()) }

  suspend fun inspectDraftFromUri(uri: Uri, idx: Int, defaultLang: String, defaultMood: String): BatchAudioDraft =
    withContext(Dispatchers.IO) {
      val fallbackName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { c ->
          val col = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (col >= 0 && c.moveToFirst()) c.getString(col) else null
        }?.substringBeforeLast('.')?.ifBlank { "Track ${idx + 1}" } ?: "Track ${idx + 1}"

      var rawTitle = fallbackName
      var rawArtist = ""
      var durSec = 0.0
      var extractedCover: Uri? = null

      val mmr = MediaMetadataRetriever()
      runCatching {
        mmr.setDataSource(context, uri)
        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { rawTitle = it }
        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let { rawArtist = it }
        durSec = (mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) / 1000.0
        mmr.embeddedPicture?.takeIf { it.isNotEmpty() }?.let { picBytes ->
          val artDir = File(context.cacheDir, "studio_covers").apply { mkdirs() }
          val artFile = File(artDir, "cover_${uri.toString().hashCode().toUInt()}.jpg")
          artFile.writeBytes(picBytes)
          extractedCover = Uri.fromFile(artFile)
        }
      }
      runCatching { mmr.release() }

      val cleaned = MetadataCleaner.clean(rawTitle, rawArtist)
      BatchAudioDraft(
        title = cleaned.cleanTitle.ifBlank { fallbackName },
        artist = cleaned.primaryArtist.ifBlank { cleaned.cleanArtist.ifBlank { "Unknown Artist" } },
        language = defaultLang,
        mood = defaultMood,
        audioUri = uri,
        coverUri = extractedCover,
        durationSec = durSec,
      )
    }

  val batchPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
    if (uris.isNotEmpty()) {
      scope.launch {
        val parsed = uris.mapIndexed { idx, uri -> inspectDraftFromUri(uri, idx, language, mood) }
        batchDrafts = (batchDrafts + parsed).distinctBy { it.audioUri }
      }
    }
  }

  val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
    if (uri != null) {
      audioUri = uri
      scope.launch {
        val meta = withContext(Dispatchers.IO) {
          val mmr = MediaMetadataRetriever()
          var t: String? = null
          var a: String? = null
          var d = 0L
          runCatching {
            mmr.setDataSource(context, uri)
            t = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            a = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            d = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
          }
          runCatching { mmr.release() }
          Triple(t, a, d)
        }
        if (title.isBlank() && !meta.first.isNullOrBlank()) title = meta.first!!
        if (artist.isBlank() && !meta.second.isNullOrBlank()) artist = meta.second!!
        durationSec = meta.third / 1000.0
      }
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
            val coverRequest = remember(coverUri) {
              ImageRequest.Builder(context).data(coverUri).size(CoilSize(800, 800)).crossfade(true).build()
            }
            AsyncImage(
              model = coverRequest,
              contentDescription = "Cover",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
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

      Spacer(Modifier.height(6.dp))

      // Batch Multi-Song Block Upload Section
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(24.dp))
          .background(Color.White.copy(alpha = 0.06f))
          .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Upload Block (Multiple Songs)", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            Text(
              "Pick many songs at once — reads ID3 titles, artists & covers automatically.",
              color = Color.White.copy(alpha = 0.62f),
              fontSize = 11.sp,
            )
          }
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(Color.White)
              .clickable(enabled = !uploadState.isUploading) { batchPicker.launch(arrayOf("audio/*")) }
              .padding(horizontal = 14.dp, vertical = 8.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
              Icon(Icons.Rounded.LibraryAdd, contentDescription = null, tint = Color(0xFF120408), modifier = Modifier.size(15.dp))
              Text("Select Block", color = Color(0xFF120408), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
          }
        }

        if (batchDrafts.isNotEmpty()) {
          batchDrafts.forEachIndexed { idx, draft ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black.copy(alpha = 0.32f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text("${idx + 1}.", color = RhythmRose, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              Column(modifier = Modifier.weight(1f)) {
                Text(draft.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                  "${draft.artist} • $language",
                  color = Color.White.copy(alpha = 0.6f),
                  fontSize = 11.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (!uploadState.isUploading) {
                IconButton(
                  onClick = { batchDrafts = batchDrafts.filterIndexed { i, _ -> i != idx } },
                  modifier = Modifier.size(28.dp),
                ) {
                  Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(16.dp))
                }
              }
            }
          }

          Button(
            onClick = {
              val synced = batchDrafts.map { it.copy(language = language, mood = mood) }
              onPublishBatch(synced) {
                batchDrafts = emptyList()
              }
            },
            enabled = !uploadState.isUploading && batchDrafts.isNotEmpty(),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent, contentColor = Color(0xFF120408)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Upload All (${batchDrafts.size} Songs)", fontWeight = FontWeight.Black)
          }
        }
      }
    }
  }
}
