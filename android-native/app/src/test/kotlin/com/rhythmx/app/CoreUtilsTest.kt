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
}
