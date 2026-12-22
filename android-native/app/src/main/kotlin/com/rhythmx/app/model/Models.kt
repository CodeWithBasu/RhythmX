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
import java.text.Normalizer
import java.util.Calendar
import java.util.TimeZone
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
  val matchedLyric: String? = null,
  val lyricScore: Int = 0,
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
  val guestToken: String? = null,
)

@Serializable
data class LikeToggleResponse(
  val success: Boolean = false,
  val songId: String = "",
  val liked: Boolean = false,
  val likesCount: Int = 0,
  val guestToken: String? = null,
)

@Serializable
data class PartyRoomResponse(
  val id: String = "",
  val hostKey: String? = null,
  val joinToken: String? = null,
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

enum class AppAppearanceMode(val id: String, val label: String, val subtitle: String) {
  SYSTEM("system", "Auto (System)", "White mode in daylight, Red dark luxury at night"),
  DARK("dark", "Dark Luxury", "Rich atmospheric dark canvas everywhere"),
  LIGHT("light", "Pure White", "Crisp full-white theme with ink typography"),
  AMOLED("amoled", "AMOLED Black", "True zero-light OLED dark surfaces");

  companion object {
    fun fromId(raw: String?): AppAppearanceMode =
      entries.firstOrNull { it.id == raw } ?: SYSTEM
  }
}

enum class AppThemePalette(val id: String, val label: String, val tagline: String, val swatchArgb: Long) {
  CRIMSON("crimson", "Crimson Noir", "Original signature RhythmX red (Default)", 0xFFF43F5EL),
  SAPPHIRE("sapphire", "Sapphire Royal", "Deep midnight royal blue & crystal glow", 0xFF3B82F6L),
  EMERALD("emerald", "Emerald Velour", "Obsidian emerald green & mint aura", 0xFF10B981L),
  AMETHYST("amethyst", "Amethyst Imperial", "Velvet royal violet & iris bloom", 0xFF8B5CF6L),
  AMBER_GOLD("amber_gold", "Champagne Gold", "Warm burnished gold & bronze obsidian", 0xFFF59E0BL),
  OBSIDIAN_CYAN("obsidian_cyan", "Arctic Cyan", "Midnight glacier teal & electric cyan", 0xFF06B6D4L),
  ROSE_QUARTZ("rose_quartz", "Rose Couture", "Velvet magenta & couture rose highlights", 0xFFEC4899L),
  NOTHING_MONO("nothing_mono", "Nothing Minimal", "Monochrome high-contrast UI with #D71921 accent", 0xFFD71921L);

  companion object {
    fun fromId(raw: String?): AppThemePalette =
      entries.firstOrNull { it.id == raw } ?: CRIMSON
  }
}

enum class HapticIntensity(val id: String, val label: String) {
  OFF("off", "Off"),
  LIGHT("light", "Light"),
  MEDIUM("medium", "Balanced"),
  STRONG("strong", "Strong");

  companion object {
    fun fromId(raw: String?): HapticIntensity =
      entries.firstOrNull { it.id == raw } ?: MEDIUM
  }
}

enum class AutoDownloadLimit(val id: String, val label: String, val maxCount: Int?) {
  LIMIT_10("10", "10 songs", 10),
  LIMIT_25("25", "25 songs", 25),
  LIMIT_50("50", "50 songs", 50),
  LIMIT_100("100", "100 songs", 100),
  UNLIMITED("unlimited", "Unlimited", null);

  companion object {
    fun fromId(raw: String?): AutoDownloadLimit =
      entries.firstOrNull { it.id == raw } ?: LIMIT_50
  }
}

enum class CrossmixStyle(val id: String, val label: String, val subtitle: String) {
  AUTO("auto", "Auto Mix", "Smart equal-power blend tuned per track"),
  SMOOTH_BLEND("smooth_blend", "Smooth Blend", "Silky long overlap with gentle vocal handoff"),
  BEAT_MATCH("beat_match", "Beat Drop", "Crisp tempo-tight intro & hook segue"),
  WARM_FADE("warm_fade", "Warm Fade", "Soft studio tail decay into next intro"),
  ECHO_OUT("echo_out", "Echo Trail", "Spacious tail ringout across transitions"),
  QUICK_CUT("quick_cut", "Snap Cut", "Tight snappy switch without gaps");

  companion object {
    fun fromId(raw: String?): CrossmixStyle =
      entries.firstOrNull { it.id == raw } ?: AUTO
  }
}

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
  ARTIST("Artist"),
  SETTINGS("Settings"),
}

@Serializable
data class ArtistSummaryDto(
  val id: String = "",
  val name: String = "",
  val imageUrl: String? = null,
  val subtitle: String = "Artist",
  val followerCount: String = "",
  val monthlyListeners: String = "",
  val isVerified: Boolean = false,
  val dominantLanguage: String = "",
  val shareUrl: String? = null,
)

@Serializable
data class ArtistAlbumDto(
  val id: String = "",
  val title: String = "",
  val subtitle: String = "",
  val imageUrl: String? = null,
  val year: String = "",
  val language: String = "",
  val isSingle: Boolean = false,
)

@Serializable
data class ArtistProfileDto(
  val id: String = "",
  val name: String = "",
  val imageUrl: String? = null,
  val subtitle: String = "Artist",
  val followerCount: String = "",
  val monthlyListeners: String = "",
  val isVerified: Boolean = false,
  val dominantLanguage: String = "",
  val bio: String? = null,
  val dob: String? = null,
  val shareUrl: String? = null,
  val availableLanguages: List<String> = emptyList(),
  val topSongs: List<SongDto> = emptyList(),
  val latestReleases: List<ArtistAlbumDto> = emptyList(),
  val topAlbums: List<ArtistAlbumDto> = emptyList(),
  val singles: List<ArtistAlbumDto> = emptyList(),
  val hasMoreSongs: Boolean = true,
)

@Serializable
data class ArtistSearchApiResponse(
  val artists: List<ArtistSummaryDto> = emptyList(),
)

@Serializable
data class ArtistProfileApiResponse(
  val profile: ArtistProfileDto? = null,
  val tracks: List<SongDto> = emptyList(),
)

@Serializable
data class RhythmBackupPayload(
  val exportedAt: String = "",
  val appVersion: String = "",
  val likedIds: Set<String> = emptySet(),
  val followedArtists: Set<String> = emptySet(),
  val recentSearches: List<String> = emptyList(),
  val recentTracks: List<SongDto> = emptyList(),
  val savedExternalTracks: List<SongDto> = emptyList(),
  val paletteMode: String = "expressive",
  val visualizerTheme: String = "neon",
  val equalizerPresetId: String = "flat",
  val equalizerBandGains: List<Float> = emptyList(),
)

