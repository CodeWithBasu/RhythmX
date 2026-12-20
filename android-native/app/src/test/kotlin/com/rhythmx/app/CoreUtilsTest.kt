package com.rhythmx.app

import androidx.compose.ui.graphics.Color
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.rhythmx.app.audio.ProgenitorReverbPreset
import com.rhythmx.app.audio.RhythmEqPresets
import com.rhythmx.app.audio.SpectrumAnd8DAudioProcessor
import com.rhythmx.app.model.AppAppearanceMode
import com.rhythmx.app.model.AppThemePalette
import com.rhythmx.app.model.BestPartDetector
import com.rhythmx.app.model.BestPartSource
import com.rhythmx.app.model.LyricLine
import com.rhythmx.app.model.PlaylistImporter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import com.rhythmx.app.data.RhythmXApi
import com.rhythmx.app.model.AppUpdateChecker
import com.rhythmx.app.model.AppUpdateMetadataDto
import com.rhythmx.app.model.DynamicPaletteMode
import com.rhythmx.app.model.FriendlyErrors
import com.rhythmx.app.model.EqualPowerCurve
import com.rhythmx.app.model.HomeCategory
import com.rhythmx.app.model.HomeMixRotation
import com.rhythmx.app.model.KaraokeMatcher
import com.rhythmx.app.model.LyricSearchUtils
import com.rhythmx.app.model.MetadataCleaner
import com.rhythmx.app.model.NotificationContentPlanner
import com.rhythmx.app.model.PartySyncEngine
import com.rhythmx.app.model.PlayLaunchCountdownPlanner
import com.rhythmx.app.model.SongDto
import java.util.Calendar
import java.util.TimeZone
import com.rhythmx.app.model.TrackRanking
import com.rhythmx.app.model.VoiceCommandAction
import com.rhythmx.app.model.VoiceCommandPlanner
import com.rhythmx.app.model.categorizeSongs
import com.rhythmx.app.model.extractPartyRoomId
import com.rhythmx.app.model.formatCompactCount
import com.rhythmx.app.ui.theme.Rgb
import com.rhythmx.app.ui.theme.RhythmCrimsonBase
import com.rhythmx.app.ui.theme.RhythmCrimsonDark
import com.rhythmx.app.ui.theme.RhythmCrimsonRadialMid
import com.rhythmx.app.ui.theme.RhythmCrimsonRadialTop
import com.rhythmx.app.ui.theme.RhythmRed
import com.rhythmx.app.ui.theme.RhythmRose
import com.rhythmx.app.ui.theme.deriveSeededRgb
import com.rhythmx.app.ui.theme.generateDynamicThemeColors
import com.rhythmx.app.ui.theme.resolveRhythmPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreUtilsTest {
  @Test
  fun `parseSyncedLrc parses single and multi-timestamp chorus lines sorted`() {
    val lrc = """
      [ar:Test Artist]
      [01:10.50]Second verse
      [00:12.25][01:45.000]Chorus line
      [00:05.0]Intro
    """.trimIndent()

    val lines = RhythmXApi.parseSyncedLrc(lrc)
    assertEquals(4, lines.size)
    assertEquals("Intro", lines[0].text)
    assertEquals(5.0, lines[0].timeSec, 0.01)
    assertEquals("Chorus line", lines[1].text)
    assertEquals(12.25, lines[1].timeSec, 0.01)
    assertEquals("Second verse", lines[2].text)
    assertEquals(70.50, lines[2].timeSec, 0.01)
    assertEquals("Chorus line", lines[3].text)
    assertEquals(105.0, lines[3].timeSec, 0.01)
  }

  @Test
  fun `songDto resolves cleanTitle and parenthetical artist fallback`() {
    val track = SongDto(id = "1", title = "~/Midnight City (M83)", artist = "Unknown Artist", duration = 243.0)
    assertEquals("Midnight City (M83)", track.cleanTitle)
    assertEquals("M83", track.resolvedArtist)
    assertTrue(track.subtitle.contains("4:03"))
  }

  @Test
  fun `dynamic palette modes produce expected distinct themes`() {
    val seed = deriveSeededRgb("Midnight Star")
    val mono = generateDynamicThemeColors(seed, DynamicPaletteMode.MONOCHROME)
    val expressive = generateDynamicThemeColors(Rgb(240, 60, 110), DynamicPaletteMode.EXPRESSIVE)
    assertEquals(Color(0xFFF4F4F5), mono.accent)
    assertNotEquals(expressive.accent, expressive.accentMuted)
  }

  @Test
  fun `audio processor manages 8D toggle and decays bands cleanly`() {
    val processor = SpectrumAnd8DAudioProcessor()
    assertFalse(processor.is8DEnabled)
    processor.is8DEnabled = true
    assertTrue(processor.is8DEnabled)

    val out = FloatArray(SpectrumAnd8DAudioProcessor.BAND_COUNT)
    processor.decayIdle()
    processor.copyBandsInto(out)
    assertTrue(out.all { it in 0f..1f })
  }

  @Test
  fun `decodeSongsArraySafely handles mmss duration strings and inline data URLs`() {
    val api = RhythmXApi()
    val payload = """
      [
        {"_id":"69a6ec98","id":"69a6ec98","title":"Aankh Marey (Simmba)","language":"Hindi","url":"/songs/Aankh Marey Simmba.mp3","duration":213,"likesCount":2},
        {"_id":"69aefe87","id":"69aefe87","title":"Aavan Jaavan","language":"Hindi","url":"/songs/aavan-jaavan.mp3","duration":"03:15","likesCount":null},
        {"_id":"69af0a81","id":"69af0a81","title":"Na Kajre Ki Dhar","language":"Hindi","url":"data:audio/mpeg;base64,SUQz","duration":194}
      ]
    """.trimIndent()

    val decoded = api.decodeSongsArraySafely(payload)
    assertEquals(3, decoded.size)
    assertEquals(195.0, decoded[1].duration, 0.01)
    assertEquals(0, decoded[1].likesCount)
    assertEquals("/api/songs/69af0a81/stream", decoded[2].url)
    assertTrue(api.resolveStreamUrl(decoded[0]).endsWith("/songs/Aankh%20Marey%20Simmba.mp3"))
  }

  @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
  @Test
  fun `audio processor resolves distinct bass vs treble rhythm peaks via 4096-pt FFT`() {
    val processor = SpectrumAnd8DAudioProcessor()
    processor.configure(AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
    processor.flush()

    // Feed 80 Hz kick-drum bass sine wave (~4600 stereo frames = > 4096 FFT window)
    val frames = 4608
    val buf = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
    for (i in 0 until frames) {
      val s = (sin(2.0 * PI * 80.0 * i / 44100.0) * 26000.0).toInt().toShort()
      buf.putShort(s)
      buf.putShort(s)
    }
    buf.flip()
    val wasActive = processor.isVisualizerActive
    processor.isVisualizerActive = true
    try {
      processor.queueInput(buf)

      val out = FloatArray(SpectrumAnd8DAudioProcessor.BAND_COUNT)
      processor.readTargetBandsAt(System.nanoTime() + 500_000_000L, out)
      val bassAvg = out.slice(4..16).average()
      val trebleAvg = out.slice(45..60).average()
      assertTrue("Expected 80 Hz bass energy ($bassAvg) > treble ($trebleAvg)", bassAvg > trebleAvg + 0.15)
    } finally {
      processor.isVisualizerActive = wasActive
    }
  }

  @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
  @Test
  fun `audio processor flush clears stale song frames and streams new song smoothly`() {
    val processor = SpectrumAnd8DAudioProcessor()
    processor.configure(AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
    processor.isVisualizerActive = true

    fun feedSine(freqHz: Double, frames: Int = 5632) {
      val buf = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
      for (i in 0 until frames) {
        val s = (sin(2.0 * PI * freqHz * i / 44100.0) * 24000.0).toInt().toShort()
        buf.putShort(s)
        buf.putShort(s)
      }
      buf.flip()
      processor.queueInput(buf)
    }

    // Song A: 80 Hz heavy bass
    feedSine(80.0)
    val songAOut = FloatArray(SpectrumAnd8DAudioProcessor.BAND_COUNT)
    assertTrue(processor.readTargetBandsAt(System.nanoTime() + 500_000_000L, songAOut))

    // Simulate track skip -> ExoPlayer calls flush() on the AudioProcessor
    processor.flush()
    val emptyAfterFlush = FloatArray(SpectrumAnd8DAudioProcessor.BAND_COUNT)
    assertFalse("Latency queue should be empty immediately after flush", processor.readTargetBandsAt(System.nanoTime(), emptyAfterFlush))

    // Song B: 4500 Hz treble (larger burst >64 hops shouldn't wrap/stall)
    feedSine(4500.0, frames = 40960)
    val baseReadNs = System.nanoTime()
    val songBOut = FloatArray(SpectrumAnd8DAudioProcessor.BAND_COUNT)
    assertTrue(processor.readTargetBandsAt(baseReadNs + 700_000_000L, songBOut))
    val bassAvgB = songBOut.slice(4..14).average()
    val treblePeakB = songBOut.slice(45..58).max()
    assertTrue("Expected Song A 80 Hz bass ($bassAvgB) cleared after flush", bassAvgB < 0.035)
    assertTrue("Expected Song B treble peak ($treblePeakB) >> bass ($bassAvgB) after flush", treblePeakB > bassAvgB + 0.30)
  }

  @Test
  fun `categorizeSongs populates all 11 mood pills cleanly without duplicates`() {
    val catalog = listOf(
      SongDto(id = "1", title = "Gym Beast Power", artist = "Badshah", language = "Hindi", mood = "Workout", duration = 200.0),
      SongDto(id = "2", title = "Bom Diggy Diggy", artist = "Zack Knight", language = "Hindi", mood = "Feel Good", duration = 210.0),
      SongDto(id = "3", title = "Kala Chashma Remix", artist = "Amar Arshi", language = "Hindi", mood = "Energized", duration = 190.0),
      SongDto(id = "4", title = "Sukoon Acoustic", artist = "Arijit", language = "Hindi", mood = "Relief", duration = 220.0),
      SongDto(id = "5", title = "Flight Chill Lofi", artist = "Mellow", language = "English", mood = "Relax", duration = 180.0),
      SongDto(id = "6", title = "Tum Hi Ho", artist = "Arijit Singh", language = "Hindi", mood = "Romance", duration = 250.0),
      SongDto(id = "7", title = "Saturday Club Party", artist = "Indeep Bakshi", language = "Hindi", mood = "Party", duration = 205.0),
      SongDto(id = "8", title = "Highway Drive", artist = "Coastal", language = "English", mood = "Commute", duration = 230.0),
      SongDto(id = "9", title = "Channa Mereya", artist = "Arijit Singh", language = "Hindi", mood = "Sad", duration = 260.0),
      SongDto(id = "10", title = "Deep Ambient Focus", artist = "Synth", language = "English", mood = "Focus", duration = 240.0),
      SongDto(id = "11", title = "Midnight Dream", artist = "Luna", language = "English", mood = "Sleep", duration = 270.0),
      SongDto(id = "12", title = "Raatan Lambiyan", artist = "Jubin", language = "Hindi", mood = null, duration = 230.0),
    )

    assertEquals(12, HomeCategory.entries.size)
    assertEquals(catalog.size, categorizeSongs(catalog, HomeCategory.ALL).size)

    HomeCategory.entries.forEach { cat ->
      val result = categorizeSongs(catalog, cat)
      assertTrue("Expected non-empty mix for ${cat.label}", result.isNotEmpty())
      assertEquals("Duplicate track in ${cat.label}", result.size, result.distinctBy { it.songKey }.size)
    }

    assertTrue(categorizeSongs(catalog, HomeCategory.WORKOUT).any { it.id == "1" })
    assertTrue(categorizeSongs(catalog, HomeCategory.ROMANCE).any { it.id == "6" })
    assertTrue(categorizeSongs(catalog, HomeCategory.SAD).any { it.id == "9" })
  }

  @Test
  fun `extractPartyRoomId parses raw ids, web urls, custom schemes, and share text`() {
    val roomId = "69af0a81b3d2c1e4f5a67890"
    assertEquals(roomId, extractPartyRoomId(roomId))
    assertEquals(roomId, extractPartyRoomId("https://rhythm-x.vercel.app/player?party=$roomId"))
    assertEquals(roomId, extractPartyRoomId("https://rhythm-x.vercel.app/?party=$roomId&web=1"))
    assertEquals(roomId, extractPartyRoomId("rhythmx://listen?party=$roomId"))
    assertEquals(roomId, extractPartyRoomId("rhythmx://party/$roomId"))
    assertEquals(roomId, extractPartyRoomId("Join my RhythmX Listen Together room!\nOpen: https://rhythm-x.vercel.app/player?party=$roomId"))
    assertEquals(null, extractPartyRoomId("https://rhythm-x.vercel.app/player?song=$roomId"))
    assertEquals(null, extractPartyRoomId("invalid-room-code"))
  }

  @Test
  fun `metadataCleaner strips upload noise, Topic suffix, and extracts artists`() {
    val cleaned = MetadataCleaner.clean(
      rawTitle = "~/Arijit Singh - Tum Hi Ho (Official Video) [320kbps] (feat. Mithoon)",
      rawArtist = "Arijit Singh - Topic",
    )
    assertEquals("Tum Hi Ho", cleaned.cleanTitle)
    assertEquals("Arijit Singh", cleaned.primaryArtist)
    assertTrue(cleaned.featuredArtists.contains("Mithoon"))
    assertEquals("Tum Hi Ho Arijit Singh", cleaned.searchQuery)
  }

  @Test
  fun `equalPowerCurve preserves constant acoustic power across crossfade`() {
    val start = EqualPowerCurve.calculateGains(0f)
    assertEquals(1f, start.outgoingGain, 0.001f)
    assertEquals(0f, start.incomingGain, 0.001f)

    val mid = EqualPowerCurve.calculateGains(0.5f)
    val midPower = mid.outgoingGain * mid.outgoingGain + mid.incomingGain * mid.incomingGain
    assertEquals(1f, midPower, 0.001f)

    val end = EqualPowerCurve.calculateGains(1f)
    assertEquals(0f, end.outgoingGain, 0.001f)
    assertEquals(1f, end.incomingGain, 0.001f)
  }

  @Test
  fun `ttmlToLrc converts BetterLyrics TTML timestamps and unescapes entities`() {
    val ttml = """
      <tt><body><div>
        <p begin="00:12.45">First &amp; crisp line</p>
        <p begin="25.5s">Don&apos;t stop the beat</p>
      </div></body></tt>
    """.trimIndent()

    val lrc = RhythmXApi.ttmlToLrc(ttml) ?: error("Expected parsed LRC")
    val lines = RhythmXApi.parseSyncedLrc(lrc)
    assertEquals(2, lines.size)
    assertEquals("First & crisp line", lines[0].text)
    assertEquals(12.45, lines[0].timeSec, 0.02)
    assertEquals("Don't stop the beat", lines[1].text)
    assertEquals(25.5, lines[1].timeSec, 0.02)
  }

  @Test
  fun `glow palette mode populates six distinct orb colors`() {
    val swatches = listOf(
      Rgb(225, 30, 80),
      Rgb(255, 140, 60),
      Rgb(45, 20, 65),
      Rgb(120, 90, 170),
      Rgb(60, 160, 190),
      Rgb(20, 10, 30),
    )
    val theme = generateDynamicThemeColors(swatches.first(), DynamicPaletteMode.GLOW, swatches)
    assertEquals(6, theme.orbColors.size)
    assertTrue(theme.orbColors.distinct().size >= 4)
  }

  @Test
  fun `partySyncEngine calibrates min-RTT server clock and extrapolates across buffering`() {
    var est = PartySyncEngine.ClockEstimate()
    est = PartySyncEngine.recordClockSample(est, t0MonoMs = 1_000L, serverTimeMs = 100_050L, t1MonoMs = 1_100L) // rtt 100 -> offset 99,000
    est = PartySyncEngine.recordClockSample(est, t0MonoMs = 2_000L, serverTimeMs = 101_010L, t1MonoMs = 2_020L) // rtt 20 -> offset 99,000
    est = PartySyncEngine.recordClockSample(est, t0MonoMs = 3_000L, serverTimeMs = 105_000L, t1MonoMs = 5_800L) // outlier spike >2.5s ignored

    assertTrue(est.calibrated)
    assertEquals(20L, est.bestRttMs)
    assertEquals(104_000L, PartySyncEngine.estimateServerNowMs(est, nowMonoMs = 5_000L))

    val anchor = PartySyncEngine.PartySyncAnchor(
      songKey = "s1",
      basePosMs = 30_000L,
      anchorServerMs = 100_000L,
      isPlaying = true,
      playbackRate = 1f,
    )
    val extrapolated = PartySyncEngine.computeTargetPositionMs(anchor, estimatedServerNowMs = 101_650L, manualOffsetMs = 50)
    assertEquals(31_700L, extrapolated)
  }

  @Test
  fun `partySyncEngine selects locked, smooth pitch-safe micro-nudge, or hard seek across drift zones`() {
    val locked = PartySyncEngine.decideDriftCorrection(targetPosMs = 10_020L, actualPosMs = 10_000L)
    assertTrue(locked is PartySyncEngine.SyncDecision.Locked)

    val behind = PartySyncEngine.decideDriftCorrection(targetPosMs = 10_220L, actualPosMs = 10_000L)
    assertTrue(behind is PartySyncEngine.SyncDecision.MicroNudge)
    val behindSpeed = (behind as PartySyncEngine.SyncDecision.MicroNudge).speed
    assertTrue(behindSpeed > 1.0f && behindSpeed <= 1.07f)

    val ahead = PartySyncEngine.decideDriftCorrection(targetPosMs = 9_820L, actualPosMs = 10_000L)
    assertTrue(ahead is PartySyncEngine.SyncDecision.MicroNudge)
    val aheadSpeed = (ahead as PartySyncEngine.SyncDecision.MicroNudge).speed
    assertTrue(aheadSpeed < 1.0f && aheadSpeed >= 0.93f)

    val bigJump = PartySyncEngine.decideDriftCorrection(targetPosMs = 12_000L, actualPosMs = 10_000L)
    assertTrue(bigJump is PartySyncEngine.SyncDecision.HardSeek)

    val postBufferSnap = PartySyncEngine.decideDriftCorrection(
      targetPosMs = 10_140L,
      actualPosMs = 10_000L,
      isSnapWindow = true,
    )
    assertTrue(postBufferSnap is PartySyncEngine.SyncDecision.HardSeek)
  }

  @Test
  fun `trackRanking promotes authentic originals over covers and collapses duplicate copies`() {
    val alfaazPool = listOf(
      SongDto(id = "1", title = "Alfaaz (Alan Walker Relight)", artist = "Alan Walker, Hamza Malik", url = "https://a/1", isExternal = true),
      SongDto(id = "2", title = "Alfaaz - Acoustic", artist = "Hamza Malik, Atif Khan", url = "https://a/2", isExternal = true),
      SongDto(id = "3", title = "Alfaaz (Female Version)", artist = "Tuneit, Ajima", url = "https://a/3", isExternal = true),
      SongDto(id = "4", title = "Alfaaz (Cover of Hamza Mailk &amp; Zain Zohaib)", artist = "Teesh Beats", url = "https://a/4", isExternal = true),
      SongDto(id = "5", title = "ALFAAZ", artist = "Toshit Saini, Samaya", url = "https://a/5", isExternal = true),
      SongDto(id = "db1", title = "Alfaaz", artist = "Hamza Malik & Zain Zohaib", url = "https://res.cloudinary.com/demo/alfaaz.m4a", isExternal = false),
    )
    val ranked = TrackRanking.rankAndDeduplicate(alfaazPool, "Alfaaz Hamza Malik", limit = 10)
    assertEquals("db1", ranked.first().id)
    assertFalse(ranked.any { it.title.contains("Cover", ignoreCase = true) || it.title.contains("Female", ignoreCase = true) })

    val acousticRanked = TrackRanking.rankAndDeduplicate(alfaazPool, "Alfaaz Acoustic", limit = 10)
    assertEquals("2", acousticRanked.first().id)

    val raanjhanPool = listOf(
      SongDto(id = "r1", title = "Raanjhan (From &quot;Do Patti&quot;)", artist = "Parampara Tandon, Sachet-Parampara", url = "https://r/1", isExternal = true),
      SongDto(id = "r2", title = "Raanjhan", artist = "Sachet-Parampara, Parampara Tandon", url = "https://r/2", isExternal = true),
      SongDto(id = "r3", title = "Raanjhan (Slowed + Reverb)", artist = "DJ Lofi", url = "https://r/3", isExternal = true),
    )
    val dedupedRaanjhan = TrackRanking.rankAndDeduplicate(raanjhanPool, "Raanjhan", limit = 10)
    assertEquals(1, dedupedRaanjhan.size)
    assertEquals("r2", dedupedRaanjhan.first().id)
  }

  @Test
  fun `homeMixRotation fills 15-20 carousel tracks and rotates shelves across seeds`() {
    val catalog = (1..36).map { i ->
      SongDto(
        id = "s$i",
        title = "Trending Track $i",
        artist = "Artist ${(i % 9) + 1}",
        imageUrl = "https://img/$i.jpg",
        likesCount = i,
      )
    }

    val carouselA = HomeMixRotation.buildTrendingCarousel(catalog, seed = 101L, targetCount = 18)
    val carouselB = HomeMixRotation.buildTrendingCarousel(catalog, seed = 202L, targetCount = 18)
    assertEquals(18, carouselA.size)
    assertEquals(18, carouselA.distinctBy { it.songKey }.size)
    assertNotEquals(carouselA.map { it.id }, carouselB.map { it.id })

    val shelfA = HomeMixRotation.buildRotatingShelf(catalog, seed = 101L, salt = "feelgood-relax")
    val shelfB = HomeMixRotation.buildRotatingShelf(catalog, seed = 202L, salt = "feelgood-relax")
    assertEquals(catalog.size, shelfA.size)
    assertNotEquals(shelfA.take(8).map { it.id }, shelfB.take(8).map { it.id })
  }

  @Test
  fun `appUpdateChecker prompts older app versions on startup until updated`() {
    val release = AppUpdateMetadataDto(
      latestVersionCode = 3,
      latestVersionName = "2.1.0",
      minRequiredVersionCode = 1,
      apkUrl = "https://rhythm-x.vercel.app/downloads/RhythmX.apk",
    )

    assertTrue(AppUpdateChecker.shouldPromptOnStartup(currentVersionCode = 2, info = release, sessionDismissed = false))
    assertFalse(AppUpdateChecker.shouldPromptOnStartup(currentVersionCode = 2, info = release, sessionDismissed = true))
    assertTrue(AppUpdateChecker.shouldPromptOnStartup(currentVersionCode = 2, info = release, sessionDismissed = true, forceManual = true))
    assertFalse(AppUpdateChecker.shouldPromptOnStartup(currentVersionCode = 3, info = release, sessionDismissed = false))

    val mandatory = release.copy(minRequiredVersionCode = 3)
    assertTrue(AppUpdateChecker.shouldPromptOnStartup(currentVersionCode = 2, info = mandatory, sessionDismissed = true))
  }

  @Test
  fun `friendlyErrors hides raw ExoPlayer codes and reports clear offline internet message`() {
    val offlinePlayback = FriendlyErrors.fromPlaybackError(
      errorCode = 2001,
      errorCodeName = "ERROR_CODE_IO_NETWORK_CONNECTION_FAILED",
      isOnline = false,
    )
    assertFalse(offlinePlayback.contains("ERROR_CODE"))
    assertTrue(offlinePlayback.contains("internet connection", ignoreCase = true))

    val dnsError = FriendlyErrors.fromThrowable(
      err = java.net.UnknownHostException("Unable to resolve host \"rhythm-x.vercel.app\""),
      fallback = "Request failed",
      isOnline = true,
    )
    assertTrue(dnsError.contains("internet connection", ignoreCase = true))

    val timeoutError = FriendlyErrors.fromThrowable(
      err = java.net.SocketTimeoutException("timeout"),
      fallback = "Request failed",
      isOnline = true,
    )
    assertTrue(timeoutError.contains("timed out", ignoreCase = true))

    val missingLocal = FriendlyErrors.fromPlaybackError(
      errorCode = 2005,
      errorCodeName = "ERROR_CODE_IO_FILE_NOT_FOUND",
      isOnline = true,
    )
    assertTrue(missingLocal.contains("not available", ignoreCase = true) || missingLocal.contains("isn't available", ignoreCase = true))
  }

  @Test
  fun `notificationContentPlanner rotates Hindi and English trending and mood picks`() {
    val catalog = listOf(
      SongDto(id = "1", title = "Alfaaz", artist = "Hamza Malik", language = "Urdu", mood = "Romance"),
      SongDto(id = "2", title = "Blinding Lights", artist = "The Weeknd", language = "English", mood = "Energized"),
    )
    val items = (0..3).map { NotificationContentPlanner.buildPeriodicMessage(it, catalog) }
    assertEquals(listOf("trending", "mood", "trending", "mood"), items.map { it.action })
    assertTrue(items[0].body.contains("Alfaaz"))
    assertTrue(items[2].body.contains("Blinding Lights"))
    assertTrue(items.all { it.title.isNotBlank() && it.body.isNotBlank() })
  }

  @Test
  fun `formatCompactCount and Echo equalizer reverb presets match expected bounds`() {
    assertEquals("15.6M", formatCompactCount("15642123"))
    assertEquals("2.7M", formatCompactCount("2,740,000"))
    assertEquals("942.0K", formatCompactCount("942000"))
    assertEquals("720", formatCompactCount("720"))
    assertEquals("", formatCompactCount("0"))

    assertTrue(RhythmEqPresets.ALL.size >= 15)
    assertTrue(RhythmEqPresets.ALL.all { it.gains10.size == 10 })
    val dolby = RhythmEqPresets.findById("dolby_open") ?: error("Missing Dolby preset")
    assertEquals("Dolby", dolby.group)
    assertEquals(ProgenitorReverbPreset.ARENA, ProgenitorReverbPreset.fromName("ARENA"))
    assertEquals(ProgenitorReverbPreset.OFF, ProgenitorReverbPreset.fromName("nonexistent"))
  }

  @Test
  fun `buildSavedArtistFirstMix prioritizes followed artists first and rotates by time seed`() {
    val catalog = listOf(
      SongDto(id = "c1", title = "Pop Track 1", artist = "Artist A", url = "https://a/1"),
      SongDto(id = "c2", title = "Pop Track 2", artist = "Artist B", url = "https://a/2"),
      SongDto(id = "c3", title = "Pop Track 3", artist = "Artist C", url = "https://a/3"),
    )
    val savedTracks = listOf(
      SongDto(id = "s1", title = "Namo Namo", artist = "Shreya Ghoshal", url = "https://s/1"),
      SongDto(id = "s2", title = "Deewani Mastani", artist = "Shreya Ghoshal", url = "https://s/2"),
      SongDto(id = "s3", title = "Sun Raha Hai", artist = "Shreya Ghoshal", url = "https://s/3"),
      SongDto(id = "s4", title = "Ghar More Pardesiya", artist = "Shreya Ghoshal", url = "https://s/4"),
    )
    val mixA = HomeMixRotation.buildSavedArtistFirstMix(catalog, savedTracks, setOf("Shreya Ghoshal"), seed = 101L, salt = "todays")
    val mixB = HomeMixRotation.buildSavedArtistFirstMix(catalog, savedTracks, setOf("Shreya Ghoshal"), seed = 202L, salt = "todays")

    assertEquals(7, mixA.size)
    assertTrue(mixA.take(4).all { it.resolvedArtist.contains("Shreya", ignoreCase = true) })
    assertTrue(mixB.take(4).all { it.resolvedArtist.contains("Shreya", ignoreCase = true) })
    assertNotEquals(mixA.take(4).map { it.id }, mixB.take(4).map { it.id })
  }

  @Test
  fun `PlayLaunchCountdownPlanner schedules Jan 1 through Feb 11 Saraswati Puja milestones cleanly`() {
    val ist = TimeZone.getTimeZone("Asia/Kolkata")
    fun millisIst(year: Int, month: Int, day: Int, hour: Int = 9): Long =
      Calendar.getInstance(ist).apply {
        clear()
        set(year, month, day, hour, 0, 0)
      }.timeInMillis

    // Before Jan 1, 2027 -> inactive
    assertNull(PlayLaunchCountdownPlanner.buildScheduledMessage(millisIst(2026, Calendar.DECEMBER, 9)))
    assertNull(PlayLaunchCountdownPlanner.buildScheduledMessage(millisIst(2026, Calendar.DECEMBER, 31, 23)))

    // Jan 1, 2027 kickoff -> 41 days remaining
    val jan1 = PlayLaunchCountdownPlanner.buildScheduledMessage(millisIst(2027, Calendar.JANUARY, 1))
      ?: error("Expected Jan 1 launch countdown copy")
    assertEquals("jan1_kickoff", jan1.tag)
    assertEquals(41, jan1.daysRemaining)
    assertEquals(PlayLaunchCountdownPlanner.ACTION_COUNTDOWN, jan1.action)
    assertTrue(jan1.body.contains("Feb 11", ignoreCase = true))

    // Jan 12 milestone -> 30 days remaining
    val jan12 = PlayLaunchCountdownPlanner.buildScheduledMessage(millisIst(2027, Calendar.JANUARY, 12))
      ?: error("Expected Jan 12 milestone copy")
    assertEquals("m_30d", jan12.tag)
    assertEquals(30, jan12.daysRemaining)

    // Final week daily + Tomorrow + Launch Day
    val feb4 = PlayLaunchCountdownPlanner.buildScheduledMessage(millisIst(2027, Calendar.FEBRUARY, 4))!!
    assertEquals("m_7d", feb4.tag)
    assertEquals(7, feb4.daysRemaining)

    val feb10 = PlayLaunchCountdownPlanner.buildScheduledMessage(millisIst(2027, Calendar.FEBRUARY, 10))!!
    assertEquals("m_1d", feb10.tag)
    assertEquals(1, feb10.daysRemaining)

    val feb11 = PlayLaunchCountdownPlanner.buildScheduledMessage(millisIst(2027, Calendar.FEBRUARY, 11))!!
    assertEquals("live_feb11", feb11.tag)
    assertEquals(0, feb11.daysRemaining)
    assertEquals(PlayLaunchCountdownPlanner.ACTION_LIVE, feb11.action)
    assertTrue(feb11.title.contains("Saraswati Puja", ignoreCase = true))

    // Past 7-day grace window -> inactive again
    assertNull(PlayLaunchCountdownPlanner.buildScheduledMessage(millisIst(2027, Calendar.FEBRUARY, 25)))
  }

  @Test
  fun `VoiceCommandPlanner parses assistant queries, 8D controls, moods, and Hinglish requests cleanly`() {
    assertEquals(
      VoiceCommandAction.PlaySearch("Alfaaz"),
      VoiceCommandPlanner.parse("Play Alfaaz on RhythmX"),
    )
    assertEquals(
      VoiceCommandAction.PlaySearch("Lover Diljit Dosanjh"),
      VoiceCommandPlanner.parse("play Lover in rhythmx", artistHint = "Diljit Dosanjh"),
    )
    assertEquals(
      VoiceCommandAction.PlaySearch("Barsaat"),
      VoiceCommandPlanner.parse("Chala do Barsaat song"),
    )
    assertEquals(
      VoiceCommandAction.Toggle8D(true),
      VoiceCommandPlanner.parse("Turn on 8D audio"),
    )
    assertEquals(
      VoiceCommandAction.Toggle8D(false),
      VoiceCommandPlanner.parse("Disable 8D mode"),
    )
    assertEquals(
      VoiceCommandAction.Control("next"),
      VoiceCommandPlanner.parse("Skip song"),
    )
    assertEquals(
      VoiceCommandAction.OpenMode("visualizer"),
      VoiceCommandPlanner.parse("Show visualizer"),
    )
    assertEquals(
      VoiceCommandAction.PlayMood(HomeCategory.RELAX),
      VoiceCommandPlanner.parse("Play Relax Mix"),
    )
    assertEquals(
      VoiceCommandAction.PlaySearch("hum tere bin ab reh nahi sakte love"),
      VoiceCommandPlanner.parse("Play hum tere bin ab reh nahi sakte love"),
    )
  }

  @Test
  fun `LyricSearchUtils cleans multilingual YouTube titles and TrackRanking boosts lyric matches`() {
    val hindiCand = LyricSearchUtils.sanitizeYouTubeCandidate(
      rawTitle = "Aasan Nahin Yahan  Lyrics  Arijit Singh Full Song   Jismo Ke Peeche Bhaage Ho Phirte Song Lyrics",
      channelOrSubtitle = "Music God Arijit Singh",
      rawQuery = "jismon ke peeche bhage ho",
    )
    assertEquals("Aasan Nahin Yahan", hindiCand?.first)
    assertTrue(hindiCand?.second?.contains("Arijit", ignoreCase = true) == true)

    val odiaCand = LyricSearchUtils.sanitizeYouTubeCandidate(
      rawTitle = "ନା ତମେ ମୋର । NA TAME MORA । Odia Full Lyrics Song Suresh Wadekar, Nivedita",
      channelOrSubtitle = "JEET MUSIC",
      rawQuery = "tume mora nayanara tara",
    )
    assertEquals("NA TAME MORA", odiaCand?.first)

    val punjabiCand = LyricSearchUtils.sanitizeYouTubeCandidate(
      rawTitle = "Narazgi (Lyrics)harsh benipal",
      channelOrSubtitle = "Hindi कहानियां",
      rawQuery = "karda ae gussa meri nikki nikki",
    )
    assertEquals("Narazgi", punjabiCand?.first)
    assertTrue(punjabiCand?.second?.contains("harsh benipal", ignoreCase = true) == true)

    val noisyYtmPunjabi = LyricSearchUtils.sanitizeYouTubeCandidate(
      rawTitle = "Narazgi   New Heart Touching Video   Sad Punjabi Song   2018",
      channelOrSubtitle = "Shaker K M G",
      rawQuery = "karda ae gussa meri nikki nikki",
    )
    assertEquals("Narazgi", noisyYtmPunjabi?.first)

    val echoNoise = LyricSearchUtils.sanitizeYouTubeCandidate(
      rawTitle = "karda ae gussa meri nikki nikki gal da new love Romantic songs 2018",
      channelOrSubtitle = "Random Uploader",
      rawQuery = "karda ae gussa meri nikki nikki",
    )
    assertNull(echoNoise)

    val falseOverlap = SongDto(
      id = "s-overlap",
      title = "Chura Ke Dil Mera",
      artist = "Kumar Sanu",
      url = "https://cdn.example/1.mp4",
      isExternal = true,
    )
    val lyricHit = SongDto(
      id = "s-khairiyat",
      title = "Khairiyat",
      artist = "Arijit Singh",
      url = "https://cdn.example/2.mp4",
      isExternal = true,
      matchedLyric = "dil mera dekho na meri haisiyat pucho",
      lyricScore = 1650,
    )
    val ranked = TrackRanking.rankAndDeduplicate(
      songs = listOf(falseOverlap, lyricHit),
      rawQuery = "dil mera dekho na meri haisiyat pucho",
    )
    assertEquals("s-khairiyat", ranked.first().id)
  }

  @Test
  fun `BestPartDetector finds repeated chorus block and computes clean fallback drop`() {
    val chorusLines = listOf(
      LyricLine(4.0, "Soft intro whisper"),
      LyricLine(24.0, "Shining through the night we run"),
      LyricLine(29.0, "Hearts beating under neon sun"),
      LyricLine(65.0, "Second verse slows down"),
      LyricLine(92.0, "Shining through the night we run"),
      LyricLine(97.0, "Hearts beating under neon sun"),
    )
    val chorusHit = BestPartDetector.detect(chorusLines, durationMs = 210_000L)
    assertEquals(BestPartSource.CHORUS, chorusHit?.source)
    assertTrue((chorusHit?.startMs ?: 0L) in 20_000L..25_000L)

    val noRepeatLines = listOf(
      LyricLine(8.0, "Unique opening"),
      LyricLine(58.0, "Unique middle"),
    )
    val fallbackHit = BestPartDetector.detect(noRepeatLines, durationMs = 200_000L)
    assertEquals(BestPartSource.FALLBACK, fallbackHit?.source)
    assertTrue((fallbackHit?.startMs ?: 0L) >= 22_000L)
  }

  @Test
  fun `PlaylistImporter parses EXTM3U and Spotify CSV cleanly`() {
    val m3u = """
      #EXTM3U
      #EXTINF:240,Arijit Singh - Tum Hi Ho (Official Video)
      https://cdn.example/tumhiho.mp3
      #EXTINF:195,The Weeknd - Blinding Lights
      https://cdn.example/blinding.mp3
      #EXTINF:195,The Weeknd - Blinding Lights [Lyrics]
      https://cdn.example/blinding_dup.mp3
    """.trimIndent()
    val m3uItems = PlaylistImporter.parse(m3u)
    assertEquals(2, m3uItems.size)
    assertTrue(m3uItems[0].query.contains("Tum Hi Ho", ignoreCase = true))

    val csv = """
      Track Name,Artist Name,Album
      "Kesariya","Arijit Singh","Brahmastra"
      "Alfaaz","Hamza Malik","Single"
    """.trimIndent()
    val csvItems = PlaylistImporter.parse(csv)
    assertEquals(2, csvItems.size)
    assertEquals("Kesariya Arijit Singh", csvItems[0].query)
    assertEquals("Alfaaz Hamza Malik", csvItems[1].query)
  }

  @Test
  fun `RhythmThemePalette keeps Crimson Dark exact and adapts Pure White and Sapphire Blue`() {
    val crimsonDark = resolveRhythmPalette(
      isDark = true,
      appearanceMode = AppAppearanceMode.SYSTEM,
      themePalette = AppThemePalette.CRIMSON,
    )
    assertTrue(crimsonDark.isDefaultCrimsonDark)
    assertEquals(RhythmCrimsonBase, crimsonDark.backdropBase)
    assertEquals(RhythmCrimsonRadialTop, crimsonDark.backdropRadialTop)
    assertEquals(RhythmCrimsonRadialMid, crimsonDark.backdropRadialMid)
    assertEquals(RhythmCrimsonDark, crimsonDark.backdropRadialBottom)
    assertEquals(RhythmRed, crimsonDark.accentStrong)
    assertEquals(RhythmRose, crimsonDark.accent)
    assertEquals(Color.White, crimsonDark.textPrimary)

    val pureWhite = resolveRhythmPalette(
      isDark = false,
      appearanceMode = AppAppearanceMode.LIGHT,
      themePalette = AppThemePalette.CRIMSON,
    )
    assertFalse(pureWhite.isDark)
    assertFalse(pureWhite.isDefaultCrimsonDark)
    assertEquals(Color(0xFFFFFFFF), pureWhite.surface)
    assertTrue(pureWhite.textPrimary.red < 0.15f && pureWhite.textPrimary.green < 0.15f)

    val sapphireDark = resolveRhythmPalette(
      isDark = true,
      appearanceMode = AppAppearanceMode.DARK,
      themePalette = AppThemePalette.SAPPHIRE,
    )
    assertFalse(sapphireDark.isDefaultCrimsonDark)
    assertEquals(Color(0xFF020B29), sapphireDark.backdropBase)
    assertEquals(Color(0xFF3B82F6), sapphireDark.accent)
    assertEquals(Color(0xFF2563EB), sapphireDark.accentStrong)
  }

  @Test
  fun `MetadataCleaner repeatedly strips official junk tags and resolves primary artist`() {
    val first = MetadataCleaner.clean("Hamza Malik - Alfaaz (Official Video) [4K] | Lyrics", "")
    val second = MetadataCleaner.clean("Hamza Malik - Alfaaz (Official Video) [4K] | Lyrics", "")
    assertEquals(first, second)
    assertEquals("Alfaaz", first.cleanTitle)
    assertEquals("Hamza Malik", first.primaryArtist)
  }

  @Test
  fun `NotificationContentPlanner produces 12 consecutive non-repeating draws with no back-to-back artists`() {
    val pool = listOf(
      SongDto(id = "n1", title = "Tum Hi Ho", artist = "Arijit Singh", language = "Hindi", mood = "Romance"),
      SongDto(id = "n2", title = "Blinding Lights", artist = "The Weeknd", language = "English", mood = "Workout"),
      SongDto(id = "n3", title = "Born to Shine", artist = "Diljit Dosanjh", language = "Punjabi", mood = "Energized"),
      SongDto(id = "n4", title = "Husn", artist = "Anuv Jain", language = "Hindi", mood = "Relax"),
      SongDto(id = "n5", title = "Chahun Main Ya Naa", artist = "Palak Muchhal", language = "Hindi", mood = "Romance"),
      SongDto(id = "n6", title = "Rangabati", artist = "Krishna Beuraa", language = "Odia", mood = "Feel Good"),
      SongDto(id = "n7", title = "Levitating", artist = "Dua Lipa", language = "English", mood = "Party"),
      SongDto(id = "n8", title = "Softly", artist = "Karan Aujla", language = "Punjabi", mood = "Feel Good"),
      SongDto(id = "n9", title = "Tera Yaar Hoon Main", artist = "Rochak Kohli", language = "Hindi", mood = "Feel Good"),
      SongDto(id = "n10", title = "Die With A Smile", artist = "Bruno Mars", language = "English", mood = "Romance"),
      SongDto(id = "n11", title = "Alfaaz", artist = "Hamza Malik", language = "Hindi", mood = "Relax"),
      SongDto(id = "n12", title = "Mu Pardesi", artist = "Humane Sagar", language = "Odia", mood = "Romance"),
      SongDto(id = "n13", title = "Espresso", artist = "Sabrina Carpenter", language = "English", mood = "Feel Good"),
      SongDto(id = "n14", title = "Kesariya", artist = "Pritam", language = "Hindi", mood = "Romance"),
    )

    val seenKeys = mutableListOf<String>()
    val pickedArtists = mutableListOf<String>()
    var lastArtist = ""

    for (cycle in 0 until 12) {
      val copy = NotificationContentPlanner.buildFreshPeriodicMessage(
        cycleIndex = cycle,
        catalog = pool,
        followedArtists = setOf("Pritam", "Bruno Mars"),
        recentSongKeys = seenKeys,
        lastArtistName = lastArtist,
      )
      assertTrue("Duplicate songKey on cycle $cycle: ${copy.songKey}", copy.songKey !in seenKeys)
      assertFalse(
        "Repeated artist back-to-back on cycle $cycle: $lastArtist",
        copy.artistName.equals(lastArtist, ignoreCase = true),
      )
      seenKeys += copy.songKey
      pickedArtists += copy.artistName
      lastArtist = copy.artistName
    }

    assertEquals(12, seenKeys.distinct().size)
    assertTrue(pickedArtists.distinct().size >= 8)
  }

  @Test
  fun `rhythmBrain prioritizes matching momentum and prevents consecutive duplicate artists`() {
    val seed = SongDto(id = "s0", title = "Tum Hi Ho", artist = "Arijit Singh", language = "Hindi", mood = "Romance")
    val pool = listOf(
      seed,
      SongDto(id = "s1", title = "Apna Bana Le", artist = "Arijit Singh", language = "Hindi", mood = "Romance"),
      SongDto(id = "s2", title = "Kesariya", artist = "Pritam", language = "Hindi", mood = "Romance"),
      SongDto(id = "s3", title = "Raanjhan", artist = "Sachet-Parampara", language = "Hindi", mood = "Romance"),
      SongDto(id = "s4", title = "Workout Pump", artist = "Gym DJ", language = "English", mood = "Workout"),
    )
    val queued = com.rhythmx.app.model.RhythmBrain.buildSmartQueue(
      seedSong = seed,
      recentSongs = listOf(seed),
      pool = pool,
      likedIds = setOf("s2"),
      followedArtists = setOf("Pritam"),
      hourOfDay = 20,
      limit = 4,
      seed = 42L,
    )
    assertEquals(4, queued.size)
    assertFalse("Seed song must not repeat", queued.any { it.songKey == seed.songKey })
    assertEquals("s2", queued.first().songKey)
    assertFalse(
      "First smart-queue pick must not repeat seed artist back-to-back",
      queued.first().resolvedArtist.equals(seed.resolvedArtist, ignoreCase = true),
    )
    assertEquals("s4", queued.last().songKey)
  }

  @Test
  fun `karaokeMatcher selects exact instrumental tracks and rejects wrong-language or negated songs`() {
    val excuses = SongDto(
      id = "orig-excuses",
      title = "Excuses AP Dhillon",
      artist = "Punjab 2 Toronto",
      language = "Punjabi",
      url = "https://cdn/excuses.mp3",
      duration = 180.0,
    )
    val excusesQueries = KaraokeMatcher.buildQueries(excuses)
    assertTrue(excusesQueries.contains("Excuses instrumental"))
    assertTrue(excusesQueries.contains("Excuses karaoke"))

    val excusesPool = listOf(
      excuses,
      SongDto(id = "wrong-neg", title = "No Excuses (Karaoke Version)", artist = "Voice Versa", language = "English", url = "https://cdn/no.mp4", duration = 252.0),
      SongDto(id = "wrong-lang", title = "Excuses (Instrumental)", artist = "Saint Hills", language = "Portuguese", url = "https://cdn/sh.mp4", duration = 175.0),
      SongDto(id = "wrong-vocal", title = "Excuses", artist = "AP Dhillon", language = "Punjabi", url = "https://cdn/voc.mp4", duration = 177.0),
      SongDto(id = "good-punjabi", title = "Excuses (Instrumental)", artist = "Desi Keys", language = "Punjabi", url = "https://cdn/dk.mp4", duration = 178.0),
    )
    val excusesRanked = KaraokeMatcher.rankCandidates(excuses, excusesPool)
    assertEquals(listOf("good-punjabi"), excusesRanked.map { it.id })
    assertEquals("Studio Instrumental", KaraokeMatcher.describeTrack(excusesRanked.first()))

    val tumHiHo = SongDto(id = "orig-thh", title = "Tum Hi Ho", artist = "Mithoon, Arijit Singh", language = "Hindi", url = "https://cdn/thh.mp4", duration = 262.0)
    val thhPool = listOf(
      SongDto(id = "wrong-bandhu", title = "Tum Hi Ho Bandhu (Karaoke Version)", artist = "Studio", language = "Hindi", url = "https://cdn/b.mp4", duration = 283.0),
      SongDto(id = "good-flute", title = "Tum Hi Ho - Flute Instrumental", artist = "Mithoon", language = "Hindi", url = "https://cdn/f.mp4", duration = 262.0),
    )
    val thhRanked = KaraokeMatcher.rankCandidates(tumHiHo, thhPool)
    assertEquals(listOf("good-flute"), thhRanked.map { it.id })
    assertEquals("Flute Instrumental", KaraokeMatcher.describeTrack(thhRanked.first()))
  }

  @Test
  fun `stft vocal eliminator crushes center and off-center vocals while preserving bass and stereo instruments`() {
    fun runRms(freqHz: Double, gainL: Double, gainR: Double, sampleRate: Int = 44100, frames: Int = 8192): Pair<Double, Double> {
      val proc = SpectrumAnd8DAudioProcessor()
      proc.configure(AudioFormat(sampleRate, 2, C.ENCODING_PCM_16BIT))
      proc.flush()
      proc.karaokeEnabled = true
      proc.karaokeVocalCut = 1.0f
      proc.karaokeBassPreserve = true
      val input = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
      var inSumSq = 0.0
      for (n in 0 until frames) {
        val v = sin(2.0 * PI * freqHz * n / sampleRate)
        val sL = (v * gainL * 32000.0).toInt().coerceIn(-32768, 32767)
        val sR = (v * gainR * 32000.0).toInt().coerceIn(-32768, 32767)
        input.putShort(sL.toShort())
        input.putShort(sR.toShort())
        if (n >= 4096) inSumSq += (sL * sL + sR * sR) * 0.5
      }
      input.flip()
      proc.queueInput(input)
      val out = proc.output.order(ByteOrder.LITTLE_ENDIAN)
      var outSumSq = 0.0
      var counted = 0
      for (n in 0 until frames) {
        val oL = out.short.toDouble()
        val oR = out.short.toDouble()
        if (n >= 4096) {
          outSumSq += (oL * oL + oR * oR) * 0.5
          counted++
        }
      }
      val inRms = kotlin.math.sqrt(inSumSq / counted.coerceAtLeast(1))
      val outRms = kotlin.math.sqrt(outSumSq / counted.coerceAtLeast(1))
      return inRms to outRms
    }

    val (cIn, cOut) = runRms(1000.0, 0.5, 0.5)
    assertTrue("Dead-center 1kHz vocal should drop >30dB, ratio=${cOut / cIn}", cOut / cIn < 0.03)

    val (sibIn, sibOut) = runRms(7000.0, 0.5, 0.5)
    assertTrue("Dead-center 7kHz vocal sibilance should drop >26dB, ratio=${sibOut / sibIn}", sibOut / sibIn < 0.05)

    val (oIn, oOut) = runRms(1000.0, 0.72, 0.48)
    assertTrue("Off-center 1kHz vocal should drop >18dB, ratio=${oOut / oIn}", oOut / oIn < 0.12)

    val (sIn, sOut) = runRms(1000.0, 0.5, -0.5)
    assertTrue("Wide stereo 1kHz instrument should be preserved, ratio=${sOut / sIn}", sOut / sIn > 0.70)

    val (bIn, bOut) = runRms(60.0, 0.5, 0.5)
    assertTrue("Sub-bass 60Hz kick should be preserved, ratio=${bOut / bIn}", bOut / bIn > 0.75)

    // Verify cascaded 3-band mono vocal notch suppresses 1.5kHz mono singing cleanly
    val monoProc = SpectrumAnd8DAudioProcessor()
    monoProc.configure(AudioFormat(44100, 1, C.ENCODING_PCM_16BIT))
    monoProc.flush()
    monoProc.karaokeEnabled = true
    monoProc.karaokeVocalCut = 1.0f
    val mFrames = 4096
    val mInBuf = ByteBuffer.allocateDirect(mFrames * 2).order(ByteOrder.LITTLE_ENDIAN)
    var mInSq = 0.0
    for (n in 0 until mFrames) {
      val s = (sin(2.0 * PI * 1500.0 * n / 44100.0) * 16000.0).toInt().coerceIn(-32768, 32767)
      mInBuf.putShort(s.toShort())
      if (n >= 2048) mInSq += s * s
    }
    mInBuf.flip()
    monoProc.queueInput(mInBuf)
    val mOut = monoProc.output.order(ByteOrder.LITTLE_ENDIAN)
    var mOutSq = 0.0
    for (n in 0 until mFrames) {
      val s = mOut.short.toDouble()
      if (n >= 2048) mOutSq += s * s
    }
    val monoRatio = kotlin.math.sqrt(mOutSq / mInSq)
    assertTrue("Mono 1.5kHz vocal should drop >12dB, ratio=$monoRatio", monoRatio < 0.25)
  }

  @Test
  fun `audioProcessor outputs zero PCM when karaokeMuteSong is enabled`() {
    val proc = SpectrumAnd8DAudioProcessor()
    proc.configure(AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
    proc.flush()
    proc.karaokeMuteSong = true
    val input = ByteBuffer.allocateDirect(400).order(ByteOrder.LITTLE_ENDIAN)
    for (i in 0 until 200) input.putShort(((i * 97) % 12000).toShort())
    input.flip()
    proc.queueInput(input)
    val out = proc.output.order(ByteOrder.LITTLE_ENDIAN)
    assertTrue(out.remaining() == 400)
    while (out.hasRemaining()) {
      assertEquals(0.toShort(), out.short)
    }
  }

  @Test
  fun `uvrAiVocalSeparator 4096-pt center periodic-Hann STFT round-trips near machine precision`() {
    val segLen = com.rhythmx.app.audio.UvrAiVocalSeparator.SEG_SAMPLES
    val signal = FloatArray(segLen) { n ->
      (0.35 * sin(2.0 * PI * 440.0 * n / 44100.0) +
        0.25 * sin(2.0 * PI * 1850.0 * n / 44100.0) +
        0.20 * sin(2.0 * PI * 80.0 * n / 44100.0)).toFloat()
    }
    val maxErr = com.rhythmx.app.audio.UvrAiVocalSeparator.stftRoundtripMaxError(signal)
    assertTrue("Expected UVR STFT/iSTFT round-trip maxErr < 1e-4, got $maxErr", maxErr < 1e-4f)
  }
}
