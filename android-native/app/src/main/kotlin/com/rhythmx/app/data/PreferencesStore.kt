package com.rhythmx.app.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import com.rhythmx.app.model.AppAppearanceMode
import com.rhythmx.app.model.AppThemePalette
import com.rhythmx.app.model.AutoDownloadLimit
import com.rhythmx.app.model.CrossmixStyle
import com.rhythmx.app.model.DynamicPaletteMode
import com.rhythmx.app.model.HapticIntensity
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.model.VisualizerTheme
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private object AndroidKeyStoreSecretBox {
  private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
  private const val ALIAS = "rhythmx_prefs_aes_v1"
  private const val TRANSFORMATION = "AES/GCM/NoPadding"
  private const val PREFIX = "enc_v1:"

  private fun getOrCreateKey(): SecretKey? = runCatching {
    val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
    val existing = ks.getKey(ALIAS, null) as? SecretKey
    if (existing != null) return@runCatching existing
    val spec = KeyGenParameterSpec.Builder(
      ALIAS,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .build()
    KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER).run {
      init(spec)
      generateKey()
    }
  }.getOrNull()

  fun encrypt(plaintext: String): String {
    if (plaintext.isEmpty()) return ""
    val key = getOrCreateKey() ?: return plaintext
    return runCatching {
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.ENCRYPT_MODE, key)
      val iv = cipher.iv
      val enc = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
      val combined = ByteArray(iv.size + enc.size).apply {
        System.arraycopy(iv, 0, this, 0, iv.size)
        System.arraycopy(enc, 0, this, iv.size, enc.size)
      }
      PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
    }.getOrDefault(plaintext)
  }

  fun decrypt(stored: String?): String? {
    if (stored.isNullOrBlank()) return null
    if (!stored.startsWith(PREFIX)) return stored // Legacy plaintext value -> caller migrates transparently
    val key = getOrCreateKey() ?: return null
    return runCatching {
      val combined = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
      if (combined.size <= 12) return@runCatching null
      val iv = combined.copyOfRange(0, 12)
      val ciphertext = combined.copyOfRange(12, combined.size)
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
      String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }.getOrNull()
  }
}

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
  private val appContext = context.applicationContext
  private val prefs: SharedPreferences =
    appContext.getSharedPreferences("rhythmx_native_prefs", Context.MODE_PRIVATE)
  private val securePrefs: SharedPreferences =
    appContext.getSharedPreferences("rhythmx_secure_prefs", Context.MODE_PRIVATE)

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    encodeDefaults = true
  }

  private fun readSecureString(key: String, legacyKey: String? = null): String? {
    val encryptedOrPlain = securePrefs.getString(key, null)
    if (!encryptedOrPlain.isNullOrBlank()) {
      return AndroidKeyStoreSecretBox.decrypt(encryptedOrPlain)
    }
    if (legacyKey != null) {
      val legacy = prefs.getString(legacyKey, null)
      if (!legacy.isNullOrBlank()) {
        writeSecureString(key, legacy)
        prefs.edit { remove(legacyKey) }
        return legacy
      }
    }
    return null
  }

  private fun writeSecureString(key: String, value: String?) {
    if (value.isNullOrBlank()) {
      securePrefs.edit { remove(key) }
    } else {
      securePrefs.edit { putString(key, AndroidKeyStoreSecretBox.encrypt(value)) }
    }
  }

  val guestId: String by lazy {
    val existing = readSecureString(KEY_GUEST_ID, legacyKey = KEY_GUEST_ID)
    if (!existing.isNullOrBlank()) return@lazy existing
    val generated = "rx_${UUID.randomUUID().toString().replace("-", "").take(20)}"
    writeSecureString(KEY_GUEST_ID, generated)
    generated
  }

  var signedGuestToken: String?
    get() = readSecureString(KEY_SIGNED_GUEST_TOKEN)
    set(value) = writeSecureString(KEY_SIGNED_GUEST_TOKEN, value?.trim())

  fun loadLikedIds(): Set<String> = readStringSet(KEY_LIKED_IDS)
  fun saveLikedIds(ids: Set<String>) = writeStringSet(KEY_LIKED_IDS, ids)

  fun loadFollowedArtists(): Set<String> = readStringSet(KEY_FOLLOWED_ARTISTS)
  fun saveFollowedArtists(artists: Set<String>) = writeStringSet(KEY_FOLLOWED_ARTISTS, artists)

  fun loadSavedArtistTracks(): List<SongDto> = readSongList(KEY_SAVED_ARTIST_TRACKS)
  fun saveSavedArtistTracks(tracks: List<SongDto>) = writeSongList(KEY_SAVED_ARTIST_TRACKS, tracks.take(80))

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
    get() = readSecureString(KEY_PARTY_USERNAME, legacyKey = KEY_PARTY_USERNAME).orEmpty()
    set(value) = writeSecureString(KEY_PARTY_USERNAME, value.trim())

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

  var nextNotificationAlarmAtMs: Long
    get() = prefs.getLong(KEY_NEXT_ALARM_AT_MS, 0L)
    set(value) = prefs.edit { putLong(KEY_NEXT_ALARM_AT_MS, value) }

  var notificationCycleIndex: Int
    get() = prefs.getInt(KEY_NOTIF_CYCLE_INDEX, 0)
    set(value) = prefs.edit { putInt(KEY_NOTIF_CYCLE_INDEX, value) }

  var lastLaunchNotifTag: String
    get() = prefs.getString(KEY_LAST_LAUNCH_TAG, "").orEmpty()
    set(value) = prefs.edit { putString(KEY_LAST_LAUNCH_TAG, value) }

  var recentNotifiedSongKeys: List<String>
    get() = readStringList(KEY_RECENT_NOTIFIED_SONG_KEYS)
    set(value) = writeStringList(KEY_RECENT_NOTIFIED_SONG_KEYS, value.distinct().takeLast(45))

  var lastNotifiedArtistName: String
    get() = prefs.getString(KEY_LAST_NOTIFIED_ARTIST, "").orEmpty()
    set(value) = prefs.edit { putString(KEY_LAST_NOTIFIED_ARTIST, value) }

  var appearanceMode: AppAppearanceMode
    get() = AppAppearanceMode.fromId(prefs.getString(KEY_APPEARANCE_MODE, null))
    set(value) = prefs.edit { putString(KEY_APPEARANCE_MODE, value.id) }

  var themePalette: AppThemePalette
    get() = AppThemePalette.fromId(prefs.getString(KEY_THEME_PALETTE, null))
    set(value) = prefs.edit { putString(KEY_THEME_PALETTE, value.id) }

  var glassEffectEnabled: Boolean
    get() = prefs.getBoolean(KEY_GLASS_ENABLED, true)
    set(value) = prefs.edit { putBoolean(KEY_GLASS_ENABLED, value) }

  var glassBlurDp: Float
    get() = prefs.getFloat(KEY_GLASS_BLUR_DP, 20f).coerceIn(6f, 32f)
    set(value) = prefs.edit { putFloat(KEY_GLASS_BLUR_DP, value.coerceIn(6f, 32f)) }

  var glassOpacity: Float
    get() = prefs.getFloat(KEY_GLASS_OPACITY, 0.40f).coerceIn(0.10f, 0.85f)
    set(value) = prefs.edit { putFloat(KEY_GLASS_OPACITY, value.coerceIn(0.10f, 0.85f)) }

  var glassVibrancy: Float
    get() = prefs.getFloat(KEY_GLASS_VIBRANCY, 1.50f).coerceIn(0.80f, 2.20f)
    set(value) = prefs.edit { putFloat(KEY_GLASS_VIBRANCY, value.coerceIn(0.80f, 2.20f)) }

  var hapticIntensity: HapticIntensity
    get() = HapticIntensity.fromId(prefs.getString(KEY_HAPTIC_INTENSITY, null))
    set(value) = prefs.edit { putString(KEY_HAPTIC_INTENSITY, value.id) }

  var reverbRoomSize: Float
    get() = prefs.getFloat(KEY_REVERB_ROOM_SIZE, 0.58f).coerceIn(0.10f, 0.95f)
    set(value) = prefs.edit { putFloat(KEY_REVERB_ROOM_SIZE, value.coerceIn(0.10f, 0.95f)) }

  var reverbWetMix: Float
    get() = prefs.getFloat(KEY_REVERB_WET_MIX, 0.24f).coerceIn(0.05f, 0.70f)
    set(value) = prefs.edit { putFloat(KEY_REVERB_WET_MIX, value.coerceIn(0.05f, 0.70f)) }

  var manualSkipCrossfadeEnabled: Boolean
    get() = prefs.getBoolean(KEY_MANUAL_SKIP_CROSSFADE, false)
    set(value) = prefs.edit { putBoolean(KEY_MANUAL_SKIP_CROSSFADE, value) }

  var crossmixStyle: CrossmixStyle
    get() = CrossmixStyle.fromId(prefs.getString(KEY_CROSSMIX_STYLE, null))
    set(value) = prefs.edit { putString(KEY_CROSSMIX_STYLE, value.id) }

  var showBestPartEnabled: Boolean
    get() = prefs.getBoolean(KEY_SHOW_BEST_PART, true)
    set(value) = prefs.edit { putBoolean(KEY_SHOW_BEST_PART, value) }

  var translateTargetLanguage: String
    get() = prefs.getString(KEY_TRANSLATE_LANG, "Hindi").orEmpty().ifBlank { "Hindi" }
    set(value) = prefs.edit { putString(KEY_TRANSLATE_LANG, value) }

  var autoTranslateLyrics: Boolean
    get() = prefs.getBoolean(KEY_AUTO_TRANSLATE_LYRICS, false)
    set(value) = prefs.edit { putBoolean(KEY_AUTO_TRANSLATE_LYRICS, value) }

  var autoDownloadOnLike: Boolean
    get() = prefs.getBoolean(KEY_AUTO_DOWNLOAD_ON_LIKE, false)
    set(value) = prefs.edit { putBoolean(KEY_AUTO_DOWNLOAD_ON_LIKE, value) }

  var autoDownloadLimit: AutoDownloadLimit
    get() = AutoDownloadLimit.fromId(prefs.getString(KEY_AUTO_DOWNLOAD_LIMIT, null))
    set(value) = prefs.edit { putString(KEY_AUTO_DOWNLOAD_LIMIT, value.id) }

  // Echo-Music Audio DSP & Playback preferences
  var equalizerEnabled: Boolean
    get() = prefs.getBoolean(KEY_EQ_ENABLED, false)
    set(value) = prefs.edit { putBoolean(KEY_EQ_ENABLED, value) }

  var equalizerPresetId: String
    get() = prefs.getString(KEY_EQ_PRESET, "flat").orEmpty().ifBlank { "flat" }
    set(value) = prefs.edit { putString(KEY_EQ_PRESET, value) }

  var equalizerSimpleMode: Boolean
    get() = prefs.getBoolean(KEY_EQ_SIMPLE_MODE, true)
    set(value) = prefs.edit { putBoolean(KEY_EQ_SIMPLE_MODE, value) }

  var equalizerBandGains: List<Float>
    get() {
      val raw = prefs.getString(KEY_EQ_BANDS, null) ?: return List(10) { 0f }
      val parsed = raw.split(",").mapNotNull { it.trim().toFloatOrNull() }
      return List(10) { idx -> parsed.getOrElse(idx) { 0f }.coerceIn(-600f, 600f) }
    }
    set(values) {
      val serialized = List(10) { idx ->
        values.getOrElse(idx) { 0f }.coerceIn(-600f, 600f).toInt().toString()
      }.joinToString(",")
      prefs.edit { putString(KEY_EQ_BANDS, serialized) }
    }

  var reverbPreset: String
    get() = prefs.getString(KEY_REVERB_PRESET, "OFF").orEmpty().ifBlank { "OFF" }
    set(value) = prefs.edit { putString(KEY_REVERB_PRESET, value) }

  var stereoWidenerEnabled: Boolean
    get() = prefs.getBoolean(KEY_STEREO_WIDENER, false)
    set(value) = prefs.edit { putBoolean(KEY_STEREO_WIDENER, value) }

  var audioNormalizationEnabled: Boolean
    get() = prefs.getBoolean(KEY_AUDIO_NORM, true)
    set(value) = prefs.edit { putBoolean(KEY_AUDIO_NORM, value) }

  var skipSilenceEnabled: Boolean
    get() = prefs.getBoolean(KEY_SKIP_SILENCE, false)
    set(value) = prefs.edit { putBoolean(KEY_SKIP_SILENCE, value) }

  var keepScreenOn: Boolean
    get() = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false)
    set(value) = prefs.edit { putBoolean(KEY_KEEP_SCREEN_ON, value) }

  var autoLoadMore: Boolean
    get() = prefs.getBoolean(KEY_AUTO_LOAD_MORE, true)
    set(value) = prefs.edit { putBoolean(KEY_AUTO_LOAD_MORE, value) }

  var pauseOnMute: Boolean
    get() = prefs.getBoolean(KEY_PAUSE_ON_MUTE, false)
    set(value) = prefs.edit { putBoolean(KEY_PAUSE_ON_MUTE, value) }

  var downloadWifiOnly: Boolean
    get() = prefs.getBoolean(KEY_DOWNLOAD_WIFI_ONLY, false)
    set(value) = prefs.edit { putBoolean(KEY_DOWNLOAD_WIFI_ONLY, value) }

  // Music Flow settings
  var flowAutoplay: Boolean
    get() = prefs.getBoolean(KEY_FLOW_AUTOPLAY, true)
    set(value) = prefs.edit { putBoolean(KEY_FLOW_AUTOPLAY, value) }

  var flowAutoNext: Boolean
    get() = prefs.getBoolean(KEY_FLOW_AUTO_NEXT, true)
    set(value) = prefs.edit { putBoolean(KEY_FLOW_AUTO_NEXT, value) }

  var flowHideRecent: Boolean
    get() = prefs.getBoolean(KEY_FLOW_HIDE_RECENT, false)
    set(value) = prefs.edit { putBoolean(KEY_FLOW_HIDE_RECENT, value) }

  var flowAnimatedBackground: Boolean
    get() = prefs.getBoolean(KEY_FLOW_ANIMATED_BG, true)
    set(value) = prefs.edit { putBoolean(KEY_FLOW_ANIMATED_BG, value) }

  var flowShowLyrics: Boolean
    get() = prefs.getBoolean(KEY_FLOW_LYRICS, true)
    set(value) = prefs.edit { putBoolean(KEY_FLOW_LYRICS, value) }

  // Content & Privacy settings
  var contentLanguageFilter: String
    get() = prefs.getString(KEY_CONTENT_LANG, "all").orEmpty().ifBlank { "all" }
    set(value) = prefs.edit { putString(KEY_CONTENT_LANG, value) }

  var hideExplicitContent: Boolean
    get() = prefs.getBoolean(KEY_HIDE_EXPLICIT, false)
    set(value) = prefs.edit { putBoolean(KEY_HIDE_EXPLICIT, value) }

  var pauseListenHistory: Boolean
    get() = prefs.getBoolean(KEY_PAUSE_LISTEN_HISTORY, false)
    set(value) = prefs.edit { putBoolean(KEY_PAUSE_LISTEN_HISTORY, value) }

  var pauseSearchHistory: Boolean
    get() = prefs.getBoolean(KEY_PAUSE_SEARCH_HISTORY, false)
    set(value) = prefs.edit { putBoolean(KEY_PAUSE_SEARCH_HISTORY, value) }

  var disableScreenshots: Boolean
    get() = prefs.getBoolean(KEY_DISABLE_SCREENSHOTS, false)
    set(value) = prefs.edit { putBoolean(KEY_DISABLE_SCREENSHOTS, value) }

  var listenTogetherAutoApprove: Boolean
    get() = prefs.getBoolean(KEY_LT_AUTO_APPROVE, true)
    set(value) = prefs.edit { putBoolean(KEY_LT_AUTO_APPROVE, value) }

  var listenTogetherSmartResync: Boolean
    get() = prefs.getBoolean(KEY_LT_SMART_RESYNC, true)
    set(value) = prefs.edit { putBoolean(KEY_LT_SMART_RESYNC, value) }

  var highRefreshRateEnabled: Boolean
    get() = prefs.getBoolean(KEY_HIGH_REFRESH_RATE, true)
    set(value) = prefs.edit { putBoolean(KEY_HIGH_REFRESH_RATE, value) }

  @Volatile
  private var dailyStatsCache: MutableMap<String, Long>? = null

  // Listening summary daily buckets: `"YYYY-MM-DD:seconds,YYYY-MM-DD:seconds"`
  fun loadDailyListeningSeconds(): Map<String, Long> {
    dailyStatsCache?.let { return it.toMap() }
    val raw = prefs.getString(KEY_DAILY_LISTEN_STATS, null).orEmpty()
    val out = linkedMapOf<String, Long>()
    if (raw.isNotBlank()) {
      raw.split(",").forEach { entry ->
        val parts = entry.split(":")
        if (parts.size == 2) {
          val sec = parts[1].toLongOrNull()
          if (parts[0].isNotBlank() && sec != null && sec > 0L) {
            out[parts[0]] = sec
          }
        }
      }
    }
    dailyStatsCache = out
    return out.toMap()
  }

  fun addListeningSeconds(dayIso: String, deltaSeconds: Long) {
    if (dayIso.isBlank() || deltaSeconds <= 0L) return
    val current = (dailyStatsCache ?: loadDailyListeningSeconds().toMutableMap())
    current[dayIso] = (current[dayIso] ?: 0L) + deltaSeconds
    dailyStatsCache = current
    // Keep last 14 days
    val trimmed = current.entries.sortedBy { it.key }.takeLast(14)
    val serialized = trimmed.joinToString(",") { "${it.key}:${it.value}" }
    prefs.edit { putString(KEY_DAILY_LISTEN_STATS, serialized) }
  }

  fun clearDailyListeningStats() {
    dailyStatsCache = linkedMapOf()
    prefs.edit { remove(KEY_DAILY_LISTEN_STATS) }
  }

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
    private const val KEY_SIGNED_GUEST_TOKEN = "signed_guest_token_v1"
    private const val KEY_LIKED_IDS = "liked_ids"
    private const val KEY_FOLLOWED_ARTISTS = "followed_artists"
    private const val KEY_SAVED_ARTIST_TRACKS = "saved_artist_tracks_v1"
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
    private const val KEY_NEXT_ALARM_AT_MS = "notif_next_alarm_at_ms"
    private const val KEY_NOTIF_CYCLE_INDEX = "notif_cycle_idx"
    private const val KEY_LAST_LAUNCH_TAG = "notif_last_launch_tag_v1"
    private const val KEY_EQ_ENABLED = "eq_enabled_v1"
    private const val KEY_EQ_PRESET = "eq_preset_v1"
    private const val KEY_EQ_SIMPLE_MODE = "eq_simple_mode_v1"
    private const val KEY_EQ_BANDS = "eq_bands_v1"
    private const val KEY_REVERB_PRESET = "reverb_preset_v1"
    private const val KEY_STEREO_WIDENER = "stereo_widener_v1"
    private const val KEY_AUDIO_NORM = "audio_normalization_v1"
    private const val KEY_SKIP_SILENCE = "skip_silence_v1"
    private const val KEY_KEEP_SCREEN_ON = "keep_screen_on_v1"
    private const val KEY_AUTO_LOAD_MORE = "auto_load_more_v1"
    private const val KEY_PAUSE_ON_MUTE = "pause_on_mute_v1"
    private const val KEY_DOWNLOAD_WIFI_ONLY = "download_wifi_only_v1"
    private const val KEY_FLOW_AUTOPLAY = "flow_autoplay_v1"
    private const val KEY_FLOW_AUTO_NEXT = "flow_autonext_v1"
    private const val KEY_FLOW_HIDE_RECENT = "flow_hide_recent_v1"
    private const val KEY_FLOW_ANIMATED_BG = "flow_anim_bg_v1"
    private const val KEY_FLOW_LYRICS = "flow_lyrics_v1"
    private const val KEY_CONTENT_LANG = "content_lang_v1"
    private const val KEY_HIDE_EXPLICIT = "hide_explicit_v1"
    private const val KEY_PAUSE_LISTEN_HISTORY = "pause_listen_history_v1"
    private const val KEY_PAUSE_SEARCH_HISTORY = "pause_search_history_v1"
    private const val KEY_DISABLE_SCREENSHOTS = "disable_screenshots_v1"
    private const val KEY_LT_AUTO_APPROVE = "lt_auto_approve_v1"
    private const val KEY_LT_SMART_RESYNC = "lt_smart_resync_v1"
    private const val KEY_HIGH_REFRESH_RATE = "high_refresh_rate_v1"
    private const val KEY_DAILY_LISTEN_STATS = "daily_listen_stats_v1"
    private const val KEY_RECENT_NOTIFIED_SONG_KEYS = "notif_recent_song_keys_v1"
    private const val KEY_LAST_NOTIFIED_ARTIST = "notif_last_artist_v1"
    private const val KEY_APPEARANCE_MODE = "appearance_mode_v1"
    private const val KEY_THEME_PALETTE = "theme_palette_v1"
    private const val KEY_GLASS_ENABLED = "glass_enabled_v1"
    private const val KEY_GLASS_BLUR_DP = "glass_blur_dp_v1"
    private const val KEY_GLASS_OPACITY = "glass_opacity_v1"
    private const val KEY_GLASS_VIBRANCY = "glass_vibrancy_v1"
    private const val KEY_HAPTIC_INTENSITY = "haptic_intensity_v1"
    private const val KEY_REVERB_ROOM_SIZE = "reverb_room_size_v1"
    private const val KEY_REVERB_WET_MIX = "reverb_wet_mix_v1"
    private const val KEY_MANUAL_SKIP_CROSSFADE = "manual_skip_crossfade_v1"
    private const val KEY_CROSSMIX_STYLE = "crossmix_style_v1"
    private const val KEY_SHOW_BEST_PART = "show_best_part_v1"
    private const val KEY_TRANSLATE_LANG = "translate_lang_v1"
    private const val KEY_AUTO_TRANSLATE_LYRICS = "auto_translate_lyrics_v1"
    private const val KEY_AUTO_DOWNLOAD_ON_LIKE = "auto_download_on_like_v1"
    private const val KEY_AUTO_DOWNLOAD_LIMIT = "auto_download_limit_v1"
  }
}
