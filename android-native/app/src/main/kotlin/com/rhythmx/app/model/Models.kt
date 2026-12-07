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
) {
  val resolvedId: String get() = id.ifBlank { _id.orEmpty() }
  val songKey: String get() = resolvedId.ifBlank { title }
  val cleanTitle: String get() = title.removePrefix("~/").trim()
  val resolvedArtist: String
    get() {
      val trimmed = artist.trim()
      if (trimmed.isNotBlank() && !trimmed.equals("Unknown Artist", ignoreCase = true)) {
        return trimmed
      }
      val paren = Regex("\\(([^)]+)\\)").find(cleanTitle)?.groupValues?.getOrNull(1)?.trim()
      if (!paren.isNullOrBlank()) return paren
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
  val updatedAt: Long = 0L,
  val serverTime: Long = 0L,
)

@Serializable
data class PartySyncEvent(
  val song: SongDto? = null,
  val currentTime: Double = 0.0,
  val isPlaying: Boolean = false,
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
)

enum class DynamicPaletteMode(val id: String, val label: String) {
  MONOCHROME("monochrome", "Mono"),
  TONAL("tonal", "Tonal"),
  VIBRANT("vibrant", "Vibrant"),
  EXPRESSIVE("expressive", "Expressive"),
  AURORA("aurora", "Aurora");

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
}

enum class HomeCategory(val id: String, val label: String) {
  ALL("all", "All Hits"),
  FLIGHT("flight", "Flight"),
  SAD("sad", "Sad"),
  ROMANTIC("romantic", "Romantic"),
}

enum class LibraryFilter(val id: String, val label: String) {
  ALL("all", "All"),
  LIKED("liked", "Liked"),
  UPLOADS("uploads", "Uploads"),
  RECENT("recent", "Recent"),
  LOCAL("local", "Offline"),
}
