package com.rhythmx.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.ui.components.RhythmArtwork
import com.rhythmx.app.ui.theme.RhythmTheme

/**
 * RhythmX Find: listens for nearby lyrics via microphone RMS sonar (or typed words)
 * and resolves matching studio songs using RhythmX's multilingual lyric search backend.
 */
@Composable
fun SongFinderSheetContent(
  results: List<SongDto>,
  isSearching: Boolean,
  lastQuery: String,
  accentColor: Color,
  resolveUrl: (String?) -> String,
  onSearchQuery: (String) -> Unit,
  onPlayMatch: (SongDto) -> Unit,
  onSingMatch: (SongDto) -> Unit,
  onQueueMatch: (SongDto) -> Unit,
  onClose: () -> Unit,
) {
  val ctx = LocalContext.current
  val palette = RhythmTheme
  var isListening by remember { mutableStateOf(false) }
  var rmsLevel by remember { mutableFloatStateOf(0f) }
  var manualLine by remember { mutableStateOf("") }
  var hint by remember { mutableStateOf("Tap the radar to hear nearby lyrics across Hindi, Odia, English & Punjabi") }
  var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

  DisposableEffect(Unit) {
    onDispose {
      runCatching { recognizer?.cancel() }
      runCatching { recognizer?.destroy() }
    }
  }

  fun beginCapture() {
    if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
      hint = "Mic speech service unavailable — type a heard line below"
      return
    }
    runCatching { recognizer?.destroy() }
    val sr = SpeechRecognizer.createSpeechRecognizer(ctx)
    recognizer = sr
    sr.setRecognitionListener(object : RecognitionListener {
      override fun onReadyForSpeech(params: Bundle?) {
        isListening = true
        hint = "Listening… hold phone near speaker or sing a line"
      }
      override fun onBeginningOfSpeech() {}
      override fun onRmsChanged(rmsdB: Float) {
        rmsLevel = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
      }
      override fun onBufferReceived(buffer: ByteArray?) {}
      override fun onEndOfSpeech() {
        isListening = false
        rmsLevel = 0f
      }
      override fun onError(error: Int) {
        isListening = false
        rmsLevel = 0f
        hint = "Could not catch words clearly — tap again or type below"
      }
      override fun onResults(bundle: Bundle?) {
        isListening = false
        rmsLevel = 0f
        val heard = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
        if (heard.isNotEmpty()) {
          manualLine = heard
          hint = "Searching matches for \"$heard\""
          onSearchQuery(heard)
        } else {
          hint = "No words detected — try moving closer to the speaker"
        }
      }
      override fun onPartialResults(partialResults: Bundle?) {
        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
        if (partial.isNotBlank()) hint = "\"$partial\""
      }
      override fun onEvent(eventType: Int, params: Bundle?) {}
    })
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
      putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
    }
    runCatching { sr.startListening(intent) }.onFailure {
      isListening = false
      hint = "Unable to start microphone right now"
    }
  }

  val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    if (granted) beginCapture() else hint = "Microphone permission denied — use the text field below"
  }

  val pulseInf = rememberInfiniteTransition(label = "find_sonar")
  val pulse by pulseInf.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Restart),
    label = "find_sonar_ring",
  )

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .padding(bottom = 26.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column {
        Text("RhythmX Find", color = palette.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        Text("Lyric-radar song recognition", color = palette.textMuted, fontSize = 11.sp)
      }
      IconButton(onClick = onClose) {
        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.textPrimary)
      }
    }

    // Sonar Radar Mic Button
    Box(
      modifier = Modifier.size(144.dp),
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.size(144.dp)) {
        val base = size.minDimension * 0.30f
        val maxR = size.minDimension * 0.49f
        if (isListening) {
          drawCircle(
            color = accentColor.copy(alpha = (1f - pulse) * 0.45f),
            radius = base + (maxR - base) * pulse,
            style = Stroke(width = 3.dp.toPx()),
          )
          val ring2 = (pulse + 0.5f) % 1f
          drawCircle(
            color = accentColor.copy(alpha = (1f - ring2) * 0.30f),
            radius = base + (maxR - base) * ring2,
            style = Stroke(width = 2.dp.toPx()),
          )
        }
        drawCircle(
          brush = Brush.radialGradient(
            listOf(accentColor.copy(alpha = if (isListening) 0.38f + rmsLevel * 0.32f else 0.16f), Color.Transparent),
          ),
          radius = base * (1.25f + rmsLevel * 0.35f),
        )
      }
      Box(
        modifier = Modifier
          .size(76.dp)
          .clip(CircleShape)
          .background(
            Brush.linearGradient(
              if (isListening) listOf(Color(0xFFFF2E63), Color(0xFFF5C451))
              else listOf(accentColor, accentColor.copy(alpha = 0.78f)),
            ),
          )
          .clickable {
            if (isListening) {
              runCatching { recognizer?.stopListening() }
              isListening = false
            } else {
              val hasMic = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
              if (hasMic) beginCapture() else permLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
          },
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (isListening) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
          contentDescription = if (isListening) "Stop listening" else "Listen for song",
          tint = Color.White,
          modifier = Modifier.size(34.dp),
        )
      }
    }

    Text(
      text = hint,
      color = palette.textSecondary,
      fontSize = 12.sp,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(horizontal = 8.dp),
    )

    OutlinedTextField(
      value = manualLine,
      onValueChange = { manualLine = it },
      placeholder = { Text("Or type any heard lyric line…", fontSize = 12.sp, color = palette.textMuted) },
      singleLine = true,
      shape = RoundedCornerShape(24.dp),
      trailingIcon = {
        IconButton(
          onClick = {
            val q = manualLine.trim()
            if (q.isNotEmpty()) onSearchQuery(q)
          },
        ) {
          Icon(Icons.Rounded.Search, contentDescription = "Match lyric", tint = accentColor)
        }
      },
      colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accentColor,
        unfocusedBorderColor = palette.rowBorder,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
      ),
      modifier = Modifier.fillMaxWidth(),
    )

    if (isSearching) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CircularProgressIndicator(color = accentColor, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
        Text("Matching \"$lastQuery\"…", color = palette.textSecondary, fontSize = 12.sp)
      }
    } else if (results.isNotEmpty()) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        results.take(3).forEach { track ->
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = palette.rowSurface,
            border = BorderStroke(0.75.dp, palette.rowBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              RhythmArtwork(
                imageUrl = resolveUrl(track.imageUrl),
                title = track.cleanTitle,
                artistHint = track.resolvedArtist,
                accentColor = accentColor,
                decodeSizePx = 140,
                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(track.cleanTitle, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.resolvedArtist, color = palette.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              IconButton(onClick = { onPlayMatch(track) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = accentColor)
              }
              IconButton(onClick = { onSingMatch(track) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Mic, contentDescription = "Sing", tint = Color(0xFFF5C451))
              }
              IconButton(onClick = { onQueueMatch(track) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "Queue", tint = palette.textSecondary)
              }
            }
          }
        }
      }
    }
    Spacer(Modifier.height(2.dp))
  }
}
