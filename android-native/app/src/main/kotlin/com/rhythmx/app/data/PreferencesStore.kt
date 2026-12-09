package com.rhythmx.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.rhythmx.app.model.DynamicPaletteMode
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.model.VisualizerTheme
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.util.UUID

enum class StreamingQuality(val id: String, val label: String) {
  HIGH("high", "320 kbps Ultra"),
  BALANCED("balanced", "160 kbps Balanced"),
  DATA_SAVER("saver", "96 kbps Saver");

  companion object {
    fun fromId(raw: String?): StreamingQuality =
      entries.firstOrNull { it.id == raw } ?: HIGH
  }
}

/**
 * Lightweight SharedPreferences wrapper preserving guest likes, listening history,
 * offline local tracks, and audio/visual preferences without blocking the UI thread.
 */
class PreferencesStore(context: Context) {
  private val prefs: SharedPreferences =
    context.getSharedPreferences("rhythmx_native_prefs", Context.MODE_PRIVATE)

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    encodeDefaults = true
  }

  val guestId: String by lazy {
    val existing = prefs.getString(KEY_GUEST_ID, null)
    if (!existing.isNullOrBlank()) return@lazy existing
    val generated = "rx_${UUID.randomUUID().toString().replace("-", "").take(20)}"
    prefs.edit { putString(KEY_GUEST_ID, generated) }
    generated
  }

  fun loadLikedIds(): Set<String> = readStringSet(KEY_LIKED_IDS)
  fun saveLikedIds(ids: Set<String>) = writeStringSet(KEY_LIKED_IDS, ids)

  fun loadFollowedArtists(): Set<String> = readStringSet(KEY_FOLLOWED_ARTISTS)
  fun saveFollowedArtists(artists: Set<String>) = writeStringSet(KEY_FOLLOWED_ARTISTS, artists)

  fun loadRecentSearches(): List<String> = readStringList(KEY_RECENT_SEARCHES)
  fun saveRecentSearches(items: List<String>) = writeStringList(KEY_RECENT_SEARCHES, items.take(8))

  fun loadRecentTracks(): List<SongDto> = readSongList(KEY_RECENT_TRACKS)
  fun saveRecentTracks(tracks: List<SongDto>) = writeSongList(KEY_RECENT_TRACKS, tracks.take(24))

  fun loadLocalTracks(): List<SongDto> = readSongList(KEY_LOCAL_TRACKS)
  fun saveLocalTracks(tracks: List<SongDto>) = writeSongList(KEY_LOCAL_TRACKS, tracks)

  fun loadDownloadedTracks(): List<SongDto> = readSongList(KEY_DOWNLOADED_TRACKS)
  fun saveDownloadedTracks(tracks: List<SongDto>) = writeSongList(KEY_DOWNLOADED_TRACKS, tracks)

  fun loadCachedCatalog(): List<SongDto> = readSongList(KEY_CACHED_CATALOG)
  fun saveCachedCatalog(tracks: List<SongDto>) = writeSongList(KEY_CACHED_CATALOG, tracks.take(150))

  var paletteMode: DynamicPaletteMode
    get() = DynamicPaletteMode.fromId(prefs.getString(KEY_PALETTE_MODE, null))
    set(value) = prefs.edit { putString(KEY_PALETTE_MODE, value.id) }

  var visualizerTheme: VisualizerTheme
    get() = VisualizerTheme.entries.firstOrNull {
      it.id == prefs.getString(KEY_VISUALIZER_THEME, null)
    } ?: VisualizerTheme.NEON
    set(value) = prefs.edit { putString(KEY_VISUALIZER_THEME, value.id) }

  var streamingQuality: StreamingQuality
    get() = StreamingQuality.fromId(prefs.getString(KEY_STREAMING_QUALITY, null))
    set(value) = prefs.edit { putString(KEY_STREAMING_QUALITY, value.id) }

  var autoShowLyrics: Boolean
    get() = prefs.getBoolean(KEY_AUTO_SHOW_LYRICS, false)
    set(value) = prefs.edit { putBoolean(KEY_AUTO_SHOW_LYRICS, value) }

  var crossfadeSeconds: Int
    get() = prefs.getInt(KEY_CROSSFADE_SECONDS, 0).coerceIn(0, 12)
    set(value) = prefs.edit { putInt(KEY_CROSSFADE_SECONDS, value.coerceIn(0, 12)) }

  var partyUsername: String
    get() = prefs.getString(KEY_PARTY_USERNAME, null).orEmpty()
    set(value) = prefs.edit { putString(KEY_PARTY_USERNAME, value.trim()) }

  var notificationsOptInShown: Boolean
    get() = prefs.getBoolean(KEY_NOTIF_OPTIN_SHOWN, false)
    set(value) = prefs.edit { putBoolean(KEY_NOTIF_OPTIN_SHOWN, value) }

  var appUpdateNotificationsEnabled: Boolean
    get() = prefs.getBoolean(KEY_NOTIF_UPDATES, true)
    set(value) = prefs.edit { putBoolean(KEY_NOTIF_UPDATES, value) }

  var trendingMoodNotificationsEnabled: Boolean
    get() = prefs.getBoolean(KEY_NOTIF_TRENDING_MOOD, true)
    set(value) = prefs.edit { putBoolean(KEY_NOTIF_TRENDING_MOOD, value) }

  var lastNotifiedUpdateVersionCode: Int
    get() = prefs.getInt(KEY_LAST_NOTIFIED_VERSION_CODE, 0)
    set(value) = prefs.edit { putInt(KEY_LAST_NOTIFIED_VERSION_CODE, value) }

  var lastTrendingNotifAtMs: Long
    get() = prefs.getLong(KEY_LAST_TRENDING_NOTIF_AT, 0L)
    set(value) = prefs.edit { putLong(KEY_LAST_TRENDING_NOTIF_AT, value) }

  var notificationCycleIndex: Int
    get() = prefs.getInt(KEY_NOTIF_CYCLE_INDEX, 0)
    set(value) = prefs.edit { putInt(KEY_NOTIF_CYCLE_INDEX, value) }

  private fun readStringSet(key: String): Set<String> {
    val raw = prefs.getString(key, null) ?: return emptySet()
    return runCatching { json.decodeFromString(SetSerializer(String.serializer()), raw) }
      .getOrDefault(emptySet())
  }

  private fun writeStringSet(key: String, values: Set<String>) {
    prefs.edit { putString(key, json.encodeToString(SetSerializer(String.serializer()), values)) }
  }

  private fun readStringList(key: String): List<String> {
    val raw = prefs.getString(key, null) ?: return emptyList()
    return runCatching { json.decodeFromString(ListSerializer(String.serializer()), raw) }
      .getOrDefault(emptyList())
  }

  private fun writeStringList(key: String, values: List<String>) {
    prefs.edit { putString(key, json.encodeToString(ListSerializer(String.serializer()), values)) }
  }

  private fun readSongList(key: String): List<SongDto> {
    val raw = prefs.getString(key, null) ?: return emptyList()
    return runCatching { json.decodeFromString(ListSerializer(SongDto.serializer()), raw) }
      .getOrDefault(emptyList())
  }

  private fun writeSongList(key: String, values: List<SongDto>) {
    prefs.edit { putString(key, json.encodeToString(ListSerializer(SongDto.serializer()), values)) }
  }

  companion object {
    private const val KEY_GUEST_ID = "guest_id"
    private const val KEY_LIKED_IDS = "liked_ids"
    private const val KEY_FOLLOWED_ARTISTS = "followed_artists"
    private const val KEY_RECENT_SEARCHES = "recent_searches"
    private const val KEY_RECENT_TRACKS = "recent_tracks"
    private const val KEY_LOCAL_TRACKS = "local_tracks"
    private const val KEY_DOWNLOADED_TRACKS = "downloaded_tracks_v1"
    private const val KEY_CACHED_CATALOG = "cached_catalog_v1"
    private const val KEY_PALETTE_MODE = "palette_mode"
    private const val KEY_VISUALIZER_THEME = "visualizer_theme"
    private const val KEY_STREAMING_QUALITY = "streaming_quality"
    private const val KEY_AUTO_SHOW_LYRICS = "auto_show_lyrics"
    private const val KEY_CROSSFADE_SECONDS = "crossfade_seconds"
    private const val KEY_PARTY_USERNAME = "party_username"
    private const val KEY_NOTIF_OPTIN_SHOWN = "notif_optin_shown_v1"
    private const val KEY_NOTIF_UPDATES = "notif_updates_enabled_v1"
    private const val KEY_NOTIF_TRENDING_MOOD = "notif_trending_mood_v1"
    private const val KEY_LAST_NOTIFIED_VERSION_CODE = "notif_last_update_ver_code"
    private const val KEY_LAST_TRENDING_NOTIF_AT = "notif_last_trending_at_ms"
    private const val KEY_NOTIF_CYCLE_INDEX = "notif_cycle_idx"
  }
}
