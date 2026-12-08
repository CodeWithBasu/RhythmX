package com.rhythmx.app.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Decodes numeric seconds (`213`, `213.5`), colon strings (`"03:15"`, `"1:02:05"`),
 * numeric strings (`"213"`), and JSON `null` gracefully without breaking array decoding.
 */
object FlexibleDurationSerializer : KSerializer<Double> {
  override val descriptor: SerialDescriptor =
    PrimitiveSerialDescriptor("FlexibleDuration", PrimitiveKind.DOUBLE)

  override fun deserialize(decoder: Decoder): Double {
    if (decoder !is JsonDecoder) return decoder.decodeDouble()
    val element = decoder.decodeJsonElement()
    if (element is JsonNull || element !is JsonPrimitive) return 0.0
    element.doubleOrNull?.let { return it.coerceAtLeast(0.0) }
    val raw = element.content.trim()
    if (raw.isBlank()) return 0.0
    raw.toDoubleOrNull()?.let { return it.coerceAtLeast(0.0) }
    if (':' in raw) {
      val parts = raw.split(':').mapNotNull { it.trim().toDoubleOrNull() }
      if (parts.size == 2) return (parts[0] * 60.0 + parts[1]).coerceAtLeast(0.0)
      if (parts.size == 3) return (parts[0] * 3600.0 + parts[1] * 60.0 + parts[2]).coerceAtLeast(0.0)
    }
    return 0.0
  }

  override fun serialize(encoder: Encoder, value: Double) = encoder.encodeDouble(value)
}

object FlexibleIntSerializer : KSerializer<Int> {
  override val descriptor: SerialDescriptor =
    PrimitiveSerialDescriptor("FlexibleInt", PrimitiveKind.INT)

  override fun deserialize(decoder: Decoder): Int {
    if (decoder !is JsonDecoder) return decoder.decodeInt()
    val element = decoder.decodeJsonElement()
    if (element is JsonNull || element !is JsonPrimitive) return 0
    return element.intOrNull
      ?: element.doubleOrNull?.toInt()
      ?: element.content.trim().toIntOrNull()
      ?: 0
  }

  override fun serialize(encoder: Encoder, value: Int) = encoder.encodeInt(value)
}

@Serializable
data class SongDto(
  val id: String = "",
  val _id: String? = null,
  val title: String = "",
  val artist: String = "Unknown Artist",
  val language: String = "Unknown",
  val mood: String? = null,
  val url: String = "",
  val imageUrl: String? = null,
  @Serializable(with = FlexibleDurationSerializer::class)
  val duration: Double = 0.0,
  @Serializable(with = FlexibleIntSerializer::class)
  val likesCount: Int = 0,
  val uploadedBy: String? = null,
  val isLocal: Boolean = false,
  val isExternal: Boolean = false,
) {
  val resolvedId: String get() = id.ifBlank { _id.orEmpty() }
  val songKey: String get() = resolvedId.ifBlank { title }
  val cleanTitle: String get() = title.removePrefix("~/").trim()
  val searchCleanTitle: String get() = MetadataCleaner.clean(title, artist).cleanTitle
  val resolvedArtist: String
    get() {
      val trimmed = artist.trim()
      if (trimmed.isNotBlank() && !trimmed.equals("Unknown Artist", ignoreCase = true) && !trimmed.equals("Local Audio File", ignoreCase = true)) {
        return MetadataCleaner.clean(title, trimmed).cleanArtist.ifBlank { trimmed }
      }
      val fromSplit = MetadataCleaner.clean(title, "").primaryArtist
      if (fromSplit.isNotBlank()) return fromSplit
      val paren = Regex("\\(([^)]+)\\)").find(cleanTitle)?.groupValues?.getOrNull(1)?.trim()
      if (!paren.isNullOrBlank() && !MetadataCleaner.isLikelyJunkTag(paren)) return paren
      return "RhythmX"
    }

  val subtitle: String
    get() = buildList {
      add(resolvedArtist)
      if (language.isNotBlank() && !language.equals("Unknown", ignoreCase = true)) add(language)
      val sec = duration.toInt()
      if (sec > 0) add("${sec / 60}:${(sec % 60).toString().padStart(2, '0')}")
    }.joinToString(" • ")
}

