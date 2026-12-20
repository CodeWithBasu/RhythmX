package com.rhythmx.app.data

import android.app.DownloadManager
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.os.SystemClock
import android.provider.OpenableColumns
import com.rhythmx.app.BuildConfig
import com.rhythmx.app.model.AppUpdateMetadataDto
import com.rhythmx.app.model.ArtistAlbumDto
import com.rhythmx.app.model.ArtistProfileApiResponse
import com.rhythmx.app.model.ArtistProfileDto
import com.rhythmx.app.model.ArtistSearchApiResponse
import com.rhythmx.app.model.ArtistSummaryDto
import com.rhythmx.app.model.KaraokeMatcher
import com.rhythmx.app.model.LikeToggleResponse
import com.rhythmx.app.model.LikesResponse
import com.rhythmx.app.model.LyricLine
import com.rhythmx.app.model.LyricSearchUtils
import com.rhythmx.app.model.MetadataCleaner
import com.rhythmx.app.model.PartyRoomResponse
import com.rhythmx.app.model.PartySyncEngine
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.model.TrackInsights
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Collections
import java.util.LinkedHashMap
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit

data class LyricFetchResult(
  val lines: List<LyricLine>,
  val isSynced: Boolean,
  val provider: String? = null,
)

@Serializable
data class SongCreateBody(
  val title: String,
  val artist: String,
  val mood: String,
  val url: String,
  val imageUrl: String? = null,
  val language: String,
  val duration: Double,
)

@Serializable
private data class SongsBatchCreateBody(
  val tracks: List<SongCreateBody>,
)

@Serializable
private data class SongPatchBody(
  val id: String,
  val title: String,
  val artist: String,
  val language: String,
  val mood: String,
  val imageUrl: String? = null,
)

@Serializable
private data class LikeToggleBody(
  val songId: String,
  val liked: Boolean,
)

@Serializable
private data class PartyCreateBody(
  val song: SongDto,
  val currentTime: Double,
  val isPlaying: Boolean,
)

@Serializable
private data class PartyUpdateBody(
  val id: String,
  val hostKey: String,
  val song: SongDto? = null,
  val currentTime: Double,
  val isPlaying: Boolean,
  val playbackRate: Float = 1f,
  val syncSeq: Long = 0L,
  val updatedAt: Long? = null,
)

@Serializable
private data class PartyPingResponse(
  val serverTime: Long = 0L,
)

@Serializable
private data class ContactBody(
  val name: String,
  val email: String,
  val message: String,
)

@Serializable
private data class LrcLibCandidate(
  val syncedLyrics: String? = null,
  val plainLyrics: String? = null,
  val duration: Double? = null,
)

@Serializable
private data class BackendLyricsResponse(
  val provider: String? = null,
  val syncedLyrics: String? = null,
  val plainLyrics: String? = null,
)

@Serializable
private data class BetterLyricsResponse(
  val ttml: String? = null,
)

@Serializable
private data class YouLyLineDto(
  val text: String? = null,
  val time: Double? = null,
)

@Serializable
private data class YouLyResponse(
  val syncedLyrics: String? = null,
  val plainLyrics: String? = null,
  val lyrics: List<YouLyLineDto>? = null,
)

@Serializable
private data class UnisonLyricsData(
  val lyrics: String? = null,
)

@Serializable
private data class UnisonResponse(
  val success: Boolean = false,
  val data: UnisonLyricsData? = null,
)

@Serializable
private data class CloudinaryUploadResponse(
  val secure_url: String? = null,
)

@Serializable
private data class PresignUploadRequestBody(
  val fileName: String,
  val contentType: String,
  val resourceType: String,
  val fileSize: Long? = null,
)

@Serializable
private data class PresignUploadResponse(
  val provider: String = "cloudinary",
  val uploadUrl: String? = null,
  val publicUrl: String? = null,
  val contentType: String? = null,
)

@Serializable
private data class DiscoverApiResponse(
  val tracks: List<SongDto> = emptyList(),
)

private fun <K, V> boundedLruMap(maxEntries: Int): MutableMap<K, V> =
  Collections.synchronizedMap(
    object : LinkedHashMap<K, V>(maxEntries.coerceAtLeast(16), 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > maxEntries
    },
  )

/**
 * Pure Kotlin HTTP & metadata layer backing RhythmX REST APIs, Pusher auth, LRCLIB synced lyrics,
 * iTunes/Wikipedia enrichment, streamed Cloudinary/R2 uploads, and local audio extraction.
 */
