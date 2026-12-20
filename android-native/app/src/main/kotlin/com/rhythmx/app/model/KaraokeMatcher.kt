package com.rhythmx.app.model

import java.util.Locale
import kotlin.math.abs

/**
 * Pure Kotlin matcher & query builder that finds genuine studio karaoke / instrumental
 * backing tracks on demand while strictly rejecting wrong songs (e.g. "No Excuses" for "Excuses"
 * or "Tum Hi Ho Bandhu" for "Tum Hi Ho") and vocal covers.
 */
object KaraokeMatcher {

  private val STRONG_MARKERS = listOf(
    "karaoke", "karoake", "instrumental", "minus one", "backing track",
    "no vocals", "sing along", "originally performed",
  )

  private val HARD_REJECT_TITLE_MARKERS = listOf(
    "ringtone", "status", "mashup", "jukebox", "nonstop", "non-stop",
    "slowed", "sped up", "nightcore", "8d ", "dj remix", "club mix",
    "dialogue", "speech", "podcast", "interview",
  )

  private val MODIFIER_NOISE_TOKENS = setOf(
    "official", "version", "ver", "original", "originally", "performed", "by",
    "in", "the", "style", "of", "from", "music", "studio", "studios", "prod",
    "ft", "feat", "featuring", "with", "and", "or", "a", "an", "to", "for",
    "karaoke", "karoake", "instrumental", "instrumentals", "bgm", "minus", "one",
    "backing", "track", "tracks", "no", "vocal", "vocals", "sing", "along",
    "singalong", "piano", "flute", "guitar", "acoustic", "violin", "cello",
    "saxophone", "sax", "harmonium", "sitar", "tabla", "lofi", "lo", "fi",
    "beat", "beats", "type", "unwind", "soft", "calm", "chill", "relaxing",
    "melody", "tune", "reprise", "unplugged", "cover", "theme", "ost",
    "mix", "remix", "edit", "extended", "full", "hq", "hd", "audio", "song",
    "soundtrack", "motion", "picture", "live", "tribute", "orchestra",
    "symphony", "session", "sessions", "edition", "deluxe", "mp3",
  )

  private val NEGATION_WORDS = setOf("no", "not", "without", "never", "anti", "don't", "dont")

  private val KNOWN_VOCAL_LANGUAGES = setOf(
    "hindi", "punjabi", "odia", "oriya", "tamil", "telugu", "malayalam",
    "kannada", "bengali", "marathi", "bhojpuri", "gujarati", "assamese",
    "urdu", "haryanvi", "rajasthani", "english", "portuguese", "spanish",
    "french", "korean", "japanese", "arabic", "german", "italian", "turkish",
    "russian", "chinese", "mandarin", "indonesian",
  )

  private fun normalizeLang(raw: String): String =
    when (val l = raw.trim().lowercase(Locale.US)) {
      "oriya" -> "odia"
      else -> l
    }

  /** Normalizes a song title down to its core searchable words without upload/version junk. */
  fun cleanBaseTitle(song: SongDto): String {
    val cleaned = MetadataCleaner.clean(song.title, song.artist).cleanTitle
    val stripped = cleaned
      .replace(Regex("""\([^)]*\)|\[[^\]]*]"""), " ")
      .replace(Regex("""\s*[-–—|•:]\s*(from|feat\.?|ft\.?|official|audio|video|lyric|lyrics|remix|lofi|slowed).*$""", RegexOption.IGNORE_CASE), "")
      .replace(Regex("""\s+"""), " ")
      .trim()
    val candidate = stripped.ifBlank { song.cleanTitle.trim() }
    val primaryArtistTokens = tokenize(MetadataCleaner.clean(song.title, song.artist).primaryArtist)
    val words = candidate.split(Regex("""\s+""")).filter { it.isNotBlank() }
    // Strip trailing artist name baked into uploaded titles like "Excuses AP Dhillon"
    var end = words.size
    while (end > 1 && primaryArtistTokens.isNotEmpty()) {
      val tail = tokenize(words[end - 1]).firstOrNull() ?: break
      if (tail in primaryArtistTokens) end-- else break
    }
    return words.take(end).joinToString(" ").trim().ifBlank { candidate }
  }

