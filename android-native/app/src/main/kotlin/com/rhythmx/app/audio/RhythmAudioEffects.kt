package com.rhythmx.app.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import kotlin.math.roundToInt

enum class ProgenitorReverbPreset(
  val title: String,
  val subtitle: String,
  val androidPreset: Short,
) {
  OFF("Off", "Bypassed — pure direct signal", PresetReverb.PRESET_NONE),
  INTIMATE("Intimate", "Warm small vocal room", PresetReverb.PRESET_SMALLROOM),
  STUDIO("Studio", "Tight acoustic mastering booth", PresetReverb.PRESET_MEDIUMROOM),
  HALL("Hall", "Rich symphonic concert space", PresetReverb.PRESET_MEDIUMHALL),
  ARENA("Arena", "Expansive stadium reflection", PresetReverb.PRESET_LARGEHALL),
  PLATE("Warm Plate", "Vintage silky plate shimmer", PresetReverb.PRESET_PLATE);

  companion object {
    fun fromName(raw: String?): ProgenitorReverbPreset =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OFF
  }
}

data class EqPresetSpec(
  val id: String,
  val title: String,
  val group: String,
  val gains10: List<Float>, // 10 bands (-600..+600 millibels equivalent scale)
)

object RhythmEqPresets {
  val BAND_LABELS = listOf("31Hz", "62Hz", "125Hz", "250Hz", "500Hz", "1kHz", "2kHz", "4kHz", "8kHz", "16kHz")

  val ALL: List<EqPresetSpec> = listOf(
    EqPresetSpec("flat", "Flat", "Echo", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    EqPresetSpec("signature", "RhythmX Signature", "Echo", listOf(160f, 110f, 60f, 0f, -20f, 10f, 90f, 160f, 210f, 150f)),
    EqPresetSpec("bass_boost", "Bass Boost", "Echo", listOf(500f, 400f, 250f, 100f, 0f, -50f, 0f, 100f, 200f, 300f)),
    EqPresetSpec("soft_bass", "Soft Bass", "Echo", listOf(220f, 180f, 140f, 80f, 30f, 20f, 60f, 90f, 110f, 130f)),
    EqPresetSpec("pure_clarity", "Pure Clarity", "Echo", listOf(-100f, -50f, 0f, 60f, 160f, 260f, 310f, 260f, 160f, 110f)),
    EqPresetSpec("acoustic", "Acoustic", "Echo", listOf(150f, 150f, 50f, 75f, 100f, 75f, 125f, 175f, 150f, 75f)),
    EqPresetSpec("electronic", "Electronic", "Echo", listOf(350f, 280f, 120f, -50f, -150f, 50f, 180f, 300f, 400f, 500f)),
    EqPresetSpec("rock", "Rock", "Echo", listOf(300f, 220f, 150f, 50f, -100f, 120f, 200f, 250f, 320f, 380f)),
    EqPresetSpec("pop", "Pop", "Echo", listOf(-150f, 0f, 100f, 180f, 250f, 220f, 150f, 80f, -50f, -120f)),
    EqPresetSpec("jazz", "Jazz", "Echo", listOf(150f, 100f, 60f, 140f, 200f, 180f, 120f, 180f, 220f, 200f)),
    EqPresetSpec("voice", "Voice", "Echo", listOf(-250f, -150f, 0f, 200f, 400f, 380f, 200f, 120f, 0f, -120f)),
    EqPresetSpec("dolby_open", "Dolby Open", "Dolby", listOf(150f, 180f, 220f, 180f, 160f, 210f, 250f, 280f, 180f, 80f)),
    EqPresetSpec("dolby_rich", "Dolby Rich", "Dolby", listOf(100f, 160f, 200f, 220f, 280f, 260f, 240f, 200f, 150f, 50f)),
    EqPresetSpec("dolby_focused", "Dolby Focused", "Dolby", listOf(-300f, -50f, 130f, 180f, 220f, 120f, 140f, 100f, -50f, -300f)),
    EqPresetSpec("dirac_music", "Dirac Music", "Dirac", listOf(200f, 140f, 80f, 0f, 30f, 80f, 140f, 200f, 280f, 350f)),
  )

  fun findById(id: String?): EqPresetSpec? =
    ALL.firstOrNull { it.id.equals(id, ignoreCase = true) }
}

/**
 * Hardware Android AudioEffect controller attached to ExoPlayer's `audioSessionId`.
 * Drives real-time Equalizer bands, BassBoost, PresetReverb (Progenitor Studio Reverb), and
 * LoudnessEnhancer (Audio Normalization) safely on Android 7–16 without crashing on HAL limits.
 */
class RhythmAudioEffectsController {
  private var attachedSessionId: Int = 0
  private var eq: Equalizer? = null
  private var bassBoost: BassBoost? = null
  private var reverb: PresetReverb? = null
  private var loudness: LoudnessEnhancer? = null