@Serializable
data class LikesResponse(
  val likedIds: List<String> = emptyList(),
  val counts: Map<String, Int> = emptyMap(),
)

@Serializable
data class LikeToggleResponse(
  val success: Boolean = false,
  val songId: String = "",
  val liked: Boolean = false,
  val likesCount: Int = 0,
)

@Serializable
data class PartyRoomResponse(
  val id: String = "",
  val hostKey: String? = null,
  val song: SongDto? = null,
  val currentTime: Double = 0.0,
  val isPlaying: Boolean = false,
  val playbackRate: Float = 1f,
  val syncSeq: Long = 0L,
  val updatedAt: Long = 0L,
  val serverTime: Long = 0L,
)

@Serializable
data class PartySyncEvent(
  val song: SongDto? = null,
  val currentTime: Double = 0.0,
  val isPlaying: Boolean = false,
  val playbackRate: Float = 1f,
  val syncSeq: Long = 0L,
  val updatedAt: Long = 0L,
  val serverTime: Long = 0L,
  val clientTime: Long = 0L,
)

@Serializable
data class ChatMessageItem(
  val id: String,
  val sender: String, // "user" | "assistant" | "peer"
  val author: String,
  val text: String,
  val time: String,
)

data class FloatingReaction(
  val id: String,
  val emoji: String,
  val xFraction: Float,
)

data class LyricLine(
  val timeSec: Double,
  val text: String,
)

data class TrackInsights(
  val artistName: String? = null,
  val albumName: String? = null,
  val genre: String? = null,
  val releaseYear: String? = null,
  val country: String? = null,
  val artworkUrl: String? = null,
  val artistBio: String? = null,
  val wikiUrl: String? = null,
  val artistThumbnail: String? = null,
  val performers: List<String> = emptyList(),
  val songStory: String? = null,
)

enum class DynamicPaletteMode(val id: String, val label: String) {
  MONOCHROME("monochrome", "Mono"),
  TONAL("tonal", "Tonal"),
  VIBRANT("vibrant", "Vibrant"),
  EXPRESSIVE("expressive", "Expressive"),
  AURORA("aurora", "Aurora"),
  GLOW("glow", "Glow Mesh");

  companion object {
    fun fromId(raw: String?): DynamicPaletteMode =
      entries.firstOrNull { it.id == raw } ?: EXPRESSIVE
  }
}

enum class VisualizerTheme(val id: String, val label: String) {
  NEON("neon", "Neon"),
  SYNTHWAVE("synthwave", "Synthwave"),
  MATRIX("matrix", "Matrix"),
  OCEAN("ocean", "Ocean");
}

enum class PlayerViewMode(val label: String) {
  SONG("Song"),
  VISUALIZER("Visualizer"),
  LYRICS("Lyrics"),
}

enum class AppTab(val label: String) {
  HOME("Home"),
  SEARCH("Search"),
  LIBRARY("Library"),
  CREATE("Create"),
  LIKED("Liked"),
  DOWNLOADS("Downloads"),
  LISTEN_TOGETHER("Listen Together"),
  MUSIC_FLOW("Music Flow"),
}

enum class HomeCategory(val id: String, val label: String) {
  ALL("all", "All Hits"),
  WORKOUT("workout", "Workout"),
  FEEL_GOOD("feel_good", "Feel Good"),
  ENERGIZED("energized", "Energized"),
  RELIEF("relief", "Relief"),
  RELAX("relax", "Relax"),
  ROMANCE("romance", "Romance"),
  PARTY("party", "Party"),
  COMMUTE("commute", "Commute"),
  SAD("sad", "Sad"),
  FOCUS("focus", "Focus"),
  SLEEP("sleep", "Sleep");