  /** Builds concise JioSaavn-friendly queries that actually surface instrumental/karaoke uploads. */
  fun buildQueries(song: SongDto): List<String> {
    val base = cleanBaseTitle(song)
    if (base.isBlank()) return emptyList()
    val out = mutableListOf(
      "$base instrumental",
      "$base karaoke",
      "$base bgm",
    )
    // Handles uploaded titles that bake artist names in (e.g. "Excuses AP Dhillon" with album/label in artist field)
    val words = base.split(Regex("""\s+""")).filter { it.isNotBlank() }
    if (words.size >= 3) {
      val shortLead = if (words[0].length >= 4) words[0] else words.take(2).joinToString(" ")
      out.add("$shortLead instrumental")
      out.add("$shortLead karaoke")
    }
    return out.distinct()
  }

  /** Returns true when the track metadata explicitly indicates an instrumental / karaoke backing track. */
  fun isExplicitInstrumental(song: SongDto): Boolean {
    val titleLower = song.title.lowercase(Locale.US)
    val artistLower = song.artist.lowercase(Locale.US)
    if (STRONG_MARKERS.any { titleLower.contains(it) || artistLower.contains(it) }) return true
    val tokens = tokenize(song.title)
    if ("bgm" in tokens || "instrumental" in tokens || "karaoke" in tokens || "karoake" in tokens) return true
    if (artistLower.contains("karaoke") || artistLower.contains("instrumental") || artistLower.contains("backing")) {
      return true
    }
    return false
  }

  /** Produces a crisp, truthful luxury badge label describing a matched tuning track. */
  fun describeTrack(song: SongDto): String {
    val t = song.title.lowercase(Locale.US)
    return when {
      "official instrumental" in t -> "Official Instrumental"
      "karaoke" in t || "karoake" in t -> "Karaoke Version"
      "minus one" in t || "backing track" in t -> "Backing Track"
      "flute" in t -> "Flute Instrumental"
      "piano" in t -> "Piano Instrumental"
      "guitar" in t -> "Guitar Instrumental"
      "violin" in t -> "Violin Instrumental"
      "acoustic" in t -> "Acoustic Instrumental"
      "lofi" in t || "lo-fi" in t -> "Lo-Fi Instrumental"
      "bgm" in t -> "BGM Instrumental"
      "instrumental" in t -> "Studio Instrumental"
      else -> "Instrumental Backing"
    }
  }

