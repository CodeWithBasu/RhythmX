package com.rhythmx.app.ui.components

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.rhythmx.app.data.RhythmXApi
import com.rhythmx.app.model.LyricLine
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.ui.theme.RhythmPalette
import com.rhythmx.app.ui.theme.RhythmTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

/**
 * Echo-Music-inspired Lyric Card picker & PNG share sheet.
 * Renders a crisp 1080x1350 card offline via Canvas + Coil artwork fetch without native bloat.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsShareSheet(
  song: SongDto,
  lyrics: List<LyricLine>,
  translatedLines: List<String>,
  activeIndex: Int,
  artUrl: String?,
  onDismiss: () -> Unit,
  onToast: (String) -> Unit,
) {
  val palette = RhythmTheme
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var includeTranslation by remember { mutableStateOf(translatedLines.isNotEmpty()) }
  var isRendering by remember { mutableStateOf(false) }

  val initialSelection = remember(song.songKey, activeIndex, lyrics.size) {
    if (lyrics.isEmpty()) emptyList()
    else {
      val start = (activeIndex.coerceAtLeast(0) - 1).coerceAtLeast(0)
      val end = (start + 2).coerceAtMost(lyrics.lastIndex)
      (start..end).filter { lyrics[it].text.isNotBlank() }.ifEmpty { listOf(0) }
    }
  }
  val selectedIndices = remember(song.songKey) {
    mutableStateListOf<Int>().apply { addAll(initialSelection) }
  }

  val sortedSelected = selectedIndices.distinct().sorted()
  val previewLines = sortedSelected.mapNotNull { idx ->
    val orig = lyrics.getOrNull(idx)?.text?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
    val tr = if (includeTranslation) translatedLines.getOrNull(idx)?.takeIf { it.isNotBlank() } else null
    orig to tr
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = palette.modalSurface,
    contentColor = palette.textPrimary,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp)
        .padding(bottom = 18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Share Lyric Card",
            color = palette.textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
          )
          Text(
            text = "Tap up to 4 lyric lines for a visual card",
            color = palette.textSecondary,
            fontSize = 12.sp,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.textSecondary)
        }
      }

      // Live card preview matching RhythmTheme
      val cardTop = if (palette.isDark) palette.backdropRadialTop else palette.accent
      val cardBot = if (palette.isDark) palette.backdropBase else palette.accentStrong
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(22.dp))
          .background(Brush.linearGradient(listOf(cardTop, cardBot)))
          .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(22.dp))
          .padding(16.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            RhythmArtwork(
              imageUrl = artUrl,
              title = song.cleanTitle,
              accentColor = palette.accent,
              decodeSizePx = 160,
              modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(10.dp)),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = song.cleanTitle,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = song.resolvedArtist,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.16f))
                .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
              Text("RhythmX", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
          }

          if (previewLines.isEmpty()) {
            Text(
              text = "Select at least 1 line below",
              color = Color.White.copy(alpha = 0.72f),
              fontSize = 14.sp,
            )
          } else {
            previewLines.forEach { (line, tr) ->
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = line,
                  color = Color.White,
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Bold,
                  lineHeight = 20.sp,
                )
                if (!tr.isNullOrBlank()) {
                  Text(
                    text = tr,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                  )
                }
              }
            }
          }
        }
      }

      if (translatedLines.isNotEmpty()) {
        Row(
          modifier = Modifier
            .clip(CircleShape)
            .background(if (includeTranslation) palette.accent.copy(alpha = 0.18f) else palette.wellSurface)
            .border(1.dp, if (includeTranslation) palette.accent else palette.rowBorder, CircleShape)
            .clickable { includeTranslation = !includeTranslation }
            .padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Translate,
            contentDescription = null,
            tint = if (includeTranslation) palette.accent else palette.textSecondary,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = if (includeTranslation) "Translation included" else "Include translated lines",
            color = palette.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      // Selectable lines list
      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 210.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        itemsIndexed(lyrics, key = { idx, line -> "${idx}_${line.text.hashCode()}" }) { idx, line ->
          if (line.text.isBlank()) return@itemsIndexed
          val checked = idx in selectedIndices
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(if (checked) palette.accent.copy(alpha = 0.14f) else palette.wellSurface)
              .border(1.dp, if (checked) palette.accent.copy(alpha = 0.65f) else palette.rowBorder, RoundedCornerShape(14.dp))
              .clickable {
                if (checked) {
                  selectedIndices.remove(idx)
                } else if (selectedIndices.size < 4) {
                  selectedIndices.add(idx)
                } else {
                  onToast("Up to 4 lines fit neatly on one Lyric Card")
                }
              }
              .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(
              modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (checked) palette.accent else palette.inactiveButtonFill),
              contentAlignment = Alignment.Center,
            ) {
              if (checked) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.onAccent, modifier = Modifier.size(13.dp))
              }
            }
            Text(
              text = line.text,
              color = palette.textPrimary,
              fontSize = 13.sp,
              fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = {
            if (previewLines.isEmpty()) return@OutlinedButton
            val formatted = buildString {
              previewLines.forEach { (orig, tr) ->
                appendLine("“$orig”")
                if (!tr.isNullOrBlank()) appendLine(tr)
              }
              append("— ${song.cleanTitle} (${song.resolvedArtist}) • RhythmX")
            }
            clipboard.setText(AnnotatedString(formatted))
            onToast("Lyrics copied to clipboard")
          },
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(16.dp),
        ) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Copy Text", fontWeight = FontWeight.Bold)
        }

        Button(
          enabled = previewLines.isNotEmpty() && !isRendering,
          onClick = {
            isRendering = true
            scope.launch {
              val uri = withContext(Dispatchers.IO) {
                renderLyricCardPng(
                  context = context,
                  song = song,
                  lines = previewLines,
                  artUrl = artUrl,
                  palette = palette,
                )
              }
              isRendering = false
              if (uri != null) {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                  type = "image/png"
                  putExtra(Intent.EXTRA_STREAM, uri)
                  putExtra(Intent.EXTRA_TEXT, "${song.cleanTitle} — ${song.resolvedArtist} • Listen on RhythmX")
                  addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, "Share Lyric Card")
                if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(chooser) }
                onDismiss()
              } else {
                onToast("Could not generate lyric card")
              }
            }
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = palette.accent,
            contentColor = palette.onAccent,
          ),
          modifier = Modifier.weight(1.25f),
          shape = RoundedCornerShape(16.dp),
        ) {
          Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (isRendering) "Rendering..." else "Share Image", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

private fun renderLyricCardPng(
  context: android.content.Context,
  song: SongDto,
  lines: List<Pair<String, String?>>,
  artUrl: String?,
  palette: RhythmPalette,
): android.net.Uri? {
  return runCatching {
    val width = 1080
    val height = 1350
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)

    val topColor = (if (palette.isDark) palette.backdropRadialTop else palette.accent).toArgb()
    val botColor = (if (palette.isDark) palette.backdropBase else palette.accentStrong).toArgb()
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), topColor, botColor, Shader.TileMode.CLAMP)
    }
    canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), 48f, 48f, bgPaint)

    // Subtle glass card overlay
    val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb(38, 255, 255, 255)
    }
    canvas.drawRoundRect(RectF(56f, 56f, width - 56f, height - 56f), 44f, 44f, glassPaint)

    // Load cover bitmap synchronously if available
    val coverBmp = artUrl?.takeIf { it.isNotBlank() }?.let { url ->
      runCatching {
        val req = Request.Builder().url(url).build()
        RhythmXApi.sharedArtworkOkHttpClient(context).newCall(req).execute().use { resp ->
          resp.body?.byteStream()?.let { BitmapFactory.decodeStream(it) }
        }
      }.getOrNull()
    }

    val artRect = RectF(96f, 108f, 256f, 268f)
    if (coverBmp != null) {
      val saveCount = canvas.save()
      val clipPath = android.graphics.Path().apply {
        addRoundRect(artRect, 28f, 28f, android.graphics.Path.Direction.CW)
      }
      canvas.clipPath(clipPath)
      canvas.drawBitmap(coverBmp, null, artRect, Paint(Paint.FILTER_BITMAP_FLAG))
      canvas.restoreToCount(saveCount)
    } else {
      val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(60, 255, 255, 255)
      }
      canvas.drawRoundRect(artRect, 28f, 28f, boxPaint)
    }

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.WHITE
      textSize = 42f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb(205, 255, 255, 255)
      textSize = 30f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    canvas.drawText(song.cleanTitle.take(28), 288f, 178f, titlePaint)
    canvas.drawText(song.resolvedArtist.take(32), 288f, 228f, subPaint)

    val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.WHITE
      textSize = 54f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val trPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb(210, 255, 255, 255)
      textSize = 36f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
    }

    var cursorY = 360f
    val maxTextWidth = width - 192
    lines.forEach { (orig, tr) ->
      if (cursorY > height - 220f) return@forEach
      val origLayout = StaticLayout.Builder.obtain(orig, 0, orig.length, lyricPaint, maxTextWidth)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(6f, 1.06f)
        .build()
      canvas.save()
      canvas.translate(96f, cursorY)
      origLayout.draw(canvas)
      canvas.restore()
      cursorY += origLayout.height + 16f

      if (!tr.isNullOrBlank() && cursorY < height - 180f) {
        val trLayout = StaticLayout.Builder.obtain(tr, 0, tr.length, trPaint, maxTextWidth)
          .setAlignment(Layout.Alignment.ALIGN_NORMAL)
          .setLineSpacing(4f, 1.04f)
          .build()
        canvas.save()
        canvas.translate(96f, cursorY)
        trLayout.draw(canvas)
        canvas.restore()
        cursorY += trLayout.height + 18f
      }
      cursorY += 18f
    }

    val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb(190, 255, 255, 255)
      textSize = 28f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("RhythmX  •  Synced Studio Audio", 96f, height - 104f, footerPaint)

    val outDir = File(context.cacheDir, "shared_lyrics").apply { mkdirs() }
    val outFile = File(outDir, "rhythmx_lyric_card.png")
    FileOutputStream(outFile).use { fos ->
      bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
    }
    bitmap.recycle()
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
  }.getOrNull()
}