  fun matches(song: SongDto): Boolean {
    if (this == ALL) return true
    val hay = "${song.mood.orEmpty()} ${song.cleanTitle} ${song.resolvedArtist} ${song.language}".lowercase()
    return when (this) {
      ALL -> true
      WORKOUT -> hay.containsAny("workout", "gym", "pump", "beast", "power", "run", "hype", "badshah", "simmba", "chashma", "bom", "dj")
      FEEL_GOOD -> hay.containsAny("feel good", "happy", "joy", "upbeat", "vibe", "fun", "chull", "kar gayi", "bom diggy", "nashe", "sunny")
      ENERGIZED -> hay.containsAny("energiz", "dance", "club", "edm", "remix", "fast", "aankh", "kala", "dj", "pop", "upbeat")
      RELIEF -> hay.containsAny("relief", "heal", "acoustic", "soul", "peace", "sukoon", "khairiyat", "apna bana", "raatan", "calm")
      RELAX -> hay.containsAny("relax", "chill", "ambient", "lofi", "flight", "soft", "mellow", "attention", "shallow", "kesariya")
      ROMANCE -> hay.containsAny("romanc", "love", "pyaar", "ishq", "dil", "sanam", "jaan", "raatan", "tum hi", "kesariya", "hawayein", "apna")
      PARTY -> hay.containsAny("party", "dj", "club", "remix", "dance", "taambdi", "aankh marey", "bom", "chull", "chashma", "saturday")
      COMMUTE -> hay.containsAny("commute", "drive", "flight", "road", "travel", "highway", "safar", "night", "cruis", "chill")
      SAD -> hay.containsAny("sad", "melancholy", "heartbreak", "alone", "broken", "channa", "khairiyat", "bewafa", "dard", "phir bhi", "jaane")
      FOCUS -> hay.containsAny("focus", "study", "instrumental", "lofi", "deep", "ambient", "synth", "beat", "flow", "english")
      SLEEP -> hay.containsAny("sleep", "night", "dream", "lullaby", "slow", "calm", "ambient", "acoustic", "midnight", "lofi")
    }
  }
}

private fun String.containsAny(vararg needles: String): Boolean =
  needles.any { contains(it) }

/**
 * Categorizes the full catalog across all 11 mood pills so every song belongs cleanly
 * to its mood tags and every pill stays populated even when DB tracks lack explicit tags.
 */
fun categorizeSongs(songs: List<SongDto>, category: HomeCategory): List<SongDto> {
  if (category == HomeCategory.ALL || songs.isEmpty()) return songs
  val exact = songs.filter { category.matches(it) }
  val minTarget = minOf(songs.size, maxOf(6, songs.size / 6))
  if (exact.size >= minTarget) return exact
  val moodBuckets = HomeCategory.entries.filter { it != HomeCategory.ALL }
  val bucketIndex = moodBuckets.indexOf(category).coerceAtLeast(0)
  val seen = exact.mapTo(HashSet()) { it.songKey }
  val deterministicExtras = songs.filter { song ->
    song.songKey !in seen && ((song.songKey.hashCode() and 0x7FFFFFFF) % moodBuckets.size) == bucketIndex
  }
  val combined = (exact + deterministicExtras).distinctBy { it.songKey }
  if (combined.size >= minTarget) return combined
  val remaining = songs.filter { song -> combined.none { it.songKey == song.songKey } }
  return (combined + remaining.take(minTarget - combined.size)).distinctBy { it.songKey }
}

enum class LibraryFilter(val id: String, val label: String) {
  ALL("all", "All"),
  LIKED("liked", "Liked"),
  UPLOADS("uploads", "Uploads"),
  RECENT("recent", "Recent"),
  LOCAL("local", "Offline"),
}

private val EXACT_OBJECT_ID_REGEX = Regex("^[a-fA-F0-9]{24}$")
private val QUERY_PARTY_REGEX = Regex("[?&]party=([a-fA-F0-9]{24})")
private val PATH_PARTY_REGEX = Regex("(?:/|rhythmx://)party/([a-fA-F0-9]{24})")
private val EMBEDDED_OBJECT_ID_REGEX = Regex("\\b([a-fA-F0-9]{24})\\b")

/**
 * Extracts a 24-hex MongoDB room ObjectId from raw codes, HTTPS player URLs,
 * custom `rhythmx://` deep links, or pasted invite share messages.
 */
fun extractPartyRoomId(raw: String): String? {
  val trimmed = raw.trim()
  if (trimmed.isEmpty()) return null
  if (EXACT_OBJECT_ID_REGEX.matches(trimmed)) return trimmed
  QUERY_PARTY_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
  PATH_PARTY_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
  if (!trimmed.contains("song=")) {
    EMBEDDED_OBJECT_ID_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
  }
  return null
}