class RhythmXApi(
  private val context: Context? = null,
) {
  val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    encodeDefaults = true
    explicitNulls = false
  }

  val httpClient: OkHttpClient = getOrCreateSharedHttpClient(context?.applicationContext)

  private val catalogClient: OkHttpClient = httpClient.newBuilder()
    .readTimeout(20, TimeUnit.SECONDS)
    .callTimeout(25, TimeUnit.SECONDS)
    .build()

  private val metadataClient: OkHttpClient = httpClient.newBuilder()
    .connectTimeout(4, TimeUnit.SECONDS)
    .readTimeout(5, TimeUnit.SECONDS)
    .callTimeout(8, TimeUnit.SECONDS)
    .build()

  val baseUrl: String = BuildConfig.API_BASE_URL.trimEnd('/')

  private val insightsCache = boundedLruMap<String, TrackInsights>(100)
  private val lyricsCache = boundedLruMap<String, LyricFetchResult>(160)
  private val karaokeCache = boundedLruMap<String, List<SongDto>>(120)
  private val clockLock = Any()

  @Volatile
  private var clockEstimate = PartySyncEngine.ClockEstimate()

  fun estimatedServerNowMs(): Long =
    PartySyncEngine.estimateServerNowMs(clockEstimate, SystemClock.elapsedRealtime())

  val isClockCalibrated: Boolean
    get() = clockEstimate.calibrated

  val estimatedBestRttMs: Long
    get() = clockEstimate.bestRttMs

  private fun recordClock(t0MonoMs: Long, serverTimeMs: Long, t1MonoMs: Long) {
    if (serverTimeMs <= 0L) return
    synchronized(clockLock) {
      clockEstimate = PartySyncEngine.recordClockSample(clockEstimate, t0MonoMs, serverTimeMs, t1MonoMs)
    }
  }

  suspend fun calibrateServerClock(samples: Int = 3) = withContext(Dispatchers.IO) {
    repeat(samples.coerceIn(1, 5)) {
      val t0 = SystemClock.elapsedRealtime()
      val req = Request.Builder()
        .url("$baseUrl/api/party?ping=1")
        .header("Cache-Control", "no-cache")
        .get()
        .build()
      val raw = executeMetadataRaw(req)
      val t1 = SystemClock.elapsedRealtime()
      if (raw != null) {
        runCatching {
          val ping = json.decodeFromString(PartyPingResponse.serializer(), raw)
          recordClock(t0, ping.serverTime, t1)
        }
      }
    }
  }

  suspend fun fetchSongs(): List<SongDto> = fetchSongsIncremental {}

  /**
   * Searches millions of English, Hindi (New + 90s), Odia, Punjabi & Instrumental songs on demand
   * via RhythmX `/api/discover`, falling back to direct client-side Saavn DES resolution if needed.
   */
  suspend fun searchUnlimitedCatalog(
    query: String = "",
    category: String = "trending",
    limit: Int = 24,
    seed: Long? = null,
    nocache: Boolean = false,
  ): List<SongDto> = withContext(Dispatchers.IO) {
    val cleanQuery = query.trim()
    val safeLimit = limit.coerceIn(1, 30)
    val url = buildString {
      append("$baseUrl/api/discover?limit=$safeLimit")
      if (cleanQuery.isNotBlank()) {
        append("&q=${encodeParam(cleanQuery)}")
      } else {
        append("&category=${encodeParam(category.ifBlank { "trending" })}")
        if (seed != null && seed > 0L) append("&seed=$seed")
      }
      if (nocache) {
        append("&fresh=1")
        if (seed == null) append("&seed=${(System.currentTimeMillis() / 1000L) % 97L + 1L}")
      }
    }
    val backendTracks = runCatching {
      val req = Request.Builder()
        .url(url)
        .header("Accept", "application/json")
        .apply {
          if (nocache) header("Cache-Control", "no-cache")
        }
        .get()
        .build()
      executeJson(req) { raw ->
        json.decodeFromString(DiscoverApiResponse.serializer(), raw).tracks
      }
    }.getOrNull()

    if (!backendTracks.isNullOrEmpty() || !BuildConfig.ENABLE_DIRECT_SCRAPER) {
      return@withContext backendTracks.orEmpty()
    }

    val effectiveQuery = cleanQuery.ifBlank {
      when (category.lowercase(Locale.US)) {
        "odia" -> "Humane Sagar"
        "hindi90s" -> "Kumar Sanu"
        "punjabi" -> "Diljit Dosanjh"
        "english" -> "The Weeknd"
        "instrumental" -> "Lofi Piano"
        else -> "Arijit Singh"
      }
    }
    val directTracks = fetchSaavnDirectFallback(effectiveQuery, safeLimit)
    if (cleanQuery.isNotBlank() &&
      (LyricSearchUtils.isLikelyLyricQuery(cleanQuery) ||
        (cleanQuery.contains(' ') && !LyricSearchUtils.hasStrongTitleOrArtistMatch(directTracks, cleanQuery)) ||
        (directTracks.isEmpty() && cleanQuery.length >= 5))
    ) {
      val lyricHits = fetchLyricDirectFallback(cleanQuery)
      if (lyricHits.isNotEmpty()) {
        return@withContext (lyricHits + directTracks).distinctBy { it.songKey }
      }
    }
    directTracks
  }

  /**
   * Resolves genuine studio karaoke / instrumental backing tracks for Sing Studio in parallel
   * without backend original-song reranking burying them. Returns up to 6 verified matches.
   */
  suspend fun fetchKaraokeTracks(song: SongDto): List<SongDto> = withContext(Dispatchers.IO) {
    if (!BuildConfig.ENABLE_DIRECT_SCRAPER) return@withContext emptyList()
    val cacheKey = "${song.songKey}|${KaraokeMatcher.cleanBaseTitle(song).lowercase(Locale.US)}"
    karaokeCache[cacheKey]?.let { return@withContext it }
    val queries = KaraokeMatcher.buildQueries(song)
    if (queries.isEmpty()) return@withContext emptyList()
    val pooled = coroutineScope {
      queries.map { q ->
        async(Dispatchers.IO) { fetchSaavnDirectFallback(q, 10) }
      }.awaitAll().flatten()
    }
    val ranked = KaraokeMatcher.rankCandidates(song, pooled, maxResults = 6)
    karaokeCache[cacheKey] = ranked
    ranked
  }

  /** Searches JioSaavn directly for user-typed karaoke/instrumental/flute/piano backing tracks. */
  suspend fun searchCustomKaraokeTracks(query: String, limit: Int = 10): List<SongDto> = withContext(Dispatchers.IO) {
    if (!BuildConfig.ENABLE_DIRECT_SCRAPER) return@withContext emptyList()
    val clean = query.trim()
    if (clean.length < 2) return@withContext emptyList()
    fetchSaavnDirectFallback(clean, limit.coerceIn(1, 15))
  }

  private fun fetchLyricDirectFallback(rawQuery: String): List<SongDto> = runCatching {
    val ua = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    val bodyJson = org.json.JSONObject().apply {
      put(
        "context",
        org.json.JSONObject().put(
          "client",
          org.json.JSONObject()
            .put("clientName", "WEB_REMIX")
            .put("clientVersion", "1.20241120.01.00")
            .put("hl", "en")
            .put("gl", "IN"),
        ),
      )
      put("query", rawQuery)
    }.toString()

    val req = Request.Builder()
      .url("https://music.youtube.com/youtubei/v1/search?prettyPrint=false")
      .header("User-Agent", ua)
      .header("Origin", "https://music.youtube.com")
      .header("Referer", "https://music.youtube.com/")
      .post(bodyJson.toRequestBody("application/json".toMediaType()))
      .build()
    val raw = executeMetadataRaw(req) ?: return emptyList()
    val pairs = ArrayList<Pair<String, String>>(12)
    extractYtmTitlePairs(json.parseToJsonElement(raw), pairs)

    val cleaned = pairs
      .mapNotNull { (title, sub) ->
        val artistHint = if ('•' in sub) {
          sub.split('•').map { it.trim() }.firstOrNull {
            it.isNotBlank() && !it.equals("song", true) && !it.equals("video", true) && !Regex("""^\d+:\d+$""").matches(it)
          }.orEmpty()
        } else {
          sub
        }
        LyricSearchUtils.sanitizeYouTubeCandidate(title, artistHint, rawQuery)
      }
      .distinctBy { it.first.lowercase() }
      .take(3)

    val snippet = rawQuery.trim().let { if (it.length > 76) "${it.take(73).trim()}..." else it }
    cleaned.flatMapIndexed { idx, (candTitle, candSearchQuery) ->
      val found = fetchSaavnDirectFallback(candSearchQuery, 5)
        .filter { LyricSearchUtils.doesTrackMatchCandidate(it, candTitle) }
        .ifEmpty {
          fetchSaavnDirectFallback(candTitle, 5).filter { LyricSearchUtils.doesTrackMatchCandidate(it, candTitle) }
        }
      val boost = (1650 - idx * 160).coerceAtLeast(920)
      found.map { song ->
        val showBadge = !LyricSearchUtils.hasStrongTitleOrArtistMatch(listOf(song), rawQuery)
        song.copy(
          lyricScore = boost,
          matchedLyric = if (showBadge) snippet else song.matchedLyric,
        )
      }
    }
  }.getOrDefault(emptyList())

  private fun extractYtmTitlePairs(
    element: kotlinx.serialization.json.JsonElement,
    out: MutableList<Pair<String, String>>,
    depth: Int = 0,
  ) {
    if (depth > 20 || out.size >= 16) return
    when (element) {
      is JsonArray -> element.forEach { extractYtmTitlePairs(it, out, depth + 1) }
      is JsonObject -> {
        (element["musicCardShelfRenderer"] as? JsonObject)?.let { card ->
          val t = card["title"]?.jsonObject?.get("runs")?.jsonArray
            ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }?.joinToString("")?.trim().orEmpty()
          val s = card["subtitle"]?.jsonObject?.get("runs")?.jsonArray
            ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }?.joinToString("")?.trim().orEmpty()
          if (t.isNotBlank()) out.add(t to s)
        }
        (element["musicResponsiveListItemRenderer"] as? JsonObject)?.get("flexColumns")?.jsonArray?.let { cols ->
          val t = cols.getOrNull(0)?.jsonObject?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
            ?.get("text")?.jsonObject?.get("runs")?.jsonArray
            ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }?.joinToString("")?.trim().orEmpty()
          val s = cols.getOrNull(1)?.jsonObject?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
            ?.get("text")?.jsonObject?.get("runs")?.jsonArray
            ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }?.joinToString("")?.trim().orEmpty()
          if (t.isNotBlank()) out.add(t to s)
        }
        element.values.forEach { extractYtmTitlePairs(it, out, depth + 1) }
      }
      else -> Unit
    }
  }

  private fun fetchSaavnDirectFallback(query: String, limit: Int): List<SongDto> = runCatching {
    val ua = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
    val searchReq = Request.Builder()
      .url("https://www.jiosaavn.com/api.php?__call=search.getResults&_format=json&_marker=0&cc=in&includeMetaTags=1&n=$limit&p=1&q=${encodeParam(query)}")
      .header("User-Agent", ua)
      .get()
      .build()
    val searchRaw = executeMetadataRaw(searchReq) ?: return emptyList()
    val ids = json.parseToJsonElement(searchRaw).jsonObject["results"]?.jsonArray
      ?.mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.content?.trim()?.takeIf { id -> id.isNotBlank() } }
      ?.take(limit)
      .orEmpty()
    if (ids.isEmpty()) return emptyList()

    val detReq = Request.Builder()
      .url("https://www.jiosaavn.com/api.php?__call=song.getDetails&cc=in&_marker=0%3F_marker%3D0&_format=json&pids=${encodeParam(ids.joinToString(","))}")
      .header("User-Agent", ua)
      .get()
      .build()
    val detRaw = executeMetadataRaw(detReq) ?: return emptyList()
    val detObj = json.parseToJsonElement(detRaw).jsonObject

    ids.mapNotNull { id ->
      val item = detObj[id]?.jsonObject ?: return@mapNotNull null
      val encUrl = item["encrypted_media_url"]?.jsonPrimitive?.content ?: return@mapNotNull null
      val is320 = item["320kbps"]?.jsonPrimitive?.content?.equals("true", ignoreCase = true) == true
      val decrypted = decryptDesBase64("38346591", encUrl)
        ?.replace("http://", "https://")
        ?.replace("_96.mp4", if (is320) "_320.mp4" else "_160.mp4")
        ?: return@mapNotNull null
      val title = decodeBasicHtml(item["song"]?.jsonPrimitive?.content ?: item["title"]?.jsonPrimitive?.content.orEmpty())
      if (title.isBlank()) return@mapNotNull null
      val artist = decodeBasicHtml(
        item["primary_artists"]?.jsonPrimitive?.content
          ?: item["singers"]?.jsonPrimitive?.content
          ?: "Unknown Artist",
      )
      val img = item["image"]?.jsonPrimitive?.content
        ?.replace("150x150", "500x500")
        ?.replace("http://", "https://")
      val lang = item["language"]?.jsonPrimitive?.content?.trim()
        ?.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
        ?: "Unknown"
      val dur = item["duration"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0
      SongDto(
        id = "saavn-$id",
        title = title,
        artist = artist.ifBlank { "Unknown Artist" },
        language = lang,
        url = decrypted,
        imageUrl = img,
        duration = dur,
        isExternal = true,
      )
    }
  }.getOrDefault(emptyList())

  private fun decryptDesBase64(keyUtf8: String, cipherBase64: String): String? = runCatching {
    val cipher = javax.crypto.Cipher.getInstance("DES/ECB/PKCS5Padding")
    val keySpec = javax.crypto.spec.SecretKeySpec(keyUtf8.toByteArray(Charsets.UTF_8).copyOf(8), "DES")
    cipher.init(javax.crypto.Cipher.DECRYPT_MODE, keySpec)
    val decoded = android.util.Base64.decode(cipherBase64, android.util.Base64.DEFAULT)
    String(cipher.doFinal(decoded), Charsets.UTF_8)
  }.getOrNull()

  private fun decodeBasicHtml(raw: String): String =
    raw.replace("&quot;", "\"")
      .replace("&amp;", "&")
      .replace("&#039;", "'")
      .replace("&apos;", "'")
      .trim()

  private fun upgradeSaavnImage(raw: String?): String? {
    val clean = raw?.trim().orEmpty()
    val lower = clean.lowercase(Locale.US)
    if (
      clean.isBlank() ||
      lower.contains("artist-default") ||
      lower.contains("default-film") ||
      lower.contains("share-image") ||
      lower.contains("placeholder")
    ) {
      return null
    }
    return clean
      .replace("http://", "https://")
      .replace(Regex("_\\d+x\\d+\\."), "_500x500.")
      .replace(Regex("-\\d+x\\d+\\."), "-500x500.")
  }

  /** Checks RAM cache for an instant 0ms artist search match before hitting the network. */
  fun cachedArtistSearch(query: String): List<ArtistSummaryDto>? {
    val norm = query.trim().lowercase(Locale.US)
    if (norm.length < 2) return null
    return artistSearchCache[norm]
  }

  /** Checks RAM cache for an instant 0ms Artist Profile render (including typo aliases). */
  fun cachedArtistProfile(artistId: String? = null, artistName: String = ""): ArtistProfileDto? {
    val cid = artistId?.trim().orEmpty()
    if (cid.isNotBlank()) artistProfileCache["id:$cid:p0"]?.let { return it }
    val cname = artistName.trim().lowercase(Locale.US)
    if (cname.isNotBlank()) artistProfileCache["name:$cname:p0"]?.let { return it }
    return null
  }

  /** Pre-warms HTTPS/HTTP2 socket to the RhythmX backend edge so search calls start instantaneously. */
  suspend fun warmEdgeConnection() = withContext(Dispatchers.IO) {
    runCatching {
      val req = Request.Builder().url("$baseUrl/api/party?ping=1").get().build()
      executeMetadataRaw(req)
    }
  }

  /** Searches artists (supporting misspelled/fuzzy artist names cleanly) via `/api/artist` with cache + JioSaavn fallback. */
  suspend fun searchArtists(query: String): List<ArtistSummaryDto> = withContext(Dispatchers.IO) {
    val q = query.trim()
    if (q.length < 2) return@withContext emptyList()
    val normKey = q.lowercase(Locale.US)
    artistSearchCache[normKey]?.let { return@withContext it }

    val url = "$baseUrl/api/artist?q=${encodeParam(q)}"
    val backendRaw = executeMetadataRaw(
      Request.Builder().url(url).header("Accept", "application/json").get().build(),
    )
    val backend = backendRaw?.let { raw ->
      runCatching { json.decodeFromString(ArtistSearchApiResponse.serializer(), raw).artists }.getOrNull()
    }
    if (!backend.isNullOrEmpty() || !BuildConfig.ENABLE_DIRECT_SCRAPER) {
      if (!backend.isNullOrEmpty()) artistSearchCache[normKey] = backend
      return@withContext backend.orEmpty()
    }

    // Direct client fallback if backend offline or timed out
    val direct = runCatching {
      val ua = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
      val autoReq = Request.Builder()
        .url("https://www.jiosaavn.com/api.php?__call=autocomplete.get&_format=json&_marker=0&cc=in&query=${encodeParam(q)}")
        .header("User-Agent", ua)
        .get()
        .build()
      val raw = executeMetadataRaw(autoReq) ?: return@runCatching emptyList()
      val root = json.parseToJsonElement(raw).jsonObject
      val list = mutableListOf<ArtistSummaryDto>()
      val seen = HashSet<String>()
      fun collectArray(arr: JsonArray?) {
        arr?.forEach { elem ->
          val obj = elem.jsonObject
          if (obj["type"]?.jsonPrimitive?.content != "artist") return@forEach
          val id = obj["id"]?.jsonPrimitive?.content?.trim().orEmpty()
          val name = decodeBasicHtml(obj["title"]?.jsonPrimitive?.content ?: obj["name"]?.jsonPrimitive?.content.orEmpty())
          if (id.isNotBlank() && name.isNotBlank() && seen.add(id)) {
            list += ArtistSummaryDto(
              id = id,
              name = name,
              imageUrl = upgradeSaavnImage(obj["image"]?.jsonPrimitive?.content),
              subtitle = decodeBasicHtml(obj["description"]?.jsonPrimitive?.content ?: "Artist"),
              isVerified = obj["entity"]?.jsonPrimitive?.content == "1",
              shareUrl = obj["url"]?.jsonPrimitive?.content,
            )
          }
        }
      }
      collectArray(root["topquery"]?.jsonObject?.get("data")?.jsonArray)
      collectArray(root["artists"]?.jsonObject?.get("data")?.jsonArray)
      list.take(6)
    }.getOrDefault(emptyList())
    if (direct.isNotEmpty()) artistSearchCache[normKey] = direct
    direct
  }

  /** Fetches full artist details, latest releases, albums, singles, bio & paginated songs (cached in RAM). */
  suspend fun fetchArtistProfile(
    artistId: String? = null,
    artistName: String = "",
    page: Int = 0,
  ): ArtistProfileDto? = withContext(Dispatchers.IO) {
    val cleanId = artistId?.trim().orEmpty()
    val cleanName = artistName.trim()
    if (cleanId.isBlank() && cleanName.isBlank()) return@withContext null

    if (cleanId.isNotBlank()) {
      artistProfileCache["id:$cleanId:p$page"]?.let { return@withContext it }
    }
    if (cleanName.isNotBlank()) {
      artistProfileCache["name:${cleanName.lowercase(Locale.US)}:p$page"]?.let { return@withContext it }
    }

    val url = buildString {
      append("$baseUrl/api/artist?page=$page")
      if (cleanId.isNotBlank()) append("&id=${encodeParam(cleanId)}")
      if (cleanName.isNotBlank()) append("&name=${encodeParam(cleanName)}")
    }
    val backendRaw = executeMetadataRaw(
      Request.Builder().url(url).header("Accept", "application/json").get().build(),
    )
    val backend = backendRaw?.let { raw ->
      runCatching { json.decodeFromString(ArtistProfileApiResponse.serializer(), raw).profile }.getOrNull()
    }
    if (backend != null || !BuildConfig.ENABLE_DIRECT_SCRAPER) {
      if (backend != null) cacheArtistProfileResult(backend, cleanId, cleanName, page)
      return@withContext backend
    }

    // Direct JioSaavn fallback
    runCatching {
      val splitCredits = cleanName
        .split(Regex("\\s*(?:,|&|\\bfeat\\.?\\b|\\bft\\.?\\b|\\bfeaturing\\b|\\band\\b|\\bx\\b|/|\\+)\\s*", RegexOption.IGNORE_CASE))
        .map { it.trim() }
        .filter { it.length >= 2 }
      val resolvedCand = if (cleanId.isNotBlank()) {
        null
      } else {
        val candidates = if (splitCredits.size > 1) {
          splitCredits.take(3).flatMap { searchArtists(it) }
        } else {
          searchArtists(cleanName)
        }
        candidates.firstOrNull { !it.imageUrl.isNullOrBlank() && it.isVerified }
          ?: candidates.firstOrNull { !it.imageUrl.isNullOrBlank() }
          ?: candidates.firstOrNull()
      }
      val targetId = cleanId.ifBlank { resolvedCand?.id.orEmpty() }
      if (targetId.isBlank()) return@runCatching null
      val ua = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
      val req = Request.Builder()
        .url("https://www.jiosaavn.com/api.php?__call=artist.getArtistPageDetails&_format=json&_marker=0&api_version=4&ctx=web6dot0&artistId=${encodeParam(targetId)}&n_song=30&n_album=16&page=$page")
        .header("User-Agent", ua)
        .get()
        .build()
      val raw = executeMetadataRaw(req) ?: return@runCatching null
      val obj = json.parseToJsonElement(raw).jsonObject
      val name = decodeBasicHtml(obj["name"]?.jsonPrimitive?.content.orEmpty()).ifBlank { return@runCatching null }

      fun parseSongElem(el: JsonObject): SongDto? {
        val sid = el["id"]?.jsonPrimitive?.content?.trim().orEmpty()
        val sTitle = decodeBasicHtml(el["title"]?.jsonPrimitive?.content ?: el["song"]?.jsonPrimitive?.content.orEmpty())
        val more = el["more_info"]?.jsonObject ?: el
        val enc = more["encrypted_media_url"]?.jsonPrimitive?.content ?: el["encrypted_media_url"]?.jsonPrimitive?.content.orEmpty()
        val is320 = (more["320kbps"]?.jsonPrimitive?.content ?: el["320kbps"]?.jsonPrimitive?.content).equals("true", true)
        val dec = decryptDesBase64("38346591", enc)?.replace("http://", "https://")
          ?.replace("_96.mp4", if (is320) "_320.mp4" else "_160.mp4") ?: return null
        if (sid.isBlank() || sTitle.isBlank()) return null
        val artistLine = decodeBasicHtml(more["music"]?.jsonPrimitive?.content ?: name).ifBlank { name }
        val lang = el["language"]?.jsonPrimitive?.content?.replaceFirstChar { it.uppercase() } ?: "Unknown"
        val dur = more["duration"]?.jsonPrimitive?.content?.toDoubleOrNull()
          ?: el["duration"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0
        val year = el["year"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotBlank() }
        return SongDto(
          id = "saavn-$sid",
          title = sTitle,
          artist = artistLine,
          language = lang,
          mood = year,
          url = dec,
          imageUrl = upgradeSaavnImage(el["image"]?.jsonPrimitive?.content),
          duration = dur,
          isExternal = true,
        )
      }

      fun parseAlbums(arr: JsonArray?, single: Boolean): List<ArtistAlbumDto> =
        arr?.mapNotNull { elem ->
          val o = elem.jsonObject
          val aid = o["id"]?.jsonPrimitive?.content?.trim().orEmpty()
          val atitle = decodeBasicHtml(o["title"]?.jsonPrimitive?.content.orEmpty())
          if (aid.isBlank() || atitle.isBlank()) return@mapNotNull null
          ArtistAlbumDto(
            id = aid,
            title = atitle,
            subtitle = decodeBasicHtml(o["subtitle"]?.jsonPrimitive?.content.orEmpty()),
            imageUrl = upgradeSaavnImage(o["image"]?.jsonPrimitive?.content),
            year = o["year"]?.jsonPrimitive?.content.orEmpty(),
            language = o["language"]?.jsonPrimitive?.content.orEmpty(),
            isSingle = single,
          )
        }.orEmpty()

      val songs = obj["topSongs"]?.jsonArray?.mapNotNull { parseSongElem(it.jsonObject) }.orEmpty()
      ArtistProfileDto(
        id = obj["artistId"]?.jsonPrimitive?.content ?: targetId,
        name = name,
        imageUrl = upgradeSaavnImage(obj["image"]?.jsonPrimitive?.content),
        subtitle = decodeBasicHtml(obj["subtitle"]?.jsonPrimitive?.content ?: "Artist"),
        followerCount = obj["follower_count"]?.jsonPrimitive?.content.orEmpty(),
        monthlyListeners = obj["fan_count"]?.jsonPrimitive?.content.orEmpty(),
        isVerified = obj["isVerified"]?.jsonPrimitive?.content.equals("true", true),
        dominantLanguage = obj["dominantLanguage"]?.jsonPrimitive?.content.orEmpty(),
        topSongs = songs,
        latestReleases = parseAlbums(obj["latest_release"]?.jsonArray, false),
        topAlbums = parseAlbums(obj["topAlbums"]?.jsonArray, false),
        singles = parseAlbums(obj["singles"]?.jsonArray, true),
        hasMoreSongs = songs.size >= 20,
      ).also { cacheArtistProfileResult(it, cleanId, cleanName, page) }
    }.getOrNull()
  }

  private fun cacheArtistProfileResult(
    profile: ArtistProfileDto,
    requestedId: String,
    requestedName: String,
    page: Int,
  ) {
    if (profile.id.isNotBlank()) artistProfileCache["id:${profile.id}:p$page"] = profile
    if (requestedId.isNotBlank()) artistProfileCache["id:$requestedId:p$page"] = profile
    if (profile.name.isNotBlank()) artistProfileCache["name:${profile.name.lowercase(Locale.US)}:p$page"] = profile
    if (requestedName.isNotBlank()) artistProfileCache["name:${requestedName.lowercase(Locale.US)}:p$page"] = profile
  }

  /** Fetches playable tracks inside any Album / Single / Latest Release card (with RAM cache). */
  suspend fun fetchAlbumTracks(albumId: String): List<SongDto> = withContext(Dispatchers.IO) {
    val cleanId = albumId.trim()
    if (cleanId.isBlank()) return@withContext emptyList()
    albumTracksCache[cleanId]?.let { return@withContext it }

    val url = "$baseUrl/api/artist?albumId=${encodeParam(cleanId)}"
    val backendRaw = executeMetadataRaw(
      Request.Builder().url(url).header("Accept", "application/json").get().build(),
    )
    val backend = backendRaw?.let { raw ->
      runCatching { json.decodeFromString(ArtistProfileApiResponse.serializer(), raw).tracks }.getOrNull()
    }
    if (!backend.isNullOrEmpty() || !BuildConfig.ENABLE_DIRECT_SCRAPER) {
      if (!backend.isNullOrEmpty()) albumTracksCache[cleanId] = backend
      return@withContext backend.orEmpty()
    }

    runCatching {
      val ua = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
      val req = Request.Builder()
        .url("https://www.jiosaavn.com/api.php?__call=content.getAlbumDetails&_format=json&_marker=0&api_version=4&ctx=web6dot0&albumid=${encodeParam(cleanId)}")
        .header("User-Agent", ua)
        .get()
        .build()
      val raw = executeMetadataRaw(req) ?: return@runCatching emptyList()
      val obj = json.parseToJsonElement(raw).jsonObject
      val listArr = obj["list"]?.jsonArray ?: obj["songs"]?.jsonArray ?: return@runCatching emptyList()
      listArr.mapNotNull { el ->
        val o = el.jsonObject
        val sid = o["id"]?.jsonPrimitive?.content?.trim().orEmpty()
        val sTitle = decodeBasicHtml(o["title"]?.jsonPrimitive?.content ?: o["song"]?.jsonPrimitive?.content.orEmpty())
        val more = o["more_info"]?.jsonObject ?: o
        val enc = more["encrypted_media_url"]?.jsonPrimitive?.content ?: o["encrypted_media_url"]?.jsonPrimitive?.content.orEmpty()
        val is320 = (more["320kbps"]?.jsonPrimitive?.content ?: o["320kbps"]?.jsonPrimitive?.content).equals("true", true)
        val dec = decryptDesBase64("38346591", enc)?.replace("http://", "https://")
          ?.replace("_96.mp4", if (is320) "_320.mp4" else "_160.mp4") ?: return@mapNotNull null
        if (sid.isBlank() || sTitle.isBlank()) return@mapNotNull null
        SongDto(
          id = "saavn-$sid",
          title = sTitle,
          artist = decodeBasicHtml(more["music"]?.jsonPrimitive?.content ?: o["subtitle"]?.jsonPrimitive?.content ?: "Artist"),
          language = o["language"]?.jsonPrimitive?.content?.replaceFirstChar { it.uppercase() } ?: "Unknown",
          url = dec,
          imageUrl = upgradeSaavnImage(o["image"]?.jsonPrimitive?.content),
          duration = more["duration"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0,
          isExternal = true,
        )
      }
    }.getOrDefault(emptyList()).also {
      if (it.isNotEmpty()) albumTracksCache[cleanId] = it
    }
  }

  /**
   * Loads catalog pages cleanly (`limit=15`), streaming the first batch immediately to the UI
   * and sub-chunking any oversized batch (e.g. inline data-URI documents) so all songs appear fast.
   */
  suspend fun fetchSongsIncremental(
    onBatch: suspend (List<SongDto>) -> Unit,
  ): List<SongDto> = withContext(Dispatchers.IO) {
    val pageSize = 30
    var skip = 0
    val accumulated = ArrayList<SongDto>(128)
    val seen = HashSet<String>()
    var consecutiveFailures = 0

    while (skip < 25000) {
      val pageResult = runCatching { fetchSongsPage(skip = skip, limit = pageSize) }
      val items = pageResult.getOrNull()
      if (items != null) {
        consecutiveFailures = 0
        for (song in items) {
          if (seen.add(song.songKey)) accumulated += song
        }
        if (accumulated.isNotEmpty()) {
          onBatch(accumulated.toList())
        }
        if (items.size < pageSize) break
        skip += pageSize
      } else {
        val retryItems = runCatching { fetchSongsPage(skip = skip, limit = pageSize) }.getOrNull()
        if (retryItems != null) {
          consecutiveFailures = 0
          for (song in retryItems) {
            if (seen.add(song.songKey)) accumulated += song
          }
          if (accumulated.isNotEmpty()) onBatch(accumulated.toList())
          if (retryItems.size < pageSize) break
          skip += pageSize
        } else {
          consecutiveFailures++
          if (accumulated.isEmpty() || consecutiveFailures >= 2) {
            if (accumulated.isEmpty()) throw pageResult.exceptionOrNull() ?: IOException("Unable to load catalog")
            break
          }
          skip += pageSize
        }
      }
    }
    accumulated.toList()
  }

  private fun fetchSongsPage(skip: Int, limit: Int): List<SongDto> {
    val req = Request.Builder()
      .url("$baseUrl/api/songs?skip=$skip&limit=$limit")
      .header("Accept", "application/json")
      .get()
      .build()
    catalogClient.newCall(req).execute().use { response ->
      val body = response.body?.string().orEmpty()
      if (!response.isSuccessful) {
        throw IOException("HTTP ${response.code}: ${response.message}")
      }
      return decodeSongsArraySafely(body)
    }
  }

  fun decodeSongsArraySafely(rawJson: String): List<SongDto> {
    val arr = runCatching { json.parseToJsonElement(rawJson).jsonArray }.getOrNull() ?: return emptyList()
    return arr.mapNotNull { elem ->
      val parsed = runCatching { json.decodeFromJsonElement(SongDto.serializer(), elem) }.getOrNull()
        ?: return@mapNotNull null
      val idVal = parsed.resolvedId
      val normalizedUrl = if (parsed.url.startsWith("data:") && idVal.isNotBlank()) {
        "/api/songs/$idVal/stream"
      } else {
        parsed.url
      }
      val normalizedTitle = parsed.title.ifBlank { return@mapNotNull null }
      parsed.copy(
        id = idVal,
        title = normalizedTitle,
        url = normalizedUrl,
      )
    }
  }

  suspend fun lookupArtworkCached(rawTitle: String): String? =
    Companion.lookupArtworkCached(rawTitle)

  suspend fun createSong(
    token: String,
    title: String,
    artist: String,
    language: String,
    mood: String,
    url: String,
    imageUrl: String?,
    duration: Double,
  ): SongDto? = withContext(Dispatchers.IO) {
    val payload = json.encodeToString(
      SongCreateBody.serializer(),
      SongCreateBody(
        title = title.trim(),
        artist = artist.trim().ifBlank { "Unknown Artist" },
        mood = mood.trim().ifBlank { "All Hits" },
        url = url,
        imageUrl = imageUrl?.takeIf { it.isNotBlank() },
        language = language.trim().ifBlank { "Unknown" },
        duration = duration,
      ),
    )
    val req = Request.Builder()
      .url("$baseUrl/api/songs")
      .header("Authorization", "Bearer $token")
      .post(payload.toRequestBody(JSON_MEDIA))
      .build()
    executeJson(req) { body ->
      val obj = json.parseToJsonElement(body).jsonObject
      obj["song"]?.let { json.decodeFromJsonElement(SongDto.serializer(), it) }
    }
  }

  suspend fun createSongsBatch(
    token: String,
    tracks: List<SongCreateBody>,
  ): List<SongDto> = withContext(Dispatchers.IO) {
    if (tracks.isEmpty()) return@withContext emptyList()
    val payload = json.encodeToString(
      SongsBatchCreateBody.serializer(),
      SongsBatchCreateBody(tracks = tracks),
    )
    val req = Request.Builder()
      .url("$baseUrl/api/songs")
      .header("Authorization", "Bearer $token")
      .post(payload.toRequestBody(JSON_MEDIA))
      .build()
    executeJson(req) { body ->
      val obj = json.parseToJsonElement(body).jsonObject
      val arr = obj["songs"]?.jsonArray ?: return@executeJson emptyList()
      json.decodeFromJsonElement(ListSerializer(SongDto.serializer()), arr)
    }
  }

  suspend fun updateSong(
    token: String,
    id: String,
    title: String,
    artist: String,
    language: String,
    mood: String,
    imageUrl: String?,
  ): SongDto? = withContext(Dispatchers.IO) {
    val payload = json.encodeToString(
      SongPatchBody.serializer(),
      SongPatchBody(
        id = id,
        title = title.trim(),
        artist = artist.trim(),
        language = language.trim(),
        mood = mood.trim(),
        imageUrl = imageUrl?.takeIf { it.isNotBlank() },
      ),
    )
    val req = Request.Builder()
      .url("$baseUrl/api/songs")
      .header("Authorization", "Bearer $token")
      .patch(payload.toRequestBody(JSON_MEDIA))
      .build()
    executeJson(req) { body ->
      val obj = json.parseToJsonElement(body).jsonObject
      obj["song"]?.let { json.decodeFromJsonElement(SongDto.serializer(), it) }
    }
  }

  suspend fun deleteSong(token: String, id: String) = withContext(Dispatchers.IO) {
    val req = Request.Builder()
      .url("$baseUrl/api/songs?id=${encodeParam(id)}")
      .header("Authorization", "Bearer $token")
      .delete()
      .build()
    executeEmpty(req)
  }

  suspend fun fetchLikes(guestToken: String?, token: String?): LikesResponse = withContext(Dispatchers.IO) {
    val reqBuilder = Request.Builder()
      .url("$baseUrl/api/songs/like")
      .cacheControl(CacheControl.FORCE_NETWORK)
      .get()
    if (!token.isNullOrBlank()) reqBuilder.header("Authorization", "Bearer $token")
    if (!guestToken.isNullOrBlank()) reqBuilder.header("x-guest-token", guestToken)
    executeJson(reqBuilder.build()) { body ->
      json.decodeFromString(LikesResponse.serializer(), body)
    }
  }

  suspend fun toggleLike(
    songId: String,
    liked: Boolean,
    guestToken: String?,
    token: String?,
  ): LikeToggleResponse = withContext(Dispatchers.IO) {
    val payload = json.encodeToString(
      LikeToggleBody.serializer(),
      LikeToggleBody(songId = songId, liked = liked),
    )
    val reqBuilder = Request.Builder()
      .url("$baseUrl/api/songs/like")
      .cacheControl(CacheControl.FORCE_NETWORK)
      .post(payload.toRequestBody(JSON_MEDIA))
    if (!token.isNullOrBlank()) reqBuilder.header("Authorization", "Bearer $token")
    if (!guestToken.isNullOrBlank()) reqBuilder.header("x-guest-token", guestToken)
    executeJson(reqBuilder.build()) { body ->
      json.decodeFromString(LikeToggleResponse.serializer(), body)
    }
  }

  suspend fun createPartyRoom(
    song: SongDto,
    currentTime: Double,
    isPlaying: Boolean,
  ): PartyRoomResponse = withContext(Dispatchers.IO) {
    val payload = json.encodeToString(
      PartyCreateBody.serializer(),
      PartyCreateBody(song = song, currentTime = currentTime, isPlaying = isPlaying),
    )
    val req = Request.Builder()
      .url("$baseUrl/api/party")
      .post(payload.toRequestBody(JSON_MEDIA))
      .build()
    val t0 = SystemClock.elapsedRealtime()
    val res = executeJson(req) { body ->
      json.decodeFromString(PartyRoomResponse.serializer(), body)
    }
    recordClock(t0, res.serverTime, SystemClock.elapsedRealtime())
    res
  }

  suspend fun fetchPartyRoom(roomId: String): PartyRoomResponse = withContext(Dispatchers.IO) {
    val req = Request.Builder()
      .url("$baseUrl/api/party?id=${encodeParam(roomId.trim())}")
      .cacheControl(CacheControl.FORCE_NETWORK)
      .get()
      .build()
    val t0 = SystemClock.elapsedRealtime()
    val res = executeJson(req) { body ->
      json.decodeFromString(PartyRoomResponse.serializer(), body)
    }
    recordClock(t0, res.serverTime, SystemClock.elapsedRealtime())
    res
  }

  suspend fun updatePartyRoom(
    roomId: String,
    hostKey: String,
    song: SongDto?,
    currentTime: Double,
    isPlaying: Boolean,
    playbackRate: Float = 1f,
    syncSeq: Long = 0L,
    updatedAt: Long? = null,
  ) = withContext(Dispatchers.IO) {
    val payload = json.encodeToString(
      PartyUpdateBody.serializer(),
      PartyUpdateBody(
        id = roomId,
        hostKey = hostKey,
        song = song,
        currentTime = currentTime,
        isPlaying = isPlaying,
        playbackRate = playbackRate,
        syncSeq = syncSeq,
        updatedAt = updatedAt,
      ),
    )
    val req = Request.Builder()
      .url("$baseUrl/api/party")
      .header("x-party-key", hostKey)
      .put(payload.toRequestBody(JSON_MEDIA))
      .build()
    val t0 = SystemClock.elapsedRealtime()
    val raw = executeRaw(req)
    val t1 = SystemClock.elapsedRealtime()
    runCatching {
      val ping = json.decodeFromString(PartyPingResponse.serializer(), raw)
      recordClock(t0, ping.serverTime, t1)
    }
  }

  suspend fun endPartyRoom(roomId: String, hostKey: String) = withContext(Dispatchers.IO) {
    val req = Request.Builder()
      .url("$baseUrl/api/party?id=${encodeParam(roomId)}")
      .header("x-party-key", hostKey)
      .delete()
      .build()
    executeEmpty(req)
  }

  suspend fun authenticatePusherChannel(
    socketId: String,
    channelName: String,
    joinToken: String? = null,
    authToken: String? = null,
  ): String =
    withContext(Dispatchers.IO) {
      val form = "socket_id=${encodeParam(socketId)}&channel_name=${encodeParam(channelName)}"
      val reqBuilder = Request.Builder()
        .url("$baseUrl/api/pusher/auth")
        .post(form.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
      if (!joinToken.isNullOrBlank()) reqBuilder.header("x-party-join", joinToken)
      if (!authToken.isNullOrBlank()) reqBuilder.header("Authorization", "Bearer $authToken")
      executeJson(reqBuilder.build()) { body ->
        json.parseToJsonElement(body).jsonObject["auth"]?.jsonPrimitive?.content
          ?: error("Missing Pusher auth signature")
      }
    }

  suspend fun deleteAccount(token: String) = withContext(Dispatchers.IO) {
    val req = Request.Builder()
      .url("$baseUrl/api/account")
      .header("Authorization", "Bearer $token")
      .delete()
      .build()
    executeEmpty(req)
  }

  suspend fun submitSupportMessage(name: String, email: String, message: String) =
    withContext(Dispatchers.IO) {
      val payload = json.encodeToString(
        ContactBody.serializer(),
        ContactBody(name = name.trim(), email = email.trim(), message = message.trim()),
      )
      val req = Request.Builder()
        .url("$baseUrl/api/contact")
        .post(payload.toRequestBody(JSON_MEDIA))
        .build()
      executeEmpty(req)
    }

  private fun buildStreamingRequestBody(
    ctx: Context,
    uri: Uri,
    mime: String,
    totalBytes: Long,
    onProgress: (Float) -> Unit,
  ): RequestBody = object : RequestBody() {
    override fun contentType() = mime.toMediaTypeOrNull()
    override fun contentLength(): Long = totalBytes
    override fun writeTo(sink: BufferedSink) {
      val input = ctx.contentResolver.openInputStream(uri)
        ?: throw IOException("Unable to open selected file")
      input.use { stream ->
        val buffer = ByteArray(16 * 1024)
        var uploaded = 0L
        var lastReportMs = 0L
        while (true) {
          val read = stream.read(buffer)
          if (read == -1) break
          sink.write(buffer, 0, read)
          uploaded += read
          val now = System.currentTimeMillis()
          if (totalBytes > 0 && (now - lastReportMs >= 65L || uploaded >= totalBytes)) {
            lastReportMs = now
            onProgress((uploaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
          }
        }
      }
    }
  }

  /**
   * Requests a presigned Cloudflare R2 PUT upload target when configured on the backend,
   * seamlessly falling back to streamed Cloudinary multipart upload otherwise.
   */
  suspend fun uploadMediaAsset(
    token: String,
    uri: Uri,
    resourceType: String,
    fallbackName: String,
    onProgress: (Float) -> Unit,
  ): String = withContext(Dispatchers.IO) {
    val ctx = context ?: error("Context required for media upload.")
    val mime = ctx.contentResolver.getType(uri)
      ?: if (resourceType == "image") "image/jpeg" else "audio/mpeg"
    val fileName = queryDisplayName(ctx, uri) ?: fallbackName
    val totalBytes = queryFileSize(ctx, uri)

    val presign = runCatching {
      val payload = json.encodeToString(
        PresignUploadRequestBody.serializer(),
        PresignUploadRequestBody(
          fileName = fileName,
          contentType = mime,
          resourceType = if (resourceType == "image") "image" else "audio",
          fileSize = totalBytes.takeIf { it > 0L },
        ),
      )
      val req = Request.Builder()
        .url("$baseUrl/api/upload/presign")
        .header("Authorization", "Bearer $token")
        .post(payload.toRequestBody(JSON_MEDIA))
        .build()
      executeJson(req) { body -> json.decodeFromString(PresignUploadResponse.serializer(), body) }
    }.getOrNull()

    if (presign?.provider == "r2" && !presign.uploadUrl.isNullOrBlank() && !presign.publicUrl.isNullOrBlank()) {
      val resolvedMime = presign.contentType?.takeIf { it.isNotBlank() } ?: mime
      val putBody = buildStreamingRequestBody(ctx, uri, resolvedMime, totalBytes, onProgress)
      val putReq = Request.Builder()
        .url(presign.uploadUrl)
        .header("Content-Type", resolvedMime)
        .put(putBody)
        .build()
      executeEmpty(putReq)
      return@withContext presign.publicUrl
    }

    uploadToCloudinary(uri, resourceType, fallbackName, onProgress)
  }

  /**
   * Streams an image ("image") or audio ("video") Uri to Cloudinary with smooth byte-level progress
   * callbacks so huge WAV/MP3 files never allocate big buffers on the Java heap.
   */
  suspend fun uploadToCloudinary(
    uri: Uri,
    resourceType: String,
    fallbackName: String,
    onProgress: (Float) -> Unit,
  ): String = withContext(Dispatchers.IO) {
    val ctx = context ?: error("Context required for Cloudinary upload.")
    val cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME
    val preset = BuildConfig.CLOUDINARY_UPLOAD_PRESET
    require(cloudName.isNotBlank() && preset.isNotBlank()) {
      "Cloudinary configuration is missing."
    }

    val mime = ctx.contentResolver.getType(uri)
      ?: if (resourceType == "image") "image/jpeg" else "audio/mpeg"
    val fileName = queryDisplayName(ctx, uri) ?: fallbackName
    val totalBytes = queryFileSize(ctx, uri)

    val streamBody = buildStreamingRequestBody(ctx, uri, mime, totalBytes, onProgress)

    val multipart = MultipartBody.Builder()
      .setType(MultipartBody.FORM)
      .addFormDataPart("upload_preset", preset)
      .addFormDataPart("file", fileName, streamBody)
      .build()

    val req = Request.Builder()
      .url("https://api.cloudinary.com/v1_1/$cloudName/$resourceType/upload")
      .post(multipart)
      .build()

    executeJson(req) { body ->
      json.decodeFromString(CloudinaryUploadResponse.serializer(), body).secure_url
        ?: error("Cloudinary response did not include secure_url")
    }
  }

  /**
   * Queries RhythmX multi-provider lyrics endpoint with direct Echo-Music fallback stack
   * (LRCLIB -> BetterLyrics TTML -> YouLyPlus -> Unison) and caches results in-memory.
   */
  suspend fun fetchLyrics(song: SongDto, forceRefresh: Boolean = false): LyricFetchResult = withContext(Dispatchers.IO) {
    val cleaned = MetadataCleaner.clean(song.cleanTitle, song.resolvedArtist)
    val title = cleaned.cleanTitle.ifBlank { song.cleanTitle }
    val artistHint = cleaned.primaryArtist.ifBlank { cleaned.cleanArtist }
      .takeIf { !it.equals("RhythmX", ignoreCase = true) && !it.equals("Unknown Artist", ignoreCase = true) }
      .orEmpty()
    val cacheKey = "${song.songKey}|$title|$artistHint"
    if (!forceRefresh) {
      lyricsCache[cacheKey]?.let { return@withContext it }
    }

    // Primary fast-path: RhythmX backend fan-out already races LRCLIB, BetterLyrics, YouLyPlus & Unison
    fetchBackendLyrics(title, artistHint, song.duration)?.let { result ->
      lyricsCache[cacheKey] = result
      return@withContext result
    }

    // Offline/direct fallback stack (LRCLIB -> BetterLyrics -> YouLyPlus -> Unison -> Kugou -> Netease)
    val results = coroutineScope {
      listOf(
        async { runCatching { queryLrcLib(title, artistHint, song.duration) }.getOrNull() },
        async { runCatching { queryBetterLyrics(title, artistHint, song.duration) }.getOrNull() },
        async { runCatching { queryYouLyPlus(title, artistHint, song.duration) }.getOrNull() },
        async { runCatching { queryUnison(title, artistHint, song.duration) }.getOrNull() },
        async { runCatching { queryKugouLyrics(title, artistHint, song.duration) }.getOrNull() },
        async { runCatching { queryNeteaseLyrics(title, artistHint, song.duration) }.getOrNull() },
      ).awaitAll().filterNotNull()
    }

    val chosen = results.firstOrNull { it.isSynced && it.lines.isNotEmpty() }
      ?: results.firstOrNull { it.lines.isNotEmpty() }
      ?: LyricFetchResult(emptyList(), isSynced = false)

    chosen.also { lyricsCache[cacheKey] = it }
  }

  private fun executeMetadataRaw(request: Request): String? = runCatching {
    metadataClient.newCall(request).execute().use { response ->
      if (!response.isSuccessful) null else response.body?.string()
    }
  }.getOrNull()

  private fun buildLyricResult(
    synced: String?,
    plain: String?,
    provider: String?,
  ): LyricFetchResult? {
    val cleanSynced = synced?.trim()?.takeIf { it.isNotBlank() }
    if (cleanSynced != null) {
      val parsed = parseSyncedLrc(cleanSynced)
      if (parsed.isNotEmpty()) {
        return LyricFetchResult(parsed, isSynced = true, provider = provider)
      }
    }
    val cleanPlain = plain?.trim()?.takeIf { it.isNotBlank() }
    if (cleanPlain != null) {
      val plainLines = cleanPlain.lines()
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .map { LyricLine(timeSec = -1.0, text = it) }
      if (plainLines.isNotEmpty()) {
        return LyricFetchResult(plainLines, isSynced = false, provider = provider)
      }
    }
    return null
  }

  private fun fetchBackendLyrics(title: String, artist: String, durationSec: Double): LyricFetchResult? {
    if (title.isBlank()) return null
    val url = buildString {
      append("$baseUrl/api/lyrics?title=${encodeParam(title)}")
      if (artist.isNotBlank()) append("&artist=${encodeParam(artist)}")
      if (durationSec > 0.0) append("&duration=${kotlin.math.round(durationSec).toInt()}")
    }
    val body = executeMetadataRaw(Request.Builder().url(url).header("Accept", "application/json").get().build())
      ?: return null
    val parsed = runCatching { json.decodeFromString(BackendLyricsResponse.serializer(), body) }.getOrNull()
      ?: return null
    return buildLyricResult(parsed.syncedLyrics, parsed.plainLyrics, parsed.provider)
  }

  private fun queryLrcLib(title: String, artist: String, durationSec: Double): LyricFetchResult? {
    val queries = listOfNotNull(
      if (artist.isNotBlank()) "$title $artist" else null,
      title.ifBlank { null },
    ).distinct()

    for (q in queries) {
      val body = executeMetadataRaw(
        Request.Builder()
          .url("https://lrclib.net/api/search?q=${encodeParam(q)}")
          .header("Accept", "application/json")
          .get()
          .build(),
      ) ?: continue
      val candidates = runCatching {
        json.decodeFromString(ListSerializer(LrcLibCandidate.serializer()), body)
      }.getOrDefault(emptyList())
      if (candidates.isEmpty()) continue

      val best = candidates.sortedBy { c ->
        val durDiff = if (durationSec > 5.0 && c.duration != null) {
          kotlin.math.abs(durationSec - c.duration).toInt()
        } else {
          0
        }
        val durationMismatchPenalty = if (durationSec > 5.0 && durDiff > 22) 5000 else 0
        val hasSyncedScore = if (!c.syncedLyrics.isNullOrBlank()) 0 else 1000
        durationMismatchPenalty + hasSyncedScore + durDiff
      }.firstOrNull() ?: continue

      val allowSynced = !best.syncedLyrics.isNullOrBlank() &&
        (durationSec <= 5.0 || best.duration == null || kotlin.math.abs(durationSec - best.duration) <= 22.0)
      if (!allowSynced) continue
      buildLyricResult(best.syncedLyrics, best.plainLyrics, "lrclib")?.let { return it }
    }
    return null
  }

  /** Clean-room Kugou synced LRC fallback provider for Hindi, Punjabi, English & Asian tracks. */
  private fun queryKugouLyrics(title: String, artist: String, durationSec: Double): LyricFetchResult? {
    if (title.isBlank()) return null
    val keyword = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" ")
    val durMs = if (durationSec > 5.0) (durationSec * 1000.0).toLong() else 0L
    val searchUrl = buildString {
      append("https://krcs.kugou.com/search?ver=1&man=yes&client=mobi&keyword=${encodeParam(keyword)}")
      if (durMs > 0L) append("&duration=$durMs")
    }
    val searchRaw = executeMetadataRaw(
      Request.Builder().url(searchUrl).header("Accept", "application/json").get().build(),
    ) ?: return null
    val candidates = runCatching {
      json.parseToJsonElement(searchRaw).jsonObject["candidates"]?.jsonArray
    }.getOrNull() ?: return null
    val best = candidates.firstOrNull()?.jsonObject ?: return null
    val id = best["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
    val accessKey = best["accesskey"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
    val dlUrl = "https://krcs.kugou.com/download?ver=1&client=pc&id=${encodeParam(id)}&accesskey=${encodeParam(accessKey)}&fmt=lrc&charset=utf8"
    val dlRaw = executeMetadataRaw(
      Request.Builder().url(dlUrl).header("Accept", "application/json").get().build(),
    ) ?: return null
    val b64 = runCatching {
      json.parseToJsonElement(dlRaw).jsonObject["content"]?.jsonPrimitive?.contentOrNull
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
    val decodedLrc = runCatching {
      String(android.util.Base64.decode(b64, android.util.Base64.DEFAULT), Charsets.UTF_8)
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
    return buildLyricResult(decodedLrc, null, "kugou")
  }

  /** Clean-room Netease Cloud Music synced LRC fallback provider. */
  private fun queryNeteaseLyrics(title: String, artist: String, durationSec: Double): LyricFetchResult? {
    if (title.isBlank()) return null
    val query = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" ")
    val searchUrl = "https://music.163.com/api/search/get?s=${encodeParam(query)}&type=1&limit=5"
    val searchRaw = executeMetadataRaw(
      Request.Builder()
        .url(searchUrl)
        .header("Accept", "application/json")
        .header("Referer", "https://music.163.com/")
        .get()
        .build(),
    ) ?: return null
    val songsArr = runCatching {
      json.parseToJsonElement(searchRaw).jsonObject["result"]?.jsonObject?.get("songs")?.jsonArray
    }.getOrNull() ?: return null
    val targetMs = if (durationSec > 5.0) (durationSec * 1000.0).toLong() else 0L
    val bestSongId = songsArr
      .mapNotNull { it.jsonObject }
      .sortedBy { obj ->
        val d = obj["duration"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: targetMs
        if (targetMs > 0L) kotlin.math.abs(d - targetMs) else 0L
      }
      .firstOrNull()
      ?.get("id")?.jsonPrimitive?.contentOrNull
      ?.takeIf { it.isNotBlank() } ?: return null
    val lrcUrl = "https://music.163.com/api/song/lyric?id=${encodeParam(bestSongId)}&lv=1&tv=-1"
    val lrcRaw = executeMetadataRaw(
      Request.Builder()
        .url(lrcUrl)
        .header("Accept", "application/json")
        .header("Referer", "https://music.163.com/")
        .get()
        .build(),
    ) ?: return null
    val lrcText = runCatching {
      json.parseToJsonElement(lrcRaw).jsonObject["lrc"]?.jsonObject?.get("lyric")?.jsonPrimitive?.contentOrNull
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
    val hasTimestamps = LRC_TAG_REGEX.containsMatchIn(lrcText)
    return buildLyricResult(if (hasTimestamps) lrcText else null, if (hasTimestamps) null else lrcText, "netease")
  }

  private fun queryBetterLyrics(title: String, artist: String, durationSec: Double): LyricFetchResult? {
    if (title.isBlank() || artist.isBlank()) return null
    val url = buildString {
      append("https://lyrics-api.boidu.dev/getLyrics?s=${encodeParam(title)}&a=${encodeParam(artist)}")
      if (durationSec > 0.0) append("&d=${kotlin.math.round(durationSec).toInt()}")
    }
    val body = executeMetadataRaw(Request.Builder().url(url).header("Accept", "application/json").get().build())
      ?: return null
    val ttml = runCatching { json.decodeFromString(BetterLyricsResponse.serializer(), body).ttml }
      .getOrNull()
      ?.takeIf { it.isNotBlank() } ?: return null
    val lrc = ttmlToLrc(ttml) ?: return null
    return buildLyricResult(lrc, null, "betterlyrics")
  }

  private fun queryYouLyPlus(title: String, artist: String, durationSec: Double): LyricFetchResult? {
    if (title.isBlank() || artist.isBlank()) return null
    val durParam = if (durationSec > 0.0) kotlin.math.round(durationSec).toInt() else 0
    val servers = listOf(
      "https://lyricsplus.prjktla.my.id",
      "https://lyricsplus.atomix.one",
      "https://lyricsplus.binimum.org",
    )
    for (server in servers) {
      val url = "$server/v2/lyrics/get?title=${encodeParam(title)}&artist=${encodeParam(artist)}&duration=$durParam"
      val body = executeMetadataRaw(Request.Builder().url(url).header("Accept", "application/json").get().build())
        ?: continue
      val dto = runCatching { json.decodeFromString(YouLyResponse.serializer(), body) }.getOrNull() ?: continue
      buildLyricResult(dto.syncedLyrics, null, "youlyplus")?.let { return it }

      val lineLrc = dto.lyrics.orEmpty().mapNotNull { line ->
        val txt = line.text?.trim().orEmpty()
        val timeMs = line.time
        if (txt.isBlank() || timeMs == null) null else "${formatLrcTimestamp(timeMs / 1000.0)}$txt"
      }.joinToString("\n")
      buildLyricResult(lineLrc, dto.plainLyrics, "youlyplus")?.let { return it }
    }
    return null
  }

  private fun queryUnison(title: String, artist: String, durationSec: Double): LyricFetchResult? {
    if (title.isBlank() || artist.isBlank()) return null
    val url = buildString {
      append("https://unison.boidu.dev/lyrics?song=${encodeParam(title)}&artist=${encodeParam(artist)}")
      if (durationSec > 0.0) append("&duration=${kotlin.math.round(durationSec).toInt()}")
    }
    val body = executeMetadataRaw(Request.Builder().url(url).header("Accept", "application/json").get().build())
      ?: return null
    val dto = runCatching { json.decodeFromString(UnisonResponse.serializer(), body) }.getOrNull() ?: return null
    if (!dto.success) return null
    val lyricsText = dto.data?.lyrics?.trim().orEmpty()
    if (lyricsText.isBlank()) return null
    val isTimed = LRC_TAG_REGEX.containsMatchIn(lyricsText)
    return buildLyricResult(
      synced = if (isTimed) lyricsText else null,
      plain = if (isTimed) null else lyricsText,
      provider = "unison",
    )
  }

  /**
   * Fetches iTunes album/release/genre metadata, performers, Wikipedia artist biography,
   * and Wikipedia track background story concurrently.
   */
  suspend fun fetchTrackInsights(song: SongDto): TrackInsights = withContext(Dispatchers.IO) {
    val cleaned = MetadataCleaner.clean(song.cleanTitle, song.resolvedArtist)
    val cleanTitle = cleaned.cleanTitle.ifBlank { song.cleanTitle }
    val artistHint = cleaned.primaryArtist.ifBlank { cleaned.cleanArtist }
      .takeIf { !it.equals("RhythmX", ignoreCase = true) && !it.equals("Unknown Artist", ignoreCase = true) }
      .orEmpty()
    val cacheKey = "${cleanTitle.lowercase(Locale.US)}|${artistHint.lowercase(Locale.US)}"
    insightsCache[cacheKey]?.let { return@withContext it }

    val searchTerm = cleaned.searchQuery.ifBlank {
      listOf(cleanTitle, artistHint).filter { it.isNotBlank() }.joinToString(" ")
    }

    var artistName: String? = artistHint.takeIf { it.isNotBlank() }
    var albumName: String? = null
    var genre: String? = null
    var releaseYear: String? = null
    var country: String? = null
    var artworkUrl: String? = null

    if (searchTerm.isNotBlank()) {
      val raw = executeMetadataRaw(
        Request.Builder()
          .url("https://itunes.apple.com/search?term=${encodeParam(searchTerm)}&entity=song&limit=1")
          .get()
          .build(),
      )
      if (raw != null) {
        runCatching {
          val results = json.parseToJsonElement(raw).jsonObject["results"]?.jsonArray
          val first = results?.firstOrNull()?.jsonObject
          if (first != null) {
            artistName = first["artistName"]?.jsonPrimitive?.content ?: artistName
            albumName = first["collectionName"]?.jsonPrimitive?.content
            genre = first["primaryGenreName"]?.jsonPrimitive?.content
            releaseYear = first["releaseDate"]?.jsonPrimitive?.content?.take(4)
            country = first["country"]?.jsonPrimitive?.content
            artworkUrl = first["artworkUrl100"]?.jsonPrimitive?.content
              ?.replace("100x100", "600x600")
              ?.replace("http://", "https://")
          }
        }
      }
    }

    val wikiArtistTarget = artistName?.trim()
      ?.takeIf { it.isNotBlank() && !it.equals("Unknown Artist", true) && !it.equals("RhythmX", true) }
    val songStoryTargets = listOfNotNull(
      if (artistHint.isNotBlank()) "$cleanTitle ($artistHint song)" else null,
      if (cleanTitle.isNotBlank()) "$cleanTitle (song)" else null,
    )

    val (artistWiki, songStory) = coroutineScope {
      val artistDeferred = async {
        wikiArtistTarget?.let { fetchWikipediaSummary(it) }
      }
      val storyDeferred = async {
        songStoryTargets.firstNotNullOfOrNull { target ->
          fetchWikipediaSummary(target)?.extract?.takeIf { text ->
            text.contains("song", ignoreCase = true) ||
              text.contains("single", ignoreCase = true) ||
              text.contains("track", ignoreCase = true) ||
              (artistHint.isNotBlank() && text.contains(artistHint, ignoreCase = true))
          }
        }
      }
      artistDeferred.await() to storyDeferred.await()
    }

    val performerTokens = buildList {
      artistName?.split(Regex("\\s*(?:&|,|feat\\.?|ft\\.?|featuring|and)\\s*", RegexOption.IGNORE_CASE))
        ?.forEach { token -> if (token.isNotBlank()) add(token.trim()) }
      if (artistHint.isNotBlank()) add(artistHint)
      addAll(cleaned.featuredArtists)
    }.distinct()

    TrackInsights(
      artistName = artistName,
      albumName = albumName,
      genre = genre,
      releaseYear = releaseYear,
      country = country,
      artworkUrl = artworkUrl,
      artistBio = artistWiki?.extract,
      wikiUrl = artistWiki?.pageUrl,
      artistThumbnail = artistWiki?.thumbnailUrl,
      performers = performerTokens,
      songStory = songStory,
    ).also { insightsCache[cacheKey] = it }
  }

  private data class WikiSummaryData(
    val extract: String,
    val pageUrl: String?,
    val thumbnailUrl: String?,
  )

  private fun fetchWikipediaSummary(pageTitle: String): WikiSummaryData? {
    val raw = executeMetadataRaw(
      Request.Builder()
        .url("https://en.wikipedia.org/api/rest_v1/page/summary/${encodeParam(pageTitle).replace("+", "%20")}")
        .header("Accept", "application/json")
        .get()
        .build(),
    ) ?: return null
    return runCatching {
      val obj = json.parseToJsonElement(raw).jsonObject
      val type = obj["type"]?.jsonPrimitive?.content.orEmpty()
      if (type == "disambiguation") return@runCatching null
      val extract = obj["extract"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return@runCatching null
      val pageUrl = obj["content_urls"]?.jsonObject?.get("desktop")
        ?.jsonObject?.get("page")?.jsonPrimitive?.content
      val thumb = obj["thumbnail"]?.jsonObject?.get("source")?.jsonPrimitive?.content
      WikiSummaryData(extract = extract, pageUrl = pageUrl, thumbnailUrl = thumb)
    }.getOrNull()
  }

  /**
   * Streams remote audio + artwork into private app storage (`filesDir/rhythmx_downloads`) so
   * downloaded songs play reliably offline across all Android versions without storage permissions.
   */
  suspend fun downloadTrackOffline(
    song: SongDto,
    onProgress: (Float) -> Unit,
  ): SongDto = withContext(Dispatchers.IO) {
    val ctx = context ?: error("Context required for offline download.")
    val resolved = resolveStreamUrl(song)
    require(resolved.startsWith("http")) { "Download is unavailable for this track." }

    val dlDir = File(ctx.filesDir, "rhythmx_downloads").apply { mkdirs() }
    val safeHash = sha1Hex(song.songKey).take(16)
    val tempFile = File(dlDir, "$safeHash.part")
    val targetFile = File(dlDir, "$safeHash.mp3")

    try {
      val req = Request.Builder().url(resolved).get().build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) throw IOException("Download failed (HTTP ${resp.code})")
        val body = resp.body ?: throw IOException("Empty audio response")
        val total = body.contentLength().coerceAtLeast(1L)
        body.byteStream().use { input ->
          tempFile.outputStream().use { output ->
            val buf = ByteArray(16 * 1024)
            var copied = 0L
            var lastEmitMs = 0L
            while (true) {
              val read = input.read(buf)
              if (read < 0) break
              output.write(buf, 0, read)
              copied += read
              val now = System.currentTimeMillis()
              if (now - lastEmitMs >= 100L && total > 1L) {
                lastEmitMs = now
                onProgress((copied.toFloat() / total.toFloat()).coerceIn(0.04f, 0.96f))
              }
            }
          }
        }
      }
      if (targetFile.exists()) targetFile.delete()
      if (!tempFile.renameTo(targetFile)) {
        tempFile.copyTo(targetFile, overwrite = true)
        tempFile.delete()
      }
      onProgress(1f)

      val remoteArt = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() }
        ?: Companion.lookupArtworkCached(song.cleanTitle)
      var cachedArtUrl: String? = remoteArt
      if (!remoteArt.isNullOrBlank()) {
        runCatching {
          val artFile = File(dlDir, "$safeHash.jpg")
          val artReq = Request.Builder().url(remoteArt).get().build()
          artworkHttpClient.newCall(artReq).execute().use { r ->
            if (r.isSuccessful) {
              val bytes = r.body?.bytes()
              if (bytes != null && bytes.isNotEmpty()) {
                artFile.writeBytes(bytes)
                cachedArtUrl = Uri.fromFile(artFile).toString()
              }
            }
          }
        }
      }

      song.copy(
        id = "dl-${song.songKey}",
        title = song.cleanTitle,
        artist = song.resolvedArtist,
        mood = song.mood ?: "Downloaded",
        url = Uri.fromFile(targetFile).toString(),
        imageUrl = cachedArtUrl,
        isLocal = true,
      )
    } catch (t: Throwable) {
      tempFile.delete()
      throw t
    }
  }

  fun deleteOfflineDownloadFile(song: SongDto) {
    val ctx = context ?: return
    val dlDir = File(ctx.filesDir, "rhythmx_downloads")
    runCatching {
      val parsed = Uri.parse(song.url)
      if (parsed.scheme == "file" && !parsed.path.isNullOrBlank()) {
        val f = File(parsed.path!!)
        if (f.parentFile?.absolutePath == dlDir.absolutePath) f.delete()
      }
      val rawKey = song.songKey.removePrefix("dl-")
      val hash = sha1Hex(rawKey).take(16)
      File(dlDir, "$hash.jpg").takeIf { it.exists() }?.delete()
    }
  }

  /**
   * Enqueues system DownloadManager transfer for remote tracks so users get OS progress
   * notifications and permanent storage in Downloads/RhythmX.
   */
  fun enqueueSystemDownload(song: SongDto): Boolean {
    val ctx = context ?: return false
    val resolved = resolveStreamUrl(song)
    if (!resolved.startsWith("http")) return false
    val safeName = song.cleanTitle.replace(Regex("[^a-zA-Z0-9._ -]"), "_").ifBlank { "RhythmX_Track" }
    val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return false
    return runCatching {
      val request = DownloadManager.Request(Uri.parse(resolved))
        .setTitle(song.cleanTitle)
        .setDescription("${song.resolvedArtist} • RhythmX")
        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "RhythmX/$safeName.mp3")
      dm.enqueue(request)
      true
    }.getOrDefault(false)
  }

  /**
   * Reads native ID3 / MP4 / FLAC tags and embedded cover artwork via Android's MediaMetadataRetriever.
   */
  suspend fun extractLocalTracksFromUris(uris: List<Uri>): List<SongDto> = withContext(Dispatchers.IO) {
    val ctx = context ?: return@withContext emptyList()
    val artDir = File(ctx.cacheDir, "local_art").apply { mkdirs() }

    uris.mapNotNull { uri ->
      runCatching {
        ctx.contentResolver.takePersistableUriPermission(
          uri,
          android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
      }

      val retriever = MediaMetadataRetriever()
      try {
        retriever.setDataSource(ctx, uri)
        val displayName = queryDisplayName(ctx, uri) ?: "Audio Track"
        val baseTitle = displayName.substringBeforeLast('.').ifBlank { displayName }
        val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
          ?.trim()?.takeIf { it.isNotBlank() } ?: baseTitle
        val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
          ?.trim()?.takeIf { it.isNotBlank() } ?: "Local Device"
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
          ?.toLongOrNull() ?: 0L

        var artPath: String? = null
        val embedded = retriever.embeddedPicture
        if (embedded != null && embedded.isNotEmpty()) {
          val hash = sha1Hex(uri.toString())
          val file = File(artDir, "$hash.jpg")
          file.writeBytes(embedded)
          artPath = Uri.fromFile(file).toString()
        }

        SongDto(
          id = "local-${sha1Hex(uri.toString()).take(12)}",
          title = title,
          artist = artist,
          language = "Offline",
          mood = "Local Studio",
          url = uri.toString(),
          imageUrl = artPath,
          duration = durationMs / 1000.0,
          isLocal = true,
        )
      } catch (_: Throwable) {
        null
      } finally {
        runCatching { retriever.release() }
      }
    }
  }

  fun resolveUrl(raw: String?): String = resolveUrlWithFallback(raw, null)

  fun resolveStreamUrl(song: SongDto): String =
    resolveUrlWithFallback(song.url, song.resolvedId.takeIf { it.isNotBlank() })

  private fun resolveUrlWithFallback(raw: String?, streamFallbackId: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isBlank()) {
      return if (!streamFallbackId.isNullOrBlank()) "$baseUrl/api/songs/$streamFallbackId/stream" else ""
    }
    if (trimmed.startsWith("data:")) {
      return if (!streamFallbackId.isNullOrBlank()) "$baseUrl/api/songs/$streamFallbackId/stream" else ""
    }
    if (trimmed.startsWith("content://") || trimmed.startsWith("file://")) return trimmed
    val absolute = when {
      trimmed.startsWith("https://") -> trimmed
      trimmed.startsWith("http://") -> "https://${trimmed.removePrefix("http://")}"
      trimmed.startsWith("/") -> "$baseUrl$trimmed"
      else -> "$baseUrl/$trimmed"
    }
    return encodeWhitespaceSafe(absolute)
  }

  suspend fun fetchLatestAppRelease(): AppUpdateMetadataDto? = withContext(Dispatchers.IO) {
    val req = Request.Builder()
      .url("$baseUrl/api/app-update?t=${System.currentTimeMillis() / 30_000L}")
      .header("Accept", "application/json")
      .header("Cache-Control", "no-cache")
      .get()
      .build()
    val raw = executeMetadataRaw(req) ?: return@withContext null
    runCatching { json.decodeFromString(AppUpdateMetadataDto.serializer(), raw) }.getOrNull()
  }

  suspend fun downloadUpdateApk(
    ctx: Context,
    apkUrl: String,
    versionName: String,
    expectedSha256: String? = null,
    onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long) -> Unit,
  ): File = withContext(Dispatchers.IO) {
    val updatesDir = File(ctx.cacheDir, "updates").apply { mkdirs() }
    val safeTag = versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "latest" }
    val outFile = File(updatesDir, "RhythmX-v$safeTag.apk")
    val tmpFile = File(updatesDir, "RhythmX-v$safeTag.apk.part")
    runCatching { tmpFile.delete() }

    val req = Request.Builder()
      .url(resolveUrl(apkUrl))
      .header("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
      .get()
      .build()

    val sha256Digest = MessageDigest.getInstance("SHA-256")
    httpClient.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) {
        throw IOException("Update download failed (HTTP ${resp.code})")
      }
      val body = resp.body ?: throw IOException("Empty APK response")
      val total = body.contentLength()
      body.byteStream().use { input ->
        tmpFile.outputStream().use { output ->
          val buf = ByteArray(32 * 1024)
          var copied = 0L
          var lastReportAt = 0L
          while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            sha256Digest.update(buf, 0, n)
            output.write(buf, 0, n)
            copied += n
            val now = SystemClock.elapsedRealtime()
            if (now - lastReportAt >= 80L || (total > 0 && copied >= total)) {
              lastReportAt = now
              val frac = if (total > 0L) (copied.toFloat() / total.toFloat()).coerceIn(0f, 1f) else -1f
              onProgress(frac, copied, total)
            }
          }
          output.flush()
        }
      }
    }

    if (tmpFile.length() < 1_000_000L) {
      runCatching { tmpFile.delete() }
      throw IOException("Downloaded update file looked incomplete")
    }
    if (!expectedSha256.isNullOrBlank()) {
      val actualHex = sha256Digest.digest().joinToString("") { "%02x".format(it) }
      if (!actualHex.equals(expectedSha256.trim(), ignoreCase = true)) {
        runCatching { tmpFile.delete() }
        throw IOException("Downloaded APK failed SHA-256 integrity verification")
      }
    }
    if (outFile.exists()) outFile.delete()
    if (!tmpFile.renameTo(outFile)) {
      tmpFile.copyTo(outFile, overwrite = true)
      runCatching { tmpFile.delete() }
    }
    onProgress(1f, outFile.length(), outFile.length())
    outFile
  }

  private fun encodeWhitespaceSafe(url: String): String =
    url.replace(" ", "%20")

  private fun executeRaw(request: Request): String {
    httpClient.newCall(request).execute().use { response ->
      val body = response.body?.string().orEmpty()
      if (!response.isSuccessful) {
        val serverMsg = runCatching {
          json.parseToJsonElement(body).jsonObject["error"]?.jsonPrimitive?.content
        }.getOrNull()
        throw IOException(serverMsg ?: "HTTP ${response.code}: ${response.message}")
      }
      return body
    }
  }

  private inline fun <T> executeJson(request: Request, parse: (String) -> T): T {
    val body = executeRaw(request)
    return parse(body)
  }

  private fun executeEmpty(request: Request) {
    executeRaw(request)
  }

  private fun encodeParam(value: String): String = URLEncoder.encode(value, "UTF-8")

  private fun queryDisplayName(ctx: Context, uri: Uri): String? =
    ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
      val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
    }

  private fun queryFileSize(ctx: Context, uri: Uri): Long =
    ctx.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
      val idx = c.getColumnIndex(OpenableColumns.SIZE)
      if (idx >= 0 && c.moveToFirst()) c.getLong(idx) else -1L
    } ?: -1L

  private fun sha1Hex(input: String): String =
    MessageDigest.getInstance("SHA-1")
      .digest(input.toByteArray())
      .joinToString("") { "%02x".format(it) }

  companion object {
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val LRC_TAG_REGEX = Regex("\\[(\\d{1,3}):(\\d{2})(?:\\.(\\d{1,3}))?]")
    private val TTML_P_REGEX = Regex("""<p\b[^>]*\bbegin=["']([^"']+)["'][^>]*>([\s\S]*?)</p>""", RegexOption.IGNORE_CASE)
    private val XML_TAG_REGEX = Regex("<[^>]+>")
    private val sharedConnectionPool = ConnectionPool(12, 5, TimeUnit.MINUTES)
    private val sharedArtworkCache = boundedLruMap<String, String>(360)
    private val failedArtworkUntilMs = ConcurrentHashMap<String, Long>()
    private const val NEGATIVE_ARTWORK_TTL_MS = 15L * 60_000L
    private val artistSearchCache = boundedLruMap<String, List<ArtistSummaryDto>>(120)
    private val artistProfileCache = boundedLruMap<String, ArtistProfileDto>(60)
    private val albumTracksCache = boundedLruMap<String, List<SongDto>>(80)
    private val artworkSemaphore = Semaphore(4)

    @Volatile private var sharedApiRef: RhythmXApi? = null
    @Volatile private var sharedHttpClientRef: OkHttpClient? = null

    fun sharedInstance(context: Context): RhythmXApi {
      sharedApiRef?.let { return it }
      return synchronized(this) {
        sharedApiRef ?: RhythmXApi(context.applicationContext).also { sharedApiRef = it }
      }
    }

    private fun getOrCreateSharedHttpClient(context: Context?): OkHttpClient {
      sharedHttpClientRef?.let { return it }
      return synchronized(this) {
        sharedHttpClientRef ?: OkHttpClient.Builder()
          .connectionPool(sharedConnectionPool)
          .apply {
            context?.cacheDir?.let { cache(Cache(File(it, "rhythmx_http_cache"), 16L * 1024L * 1024L)) }
          }
          .connectTimeout(12, TimeUnit.SECONDS)
          .readTimeout(45, TimeUnit.SECONDS)
          .writeTimeout(60, TimeUnit.SECONDS)
          .callTimeout(60, TimeUnit.SECONDS)
          .build()
          .also { if (context != null) sharedHttpClientRef = it }
      }
    }

    fun sharedArtworkOkHttpClient(context: Context): OkHttpClient =
      getOrCreateSharedHttpClient(context.applicationContext).newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .build()

    private val artworkHttpClient: OkHttpClient by lazy {
      (sharedHttpClientRef ?: OkHttpClient.Builder().connectionPool(sharedConnectionPool).build())
        .newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .build()
    }
    private val artworkJson = Json { ignoreUnknownKeys = true; isLenient = true }
    private val lyricsTranslationCache = boundedLruMap<String, List<String>>(60)

    private fun normalizedArtworkCacheKey(rawTitle: String, rawArtist: String = ""): String {
      val cleaned = MetadataCleaner.clean(rawTitle, rawArtist)
      return cleaned.searchQuery.ifBlank { rawTitle.removePrefix("~/").trim() }
    }

    fun cachedArtworkForTitle(rawTitle: String, rawArtist: String = ""): String? {
      val rawKey = rawTitle.removePrefix("~/").trim()
      val cleanKey = normalizedArtworkCacheKey(rawTitle, rawArtist)
      return (sharedArtworkCache[cleanKey] ?: sharedArtworkCache[rawKey])?.ifBlank { null }
    }

    /**
     * Fetches and caches 600x600 iTunes (with 500x500 JioSaavn fallback for Hindi/Odia/Punjabi tracks)
     * album artwork when DB tracks lack `imageUrl`, sanitizing filenames first via MetadataCleaner.
     */
    suspend fun lookupArtworkCached(
      rawTitle: String,
      rawArtist: String = "",
    ): String? = withContext(Dispatchers.IO) {
      val rawKey = rawTitle.removePrefix("~/").trim()
      val cleanQuery = normalizedArtworkCacheKey(rawTitle, rawArtist)
      if (cleanQuery.isBlank() && rawKey.isBlank()) return@withContext null
      (sharedArtworkCache[cleanQuery] ?: sharedArtworkCache[rawKey])?.let { return@withContext it.ifBlank { null } }
      val negKey = cleanQuery.ifBlank { rawKey }
      val now = System.currentTimeMillis()
      val failedUntil = failedArtworkUntilMs[negKey]
      if (failedUntil != null && failedUntil > now) return@withContext null

      artworkSemaphore.acquire()
      try {
        (sharedArtworkCache[cleanQuery] ?: sharedArtworkCache[rawKey])?.let { return@withContext it.ifBlank { null } }
        val searchTerm = cleanQuery.ifBlank { rawKey }
        val encoded = URLEncoder.encode(searchTerm, "UTF-8")

        val itunesReq = Request.Builder()
          .url("https://itunes.apple.com/search?term=$encoded&entity=song&limit=1")
          .get()
          .build()
        val itunesArt = runCatching {
          artworkHttpClient.newCall(itunesReq).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val raw = resp.body?.string().orEmpty()
            val first = artworkJson.parseToJsonElement(raw).jsonObject["results"]
              ?.jsonArray?.firstOrNull()?.jsonObject ?: return@use null
            first["artworkUrl100"]?.jsonPrimitive?.content
              ?.replace("100x100", "600x600")
              ?.replace("http://", "https://")
          }
        }.getOrNull()

        val resolved = itunesArt ?: if (!BuildConfig.ENABLE_DIRECT_SCRAPER) null else runCatching {
          val saavnReq = Request.Builder()
            .url("https://www.jiosaavn.com/api.php?__call=search.getResults&_format=json&_marker=0&cc=in&n=1&p=1&q=$encoded")
            .header("User-Agent", "Mozilla/5.0")
            .get()
            .build()
          artworkHttpClient.newCall(saavnReq).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val raw = resp.body?.string().orEmpty()
            val first = artworkJson.parseToJsonElement(raw).jsonObject["results"]
              ?.jsonArray?.firstOrNull()?.jsonObject ?: return@use null
            first["image"]?.jsonPrimitive?.content
              ?.replace("150x150", "500x500")
              ?.replace("50x50", "500x500")
              ?.replace("http://", "https://")
          }
        }.getOrNull()

        if (!resolved.isNullOrBlank()) {
          failedArtworkUntilMs.remove(negKey)
          if (cleanQuery.isNotBlank()) sharedArtworkCache[cleanQuery] = resolved
          if (rawKey.isNotBlank()) sharedArtworkCache[rawKey] = resolved
        } else {
          failedArtworkUntilMs[negKey] = System.currentTimeMillis() + NEGATIVE_ARTWORK_TTL_MS
        }
        resolved
      } finally {
        artworkSemaphore.release()
      }
    }

    /**
     * Free Lyrics Translation powered by Echo-Music's Kilo AI Gateway (`kilo-auto/free`, zero API key)
     * with instant resilient fallback to Google Translate web endpoint so translations always work.
     */
    suspend fun translateLyricsFree(
      lines: List<String>,
      targetLanguage: String,
    ): List<String>? = withContext(Dispatchers.IO) {
      if (lines.isEmpty()) return@withContext emptyList()
      val joined = lines.joinToString("\n")
      val cacheKey = "${joined.hashCode()}:$targetLanguage"
      lyricsTranslationCache[cacheKey]?.let { return@withContext it }

      val langCode = when (targetLanguage.lowercase()) {
        "hindi" -> "hi"
        "punjabi" -> "pa"
        "odia" -> "or"
        "spanish" -> "es"
        "french" -> "fr"
        "japanese" -> "ja"
        "korean" -> "ko"
        else -> "en"
      }

      // 1. Try Echo-Music's free Kilo Gateway (`https://api.kilo.ai/api/gateway/chat/completions`)
      val kiloResult = runCatching {
        val numbered = lines.mapIndexed { idx, line -> "${idx + 1}. $line" }.joinToString("\n")
        val prompt = "Translate these song lyrics into $targetLanguage naturally line by line. " +
          "Return ONLY a JSON array of exactly ${lines.size} strings, matching the input order.\n\n$numbered"
        val payload = """{"model":"kilo-auto/free","messages":[{"role":"user","content":${kotlinx.serialization.json.JsonPrimitive(prompt)}}],"temperature":0.2}"""
        val req = Request.Builder()
          .url("https://api.kilo.ai/api/gateway/chat/completions")
          .post(payload.toRequestBody(JSON_MEDIA))
          .build()
        artworkHttpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@use null
          val body = resp.body?.string().orEmpty()
          val root = artworkJson.parseToJsonElement(body).jsonObject
          val content = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.content ?: return@use null
          val start = content.indexOf('[')
          val end = content.lastIndexOf(']')
          if (start >= 0 && end > start) {
            val arr = artworkJson.parseToJsonElement(content.substring(start, end + 1)).jsonArray
            val parsed = arr.map { it.jsonPrimitive.content }
            if (parsed.size >= lines.size) parsed.take(lines.size) else null
          } else null
        }
      }.getOrNull()

      if (kiloResult != null) {
        lyricsTranslationCache[cacheKey] = kiloResult
        return@withContext kiloResult
      }

      // 2. Fallback to reliable free public translate endpoint (batch chunks of 24 lines)
      val gtxOut = runCatching {
        val translated = mutableListOf<String>()
        for (chunk in lines.chunked(24)) {
          val textBlock = chunk.joinToString("\n")
          val encoded = URLEncoder.encode(textBlock, "UTF-8")
          val req = Request.Builder()
            .url("https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$langCode&dt=t&q=$encoded")
            .header("User-Agent", "Mozilla/5.0")
            .get()
            .build()
          val segJoined = artworkHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val raw = resp.body?.string().orEmpty()
            val arr = artworkJson.parseToJsonElement(raw).jsonArray
            val outer = arr.firstOrNull()?.jsonArray ?: return@use null
            buildString {
              for (seg in outer) {
                val piece = seg.jsonArray.firstOrNull()?.jsonPrimitive?.content.orEmpty()
                append(piece)
              }
            }
          } ?: return@runCatching null
          val splitLines = segJoined.split('\n')
          chunk.indices.forEach { i ->
            translated += splitLines.getOrNull(i)?.trim().orEmpty().ifBlank { chunk[i] }
          }
        }
        if (translated.size == lines.size) translated else null
      }.getOrNull()

      if (gtxOut != null) {
        lyricsTranslationCache[cacheKey] = gtxOut
      }
      gtxOut
    }

    /**
     * Checks service reachability & latency in ms for the Echo-Music Uptime & Health Screen.
     */
    suspend fun pingServiceUptime(url: String): Pair<Boolean, Long> = withContext(Dispatchers.IO) {
      val t0 = SystemClock.elapsedRealtime()
      val ok = runCatching {
        val req = Request.Builder()
          .url(url)
          .header("Cache-Control", "no-cache")
          .get()
          .build()
        artworkHttpClient.newCall(req).execute().use { resp -> resp.code in 200..499 }
      }.getOrDefault(false)
      val elapsed = (SystemClock.elapsedRealtime() - t0).coerceAtLeast(1L)
      ok to elapsed
    }

    fun formatLrcTimestamp(seconds: Double): String {
      val safe = seconds.coerceAtLeast(0.0)
      val mins = (safe / 60.0).toInt()
      val secs = (safe % 60.0).toInt()
      val centis = ((safe - kotlin.math.floor(safe)) * 100.0).toInt().coerceIn(0, 99)
      return String.format(Locale.US, "[%02d:%02d.%02d]", mins, secs, centis)
    }

    private fun parseTtmlTimestamp(raw: String): Double {
      val value = raw.trim()
      if (value.endsWith("s", ignoreCase = true)) {
        val sec = value.dropLast(1).toDoubleOrNull()
        if (sec != null) return sec
      }
      val parts = value.split(':').mapNotNull { it.toDoubleOrNull() }
      return when (parts.size) {
        3 -> parts[0] * 3600.0 + parts[1] * 60.0 + parts[2]
        2 -> parts[0] * 60.0 + parts[1]
        1 -> parts[0]
        else -> 0.0
      }
    }

    /**
     * Converts Apple Music / BetterLyrics TTML timed `<p begin="...">` lyric markup to LRC lines.
     */
    fun ttmlToLrc(ttml: String): String? {
      val lines = TTML_P_REGEX.findAll(ttml).mapNotNull { match ->
        val startSec = parseTtmlTimestamp(match.groupValues[1])
        val text = match.groupValues[2]
          .replace(XML_TAG_REGEX, " ")
          .replace("&amp;", "&")
          .replace("&quot;", "\"")
          .replace("&apos;", "'")
          .replace("&#39;", "'")
          .replace("&lt;", "<")
          .replace("&gt;", ">")
          .replace(Regex("\\s+"), " ")
          .trim()
        if (text.isBlank()) null else "${formatLrcTimestamp(startSec)}$text"
      }.toList()
      return if (lines.isNotEmpty()) lines.joinToString("\n") else null
    }

    /**
     * Parses standard LRC timestamps (including multi-tag chorus lines `[00:15.10][01:42.00]Text`)
     * into sorted `LyricLine` items. Exposed cleanly for unit verification.
     */
    fun parseSyncedLrc(rawLrc: String): List<LyricLine> {
      val lines = mutableListOf<LyricLine>()
      rawLrc.lineSequence().forEach { rawLine ->
        val matches = LRC_TAG_REGEX.findAll(rawLine).toList()
        if (matches.isEmpty()) return@forEach
        val text = rawLine.replace(LRC_TAG_REGEX, "").trim()
        if (text.isBlank()) return@forEach
        for (m in matches) {
          val mins = m.groupValues[1].toDoubleOrNull() ?: 0.0
          val secs = m.groupValues[2].toDoubleOrNull() ?: 0.0
          val fracStr = m.groupValues.getOrNull(3).orEmpty()
          val frac = when (fracStr.length) {
            0 -> 0.0
            1 -> (fracStr.toDoubleOrNull() ?: 0.0) / 10.0
            2 -> (fracStr.toDoubleOrNull() ?: 0.0) / 100.0
            else -> (fracStr.take(3).toDoubleOrNull() ?: 0.0) / 1000.0
          }
          lines += LyricLine(timeSec = mins * 60.0 + secs + frac, text = text)
        }
      }
      return lines.sortedBy { it.timeSec }
    }
  }
}