fun formatCompactCount(raw: String?): String {
  val n = raw?.trim()?.replace(",", "")?.toLongOrNull() ?: return raw.orEmpty().trim()
  if (n <= 0L) return ""
  return when {
    n >= 1_000_000_000L -> String.format(java.util.Locale.US, "%.1fB", n / 1_000_000_000.0)
    n >= 1_000_000L -> String.format(java.util.Locale.US, "%.1fM", n / 1_000_000.0)
    n >= 1_000L -> String.format(java.util.Locale.US, "%.1fK", n / 1_000.0)
    else -> n.toString()
  }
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
      WORKOUT -> hay.containsAny("workout", "gym", "pump", "beast", "power", "run", "hype", "badshah", "simmba", "chashma", "bom", "dj", "brown munde", "cheques")
      FEEL_GOOD -> hay.containsAny("feel good", "happy", "joy", "upbeat", "vibe", "fun", "pal pal", "chull", "kar gayi", "bom diggy", "nashe", "sunny", "heeriye", "levitating", "as it was", "pasoori")
      ENERGIZED -> hay.containsAny("energiz", "dance", "club", "edm", "remix", "fast", "aankh", "kala", "kana yaari", "dj", "pop", "upbeat", "tauba", "blockbuster")
      RELIEF -> hay.containsAny("relief", "heal", "acoustic", "soul", "peace", "sukoon", "maand", "khairiyat", "apna bana", "raatan", "calm", "udaarian")
      RELAX -> hay.containsAny("relax", "chill", "ambient", "lofi", "flight", "soft", "mellow", "attention", "shallow", "kesariya", "dooron", "husn", "o maahi")
      ROMANCE -> hay.containsAny("romanc", "love", "pyaar", "ishq", "dil", "alfaaz", "wishes", "raanjhan", "sahiba", "chaleya", "sanam", "jaan", "raatan", "tum hi", "kesariya", "hawayein", "apna")
      PARTY -> hay.containsAny("party", "dj", "club", "remix", "dance", "blockbuster", "taambdi", "aankh marey", "bom", "chull", "chashma", "saturday", "lemonade", "tauba")
      COMMUTE -> hay.containsAny("commute", "drive", "flight", "road", "travel", "highway", "safar", "night", "cruis", "chill", "departure lane", "excuses", "starboy")
      SAD -> hay.containsAny("sad", "melancholy", "heartbreak", "alone", "broken", "jhol", "tu hai kahan", "shikayat", "kahani suno", "long time no see", "channa", "khairiyat", "bewafa", "dard", "phir bhi", "jaane", "saiyaara")
      FOCUS -> hay.containsAny("focus", "study", "instrumental", "lofi", "deep", "ambient", "synth", "beat", "flow", "english", "departure lane")
      SLEEP -> hay.containsAny("sleep", "night", "dream", "lullaby", "slow", "calm", "ambient", "acoustic", "midnight", "lofi", "maand")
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
    """\s*\(.*?\b(official\s+music\s+video|official\s+video|official\s+audio|music\s+video|lyric\s+video|lyrics\s+video|official\s+visualizer|visualizer|lyrics?|video|audio|mv|pv|hd|hq|4k|1080p|720p|60fps|uhd|320\s*kbps|flac|mp3|full\s+song|lyrical)\b.*?\)""",
    RegexOption.IGNORE_CASE,
  )
  private val JUNK_BRACKET = Regex(
    """\s*\[.*?\b(official\s+music\s+video|official\s+video|official\s+audio|music\s+video|lyric\s+video|lyrics\s+video|official\s+visualizer|visualizer|lyrics?|video|audio|mv|pv|hd|hq|4k|1080p|720p|60fps|uhd|320\s*kbps|flac|mp3|full\s+song|lyrical)\b.*?]""",
    RegexOption.IGNORE_CASE,
  )
  private val VERSION_TAG = Regex(
    """\b(remix|flip|bootleg|vip|re-edit|club mix|dub|live|session|unplugged|acoustic|orchestral|remaster|remastered|instrumental|karaoke|radio edit|extended|slowed|reverb|sped up|nightcore)\b""",
    RegexOption.IGNORE_CASE,
  )
  private val EXTRA_JUNK_TAG = Regex(
    """\b(official|video|visualizer|audio|mv|pv|lyrics?|remaster|hd|4k|320kbps|mp3|remix)\b""",
    RegexOption.IGNORE_CASE,
  )
  private val SPLIT_DASH_REGEX = Regex("\\s+-\\s+")
  private val WHITESPACE_REGEX = Regex("\\s+")
  private val TOPIC_VEVO_REGEX = Regex("topic|vevo", RegexOption.IGNORE_CASE)
  private val CAMEL_CASE_VEVO_REGEX = Regex("(?<=[a-z])(?=[A-Z])")
  private val PIPE_OR_SLASH_TRAILING = Regex("""\s*(?:\||//)\s*(.*)$""")
  private val HASH_TAG = Regex("""\s*#\w+""")
  private val DASH_JUNK_SUFFIX = Regex("""\s*-\s*(official|video|audio|lyrics|lyric|visualizer).*$""", RegexOption.IGNORE_CASE)
  private val FEAT_PARENS = Regex("""\s*[\[(](?:feat\.?|ft\.?|featuring)\s+([^)\]]+)[\])]""", RegexOption.IGNORE_CASE)
  private val FEAT_INLINE = Regex("""(?:\s+|^)(?:feat\.?|ft\.?|featuring)\s+([^()\[\]\-|]+)""", RegexOption.IGNORE_CASE)
  private val ARTIST_SEPARATORS = listOf(" & ", ", ", " feat. ", " feat ", " ft. ", " ft ", " featuring ", " and ", " x ", " X ")

  private val cleanCache: MutableMap<String, CleanedMetadata> =
    java.util.Collections.synchronizedMap(
      object : java.util.LinkedHashMap<String, CleanedMetadata>(512, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CleanedMetadata>?): Boolean = size > 1200
      },
    )

  fun isLikelyJunkTag(text: String): Boolean =
    JUNK_PAREN.containsMatchIn("($text)") || VERSION_TAG.containsMatchIn(text) || EXTRA_JUNK_TAG.containsMatchIn(text)

  fun clean(rawTitle: String, rawArtist: String = ""): CleanedMetadata {
    val cacheKey = "$rawTitle\u0001$rawArtist"
    cleanCache[cacheKey]?.let { return it }

    var workingTitle = rawTitle.removePrefix("~/").trim()
    val safeArtist = if (GENERIC_ARTIST.matches(rawArtist.trim())) "" else rawArtist.trim()
    var workingArtist = safeArtist

    // Split `"Artist - Title"` when title contains separator cleanly (ignoring stripped parenthetical/pipe noise)
    val splitParts = workingTitle.split(SPLIT_DASH_REGEX, limit = 2)
    if (splitParts.size == 2) {
      val leftArtist = splitParts[0].trim()
      val rightTitle = splitParts[1].trim()
      val rightNoPipe = PIPE_OR_SLASH_TRAILING.find(rightTitle)?.let { match ->
        if (isLikelyJunkTag(match.groupValues[1])) rightTitle.substring(0, match.range.first).trim() else rightTitle
      } ?: rightTitle
      val rightCore = rightNoPipe
        .replace(JUNK_PAREN, " ")
        .replace(JUNK_BRACKET, " ")
        .replace(FEAT_PARENS, " ")
        .replace(WHITESPACE_REGEX, " ")
        .trim()
      if (leftArtist.isNotBlank() && rightCore.isNotBlank() && !isLikelyJunkTag(rightCore)) {
        if (workingArtist.isBlank() || workingArtist.contains(leftArtist, ignoreCase = true) ||
          leftArtist.contains(workingArtist, ignoreCase = true) ||
          TOPIC_VEVO_REGEX.containsMatchIn(workingArtist)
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

    workingTitle = workingTitle.replace(WHITESPACE_REGEX, " ").trim().trimEnd('-', '–', '—', '|', '/').trim()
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
    ).also { cleanCache[cacheKey] = it }
  }

  private fun scrubChannelJunk(raw: String): String {
    var out = raw.trim()
    if (out.endsWith(" - Topic", ignoreCase = true)) {
      out = out.substring(0, out.length - 8).trim()
    }
    if (out.endsWith("VEVO", ignoreCase = true)) {
      val base = out.substring(0, out.length - 4).trim()
      out = base.replace(CAMEL_CASE_VEVO_REGEX, " ")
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

/**
 * Pure Kotlin original-first ranking & deduplication engine matching `/api/discover`:
 * keeps genuine studio originals ranked #1, merges duplicate soundtrack tags
 * (`(From "Movie")`), and strips unsolicited cover/slowed/relight/mashup clutter
 * unless explicitly requested in the query.
 */
object TrackRanking {
  enum class DerivativeLevel { ORIGINAL, OFFICIAL_ALT, DERIVATIVE }

  private val EXPLICIT_VARIANT_QUERY = Regex(
    """\b(remix|rmx|relight|rework|flip|bootleg|club mix|lofi|lo-fi|slow|slowed|reverb|sped up|nightcore|8d|bass boosted|cover|karaoke|instrumental|acoustic|unplugged|live|reprise|mashup|jhankar|trap|drill|phonk|dj|female version|male version|female|male|sad version|dialogue|vocals|a cappella|version|edit|status|ringtone)\b""",
    RegexOption.IGNORE_CASE,
  )
  private val SPAM_DERIVATIVE = Regex(
    """\b(cover|cover of|relight|slowed|slow(?:ed)?\s*(?:\+|and|&)\s*reverb|reverb|reverb[ed]*|lofi|lo-fi|sped up|nightcore|8d|bass boosted|karaoke|instrumental|mashup|jhankar|trap mix|drill mix|phonk|dj\s+mix|dj\s+remix|dj\s+version|female version|male version|female reply|reply version|sad version|dialogue|edit audio|whatsapp status|status video|ringtone|bgm|tribute|parody|chipmunk|sped|8d audio|full album|nonstop|jukebox)\b""",
    RegexOption.IGNORE_CASE,
  )
  private val OFFICIAL_ALT_VERSION = Regex(
    """\b(remix|rmx|club mix|rework|flip|bootleg|acoustic|unplugged|live|reprise|radio edit|extended mix|extended version|vocals|a cappella|different version|version|kannada version|tamil version|telugu version|malayalam version|hindi version|english version|punjabi version|odia version|oriya version|bengali version|bhojpuri version|duet version|solo version|film version|movie version|album version|club version)\b""",
    RegexOption.IGNORE_CASE,
  )
  private val SOUNDTRACK_SUFFIX = Regex(
    """\s*[\[(](?:from\s+["'“”]?[^)\]]+["'“”]?|original motion picture soundtrack|ost|motion picture|title track|featured in[^)\]]*)[\])]""",
    RegexOption.IGNORE_CASE,
  )
  private val SUSPICIOUS_REUPLOADER = Regex(
    """\b(slow hindi|tuneit|lofi|lo-fi|reverb|slowvii|luckymuzzic|sirchox|alone lofi|echo vibe|also holic|dj remix|dj\s+[a-z]+|ringtone|karaoke|covers?|mashup|status|8d\s+audio|nightcore|sped\s+up)\b""",
    RegexOption.IGNORE_CASE,
  )

  fun decodeHtml(input: String): String =
    input
      .replace("&amp;", "&")
      .replace("&quot;", "\"")
      .replace("&#039;", "'")
      .replace("&apos;", "'")
      .replace("&#39;", "'")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .trim()

  fun normalizeTokens(input: String): List<String> {
    val folded = Normalizer.normalize(decodeHtml(input), Normalizer.Form.NFKD)
      .replace(Regex("[\\p{InCombiningDiacriticalMarks}]"), "")
      .lowercase()
      .replace(Regex("[^a-z0-9]+"), " ")
      .trim()
    if (folded.isBlank()) return emptyList()
    return folded.split(Regex("\\s+")).filter { it.isNotBlank() }
  }

  fun canonicalBaseTitle(rawTitle: String, rawArtist: String = ""): String {
    val stripped = decodeHtml(rawTitle).replace(SOUNDTRACK_SUFFIX, " ")
    val cleaned = MetadataCleaner.clean(stripped, decodeHtml(rawArtist))
    return normalizeTokens(cleaned.cleanTitle).joinToString(" ")
  }

  fun artistTokenSet(rawTitle: String, rawArtist: String = ""): Set<String> {
    val cleaned = MetadataCleaner.clean(decodeHtml(rawTitle), decodeHtml(rawArtist))
    val combined = listOf(cleaned.primaryArtist, cleaned.cleanArtist) + cleaned.featuredArtists
    return normalizeTokens(combined.joinToString(" ")).filter { it.length >= 2 }.toSet()
  }

  fun primaryArtistKey(rawTitle: String, rawArtist: String = ""): String {
    val cleaned = MetadataCleaner.clean(decodeHtml(rawTitle), decodeHtml(rawArtist))
    val first = cleaned.primaryArtist.ifBlank { cleaned.cleanArtist }.split('&', ',').firstOrNull().orEmpty().trim()
    return normalizeTokens(first).take(2).joinToString(" ")
  }

  fun classifyDerivativeLevel(title: String, artist: String = ""): DerivativeLevel {
    val safeTitle = decodeHtml(title)
    val safeArtist = decodeHtml(artist)
    if (SPAM_DERIVATIVE.containsMatchIn(safeTitle) || SUSPICIOUS_REUPLOADER.containsMatchIn(safeArtist)) {
      return DerivativeLevel.DERIVATIVE
    }
    if (OFFICIAL_ALT_VERSION.containsMatchIn(safeTitle)) {
      return DerivativeLevel.OFFICIAL_ALT
    }
    return DerivativeLevel.ORIGINAL
  }

  fun queryWantsVariant(query: String): Boolean =
    EXPLICIT_VARIANT_QUERY.containsMatchIn(decodeHtml(query))

  fun scoreRelevance(song: SongDto, rawQuery: String): Int {
    val cleanTitle = decodeHtml(song.title)
    val cleanArtist = decodeHtml(song.resolvedArtist)
    val baseTitle = canonicalBaseTitle(cleanTitle, cleanArtist)
    val titleTokens = normalizeTokens(cleanTitle)
    val baseTitleTokens = normalizeTokens(baseTitle)
    val artistTokens = normalizeTokens(cleanArtist)
    val queryTokens = normalizeTokens(rawQuery)
    val wantsVariant = queryWantsVariant(rawQuery)
    val level = classifyDerivativeLevel(cleanTitle, cleanArtist)

    var score = 0
    if (!song.isExternal) score += 25
    score += when (level) {
      DerivativeLevel.ORIGINAL -> 240
      DerivativeLevel.OFFICIAL_ALT -> if (wantsVariant) 120 else -180
      DerivativeLevel.DERIVATIVE -> if (wantsVariant) 80 else -460
    }
    if (!song.imageUrl.isNullOrBlank()) score += 15
    if (queryTokens.isEmpty()) return score

    val queryJoined = queryTokens.joinToString(" ")
    val fullTitleNorm = titleTokens.joinToString(" ")
    val titleSet = titleTokens.toSet()
    val artistSet = artistTokens.toSet()

    score += when {
      baseTitle == queryJoined || fullTitleNorm == queryJoined -> 360
      baseTitleTokens.isNotEmpty() && baseTitleTokens.all { it in queryTokens } -> 270
      baseTitle.startsWith(queryJoined) || fullTitleNorm.startsWith(queryJoined) -> 190
      else -> 0
    }

    var matchedTitle = 0
    var matchedArtist = 0
    for (qt in queryTokens) {
      if (qt in titleSet || titleTokens.any { it.startsWith(qt) }) {
        matchedTitle += 1
      } else if (qt in artistSet || artistTokens.any { it.startsWith(qt) }) {
        matchedArtist += 1
      }
    }
    val hasLyricBoost = song.lyricScore > 0 || !song.matchedLyric.isNullOrBlank()
    if (song.lyricScore > 0) {
      score += song.lyricScore
    } else if (!song.matchedLyric.isNullOrBlank()) {
      score += 1400
    }

    score += matchedTitle * 65
    score += matchedArtist * 85
    if (matchedTitle == 0 && matchedArtist == 0 && !hasLyricBoost) {
      score -= 220
    } else if (matchedTitle > 0 && matchedArtist > 0) {
      score += 130
    }

    if (wantsVariant) {
      for (qt in queryTokens) {
        if (EXPLICIT_VARIANT_QUERY.containsMatchIn(qt) && qt in titleSet) {
          score += 180
        }
      }
    }
    score -= minOf(40, cleanTitle.length / 4)
    return score
  }

  private fun shareArtist(a: Set<String>, b: Set<String>): Boolean {
    if (a.isEmpty() || b.isEmpty()) return a.isEmpty() && b.isEmpty()
    return a.any { it in b }
  }

  fun rankAndDeduplicate(
    songs: List<SongDto>,
    rawQuery: String = "",
    limit: Int = songs.size.coerceAtLeast(1),
  ): List<SongDto> {
    if (songs.isEmpty()) return emptyList()
    val wantsVariant = queryWantsVariant(rawQuery)
    data class Scored(val song: SongDto, val idx: Int, val level: DerivativeLevel, val score: Int)
    val scored = songs.mapIndexed { idx, song ->
      Scored(song, idx, classifyDerivativeLevel(song.title, song.resolvedArtist), scoreRelevance(song, rawQuery))
    }.sortedWith(compareByDescending<Scored> { it.score }.thenBy { it.idx })

    val hasOriginal = scored.any { it.level == DerivativeLevel.ORIGINAL && it.score > 150 }
    val hasQuery = rawQuery.trim().isNotEmpty()
    val queryTokens = normalizeTokens(rawQuery)
    val out = ArrayList<SongDto>(minOf(limit, scored.size))
    val seenUrls = HashSet<String>()
    val acceptedOriginals = HashMap<String, MutableList<Set<String>>>()
    val seenVariants = HashSet<String>()

    for (item in scored) {
      // Strictly keep original studio versions across Hindi, English, Punjabi, Odia unless user asked for a variant
      if (!wantsVariant && hasOriginal && item.level != DerivativeLevel.ORIGINAL) continue
      if (!hasQuery && item.level == DerivativeLevel.DERIVATIVE) continue
      // Drop irrelevant filler that matched neither title, artist, nor lyric
      if (hasQuery && queryTokens.isNotEmpty() && hasOriginal && item.score < 120) continue

      val urlKey = item.song.url.trim().lowercase()
      if (urlKey.isNotEmpty() && !seenUrls.add(urlKey)) continue

      val baseTitle = canonicalBaseTitle(item.song.title, item.song.resolvedArtist)
      val artistTokens = artistTokenSet(item.song.title, item.song.resolvedArtist)

      if (item.level == DerivativeLevel.ORIGINAL && baseTitle.isNotEmpty()) {
        val priors = acceptedOriginals.getOrPut(baseTitle) { mutableListOf() }
        if (priors.any { shareArtist(it, artistTokens) }) continue
        priors.add(artistTokens)
      } else if (baseTitle.isNotEmpty()) {
        val variantNorm = normalizeTokens(item.song.title).joinToString(" ")
        val variantKey = "$variantNorm::${primaryArtistKey(item.song.title, item.song.resolvedArtist)}"
        if (!seenVariants.add(variantKey)) continue
      }

      out.add(item.song)
      if (out.size >= limit) break
    }
    return out
  }
}

/**
 * Pure Kotlin helpers for detecting middle-lyric search clues and cleaning YouTube/YTMusic
 * candidate titles into canonical `(cleanTitle, artistHint)` pairs for offline/direct fallback.
 */
object LyricSearchUtils {
  private val LYRIC_HINT = Regex(
    """\b(lyrics?|line|lines|song\s+that\s+goes|which\s+song|konsa\s+gana|kaunsa\s+gana)\b""",
    RegexOption.IGNORE_CASE,
  )
  private val VIDEO_NOISE = Regex(
    """\b(full\s+(?:video\s+|audio\s+)?song|official\s+(?:music\s+)?(?:video|audio|lyric(?:al)?)|lyric(?:al)?(?:\s+video|\s+song)?|video\s+song|audio\s+song|romantic\s+film\s+song|film\s+song|(?:new\s+)?heart\s+touching(?:\s+(?:video|song|love\s+song))?|(?:latest|new|sad|romantic|superhit|hit|evergreen|best|old)\s+(?:punjabi|hindi|odia|english|love|sad)\s+songs?(?:\s+\d{4})?|bonus\s+track|title\s+track|status\s+video|whatsapp\s+status|with\s+lyrics?|hd\s+video|4k\s+video|8k|320kbps|ft\.?|feat\.?)\b""",
    RegexOption.IGNORE_CASE,
  )
  private val SPAM_UPLOAD = Regex(
    """\b(slowed|reverb|lofi|lo-fi|sped\s+up|nightcore|8d|karaoke|instrumental|chipmunk|ringtone|mashup|parody|cover\s+by|female\s+reply|whatsapp\s+status)\b""",
    RegexOption.IGNORE_CASE,
  )
  private val GENERIC_CHANNELS = setOf(
    "vevo", "t-series", "tseries", "t-series apna punjab", "sony music india",
    "sony music", "zee music company", "tips official", "yrf", "saregama music",
    "speed records", "sidharth music", "7clouds", "7clouds indie",
    "lyrical bam hindi", "musicroo", "music god", "unknown artist",
  )

  private fun scriptWords(input: String): List<String> =
    TrackRanking.decodeHtml(input)
      .replace(Regex("""[.,/#!$%^&*;:{}=\-_`~()\[\]"'“”‘’|।•?\\+<>]"""), " ")
      .trim()
      .split(Regex("""\s+"""))
      .filter { it.isNotBlank() }

  fun isLikelyLyricQuery(query: String): Boolean {
    val clean = TrackRanking.decodeHtml(query).trim()
    if (clean.length < 6) return false
    if (LYRIC_HINT.containsMatchIn(clean)) return true
    val words = scriptWords(clean)
    return words.size >= 4 || clean.length >= 24
  }

  fun hasStrongTitleOrArtistMatch(songs: List<SongDto>, rawQuery: String): Boolean {
    val queryTokens = TrackRanking.normalizeTokens(rawQuery).filter { it.length >= 2 }
    if (queryTokens.isEmpty()) return true
    if (queryTokens.size == 1) return songs.isNotEmpty()
    val threshold = if (queryTokens.size <= 3) 0.99 else 0.78
    for (song in songs.take(12)) {
      val combined = TrackRanking.normalizeTokens(song.title) + TrackRanking.normalizeTokens(song.resolvedArtist)
      val combinedSet = combined.toSet()
      val matched = queryTokens.count { qt -> qt in combinedSet || combined.any { it.startsWith(qt) } }
      if (matched.toDouble() / queryTokens.size >= threshold) return true
    }
    return false
  }

  private fun isEchoingQuery(text: String, rawQuery: String): Boolean {
    val qTokens = TrackRanking.normalizeTokens(rawQuery).filter { it.length >= 2 }
    val cTokens = TrackRanking.normalizeTokens(text).filter { it.length >= 2 }
    if (qTokens.size < 4 || cTokens.size < 5) return false
    val qSet = qTokens.toSet()
    val shared = cTokens.count { it in qSet }
    return shared >= 4 && shared.toDouble() / qTokens.size >= 0.7
  }

  fun sanitizeYouTubeCandidate(
    rawTitle: String,
    channelOrSubtitle: String,
    rawQuery: String,
  ): Pair<String, String>? {
    val decoded = TrackRanking.decodeHtml(rawTitle).replace(Regex("""\s+"""), " ").trim()
    if (decoded.isBlank()) return null
    if (!TrackRanking.queryWantsVariant(rawQuery) && SPAM_UPLOAD.containsMatchIn(decoded)) return null

    val firstSegmentRaw = decoded.split(Regex("""\s*[|।]\s*""")).firstOrNull().orEmpty()
    if (isEchoingQuery(firstSegmentRaw, rawQuery) && !decoded.contains(" - ")) return null

    val pipeParts = decoded
      .replace(
        Regex(
          """^(?:full\s+(?:video\s+|audio\s+)?song|official\s+(?:music\s+)?(?:video|audio|lyric(?:al)?(?:\s+video)?)|lyric(?:al)?(?:\s+video|\s+song)?|video\s+song|audio\s+song)\s*[:\-–]+\s*""",
          RegexOption.IGNORE_CASE,
        ),
        "",
      )
      .split(Regex("""\s*[|।]\s*"""))
      .map { it.trim() }
      .filter { it.isNotBlank() }

    var primarySegment = pipeParts.firstOrNull() ?: decoded
    val secondSegment = pipeParts.getOrNull(1).orEmpty()
    if (
      primarySegment.any { it.code > 127 } &&
      secondSegment.isNotBlank() &&
      Regex("""^[A-Za-z0-9\s'"&()-]+$""").matches(secondSegment) &&
      secondSegment.lowercase() !in GENERIC_CHANNELS &&
      !VIDEO_NOISE.containsMatchIn(secondSegment) &&
      scriptWords(secondSegment).size <= 7
    ) {
      primarySegment = secondSegment
    }

    var colonArtistHint = ""
    val colonIdx = primarySegment.indexOf(':')
    if (colonIdx in 1..27) {
      val left = primarySegment.substring(0, colonIdx).trim()
      val right = primarySegment.substring(colonIdx + 1).trim()
      when {
        Regex("""^(full|song|lyrical|official|track|audio|video)""", RegexOption.IGNORE_CASE).containsMatchIn(left) ->
          primarySegment = right
        Regex("""^\D+\s+\d$""").matches(left) || Regex("""album|movie|film|ost""", RegexOption.IGNORE_CASE).containsMatchIn(left) ->
          primarySegment = right
        scriptWords(left).size <= 3 && scriptWords(right).size <= 3 -> {
          primarySegment = left
          colonArtistHint = right
        }
      }
    }

    var titleSection = primarySegment
    var postLyricsHint = ""
    val lyricsSplit = Regex(
      """^(.*?)\s*(?:\(\s*lyrics?\s*\)|\[\s*lyrics?\s*\]|\blyrics?\b(?:\s+video|\s+song)?)\s*(.*)$""",
      RegexOption.IGNORE_CASE,
    ).find(primarySegment)
    if (lyricsSplit != null && lyricsSplit.groupValues[1].trim().length >= 2) {
      titleSection = lyricsSplit.groupValues[1].trim()
      postLyricsHint = lyricsSplit.groupValues[2]
        .replace(Regex("""\s*(?:\bfull\s+(?:video\s+|audio\s+)?song\b|\bofficial\s+(?:video|audio)\b|\bvideo\s+song\b|\bsong\s+lyrics?\b).*$""", RegexOption.IGNORE_CASE), "")
        .replace(VIDEO_NOISE, " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
      if (isEchoingQuery(postLyricsHint, rawQuery)) postLyricsHint = ""
    }

    titleSection = titleSection
      .replace(Regex("""\s{2,}(?:new|latest|sad|romantic|heart\s+touching|full|official|\d{4})\b.*$""", RegexOption.IGNORE_CASE), "")
      .replace(VIDEO_NOISE, " ")
      .replace(Regex("""\b(19|20)\d{2}\b"""), " ")
      .replace(Regex("""\s+"""), " ")
      .trim()
    val decodedChannel = TrackRanking.decodeHtml(channelOrSubtitle)
      .replace(Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE), "")
      .replace(Regex("""\bVEVO$""", RegexOption.IGNORE_CASE), "")
      .trim()
    val safeChannelHint = if (
      decodedChannel.isBlank() ||
      decodedChannel.lowercase() in GENERIC_CHANNELS ||
      Regex("""lyrics?|music|records|entertainment|production|kahani|कहानि|status|lofi|reverb""", RegexOption.IGNORE_CASE).containsMatchIn(decodedChannel) ||
      isEchoingQuery(decodedChannel, rawQuery)
    ) {
      ""
    } else {
      decodedChannel.take(48)
    }
    val meta = MetadataCleaner.clean(titleSection, safeChannelHint)
    val cleanTitle = meta.cleanTitle
      .replace(Regex("""\(\s*(?:bonus\s+track|from\s+[^)]+|title\s+track|full\s+song|sad\s+version|original)\s*\)""", RegexOption.IGNORE_CASE), "")
      .replace(Regex("""\s+"""), " ")
      .trim()
    if (cleanTitle.length < 2 || isEchoingQuery(cleanTitle, rawQuery)) return null

    var artistHint = meta.primaryArtist
    if (artistHint.isBlank() && postLyricsHint.isNotBlank() && scriptWords(postLyricsHint).size <= 4) {
      artistHint = postLyricsHint
    }
    if (artistHint.isBlank() && pipeParts.size > 1) {
      val singer = pipeParts.drop(1).firstOrNull { p ->
        p.length in 3..42 &&
          p.lowercase() !in GENERIC_CHANNELS &&
          !VIDEO_NOISE.containsMatchIn(p) &&
          !Regex("""\b(19|20)\d{2}\b""").containsMatchIn(p)
      }
      if (!singer.isNullOrBlank()) artistHint = singer.substringBefore(',').trim()
    }
    if (artistHint.isBlank()) {
      artistHint = colonArtistHint.ifBlank { meta.cleanArtist }.ifBlank { safeChannelHint }
    }
    artistHint = artistHint
      .replace(VIDEO_NOISE, " ")
      .replace(Regex("""\b(20\d{2}|19\d{2})\b"""), "")
      .replace(Regex("""\s+"""), " ")
      .trim()
    if (artistHint.equals(cleanTitle, ignoreCase = true)) artistHint = ""

    val searchQuery = (scriptWords(cleanTitle).take(6) + scriptWords(artistHint).take(3)).joinToString(" ").trim()
    if (searchQuery.isBlank()) return null
    return cleanTitle to searchQuery
  }

  fun doesTrackMatchCandidate(song: SongDto, candidateTitle: String): Boolean {
    var candTokens = TrackRanking.normalizeTokens(candidateTitle).filter { it.length >= 2 }
    var songTokens = TrackRanking.normalizeTokens(
      TrackRanking.canonicalBaseTitle(song.title, song.resolvedArtist).ifBlank { song.title },
    )
    if (candTokens.isEmpty()) {
      candTokens = scriptWords(candidateTitle).map { it.lowercase() }
      songTokens = scriptWords(song.title).map { it.lowercase() }
    }
    if (candTokens.isEmpty() || songTokens.isEmpty()) return false
    val songSet = songTokens.toSet()
    val overlap = candTokens.count { ct -> ct in songSet || songTokens.any { it.startsWith(ct) || ct.startsWith(it) } }
    return overlap.toDouble() / candTokens.size >= if (candTokens.size <= 2) 0.5 else 0.6
  }
}

/**
 * Pure Kotlin time-rotating home curation helpers:
 * builds a dynamic 15-20 song Trending Showcase Carousel and shuffles Home shelves
 * deterministically per time/session seed without consecutive-artist clumping.
 */
object HomeMixRotation {
  fun seededShuffle(songs: List<SongDto>, seed: Long): List<SongDto> {
    if (songs.size <= 1) return songs.toList()
    val copy = songs.toMutableList()
    val rng = kotlin.random.Random(seed)
    for (i in copy.size - 1 downTo 1) {
      val j = rng.nextInt(i + 1)
      val tmp = copy[i]
      copy[i] = copy[j]
      copy[j] = tmp
    }
    return copy
  }

  private fun spreadConsecutiveArtists(items: List<SongDto>): List<SongDto> {
    if (items.size <= 2) return items
    val keys = Array(items.size) { idx ->
      TrackRanking.primaryArtistKey(items[idx].title, items[idx].resolvedArtist)
    }
    val used = BooleanArray(items.size)
    val out = ArrayList<SongDto>(items.size)
    var lastArtist = ""
    var firstAvailable = 0
    repeat(items.size) {
      while (firstAvailable < items.size && used[firstAvailable]) firstAvailable++
      var pickedIdx = firstAvailable
      for (i in firstAvailable until items.size) {
        if (!used[i]) {
          val k = keys[i]
          if (lastArtist.isEmpty() || k.isEmpty() || k != lastArtist) {
            pickedIdx = i
            break
          }
        }
      }
      used[pickedIdx] = true
      out.add(items[pickedIdx])
      lastArtist = keys[pickedIdx]
    }
    return out
  }

  fun matchesSavedArtists(song: SongDto, followedArtists: Set<String>): Boolean {
    if (followedArtists.isEmpty()) return false
    val artistTokens = TrackRanking.artistTokenSet(song.title, song.resolvedArtist)
    val hayArtist = song.resolvedArtist.lowercase(java.util.Locale.US)
    val hayTitle = song.title.lowercase(java.util.Locale.US)
    return followedArtists.any { saved ->
      val needle = saved.trim().lowercase(java.util.Locale.US)
      needle.isNotBlank() && (
        hayArtist.contains(needle) ||
          hayTitle.contains(needle) ||
          artistTokens.any { tok -> tok.contains(needle) || needle.contains(tok) }
        )
    }
  }

  /**
   * Keeps saved artists' tracks at the very front of Home shelves/feeds while still rotating
   * song order deterministically across time seeds (`homeMixSeed`)!
   */
  fun buildSavedArtistFirstMix(
    songs: List<SongDto>,
    savedArtistTracks: List<SongDto>,
    followedArtists: Set<String>,
    seed: Long,
    salt: String = "",
  ): List<SongDto> {
    val combined = (savedArtistTracks + songs).distinctBy { it.songKey }
    if (followedArtists.isEmpty()) return buildRotatingShelf(combined, seed, salt)
    val (preferred, rest) = combined.partition { matchesSavedArtists(it, followedArtists) }
    val mixedPref = buildRotatingShelf(preferred, seed, "$salt:saved")
    val mixedRest = buildRotatingShelf(rest, seed, "$salt:rest")
    return (mixedPref + mixedRest).distinctBy { it.songKey }
  }

  fun buildRotatingShelf(
    songs: List<SongDto>,
    seed: Long,
    salt: String = "",
  ): List<SongDto> {
    if (songs.size <= 1) return songs.distinctBy { it.songKey }
    val unique = songs.distinctBy { it.songKey }
    val mixedSeed = seed xor salt.hashCode().toLong()
    return spreadConsecutiveArtists(seededShuffle(unique, mixedSeed))
  }

  fun buildTrendingCarousel(
    songs: List<SongDto>,
    seed: Long,
    targetCount: Int = 18,
    followedArtists: Set<String> = emptySet(),
    savedArtistTracks: List<SongDto> = emptyList(),
  ): List<SongDto> {
    val unique = (savedArtistTracks + songs).distinctBy { it.songKey }
    if (unique.isEmpty()) return emptyList()
    val safeTarget = minOf(unique.size, targetCount.coerceIn(15, 20))
    val savedPicks = if (followedArtists.isNotEmpty()) {
      buildRotatingShelf(
        unique.filter { matchesSavedArtists(it, followedArtists) },
        seed,
        "carousel-saved",
      ).take(minOf(6, safeTarget))
    } else {
      emptyList()
    }
    val savedKeys = savedPicks.mapTo(HashSet()) { it.songKey }
    val remainingPool = unique.filterNot { it.songKey in savedKeys }

    // Keep artwork-backed + higher-liked + newer catalog entries in the trending carousel tier
    val prioritized = remainingPool.sortedWith(
      compareByDescending<SongDto> { if (!it.imageUrl.isNullOrBlank()) 1 else 0 }
        .thenByDescending { it.likesCount },
    )
    val trendingTierSize = minOf(prioritized.size, maxOf(safeTarget + 18, (prioritized.size * 55) / 100))
    val trendingTier = prioritized.take(trendingTierSize)
    val discoveryTail = prioritized.drop(trendingTierSize)

    val mainMixed = seededShuffle(trendingTier, seed xor 0x9E3779B9L)
    val surprises = seededShuffle(discoveryTail, seed xor 0x517CC1B7L).take(minOf(5, maxOf(0, safeTarget / 4)))
    val combined = buildList {
      addAll(savedPicks)
      addAll(mainMixed.take(maxOf(0, safeTarget - savedPicks.size - surprises.size)))
      addAll(surprises)
      addAll(mainMixed.drop(maxOf(0, safeTarget - savedPicks.size - surprises.size)))
    }.distinctBy { it.songKey }

    val spreadHead = if (savedPicks.isNotEmpty()) {
      savedPicks + spreadConsecutiveArtists(combined.drop(savedPicks.size))
    } else {
      spreadConsecutiveArtists(combined)
    }
    return spreadHead.take(safeTarget)
  }
}

@Serializable
data class AppReleaseSection(
  val title: String = "",
  val items: List<String> = emptyList(),
)

@Serializable
data class AppUpdateMetadataDto(
  val latestVersionCode: Int = 0,
  val latestVersionName: String = "",
  val minRequiredVersionCode: Int = 1,
  val releasedAt: String = "",
  val apkSizeLabel: String = "",
  val apkUrl: String = "",
  val apkSha256: String? = null,
  val downloadPageUrl: String = "",
  val summary: String = "",
  val sections: List<AppReleaseSection> = emptyList(),
)

object AppUpdateChecker {
  fun isUpdateAvailable(currentVersionCode: Int, info: AppUpdateMetadataDto?): Boolean {
    if (info == null || info.latestVersionCode <= 0) return false
    return info.latestVersionCode > currentVersionCode
  }

  fun isMandatoryUpdate(currentVersionCode: Int, info: AppUpdateMetadataDto?): Boolean {
    if (info == null) return false
    return info.minRequiredVersionCode > currentVersionCode
  }

  fun shouldPromptOnStartup(
    currentVersionCode: Int,
    info: AppUpdateMetadataDto?,
    sessionDismissed: Boolean,
    forceManual: Boolean = false,
  ): Boolean {
    if (!isUpdateAvailable(currentVersionCode, info)) return false
    if (forceManual || isMandatoryUpdate(currentVersionCode, info)) return true
    return !sessionDismissed
  }
}

/**
 * Translates raw ExoPlayer IO codes, okhttp exceptions, and Java networking stack traces
 * into concise human-friendly messages so users never see internal error constants.
 */
object FriendlyErrors {
  const val OFFLINE_PLAYBACK_MSG =
    "You're offline. Please check your internet connection or play Offline Downloads."
  const val OFFLINE_ACTION_MSG =
    "You're offline. Please check your internet connection."
  const val TIMEOUT_MSG =
    "Connection timed out. Please check your internet and try again."

  fun isPlayableOffline(song: SongDto): Boolean {
    val u = song.url.trim().lowercase()
    return song.isLocal || u.startsWith("file://") || u.startsWith("content://")
  }

  fun fromPlaybackError(
    errorCode: Int,
    errorCodeName: String?,
    isOnline: Boolean,
  ): String {
    val codeName = errorCodeName.orEmpty().uppercase()
    if (!isOnline || errorCode == 2001 || "NETWORK_CONNECTION_FAILED" in codeName) {
      return OFFLINE_PLAYBACK_MSG
    }
    if (errorCode == 2002 || "TIMEOUT" in codeName) {
      return TIMEOUT_MSG
    }
    if (errorCode == 2005 || "FILE_NOT_FOUND" in codeName) {
      return "This audio file isn't available on your device."
    }
    if (errorCode in listOf(2000, 2004) || "BAD_HTTP_STATUS" in codeName || "IO_" in codeName) {
      return "Unable to load this stream right now. Try another song or check your connection."
    }
    if (errorCode in 3000..4999 || "DECOD" in codeName || "PARSING" in codeName) {
      return "This audio format couldn't be played on your device."
    }
    return "Unable to play this track right now. Please try again."
  }

  fun fromThrowable(
    err: Throwable?,
    fallback: String,
    isOnline: Boolean,
  ): String {
    if (!isOnline) return OFFLINE_ACTION_MSG
    if (err is java.net.UnknownHostException || err is java.net.ConnectException) {
      return OFFLINE_ACTION_MSG
    }
    if (err is java.net.SocketTimeoutException || err is java.io.InterruptedIOException) {
      return TIMEOUT_MSG
    }
    val msg = err?.message.orEmpty().trim()
    val lower = msg.lowercase()
    return when {
      lower.contains("unable to resolve host") ||
        lower.contains("failed to connect") ||
        lower.contains("network is unreachable") ||
        lower.contains("software caused connection abort") ||
        lower.contains("connection reset") ||
        lower.contains("econnrefused") ||
        lower.contains("no address associated") -> OFFLINE_ACTION_MSG
      lower.contains("timeout") || lower.contains("timed out") -> TIMEOUT_MSG
      msg.isNotBlank() &&
        msg.length <= 90 &&
        !lower.contains("exception") &&
        !lower.contains("error_code_") &&
        !lower.contains("http") -> msg
      else -> fallback
    }
  }
}

data class BilingualNotificationCopy(
  val title: String,
  val body: String,
  val action: String, // "trending" | "mood" | "artist"
  val songQuery: String = "",
  val songKey: String = "",
  val artistName: String = "",
  val artworkUrl: String? = null,
)

/**
 * Generates non-repeating bilingual Hindi/English/Punjabi/Odia trending artist notifications
 * grounded in live tracks, followed artists, and a sliding seen-history window so users never
 * receive identical notifications twice in a row.
 */
object NotificationContentPlanner {
  private val GENERIC_ARTISTS = setOf("", "rhythmx", "unknown artist", "local audio file", "various artists")

  private fun isNamedArtistTrack(song: SongDto): Boolean {
    if (song.cleanTitle.isBlank()) return false
    val artistLower = song.resolvedArtist.trim().lowercase()
    return artistLower !in GENERIC_ARTISTS
  }

  private fun selectFreshCandidate(
    primaryPool: List<SongDto>,
    fallbackPool: List<SongDto>,
    recentKeys: Set<String>,
    lastArtist: String,
    seedOffset: Int,
  ): SongDto? {
    val primary = primaryPool.distinctBy { it.songKey }
    val primaryKeys = primary.mapTo(HashSet()) { it.songKey }
    val fallback = fallbackPool.filter { it.songKey !in primaryKeys }.distinctBy { it.songKey }
    if (primary.isEmpty() && fallback.isEmpty()) return null

    fun pickFrom(list: List<SongDto>): SongDto? {
      if (list.isEmpty()) return null
      val idx = Math.floorMod(seedOffset, list.size)
      return list[idx]
    }

    pickFrom(
      primary.filter {
        isNamedArtistTrack(it) &&
          it.songKey !in recentKeys &&
          !it.resolvedArtist.equals(lastArtist, ignoreCase = true)
      },
    )?.let { return it }

    pickFrom(
      fallback.filter {
        isNamedArtistTrack(it) &&
          it.songKey !in recentKeys &&
          !it.resolvedArtist.equals(lastArtist, ignoreCase = true)
      },
    )?.let { return it }

    pickFrom(primary.filter { it.cleanTitle.isNotBlank() && it.songKey !in recentKeys })?.let { return it }
    pickFrom(fallback.filter { it.cleanTitle.isNotBlank() && it.songKey !in recentKeys })?.let { return it }

    val all = primary + fallback
    pickFrom(all.filter { isNamedArtistTrack(it) && !it.resolvedArtist.equals(lastArtist, ignoreCase = true) })?.let { return it }
    return pickFrom(all.filter { it.cleanTitle.isNotBlank() })
  }

  fun buildPeriodicMessage(cycleIndex: Int, catalog: List<SongDto>): BilingualNotificationCopy =
    buildFreshPeriodicMessage(
      cycleIndex = cycleIndex,
      catalog = catalog,
      followedArtists = emptySet(),
      recentSongKeys = emptyList(),
      lastArtistName = "",
    )

  fun buildFreshPeriodicMessage(
    cycleIndex: Int,
    catalog: List<SongDto>,
    followedArtists: Set<String> = emptySet(),
    recentSongKeys: List<String> = emptyList(),
    lastArtistName: String = "",
  ): BilingualNotificationCopy {
    val recentSet = recentSongKeys.toHashSet()
    val slot = Math.floorMod(cycleIndex, 12)
    val uniquePool = catalog.distinctBy { it.songKey }

    val hindiPool = uniquePool.filter {
      it.language.equals("Hindi", ignoreCase = true) || it.language.equals("Urdu", ignoreCase = true)
    }
    val punjabiPool = uniquePool.filter { it.language.equals("Punjabi", ignoreCase = true) }
    val odiaPool = uniquePool.filter { it.language.equals("Odia", ignoreCase = true) }
    val englishPool = uniquePool.filter { it.language.equals("English", ignoreCase = true) }
    val feelGoodPool = uniquePool.filter {
      val m = it.mood.orEmpty()
      m.equals("Feel Good", true) || m.equals("Relax", true) || m.equals("Romance", true) || HomeCategory.FEEL_GOOD.matches(it)
    }
    val energyPool = uniquePool.filter { HomeCategory.WORKOUT.matches(it) || HomeCategory.PARTY.matches(it) }
    val followedPool = if (followedArtists.isNotEmpty()) {
      uniquePool.filter { HomeMixRotation.matchesSavedArtists(it, followedArtists) }
    } else emptyList()

    val chosen: SongDto? = when (slot) {
      0 -> selectFreshCandidate(hindiPool, uniquePool, recentSet, lastArtistName, cycleIndex)
      1 -> selectFreshCandidate(feelGoodPool, hindiPool + uniquePool, recentSet, lastArtistName, cycleIndex + 3)
      2 -> selectFreshCandidate(englishPool, uniquePool, recentSet, lastArtistName, cycleIndex + 1)
      3 -> selectFreshCandidate(followedPool, punjabiPool + hindiPool + uniquePool, recentSet, lastArtistName, cycleIndex + 2)
      4 -> selectFreshCandidate(punjabiPool, hindiPool + uniquePool, recentSet, lastArtistName, cycleIndex + 5)
      5 -> selectFreshCandidate(uniquePool.filter { HomeCategory.ROMANCE.matches(it) }, hindiPool + uniquePool, recentSet, lastArtistName, cycleIndex + 7)
      6 -> selectFreshCandidate(odiaPool, hindiPool + uniquePool, recentSet, lastArtistName, cycleIndex + 4)
      7 -> selectFreshCandidate(englishPool, feelGoodPool + uniquePool, recentSet, lastArtistName, cycleIndex + 9)
      8 -> selectFreshCandidate(uniquePool.filter { HomeCategory.RELAX.matches(it) || HomeCategory.RELIEF.matches(it) }, uniquePool, recentSet, lastArtistName, cycleIndex + 6)
      9 -> selectFreshCandidate(energyPool, englishPool + uniquePool, recentSet, lastArtistName, cycleIndex + 8)
      10 -> selectFreshCandidate(uniquePool, hindiPool, recentSet, lastArtistName, cycleIndex * 3 + 1)
      else -> selectFreshCandidate(followedPool + feelGoodPool, uniquePool, recentSet, lastArtistName, cycleIndex * 2 + 5)
    }

    val fallbackArtist = listOf("Arijit Singh", "The Weeknd", "Diljit Dosanjh", "Anuv Jain")[slot % 4]
    val fallbackTitle = listOf("Alfaaz", "Timeless", "Born to Shine", "Husn")[slot % 4]
    val trackTitle = chosen?.cleanTitle?.takeIf { it.isNotBlank() } ?: fallbackTitle
    val artistName = chosen?.resolvedArtist?.takeIf { it.trim().lowercase() !in GENERIC_ARTISTS } ?: fallbackArtist
    val songKey = chosen?.songKey.orEmpty()
    val artworkUrl = chosen?.imageUrl
    val searchQuery = if (artistName.isNotBlank()) "$trackTitle $artistName" else trackTitle

    return when (slot) {
      0 -> BilingualNotificationCopy(
        title = "Trending Now 🔥 • $artistName",
        body = "Abhi suno \"$trackTitle\" by $artistName — trending charts me top par chal raha hai!",
        action = "trending",
        songQuery = searchQuery,
        songKey = songKey,
        artistName = artistName,
        artworkUrl = artworkUrl,
      )
      1 -> BilingualNotificationCopy(
        title = "Mood Fresh Karo 💛 • Feel-Good Pick",
        body = "Thoda tired feel ho raha hai? Play \"$trackTitle\" by $artistName & boost your mood right now.",
        action = "mood",
        songQuery = searchQuery,
        songKey = songKey,
        artistName = artistName,
        artworkUrl = artworkUrl,
      )
      2 -> BilingualNotificationCopy(
        title = "Global Hot Drop ✨ • $artistName",
        body = "Spin \"$trackTitle\" by $artistName — today's fresh English hit is ready to play on RhythmX.",
        action = "trending",
        songQuery = searchQuery,
        songKey = songKey,
        artistName = artistName,
        artworkUrl = artworkUrl,
      )
      3 -> BilingualNotificationCopy(
        title = "Artist Spotlight 🎤 • $artistName",
        body = "Naya vibe suno: \"$trackTitle\" by $artistName — tap to stream instantly!",
        action = if (followedArtists.isNotEmpty()) "artist" else "mood",
        songQuery = searchQuery,
        songKey = songKey,
        artistName = artistName,
        artworkUrl = artworkUrl,
      )
      4 -> BilingualNotificationCopy(
        title = "Punjabi Beat Drop 🚀 • $artistName",
        body = "Full volume karo! \"$trackTitle\" by $artistName aaj ke Punjabi chartbusters me trend ho raha hai.",
        action = "trending",
        songQuery = searchQuery,
        songKey = songKey,
        artistName = artistName,
        artworkUrl = artworkUrl,
      )
      5 -> BilingualNotificationCopy(
        title = "Romantic Vibe ❤️ • $artistName",
        body = "Apna sukoon dhoondho with \"$trackTitle\" ($artistName) — tap karke seedha play karo.",
        action = "mood",
        songQuery = searchQuery,
        songKey = songKey,
        artistName = artistName,
        artworkUrl = artworkUrl,
      )
      6 -> BilingualNotificationCopy(
        title = "Regional & Desi Hit ✨ • $artistName",
        body = "Fresh pick for you: \"$trackTitle\" by $artistName is buzzing right now — listen free!",
        action = "trending",
        songQuery = searchQuery,
        songKey = songKey,
        artistName = artistName,
        artworkUrl = artworkUrl,
      )
      7 -> BilingualNotificationCopy(
        title = "Reset Your Vibe 🎧 • $artistName",
        body = "Need an instant uplift? Hit play on \"$trackTitle\" by $artistName for smooth English-Hindi flow.",
        action = "mood",
        songQuery = searchQuery,
        songKey = songKey,
        artistName = artistName,
        artworkUrl = artworkUrl,
      )
      8 -> BilingualNotificationCopy(
        title = "Chill & Unwind 🌙 • $artistName",
        body = "Shaam ki thakan door karo — listen to \"$trackTitle\" by $artistName in Studio 8D clarity.",
        action = "mood",
        songQuery = searchQuery,
        songKey = songKey,
        artistName = artistName,
        artworkUrl = artworkUrl,
      )
      9 -> BilingualNotificationCopy(
        title = "High Energy Boost ⚡ • $artistName",
        body = "Power up your day with \"$trackTitle\" ($artistName) — tap to jump right into the beat!",
        action = "trending",
        songQuery = searchQuery,
        songKey = songKey,
        artistName = artistName,
        artworkUrl = artworkUrl,
      )
      10 -> BilingualNotificationCopy(
        title = "Live Chart Climber 📈 • $artistName",
        body = "Listeners can't stop replaying \"$trackTitle\" by $artistName — join the wave on RhythmX.",
        action = "trending",
        songQuery = searchQuery,
        songKey = songKey,
        artistName = artistName,
        artworkUrl = artworkUrl,
      )
      else -> BilingualNotificationCopy(
        title = "Late-Night Velvet Pick ✨ • $artistName",
        body = "Dil ko sukoon dene wala track: \"$trackTitle\" by $artistName — tap to play now.",
        action = "mood",
        songQuery = searchQuery,
        songKey = songKey,
        artistName = artistName,
        artworkUrl = artworkUrl,
      )
    }
  }
}

data class LaunchNotificationCopy(
  val tag: String,
  val daysRemaining: Int,
  val title: String,
  val body: String,
  val action: String,
)

/**
 * Computes milestone countdown alerts from Jan 1, 2027 to the Maa Saraswati Puja
 * Google Play Store release on Feb 11, 2027 (Asia/Kolkata IST calendar boundaries).
 */
object PlayLaunchCountdownPlanner {
  const val ACTION_COUNTDOWN = "play_launch_countdown"
  const val ACTION_LIVE = "play_launch_live"

  private val istTz: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

  private fun epochDayIst(year: Int, monthZeroBased: Int, dayOfMonth: Int): Long {
    val cal = Calendar.getInstance(istTz).apply {
      clear()
      set(year, monthZeroBased, dayOfMonth, 12, 0, 0)
    }
    return Math.floorDiv(cal.timeInMillis, 86_400_000L)
  }

  private fun epochDayFromMillisIst(millis: Long): Long {
    val cal = Calendar.getInstance(istTz).apply { timeInMillis = millis }
    return epochDayIst(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
  }

  fun buildScheduledMessage(nowMs: Long): LaunchNotificationCopy? {
    val startDay = epochDayIst(2027, Calendar.JANUARY, 1)
    val launchDay = epochDayIst(2027, Calendar.FEBRUARY, 11)
    val endDay = launchDay + 7L
    val today = epochDayFromMillisIst(nowMs)
    if (today < startDay || today > endDay) return null
    val daysLeft = (launchDay - today).toInt()
    return buildForDaysRemaining(daysLeft)
  }

  fun buildForDaysRemaining(daysLeft: Int): LaunchNotificationCopy = when {
    daysLeft <= 0 -> LaunchNotificationCopy(
      tag = "live_feb11",
      daysRemaining = 0,
      title = "Happy Saraswati Puja! RhythmX is LIVE on Play Store 🪷🚀",
      body = "Aaj Maa Saraswati Puja (Feb 11) ke shubh din par RhythmX officially Google Play Store par live hai — tap to view!",
      action = ACTION_LIVE,
    )
    daysLeft == 1 -> LaunchNotificationCopy(
      tag = "m_1d",
      daysRemaining = 1,
      title = "Kal Hai Launch! • Only 1 Day Left for Play Store ⏳✨",
      body = "Bas 1 din baki! Kal Maa Saraswati Puja (11 Feb 2027) ko RhythmX officially Google Play Store par aa raha hai!",
      action = ACTION_COUNTDOWN,
    )
    daysLeft in 2..7 -> LaunchNotificationCopy(
      tag = "m_${daysLeft}d",
      daysRemaining = daysLeft,
      title = if (daysLeft == 7) {
        "1 Week Left! • RhythmX Play Store Launch Feb 11 🚀"
      } else {
        "Only $daysLeft Days Left! • Play Store Launch Countdown 🔥"
      },
      body = "Bas $daysLeft din baki! Pre-release checks chal rahe hain — Maa Saraswati Puja (11 Feb 2027) ko Play Store launch!",
      action = ACTION_COUNTDOWN,
    )
    daysLeft in 8..10 -> LaunchNotificationCopy(
      tag = "m_10d",
      daysRemaining = daysLeft,
      title = "$daysLeft Days Left • RhythmX Launches Feb 11 on Play Store 🎧",
      body = "Launch month aa gaya! Maa Saraswati Puja (11 Feb 2027) ko RhythmX official release hoga Google Play Store par.",
      action = ACTION_COUNTDOWN,
    )
    daysLeft in 11..15 -> LaunchNotificationCopy(
      tag = "m_15d",
      daysRemaining = daysLeft,
      title = "$daysLeft Days to Go • RhythmX Coming to Google Play ✨",
      body = "Pre-launch countdown! Bas $daysLeft din mein Maa Saraswati Puja (11 Feb) ko Google Play Store par milte hain.",
      action = ACTION_COUNTDOWN,
    )
    daysLeft in 16..20 -> LaunchNotificationCopy(
      tag = "m_20d",
      daysRemaining = daysLeft,
      title = "$daysLeft Days Left • Play Store Release Preparing 🚀",
      body = "Google Play pre-release & testing period active hai — 11 Feb (Maa Saraswati Puja) ko public release!",
      action = ACTION_COUNTDOWN,
    )
    daysLeft in 21..30 -> LaunchNotificationCopy(
      tag = "m_30d",
      daysRemaining = daysLeft,
      title = "$daysLeft Days Left • RhythmX on Google Play Store Soon 💛",
      body = "Pre-release tayyari chal rahi hai! Official RhythmX Google Play Store launch on Feb 11, 2027 (Saraswati Puja).",
      action = ACTION_COUNTDOWN,
    )
    else -> LaunchNotificationCopy(
      tag = "jan1_kickoff",
      daysRemaining = daysLeft,
      title = if (daysLeft >= 40) {
        "Happy New Year! RhythmX Play Store Launch • Feb 11 🚀"
      } else {
        "$daysLeft Days Left • RhythmX Play Store Launch Feb 11 🚀"
      },
      body = "Official countdown shuru! RhythmX Maa Saraswati Puja (Feb 11, 2027) ko Google Play Store par launch hone ja raha hai — stay tuned!",
      action = ACTION_COUNTDOWN,
    )
  }
}

sealed interface VoiceCommandAction {
  data class Toggle8D(val enable: Boolean) : VoiceCommandAction
  data class Control(val command: String) : VoiceCommandAction
  data class OpenMode(val target: String) : VoiceCommandAction
  data class PlayMood(val category: HomeCategory) : VoiceCommandAction
  data class PlaySearch(val query: String) : VoiceCommandAction
}

/**
 * Deterministic voice command parser shared by Google Assistant / Gemini `MEDIA_PLAY_FROM_SEARCH`,
 * Samsung Bixby Quick Commands, and the in-app RhythmX Voice AI DJ.
 */
object VoiceCommandPlanner {
  private val LEADING_VERBS = Regex(
    """^(?:please\s+|hey\s+rhythmx\s+|ok\s+|okay\s+)?(?:could\s+you\s+|can\s+you\s+)?(?:play|listen\s+to|put\s+on|stream|start|search\s+for|search|find|open|show|bajao|sunao|chalao|chala\s+do|lagao)\s+""",
    RegexOption.IGNORE_CASE,
  )
  private val TRAILING_APP_NAMES = Regex(
    """\s+(?:on|in|via|with|using|from)\s+(?:the\s+)?(?:rhythmx|rhythm\s*x|my\s+music\s+app|music\s+app)(?:\s+app)?$""",
    RegexOption.IGNORE_CASE,
  )
  private val TRAILING_FILLER = Regex(
    """\s+(?:song|track|music|please)$""",
    RegexOption.IGNORE_CASE,
  )

  fun cleanSearchPhrase(raw: String): String {
    var s = raw.trim().replace(Regex("""\s+"""), " ")
    var changed = true
    var guard = 0
    while (changed && guard < 4) {
      guard++
      val prev = s
      s = s.replace(LEADING_VERBS, "").replace(TRAILING_APP_NAMES, "").trim()
      changed = s != prev
    }
    val trimmed = s.replace(TRAILING_FILLER, "").trim()
    return trimmed.ifBlank { raw.trim() }
  }

  fun parse(
    rawQuery: String,
    artistHint: String? = null,
    moodHint: String? = null,
  ): VoiceCommandAction {
    val normalized = rawQuery.trim().lowercase().replace(Regex("""\s+"""), " ")
    if (normalized.isBlank() && !moodHint.isNullOrBlank()) {
      resolveMood(moodHint)?.let { return VoiceCommandAction.PlayMood(it) }
    }

    if ("8d" in normalized) {
      val off = listOf("off", "disable", "stop", "band", "stereo").any { it in normalized }
      return VoiceCommandAction.Toggle8D(enable = !off)
    }

    when {
      normalized in setOf("pause", "stop", "pause music", "stop music", "ruko") ->
        return VoiceCommandAction.Control("pause")
      normalized in setOf("resume", "play", "continue", "unpause", "play music") ->
        return VoiceCommandAction.Control("resume")
      listOf("next song", "skip song", "next track", "skip track", "agla", "next").any { normalized == it || normalized.startsWith("skip ") } ->
        return VoiceCommandAction.Control("next")
      listOf("previous song", "previous track", "last song", "pichla", "previous", "go back").any { normalized == it } ->
        return VoiceCommandAction.Control("previous")
      normalized == "shuffle" || "shuffle mode" in normalized ->
        return VoiceCommandAction.Control("shuffle")
      normalized == "mute" || "mute audio" in normalized ->
        return VoiceCommandAction.Control("mute")
      normalized == "unmute" || "unmute audio" in normalized ->
        return VoiceCommandAction.Control("unmute")
    }

    when {
      "visualizer" in normalized || "spectrum" in normalized ->
        return VoiceCommandAction.OpenMode("visualizer")
      "lyrics" in normalized && !normalized.startsWith("play ") ->
        return VoiceCommandAction.OpenMode("lyrics")
      "listen together" in normalized || "party room" in normalized || "watch party" in normalized ->
        return VoiceCommandAction.OpenMode("party")
      "flow music" in normalized || "music flow" in normalized || normalized == "flow" || normalized == "play flow" ->
        return VoiceCommandAction.OpenMode("flow")
      normalized == "downloads" || "open downloads" in normalized ->
        return VoiceCommandAction.OpenMode("downloads")
    }

    val cleaned = cleanSearchPhrase(rawQuery)
    val cleanedLower = cleaned.lowercase()
    val wordCount = cleanedLower.split(Regex("""\s+""")).count { it.isNotBlank() }
    val explicitMoodMix = (wordCount <= 4 && listOf("mix", "vibe", "mood", "playlist", "hits").any { it in normalized }) ||
      (wordCount <= 3 && cleanedLower in setOf("workout", "feel good", "energized", "relief", "relax", "chill", "romance", "romantic", "party", "commute", "sad", "focus", "study", "sleep"))
    if (explicitMoodMix) {
      resolveMood(cleanedLower)?.let { return VoiceCommandAction.PlayMood(it) }
    }

    val combined = buildString {
      append(cleaned)
      val cleanArtist = artistHint?.trim().orEmpty()
      if (cleanArtist.isNotBlank() && !cleaned.contains(cleanArtist, ignoreCase = true)) {
        append(' ')
        append(cleanArtist)
      }
    }.trim()
    return VoiceCommandAction.PlaySearch(combined)
  }

  private fun resolveMood(text: String): HomeCategory? {
    val t = text.lowercase()
    return when {
      "workout" in t || "gym" in t -> HomeCategory.WORKOUT
      "feel good" in t || "happy" in t -> HomeCategory.FEEL_GOOD
      "energiz" in t || "pump" in t -> HomeCategory.ENERGIZED
      "relief" in t -> HomeCategory.RELIEF
      "relax" in t || "chill" in t || "lofi" in t -> HomeCategory.RELAX
      "romanc" in t || "love" in t -> HomeCategory.ROMANCE
      "party" in t || "dance" in t -> HomeCategory.PARTY
      "commute" in t || "drive" in t || "travel" in t -> HomeCategory.COMMUTE
      "sad" in t || "heartbreak" in t -> HomeCategory.SAD
      "focus" in t || "study" in t || "work" in t -> HomeCategory.FOCUS
      "sleep" in t || "night" in t -> HomeCategory.SLEEP
      else -> null
    }
  }
}
