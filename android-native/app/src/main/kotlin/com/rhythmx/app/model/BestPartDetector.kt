package com.rhythmx.app.model

import kotlin.math.abs

enum class BestPartSource {
  CHORUS,
  FALLBACK,
}

data class BestPartResult(
  val startMs: Long,
  val source: BestPartSource,
)

/**
 * Pure-Kotlin Chorus / Hook peak detector adapted from Echo-Music's `BestPart` engine.
 * Finds the first main chorus block from synced LRC lines, snaps cleanly slightly before the
 * vocal entrance, or computes a musical drop point for tracks without synced lyrics.
 */
object BestPartDetector {
  private const val SKIP_HEAD_MS = 12_000L
  private const val SKIP_TAIL_MS = 28_000L
  private const val MIN_SONG_MS = 55_000L
  private const val FALLBACK_SHARE = 0.28
  private const val FALLBACK_MIN_MS = 22_000L
  private const val FALLBACK_DEFAULT_MS = 42_000L

  private fun normalize(text: String): String =
    buildString(text.length) {
      for (ch in text) {
        if (ch.isLetterOrDigit()) append(ch.lowercaseChar())
      }
    }

  fun detect(lines: List<LyricLine>, durationMs: Long): BestPartResult? {
    if (durationMs in 1 until MIN_SONG_MS) return null
    val timed = lines.filter { it.timeSec >= 0.0 && it.text.isNotBlank() }
    if (timed.size >= 4) {
      val keys = timed.map { normalize(it.text) }
      val counts = keys.filter { it.length >= 4 }.groupingBy { it }.eachCount()
      val mostRepeated = counts.values.maxOrNull() ?: 0
      if (mostRepeated >= 2) {
        val tailLimitMs = if (durationMs > 0L) durationMs - SKIP_TAIL_MS else Long.MAX_VALUE
        val hitIdx = keys.indices.firstOrNull { i ->
          val timeMs = (timed[i].timeSec * 1000.0).toLong()
          (counts[keys[i]] ?: 0) >= maxOf(2, mostRepeated - 1) &&
            timeMs >= SKIP_HEAD_MS &&
            timeMs <= tailLimitMs
        }
        if (hitIdx != null) {
          var startIdx = hitIdx
          while (startIdx - 1 >= 0) {
            val prevCount = counts[keys[startIdx - 1]] ?: 0
            val prevMs = (timed[startIdx - 1].timeSec * 1000.0).toLong()
            if (prevCount < 2 || prevMs < SKIP_HEAD_MS || hitIdx - startIdx >= 3) break
            startIdx--
          }
          val rawTargetMs = (timed[startIdx].timeSec * 1000.0).toLong()
          val lineStarts = timed.map { (it.timeSec * 1000.0).toLong() }
          return BestPartResult(
            startMs = snapToLine(rawTargetMs, lineStarts),
            source = BestPartSource.CHORUS,
          )
        }
      }
    }

    val fallbackMs = when {
      durationMs <= 0L -> FALLBACK_DEFAULT_MS
      durationMs < MIN_SONG_MS -> return null
      else -> maxOf(FALLBACK_MIN_MS, (durationMs * FALLBACK_SHARE).toLong())
        .coerceAtMost((durationMs - SKIP_TAIL_MS).coerceAtLeast(FALLBACK_MIN_MS))
    }
    val lineStarts = timed.map { (it.timeSec * 1000.0).toLong() }
    val snappedFallback = if (lineStarts.isNotEmpty()) snapToLine(fallbackMs, lineStarts) else fallbackMs
    return BestPartResult(startMs = snappedFallback, source = BestPartSource.FALLBACK)
  }

  fun snapToLine(targetMs: Long, lineStartsMs: List<Long>): Long {
    lineStartsMs
      .filter { it in (targetMs - 4_000L)..(targetMs + 1_500L) }
      .minByOrNull { abs(it - targetMs) + if (it > targetMs) 1_500L else 0L }
      ?.let { return (it - 250L).coerceAtLeast(0L) }
    return (targetMs - 500L).coerceAtLeast(0L)
  }
}
