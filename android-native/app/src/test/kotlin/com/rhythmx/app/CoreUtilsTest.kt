package com.rhythmx.app

import androidx.compose.ui.graphics.Color
import com.rhythmx.app.audio.SpectrumAnd8DAudioProcessor
import com.rhythmx.app.data.RhythmXApi
import com.rhythmx.app.model.DynamicPaletteMode
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.ui.theme.Rgb
import com.rhythmx.app.ui.theme.deriveSeededRgb
import com.rhythmx.app.ui.theme.generateDynamicThemeColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
}
