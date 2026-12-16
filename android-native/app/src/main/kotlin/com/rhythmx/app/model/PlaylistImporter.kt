package com.rhythmx.app.model

data class ImportedTrackEntry(
  val title: String,
  val artist: String = "",
  val query: String,
)

/**
 * Pure-Kotlin M3U / CSV Playlist parser inspired by Echo-Music's backup & import pipeline.
 */
object PlaylistImporter {
  private val EXTINF_DURATION_PREFIX = Regex("""^-?\d+(?:\.\d+)?\s*,\s*""")

  fun parse(rawContent: String): List<ImportedTrackEntry> {
    if (rawContent.isBlank()) return emptyList()
    val trimmed = rawContent.trimStart()
    val lines = trimmed.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
    if (lines.isEmpty()) return emptyList()

    val isM3u = lines.any { it.startsWith("#EXTM3U", ignoreCase = true) || it.startsWith("#EXTINF", ignoreCase = true) }
    return if (isM3u) parseM3u(lines) else parseCsvOrPlain(lines)
  }

  private fun parseM3u(lines: List<String>): List<ImportedTrackEntry> {
    val out = mutableListOf<ImportedTrackEntry>()
    var pendingMeta: String? = null
    for (line in lines) {
      when {
        line.startsWith("#EXTM3U", ignoreCase = true) -> Unit
        line.startsWith("#EXTINF:", ignoreCase = true) -> {
          pendingMeta = line.substringAfter(':', "").replaceFirst(EXTINF_DURATION_PREFIX, "").trim()
        }
        line.startsWith("#") -> Unit
        else -> {
          val rawLabel = pendingMeta?.takeIf { it.isNotBlank() }
            ?: line.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.')
          pendingMeta = null
          toEntry(rawLabel)?.let(out::add)
        }
      }
    }
    if (out.isEmpty() && pendingMeta != null) {
      toEntry(pendingMeta)?.let(out::add)
    }
    return out.distinctBy { it.query.lowercase() }
  }

  private fun parseCsvOrPlain(lines: List<String>): List<ImportedTrackEntry> {
    val out = mutableListOf<ImportedTrackEntry>()
    val firstCols = splitCsvLine(lines.first()).map { it.trim().lowercase() }
    val hasHeader = firstCols.any {
      it in setOf("title", "track", "track name", "song", "song name", "artist", "artist name", "artists")
    }
    val titleIdx = if (hasHeader) {
      firstCols.indexOfFirst { it in setOf("title", "track", "track name", "song", "song name", "name") }.takeIf { it >= 0 } ?: 0
    } else 0
    val artistIdx = if (hasHeader) {
      firstCols.indexOfFirst { it in setOf("artist", "artist name", "artists", "artist(s)", "singer") }
    } else if (firstCols.size >= 2) 1 else -1

    val dataLines = if (hasHeader) lines.drop(1) else lines
    for (line in dataLines) {
      if (line.startsWith("#")) continue
      val cols = splitCsvLine(line)
      if (cols.isEmpty()) continue
      val rawTitle = cols.getOrNull(titleIdx).orEmpty().trim()
      val rawArtist = if (artistIdx >= 0) cols.getOrNull(artistIdx).orEmpty().trim() else ""
      if (rawTitle.isBlank()) continue
      if (rawArtist.isNotBlank()) {
        val cleaned = MetadataCleaner.clean(rawTitle, rawArtist)
        out += ImportedTrackEntry(
          title = cleaned.cleanTitle.ifBlank { rawTitle },
          artist = cleaned.cleanArtist.ifBlank { rawArtist },
          query = "${cleaned.cleanTitle.ifBlank { rawTitle }} ${cleaned.primaryArtist.ifBlank { rawArtist }}".trim(),
        )
      } else {
        toEntry(rawTitle)?.let(out::add)
      }
    }
    return out.distinctBy { it.query.lowercase() }
  }

  private fun toEntry(rawLabel: String): ImportedTrackEntry? {
    val cleaned = MetadataCleaner.clean(rawLabel, "")
    val t = cleaned.cleanTitle.ifBlank { rawLabel.trim() }
    if (t.isBlank()) return null
    val a = cleaned.cleanArtist
    val query = if (a.isNotBlank()) "$t $a" else t
    return ImportedTrackEntry(title = t, artist = a, query = query)
  }

  private fun splitCsvLine(line: String): List<String> {
    if (!line.contains(',') && !line.contains(';')) return listOf(line)
    val delimiter = if (line.count { it == ',' } >= line.count { it == ';' }) ',' else ';'
    val result = mutableListOf<String>()
    val cur = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < line.length) {
      val c = line[i]
      when {
        c == '"' -> {
          if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
            cur.append('"')
            i++
          } else {
            inQuotes = !inQuotes
          }
        }
        c == delimiter && !inQuotes -> {
          result.add(cur.toString().trim())
          cur.clear()
        }
        else -> cur.append(c)
      }
      i++
    }
    result.add(cur.toString().trim())
    return result
  }
}
