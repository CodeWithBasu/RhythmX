package com.rhythmx.app.data

import android.app.DownloadManager
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import com.rhythmx.app.BuildConfig
import com.rhythmx.app.model.LikeToggleResponse
import com.rhythmx.app.model.LikesResponse
import com.rhythmx.app.model.LyricLine
import com.rhythmx.app.model.PartyRoomResponse
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.model.TrackInsights
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit

data class LyricFetchResult(
  val lines: List<LyricLine>,
  val isSynced: Boolean,
)

@Serializable
private data class SongCreateBody(
  val title: String,
  val artist: String,
  val mood: String,
  val url: String,
  val imageUrl: String? = null,
  val language: String,
  val duration: Double,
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
  val guestId: String,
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
private data class CloudinaryUploadResponse(
  val secure_url: String? = null,
)

/**
 * Pure Kotlin HTTP & metadata layer backing RhythmX REST APIs, Pusher auth, LRCLIB synced lyrics,
 * iTunes/Wikipedia enrichment, streamed Cloudinary uploads, and local audio extraction.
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

  val httpClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(45, TimeUnit.SECONDS)
    .writeTimeout(60, TimeUnit.SECONDS)
    .build()

  private val catalogClient: OkHttpClient = httpClient.newBuilder()
    .readTimeout(20, TimeUnit.SECONDS)
    .build()

  val baseUrl: String = BuildConfig.API_BASE_URL.trimEnd('/')

  private val insightsCache = ConcurrentHashMap<String, TrackInsights>()
  private val lyricsCache = ConcurrentHashMap<String, LyricFetchResult>()

  suspend fun fetchSongs(): List<SongDto> = fetchSongsIncremental {}

  /**
   * Loads catalog pages cleanly (`limit=15`), streaming the first batch immediately to the UI
   * and sub-chunking any oversized batch (e.g. inline data-URI documents) so all songs appear fast.
   */
  suspend fun fetchSongsIncremental(
    onBatch: suspend (List<SongDto>) -> Unit,
  ): List<SongDto> = withContext(Dispatchers.IO) {
    val pageSize = 15
    var skip = 0
    val accumulated = ArrayList<SongDto>(96)
    val seen = HashSet<String>()
    var consecutiveFailures = 0

    while (skip < 500) {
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
        // Retry oversized / transient windows in fine slices of 3 records so one 4MB item won't block 76 others.
        var recoveredAny = false
        for (subSkip in skip until (skip + pageSize) step 3) {
          val subItems = runCatching { fetchSongsPage(skip = subSkip, limit = 3) }.getOrNull()
          if (subItems != null) {
            recoveredAny = true
            for (song in subItems) {
              if (seen.add(song.songKey)) accumulated += song
            }
          }
        }
        if (recoveredAny) {
          consecutiveFailures = 0
          if (accumulated.isNotEmpty()) onBatch(accumulated.toList())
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

  suspend fun fetchLikes(guestId: String, token: String?): LikesResponse = withContext(Dispatchers.IO) {
    val reqBuilder = Request.Builder()
      .url("$baseUrl/api/songs/like?guestId=${encodeParam(guestId)}")
      .get()
    if (!token.isNullOrBlank()) reqBuilder.header("Authorization", "Bearer $token")
    executeJson(reqBuilder.build()) { body ->
      json.decodeFromString(LikesResponse.serializer(), body)
    }
  }

  suspend fun toggleLike(
    songId: String,
    liked: Boolean,
    guestId: String,
    token: String?,
  ): LikeToggleResponse = withContext(Dispatchers.IO) {
    val payload = json.encodeToString(
      LikeToggleBody.serializer(),
      LikeToggleBody(songId = songId, liked = liked, guestId = guestId),
    )
    val reqBuilder = Request.Builder()
      .url("$baseUrl/api/songs/like")
      .post(payload.toRequestBody(JSON_MEDIA))
    if (!token.isNullOrBlank()) reqBuilder.header("Authorization", "Bearer $token")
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
    executeJson(req) { body ->
      json.decodeFromString(PartyRoomResponse.serializer(), body)
    }
  }

  suspend fun fetchPartyRoom(roomId: String): PartyRoomResponse = withContext(Dispatchers.IO) {
    val req = Request.Builder()
      .url("$baseUrl/api/party?id=${encodeParam(roomId.trim())}")
      .get()
      .build()
    executeJson(req) { body ->
      json.decodeFromString(PartyRoomResponse.serializer(), body)
    }
  }

  suspend fun updatePartyRoom(
    roomId: String,
    hostKey: String,
    song: SongDto?,
    currentTime: Double,
    isPlaying: Boolean,
  ) = withContext(Dispatchers.IO) {
    val payload = json.encodeToString(
      PartyUpdateBody.serializer(),
      PartyUpdateBody(
        id = roomId,
        hostKey = hostKey,
        song = song,
        currentTime = currentTime,
        isPlaying = isPlaying,
      ),
    )
    val req = Request.Builder()
      .url("$baseUrl/api/party")
      .header("x-party-key", hostKey)
      .put(payload.toRequestBody(JSON_MEDIA))
      .build()
    executeEmpty(req)
  }

  suspend fun endPartyRoom(roomId: String, hostKey: String) = withContext(Dispatchers.IO) {
    val req = Request.Builder()
      .url("$baseUrl/api/party?id=${encodeParam(roomId)}")
      .header("x-party-key", hostKey)
      .delete()
      .build()
    executeEmpty(req)
  }

  suspend fun authenticatePusherChannel(socketId: String, channelName: String): String =
    withContext(Dispatchers.IO) {
      val form = "socket_id=${encodeParam(socketId)}&channel_name=${encodeParam(channelName)}"
      val req = Request.Builder()
        .url("$baseUrl/api/pusher/auth")
        .post(form.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
        .build()
      executeJson(req) { body ->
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

    val streamBody = object : RequestBody() {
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
   * Queries LRCLIB synced lyrics with multi-step query fallback and caches results in-memory.
   */
  suspend fun fetchLyrics(song: SongDto): LyricFetchResult = withContext(Dispatchers.IO) {
    val cacheKey = "${song.songKey}|${song.cleanTitle}|${song.resolvedArtist}"
    lyricsCache[cacheKey]?.let { return@withContext it }

    val cleanedTitle = song.cleanTitle
      .replace(Regex("\\([^)]*\\)|\\[[^]]*]"), " ")
      .replace(Regex("\\s+"), " ")
      .trim()
    val artistHint = song.resolvedArtist.takeIf { !it.equals("RhythmX", ignoreCase = true) }.orEmpty()
    val queries = listOfNotNull(
      if (artistHint.isNotBlank()) "$cleanedTitle $artistHint" else null,
      cleanedTitle.ifBlank { null },
    ).distinct()

    for (q in queries) {
      val req = Request.Builder()
        .url("https://lrclib.net/api/search?q=${encodeParam(q)}")
        .header("Accept", "application/json")
        .get()
        .build()
      val body = runCatching { executeRaw(req) }.getOrNull() ?: continue
      val candidates = runCatching {
        json.decodeFromString(ListSerializer(LrcLibCandidate.serializer()), body)
      }.getOrDefault(emptyList())
      if (candidates.isEmpty()) continue

      val best = candidates.sortedBy { c ->
        val hasSyncedScore = if (!c.syncedLyrics.isNullOrBlank()) 0 else 1000
        val durDiff = if (song.duration > 5.0 && c.duration != null) {
          kotlin.math.abs(song.duration - c.duration).toInt()
        } else {
          0
        }
        hasSyncedScore + durDiff
      }.firstOrNull() ?: continue

      val synced = best.syncedLyrics?.takeIf { it.isNotBlank() }
      if (synced != null) {
        val parsed = parseSyncedLrc(synced)
        if (parsed.isNotEmpty()) {
          return@withContext LyricFetchResult(parsed, isSynced = true).also {
            lyricsCache[cacheKey] = it
          }
        }
      }

      val plain = best.plainLyrics?.takeIf { it.isNotBlank() }
      if (plain != null) {
        val plainLines = plain.lines()
          .map { it.trim() }
          .filter { it.isNotBlank() }
          .map { LyricLine(timeSec = -1.0, text = it) }
        if (plainLines.isNotEmpty()) {
          return@withContext LyricFetchResult(plainLines, isSynced = false).also {
            lyricsCache[cacheKey] = it
          }
        }
      }
    }

    LyricFetchResult(emptyList(), isSynced = false).also { lyricsCache[cacheKey] = it }
  }

  /**
   * Fetches iTunes album/release/genre metadata and Wikipedia artist biography concurrently.
   */
  suspend fun fetchTrackInsights(song: SongDto): TrackInsights = withContext(Dispatchers.IO) {
    val cacheKey = "${song.cleanTitle.lowercase()}|${song.resolvedArtist.lowercase()}"
    insightsCache[cacheKey]?.let { return@withContext it }

    val cleanedTitle = song.cleanTitle.replace(Regex("\\([^)]*\\)|\\[[^]]*]"), " ").trim()
    val artistHint = song.resolvedArtist.takeIf { !it.equals("RhythmX", ignoreCase = true) }.orEmpty()
    val searchTerm = listOf(cleanedTitle, artistHint).filter { it.isNotBlank() }.joinToString(" ")

    var artistName: String? = artistHint.takeIf { it.isNotBlank() }
    var albumName: String? = null
    var genre: String? = null
    var releaseYear: String? = null
    var country: String? = null
    var artworkUrl: String? = null

    if (searchTerm.isNotBlank()) {
      val itunesReq = Request.Builder()
        .url("https://itunes.apple.com/search?term=${encodeParam(searchTerm)}&entity=song&limit=1")
        .get()
        .build()
      runCatching { executeRaw(itunesReq) }.getOrNull()?.let { raw ->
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
          }
        }
      }
    }

    var artistBio: String? = null
    var wikiUrl: String? = null
    var artistThumb: String? = null
    val wikiTarget = artistName?.trim()?.takeIf { it.isNotBlank() && !it.equals("Unknown Artist", true) }
    if (wikiTarget != null) {
      val wikiReq = Request.Builder()
        .url("https://en.wikipedia.org/api/rest_v1/page/summary/${encodeParam(wikiTarget).replace("+", "%20")}")
        .header("Accept", "application/json")
        .get()
        .build()
      runCatching { executeRaw(wikiReq) }.getOrNull()?.let { raw ->
        runCatching {
          val obj = json.parseToJsonElement(raw).jsonObject
          val type = obj["type"]?.jsonPrimitive?.content.orEmpty()
          if (type != "disambiguation") {
            artistBio = obj["extract"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            wikiUrl = obj["content_urls"]?.jsonObject?.get("desktop")
              ?.jsonObject?.get("page")?.jsonPrimitive?.content
            artistThumb = obj["thumbnail"]?.jsonObject?.get("source")?.jsonPrimitive?.content
          }
        }
      }
    }

    TrackInsights(
      artistName = artistName,
      albumName = albumName,
      genre = genre,
      releaseYear = releaseYear,
      country = country,
      artworkUrl = artworkUrl,
      artistBio = artistBio,
      wikiUrl = wikiUrl,
      artistThumbnail = artistThumb,
    ).also { insightsCache[cacheKey] = it }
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
    val request = DownloadManager.Request(Uri.parse(resolved))
      .setTitle(song.cleanTitle)
      .setDescription("${song.resolvedArtist} • RhythmX")
      .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
      .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "RhythmX/$safeName.mp3")
    dm.enqueue(request)
    return true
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
    private val sharedArtworkCache = ConcurrentHashMap<String, String>()
    private val artworkSemaphore = Semaphore(4)
    private val artworkHttpClient: OkHttpClient by lazy {
      OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
    }
    private val artworkJson = Json { ignoreUnknownKeys = true; isLenient = true }

    fun cachedArtworkForTitle(rawTitle: String): String? {
      val clean = rawTitle.removePrefix("~/").trim()
      return sharedArtworkCache[clean]?.ifBlank { null }
    }

    /**
     * Fetches and caches 600x600 iTunes album artwork when DB tracks lack `imageUrl`.
     */
    suspend fun lookupArtworkCached(rawTitle: String): String? = withContext(Dispatchers.IO) {
      val cleanTitle = rawTitle.removePrefix("~/").trim()
      if (cleanTitle.isBlank()) return@withContext null
      sharedArtworkCache[cleanTitle]?.let { return@withContext it.ifBlank { null } }

      artworkSemaphore.acquire()
      try {
        sharedArtworkCache[cleanTitle]?.let { return@withContext it.ifBlank { null } }
        val encoded = URLEncoder.encode(cleanTitle, "UTF-8")
        val req = Request.Builder()
          .url("https://itunes.apple.com/search?term=$encoded&entity=song&limit=1")
          .get()
          .build()
        val artUrl = runCatching {
          artworkHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val raw = resp.body?.string().orEmpty()
            val first = artworkJson.parseToJsonElement(raw).jsonObject["results"]
              ?.jsonArray?.firstOrNull()?.jsonObject ?: return@use null
            first["artworkUrl100"]?.jsonPrimitive?.content
              ?.replace("100x100", "600x600")
              ?.replace("http://", "https://")
          }
        }.getOrNull()
        sharedArtworkCache[cleanTitle] = artUrl.orEmpty()
        artUrl
      } finally {
        artworkSemaphore.release()
      }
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