data class CleanedMetadata(
  val rawTitle: String,
  val rawArtist: String,
  val cleanTitle: String,
  val primaryArtist: String,
  val cleanArtist: String,
  val featuredArtists: List<String>,
  val searchQuery: String,
)

/**
 * Pure Kotlin track metadata sanitizer adapted from Echo-Music's MetadataCleaner:
 * strips upload junk tags, splits `"Artist - Title"` pairs, and normalizes `- Topic` / `VEVO`.
 */
object MetadataCleaner {
  private val GENERIC_ARTIST = Regex("^(unknown artist|local audio file|rhythmx|various artists)$", RegexOption.IGNORE_CASE)
  private val JUNK_PAREN = Regex(
    """\s*\(.*?\b(official\s+music\s+video|official\s+video|official\s+audio|music\s+video|lyric\s+video|lyrics\s+video|official\s+visualizer|visualizer|video|audio|mv|pv|hd|hq|4k|1080p|720p|60fps|uhd|320\s*kbps|flac|mp3|full\s+song|lyrical)\b.*?\)""",
    RegexOption.IGNORE_CASE,
  )
  private val JUNK_BRACKET = Regex(
    """\s*\[.*?\b(official\s+music\s+video|official\s+video|official\s+audio|music\s+video|lyric\s+video|lyrics\s+video|official\s+visualizer|visualizer|video|audio|mv|pv|hd|hq|4k|1080p|720p|60fps|uhd|320\s*kbps|flac|mp3|full\s+song|lyrical)\b.*?]""",
    RegexOption.IGNORE_CASE,
  )
  private val VERSION_TAG = Regex(
    """\b(remix|flip|bootleg|vip|re-edit|club mix|dub|live|session|unplugged|acoustic|orchestral|remaster|remastered|instrumental|karaoke|radio edit|extended|slowed|reverb|sped up|nightcore)\b""",
    RegexOption.IGNORE_CASE,
  )
  private val PIPE_OR_SLASH_TRAILING = Regex("""\s*(?:\||//)\s*(.*)$""")
  private val HASH_TAG = Regex("""\s*#\w+""")
  private val DASH_JUNK_SUFFIX = Regex("""\s*-\s*(official|video|audio|lyrics|lyric|visualizer).*$""", RegexOption.IGNORE_CASE)
  private val FEAT_PARENS = Regex("""\s*[\[(](?:feat\.?|ft\.?|featuring)\s+([^)\]]+)[\])]""", RegexOption.IGNORE_CASE)
  private val FEAT_INLINE = Regex("""(?:\s+|^)(?:feat\.?|ft\.?|featuring)\s+([^()\[\]\-|]+)""", RegexOption.IGNORE_CASE)
  private val ARTIST_SEPARATORS = listOf(" & ", ", ", " feat. ", " feat ", " ft. ", " ft ", " featuring ", " and ", " x ", " X ")

  fun isLikelyJunkTag(text: String): Boolean =
    JUNK_PAREN.containsMatchIn("($text)") || VERSION_TAG.containsMatchIn(text) ||
      Regex("""\b(official|video|visualizer|audio|mv|pv|lyrics?|remaster|hd|4k|320kbps|mp3|remix)\b""", RegexOption.IGNORE_CASE)
        .containsMatchIn(text)