  @Synchronized
  fun bindSession(
    audioSessionId: Int,
    eqEnabled: Boolean,
    bandGains10: List<Float>,
    reverbPreset: ProgenitorReverbPreset,
    normalizationEnabled: Boolean,
  ) {
    if (audioSessionId <= 0) return
    if (attachedSessionId != audioSessionId) {
      release()
      attachedSessionId = audioSessionId
      runCatching { eq = Equalizer(0, audioSessionId) }
      runCatching { bassBoost = BassBoost(0, audioSessionId) }
      runCatching { reverb = PresetReverb(0, audioSessionId) }
      runCatching { loudness = LoudnessEnhancer(audioSessionId) }
    }
    applyParameters(eqEnabled, bandGains10, reverbPreset, normalizationEnabled)
  }

  @Synchronized
  fun applyParameters(
    eqEnabled: Boolean,
    bandGains10: List<Float>,
    reverbPreset: ProgenitorReverbPreset,
    normalizationEnabled: Boolean,
  ) {
    val safe10 = List(10) { idx -> bandGains10.getOrElse(idx) { 0f }.coerceIn(-600f, 600f) }

    runCatching {
      eq?.let { hwEq ->
        hwEq.enabled = eqEnabled
        if (eqEnabled) {
          val bands = hwEq.numberOfBands.toInt().coerceAtLeast(1)
          val range = hwEq.bandLevelRange
          val minLvl = range[0].toFloat()
          val maxLvl = range[1].toFloat()
          for (b in 0 until bands) {
            val mappedIdx = if (bands == 1) 0 else (b * 9f / (bands - 1)).roundToInt().coerceIn(0, 9)
            val gainNorm = safe10[mappedIdx] / 600f // -1.0 .. +1.0
            val targetMb = (gainNorm * (if (gainNorm >= 0f) maxLvl else -minLvl))
              .roundToInt()
              .coerceIn(range[0].toInt(), range[1].toInt())
              .toShort()
            hwEq.setBandLevel(b.toShort(), targetMb)
          }
        }
      }
    }

    runCatching {
      bassBoost?.let { bb ->
        val subBassBoost = ((safe10[0] + safe10[1]) * 0.5f).coerceAtLeast(0f)
        val strength = ((subBassBoost / 600f) * 650f).roundToInt().coerceIn(0, 1000).toShort()
        bb.enabled = eqEnabled && strength > 20
        if (bb.enabled) bb.setStrength(strength)
      }
    }

    runCatching {
      reverb?.let { rev ->
        val enableRev = reverbPreset != ProgenitorReverbPreset.OFF
        rev.preset = reverbPreset.androidPreset
        rev.enabled = enableRev
      }
    }

    runCatching {
      loudness?.let { le ->
        le.enabled = normalizationEnabled
        if (normalizationEnabled) {
          le.setTargetGain(280) // +2.8 dB gentle acoustic normalization
        }
      }
    }
  }

  @Synchronized
  fun release() {
    runCatching { eq?.release() }
    runCatching { bassBoost?.release() }
    runCatching { reverb?.release() }
    runCatching { loudness?.release() }
    eq = null
    bassBoost = null
    reverb = null
    loudness = null
    attachedSessionId = 0
  }
}