  /** Scores and returns up to [maxResults] verified instrumental/karaoke matches for [original]. */
  fun rankCandidates(
    original: SongDto,
    pool: List<SongDto>,
    maxResults: Int = 6,
  ): List<SongDto> {
    val baseTitle = cleanBaseTitle(original)
    val origTokens = tokenize(baseTitle).filterNot { it in MODIFIER_NOISE_TOKENS }.ifEmpty { tokenize(baseTitle) }
    if (origTokens.isEmpty()) return emptyList()
    val origTokenSet = origTokens.toSet()
    val origArtistTokens = tokenize(original.resolvedArtist).filter { it.length >= 3 }.toSet()
    val origDur = original.duration
    val origKey = original.songKey

    return pool
      .distinctBy { it.songKey }
      .mapNotNull { cand ->
        if (cand.songKey == origKey) return@mapNotNull null
        if (cand.url.isBlank()) return@mapNotNull null
        if (!isExplicitInstrumental(cand)) return@mapNotNull null

        val candTitleLower = cand.title.lowercase(Locale.US)
        if (HARD_REJECT_TITLE_MARKERS.any { candTitleLower.contains(it) }) return@mapNotNull null

        // Strip bracketed tags like "(Originally Performed by AP Dhillon)" before checking title words
        val candCore = cand.title
          .replace(Regex("""\([^)]*\)|\[[^\]]*]"""), " ")
          .replace(Regex("""\s*[-–—|:]\s*(karaoke|karoake|instrumental|flute|piano|guitar|acoustic|lofi|lo-fi|bgm|minus one|backing track|unwind|reprise|cover).*$""", RegexOption.IGNORE_CASE), "")
          .trim()
        val rawCandTokens = tokenize(candCore)
        // Reject negated titles like "No Excuses" when original is "Excuses"
        if (rawCandTokens.isNotEmpty() && rawCandTokens.first() in NEGATION_WORDS && rawCandTokens.first() !in origTokenSet) {
          return@mapNotNull null
        }

        val candContentTokens = rawCandTokens.filterNot { it in MODIFIER_NOISE_TOKENS || it in origArtistTokens }
        if (candContentTokens.isEmpty()) return@mapNotNull null

        // Exact content match OR clean leading prefix match (handles titles like "Excuses AP Dhillon" -> "Excuses (Instrumental)")
        val isExactMatch = candContentTokens.size == origTokens.size &&
          origTokens.all { it in candContentTokens } &&
          candContentTokens.all { it in origTokenSet }
        val isLeadingPrefixMatch = !isExactMatch &&
          candContentTokens.isNotEmpty() &&
          candContentTokens.size < origTokens.size &&
          candContentTokens.indices.all { i -> candContentTokens[i] == origTokens[i] } &&
          (origTokens.size - candContentTokens.size <= 3) &&
          (candContentTokens.size >= 2 || candContentTokens[0].length >= 5)
        if (!isExactMatch && !isLeadingPrefixMatch) return@mapNotNull null

        // Artist match check (e.g. composer Mithoon / Pritam or "Originally Performed by <artist>")
        val candHay = "${cand.title} ${cand.artist}".lowercase(Locale.US)
        val hasArtistMatch = origArtistTokens.isNotEmpty() && origArtistTokens.any { candHay.contains(it) }

        // Reject wrong-language homonym tracks (e.g. Portuguese "Excuses (Instrumental)" for Punjabi "Excuses AP Dhillon")
        val origLang = normalizeLang(original.language)
        val candLang = normalizeLang(cand.language)
        val origKnownLang = origLang in KNOWN_VOCAL_LANGUAGES
        val candKnownLang = candLang in KNOWN_VOCAL_LANGUAGES
        if (!hasArtistMatch && origKnownLang && candKnownLang && origLang != candLang) {
          return@mapNotNull null
        }
        // For regional/Indic songs, require artist credit or tight duration alignment if candidate language is unknown
        val isIndicOrig = origLang in setOf("hindi", "punjabi", "odia", "tamil", "telugu", "malayalam", "kannada", "bengali", "marathi", "bhojpuri", "gujarati", "urdu", "haryanvi", "rajasthani")
        if (!hasArtistMatch && isIndicOrig && !candKnownLang) {
          val durDiff = if (origDur >= 30.0 && cand.duration >= 30.0) abs(cand.duration - origDur) else Double.MAX_VALUE
          if (durDiff > 12.0) return@mapNotNull null
        }

        // For shortened leading-prefix matches, require reasonable duration proximity to avoid wrong tracks
        if (isLeadingPrefixMatch && origDur >= 30.0 && cand.duration >= 30.0 && abs(cand.duration - origDur) > 35.0) {
          return@mapNotNull null
        }

        var score = if (isExactMatch) 170 else 100
        if (STRONG_MARKERS.any { candTitleLower.contains(it) }) score += 60
        if (candTitleLower.contains("official instrumental")) score += 40
        if (candTitleLower.contains("karaoke") || candTitleLower.contains("karoake")) score += 35
        if (candTitleLower.contains("instrumental")) score += 30
        if (candTitleLower.contains("lofi") || candTitleLower.contains("lo-fi")) score -= 22
        if (candTitleLower.contains("flute") || candTitleLower.contains("piano") || candTitleLower.contains("guitar")) {
          // Slightly below pure full-band studio instrumental/karaoke so original beat ranks first
          score -= 10
        }

        if (hasArtistMatch) {
          score += 65
        }
        if (origKnownLang && candLang == origLang) {
          score += 45
        }

        // Duration alignment bonus keeps original synced lyrics tight
        if (origDur >= 30.0 && cand.duration >= 30.0) {
          val diff = abs(cand.duration - origDur)
          score += when {
            diff <= 8.0 -> 55
            diff <= 18.0 -> 35
            diff <= 35.0 -> 15
            diff > 90.0 -> -25
            else -> 0
          }
        } else if (cand.duration in 1.0..45.0) {
          score -= 40
        }

        cand to score
      }
      .sortedByDescending { it.second }
      .take(maxResults)
      .map { it.first }
  }

  private fun tokenize(raw: String): List<String> =
    raw.lowercase(Locale.US)
      .replace(Regex("""[^a-z0-9\s]"""), " ")
      .split(Regex("""\s+"""))
      .filter { it.isNotBlank() }
}