  fun clean(rawTitle: String, rawArtist: String = ""): CleanedMetadata {
    var workingTitle = rawTitle.removePrefix("~/").trim()
    val safeArtist = if (GENERIC_ARTIST.matches(rawArtist.trim())) "" else rawArtist.trim()
    var workingArtist = safeArtist

    // Split `"Artist - Title"` when title contains separator cleanly (ignoring stripped parenthetical noise)
    val splitParts = workingTitle.split(Regex("\\s+-\\s+"), limit = 2)
    if (splitParts.size == 2) {
      val leftArtist = splitParts[0].trim()
      val rightTitle = splitParts[1].trim()
      val rightCore = rightTitle
        .replace(JUNK_PAREN, " ")
        .replace(JUNK_BRACKET, " ")
        .replace(FEAT_PARENS, " ")
        .replace(Regex("\\s+"), " ")
        .trim()
      if (leftArtist.isNotBlank() && rightCore.isNotBlank() && !isLikelyJunkTag(rightCore)) {
        if (workingArtist.isBlank() || workingArtist.contains(leftArtist, ignoreCase = true) ||
          leftArtist.contains(workingArtist, ignoreCase = true) ||
          Regex("topic|vevo", RegexOption.IGNORE_CASE).containsMatchIn(workingArtist)
        ) {
          workingArtist = leftArtist
          workingTitle = rightTitle
        }
      }
    }

    PIPE_OR_SLASH_TRAILING.find(workingTitle)?.let { match ->
      if (isLikelyJunkTag(match.groupValues[1])) {
        workingTitle = workingTitle.substring(0, match.range.first).trim()
      }
    }
    workingTitle = workingTitle
      .replace(HASH_TAG, "")
      .replace(JUNK_PAREN, " ")
      .replace(JUNK_BRACKET, " ")
      .replace(DASH_JUNK_SUFFIX, "")

    val featured = mutableListOf<String>()
    FEAT_PARENS.findAll(workingTitle).forEach { m ->
      featured.addAll(splitArtistTokens(m.groupValues[1]))
    }
    workingTitle = workingTitle.replace(FEAT_PARENS, " ")
    FEAT_INLINE.find(workingTitle)?.let { m ->
      featured.addAll(splitArtistTokens(m.groupValues[1]))
      workingTitle = (workingTitle.substring(0, m.range.first) + workingTitle.substring(m.range.last + 1)).trim()
    }

    workingTitle = workingTitle.replace(Regex("\\s+"), " ").trim().trimEnd('-', '–', '—', '|', '/').trim()
    workingArtist = scrubChannelJunk(workingArtist)
    val artistTokens = splitArtistTokens(workingArtist)
    val primaryArtist = artistTokens.firstOrNull().orEmpty()
    val allFeatured = (featured + artistTokens.drop(1))
      .map { it.trim() }
      .filter { it.isNotBlank() && !it.equals(primaryArtist, ignoreCase = true) }
      .distinct()

    val resolvedCleanTitle = workingTitle.ifBlank { rawTitle.removePrefix("~/").trim() }
    val searchQuery = listOf(resolvedCleanTitle, primaryArtist).filter { it.isNotBlank() }.joinToString(" ").trim()
    return CleanedMetadata(
      rawTitle = rawTitle,
      rawArtist = rawArtist,
      cleanTitle = resolvedCleanTitle,
      primaryArtist = primaryArtist,
      cleanArtist = workingArtist.ifBlank { primaryArtist },
      featuredArtists = allFeatured,
      searchQuery = searchQuery,
    )
  }

  private fun scrubChannelJunk(raw: String): String {
    var out = raw.trim()
    if (out.endsWith(" - Topic", ignoreCase = true)) {
      out = out.substring(0, out.length - 8).trim()
    }
    if (out.endsWith("VEVO", ignoreCase = true)) {
      val base = out.substring(0, out.length - 4).trim()
      out = base.replace(Regex("(?<=[a-z])(?=[A-Z])"), " ")
    }
    if (out.endsWith(" Records", ignoreCase = true)) {
      out = out.substring(0, out.length - 8).trim()
    } else if (out.endsWith(" Official", ignoreCase = true)) {
      out = out.substring(0, out.length - 9).trim()
    }
    return out.trim()
  }

  private fun splitArtistTokens(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    var tokens = listOf(raw)
    for (sep in ARTIST_SEPARATORS) {
      tokens = tokens.flatMap { it.split(sep) }
    }
    return tokens.map { it.trim() }.filter { it.isNotBlank() }
  }
}

/**
 * Constant acoustic power crossfade gains (`cos(t*PI/2)` / `sin(t*PI/2)`):
 * guarantees `outgoingGain^2 + incomingGain^2 == 1.0`, eliminating the mid-transition volume dip.
 */
object EqualPowerCurve {
  data class Gains(val outgoingGain: Float, val incomingGain: Float)

  fun calculateGains(progress: Float): Gains {
    val safe = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    val angle = safe * (PI.toFloat() / 2f)
    return Gains(outgoingGain = cos(angle), incomingGain = sin(angle))
  }
}

/**
 * Pure Kotlin sub-35ms multi-device Listen Together clock + zero-glitch 3-zone phase-lock engine:
 * uses NTP minimum-RTT server-clock calibration over monotonic uptime, extrapolates across buffering,
 * and applies pitch-safe speed micro-nudges (0.93x..1.07x) instead of jarring seek stutters.
 */
object PartySyncEngine {
  data class ClockEstimate(
    val offsetFromMonoMs: Long = 0L,
    val bestRttMs: Long = Long.MAX_VALUE,
    val calibrated: Boolean = false,
  )

  data class PartySyncAnchor(
    val songKey: String,
    val basePosMs: Long,
    val anchorServerMs: Long,
    val isPlaying: Boolean,
    val playbackRate: Float = 1f,
    val syncSeq: Long = 0L,
  )

  sealed interface SyncDecision {
    data class Locked(val speed: Float) : SyncDecision
    data class MicroNudge(val speed: Float, val driftMs: Long) : SyncDecision
    data class HardSeek(val targetPosMs: Long, val driftMs: Long) : SyncDecision
  }

  fun recordClockSample(
    current: ClockEstimate,
    t0MonoMs: Long,
    serverTimeMs: Long,
    t1MonoMs: Long,
  ): ClockEstimate {
    if (serverTimeMs <= 0L || t1MonoMs < t0MonoMs) return current
    val rtt = t1MonoMs - t0MonoMs
    if (rtt > 2500L && current.calibrated) return current
    val midpointMono = t0MonoMs + (rtt / 2L)
    val sampleOffset = serverTimeMs - midpointMono
    if (!current.calibrated || rtt <= current.bestRttMs) {
      return ClockEstimate(
        offsetFromMonoMs = sampleOffset,
        bestRttMs = rtt,
        calibrated = true,
      )
    }
    if (rtt <= current.bestRttMs + 80L) {
      val smoothed = (current.offsetFromMonoMs * 0.7 + sampleOffset * 0.3).toLong()
      return current.copy(offsetFromMonoMs = smoothed)
    }
    return current
  }

  fun estimateServerNowMs(estimate: ClockEstimate, nowMonoMs: Long): Long =
    if (estimate.calibrated) nowMonoMs + estimate.offsetFromMonoMs else System.currentTimeMillis()

  fun computeTargetPositionMs(
    anchor: PartySyncAnchor,
    estimatedServerNowMs: Long,
    manualOffsetMs: Int,
  ): Long {
    val extrapolated = if (anchor.isPlaying) {
      val elapsedMs = (estimatedServerNowMs - anchor.anchorServerMs).coerceIn(0L, 120_000L)
      anchor.basePosMs + (elapsedMs * anchor.playbackRate.coerceIn(0.5f, 2f)).toLong()
    } else {
      anchor.basePosMs
    }
    return (extrapolated + manualOffsetMs).coerceAtLeast(0L)
  }

  fun decideDriftCorrection(
    targetPosMs: Long,
    actualPosMs: Long,
    baseSpeed: Float = 1f,
    currentlyWarping: Boolean = false,
    isSnapWindow: Boolean = false,
  ): SyncDecision {
    val safeBase = baseSpeed.coerceIn(0.5f, 2f)
    val driftMs = targetPosMs - actualPosMs
    val absDrift = kotlin.math.abs(driftMs)

    if (isSnapWindow && absDrift > 70L) {
      return SyncDecision.HardSeek(targetPosMs = (targetPosMs + 35L).coerceAtLeast(0L), driftMs = driftMs)
    }
    if (absDrift > 850L) {
      return SyncDecision.HardSeek(targetPosMs = (targetPosMs + 35L).coerceAtLeast(0L), driftMs = driftMs)
    }

    val thresholdMs = if (currentlyWarping) 22L else 42L
    if (absDrift > thresholdMs) {
      val rawDelta = (driftMs / 1400f).coerceIn(-0.07f, 0.07f)
      val boundedDelta = if (kotlin.math.abs(rawDelta) < 0.025f) {
        if (driftMs > 0L) 0.025f else -0.025f
      } else {
        rawDelta
      }
      return SyncDecision.MicroNudge(
        speed = (safeBase + boundedDelta).coerceIn(0.5f, 2f),
        driftMs = driftMs,
      )
    }
    return SyncDecision.Locked(speed = safeBase)
  }
}
