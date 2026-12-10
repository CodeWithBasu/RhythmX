package com.rhythmx.app.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Lock-free ExoPlayer PCM audio processor computing a rhythm-locked 64-band 4096-pt FFT
 * spectrum (latency-compensated to speaker output) and optional 8D stereo panning orbit.
 */
@OptIn(UnstableApi::class)
class SpectrumAnd8DAudioProcessor : BaseAudioProcessor() {

  companion object {
    const val BAND_COUNT = 64
    private const val FFT_SIZE = 4096
    private const val HOP_SAMPLES = 512
    private const val RING_CAPACITY = 192
    private const val AUDIO_OUTPUT_LATENCY_NS = 95_000_000L
    private const val MAX_BUFFER_AHEAD_NS = 1_650_000_000L
  }

  @Volatile var is8DEnabled: Boolean = false
  @Volatile var isVisualizerActive: Boolean = false
  @Volatile var stereoWidth: Float = 1.0f // 1.0 = neutral, 1.35 = Progenitor Stereo Widener
  @Volatile private var activeSampleRate: Int = 44100

  private val bandEnergies = FloatArray(BAND_COUNT) { 0.02f }
  private val rawTargets = FloatArray(BAND_COUNT) { 0.02f }
  private val fftRing = FloatArray(FFT_SIZE)
  private var ringIndex = 0
  private var samplesSinceFft = 0
  private var panPhaseRad = 0.0

  // Time-aligned circular spectrum queue so visuals hit on the speaker beat (~145ms output latency)
  private val latencyLock = Any()
  private val queuedTimestampsNs = LongArray(RING_CAPACITY)
  private val queuedBars = Array(RING_CAPACITY) { FloatArray(BAND_COUNT) { 0.02f } }
  private var queueWriteIdx = 0
  private var queueCount = 0
  private var audioClockAnchorNs = 0L

  // Reusable FFT scratch buffers on the audio render thread only
  private val real = FloatArray(FFT_SIZE)
  private val imag = FloatArray(FFT_SIZE)
  private val hann = FloatArray(FFT_SIZE) { i ->
    (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
  }

  /** Copies the latest computed 64 normalized frequency band bars. */
  fun copyBandsInto(out: FloatArray) {
    val len = min(out.size, BAND_COUNT)
    for (i in 0 until len) {
      out[i] = bandEnergies[i]
    }
  }

  /**
   * Returns the spectrum frame timed to match speaker playback at [nowNs], linearly
   * interpolating between neighboring 512-sample hops so 120Hz displays render smoothly.
   * Returns `false` when the latency queue is empty (e.g. right after a track flush).
   */
  fun readTargetBandsAt(nowNs: Long, out: FloatArray): Boolean {
    val len = min(out.size, BAND_COUNT)
    synchronized(latencyLock) {
      if (queueCount == 0) {
        for (i in 0 until len) out[i] = bandEnergies[i]
        return false
      }
      val oldestIdx = (queueWriteIdx - queueCount + RING_CAPACITY) % RING_CAPACITY
      var chosenOffset = 0
      for (offset in 0 until queueCount) {
        val idx = (oldestIdx + offset) % RING_CAPACITY
        if (queuedTimestampsNs[idx] <= nowNs) {
          chosenOffset = offset
        } else {
          break
        }
      }
      val chosenIdx = (oldestIdx + chosenOffset) % RING_CAPACITY
      val cur = queuedBars[chosenIdx]
      val ts0 = queuedTimestampsNs[chosenIdx]
      if (chosenOffset + 1 < queueCount && ts0 <= nowNs) {
        val nextIdx = (oldestIdx + chosenOffset + 1) % RING_CAPACITY
        val ts1 = queuedTimestampsNs[nextIdx]
        if (ts1 > ts0) {
          val nxt = queuedBars[nextIdx]
          val frac = ((nowNs - ts0).toDouble() / (ts1 - ts0).toDouble()).toFloat().coerceIn(0f, 1f)
          for (i in 0 until len) {
            out[i] = cur[i] + (nxt[i] - cur[i]) * frac
          }
          return true
        }
      }
      for (i in 0 until len) {
        out[i] = cur[i]
      }
      return true
    }
  }

  fun decayIdle() {
    for (i in 0 until BAND_COUNT) {
      bandEnergies[i] = max(0.02f, bandEnergies[i] * 0.88f)
    }
  }

  override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
    val enc = inputAudioFormat.encoding
    if (
      (enc != C.ENCODING_PCM_16BIT && enc != C.ENCODING_PCM_FLOAT) ||
      inputAudioFormat.channelCount <= 0 ||
      inputAudioFormat.sampleRate <= 0
    ) {
      return AudioFormat.NOT_SET
    }
    activeSampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
    return inputAudioFormat
  }

  override fun queueInput(inputBuffer: ByteBuffer) {
    val remaining = inputBuffer.remaining()
    if (remaining == 0) return

    val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
    val isFloatPcm = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
    val bytesPerSample = if (isFloatPcm) 4 else 2
    val outBuffer = replaceOutputBuffer(remaining).order(ByteOrder.LITTLE_ENDIAN)
    val inOrdered = inputBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)

    val sr = activeSampleRate.toDouble()
    val twoPiOver94s = (2.0 * PI) / (9.42 * sr) // Smooth 8D orbit ~9.4s period matching Web Audio
    val isStereo = channels == 2
    val apply8D = is8DEnabled && isStereo
    val width = stereoWidth.coerceIn(0.8f, 1.6f)
    val applyWidth = isStereo && kotlin.math.abs(width - 1f) > 0.02f

    while (inOrdered.remaining() >= channels * bytesPerSample) {
      if (isFloatPcm) {
        if (isStereo) {
          var rawL = inOrdered.float
          var rawR = inOrdered.float
          if (applyWidth) {
            val mid = (rawL + rawR) * 0.5f
            val side = (rawL - rawR) * 0.5f * width
            rawL = (mid + side).coerceIn(-1f, 1f)
            rawR = (mid - side).coerceIn(-1f, 1f)
          }
          if (isVisualizerActive) {
            pushFftSample((rawL + rawR) * 0.5f)
          }
          if (apply8D) {
            val pan = sin(panPhaseRad) * 0.80
            panPhaseRad += twoPiOver94s
            if (panPhaseRad > 2.0 * PI) panPhaseRad -= 2.0 * PI
            val angle = (pan + 1.0) * (PI / 4.0)
            val gL = (cos(angle) * 1.32).toFloat()
            val gR = (sin(angle) * 1.32).toFloat()
            outBuffer.putFloat((rawL * gL).coerceIn(-1f, 1f))
            outBuffer.putFloat((rawR * gR).coerceIn(-1f, 1f))
          } else {
            outBuffer.putFloat(rawL)
            outBuffer.putFloat(rawR)
          }
        } else {
          val analyzeSpectrum = isVisualizerActive
          var acc = 0f
          for (c in 0 until channels) {
            val s = inOrdered.float
            if (analyzeSpectrum) acc += s
            outBuffer.putFloat(s)
          }
          if (analyzeSpectrum) pushFftSample(acc / channels)
        }
      } else if (isStereo) {
        var rawL = inOrdered.short.toInt()
        var rawR = inOrdered.short.toInt()
        if (applyWidth) {
          val mid = (rawL + rawR) * 0.5f
          val side = (rawL - rawR) * 0.5f * width
          rawL = (mid + side).toInt().coerceIn(-32768, 32767)
          rawR = (mid - side).toInt().coerceIn(-32768, 32767)
        }
        if (isVisualizerActive) {
          val mono = (rawL + rawR) * (0.5f / 32768f)
          pushFftSample(mono)
        }

        if (apply8D) {
          val pan = sin(panPhaseRad) * 0.80 // [-0.8 .. +0.8]
          panPhaseRad += twoPiOver94s
          if (panPhaseRad > 2.0 * PI) panPhaseRad -= 2.0 * PI
          val angle = (pan + 1.0) * (PI / 4.0)
          val gL = cos(angle) * 1.32
          val gR = sin(angle) * 1.32
          val outL = (rawL * gL).toInt().coerceIn(-32768, 32767).toShort()
          val outR = (rawR * gR).toInt().coerceIn(-32768, 32767).toShort()
          outBuffer.putShort(outL)
          outBuffer.putShort(outR)
        } else {
          outBuffer.putShort(rawL.toShort())
          outBuffer.putShort(rawR.toShort())
        }
      } else {
        val analyzeSpectrum = isVisualizerActive
        var acc = 0f
        for (c in 0 until channels) {
          val s = inOrdered.short
          if (analyzeSpectrum) acc += s / 32768f
          outBuffer.putShort(s)
        }
        if (analyzeSpectrum) pushFftSample(acc / channels)
      }
    }

    while (inOrdered.hasRemaining()) {
      outBuffer.put(inOrdered.get())
    }
    inputBuffer.position(inputBuffer.limit())
    outBuffer.flip()
  }

  private fun pushFftSample(sample: Float) {
    fftRing[ringIndex] = sample
    ringIndex = (ringIndex + 1) and (FFT_SIZE - 1)
    samplesSinceFft++
    if (samplesSinceFft >= HOP_SAMPLES) {
      samplesSinceFft = 0
      computeSpectrum()
    }
  }

  private fun computeSpectrum() {
    for (i in 0 until FFT_SIZE) {
      val idx = (ringIndex + i) and (FFT_SIZE - 1)
      real[i] = fftRing[idx] * hann[i]
      imag[i] = 0f
    }

    fftRadix2(real, imag)

    val halfBins = FFT_SIZE / 2
    val nyquist = activeSampleRate / 2.0
    val minFreq = 24.0
    val maxFreq = min(13500.0, nyquist * 0.85)
    val ratio = maxFreq / minFreq
    val fftScale = FFT_SIZE * 0.25f

    for (i in 0 until BAND_COUNT) {
      val f0 = minFreq * ratio.pow(i.toDouble() / BAND_COUNT)
      val f1 = minFreq * ratio.pow((i + 1).toDouble() / BAND_COUNT)
      val exact0 = (f0 / nyquist) * halfBins
      val exact1 = (f1 / nyquist) * halfBins

      val combinedNorm = if (exact1 - exact0 < 1.2) {
        val center = (exact0 + exact1) * 0.5
        val lowIdx = center.toInt().coerceIn(1, halfBins - 2)
        val frac = (center - lowIdx).toFloat().coerceIn(0f, 1f)
        val m0 = binDbNorm(lowIdx, fftScale)
        val m1 = binDbNorm(lowIdx + 1, fftScale)
        m0 * (1f - frac) + m1 * frac
      } else {
        val b0 = exact0.toInt().coerceIn(1, halfBins - 1)
        val b1 = kotlin.math.ceil(exact1).toInt().coerceIn(b0, halfBins - 1)
        var peak = 0f
        var sum = 0f
        for (b in b0..b1) {
          val db = binDbNorm(b, fftScale)
          if (db > peak) peak = db
          sum += db
        }
        val avg = sum / (b1 - b0 + 1)
        peak * 0.65f + avg * 0.35f
      }

      val pos = i.toFloat() / max(1, BAND_COUNT - 1)
      val weight = if (pos < 0.36f) 1.32f - pos * 0.35f else if (pos > 0.68f) 1f + (pos - 0.68f) * 0.36f else 1.04f
      val clean = max(0f, combinedNorm - 0.08f) / 0.92f
      val shaped = (tanh((clean * weight).pow(0.84f) * 1.58) * 0.97).toFloat()
        .coerceIn(0.02f, 0.98f)

      rawTargets[i] = shaped
    }

    // 3-tap spatial smoothing + immediate band storage
    for (i in 0 until BAND_COUNT) {
      val smoothed = if (i in 1 until BAND_COUNT - 1) {
        rawTargets[i - 1] * 0.16f + rawTargets[i] * 0.68f + rawTargets[i + 1] * 0.16f
      } else {
        rawTargets[i]
      }
      val prev = bandEnergies[i]
      val alpha = if (smoothed > prev) 0.72f else 0.28f
      bandEnergies[i] = prev + (smoothed - prev) * alpha
    }

    val nowNs = System.nanoTime()
    val hopNs = (HOP_SAMPLES * 1_000_000_000L) / activeSampleRate.coerceAtLeast(8000)
    synchronized(latencyLock) {
      audioClockAnchorNs = if (audioClockAnchorNs == 0L || nowNs - audioClockAnchorNs > MAX_BUFFER_AHEAD_NS) {
        nowNs + AUDIO_OUTPUT_LATENCY_NS
      } else {
        max(nowNs + 24_000_000L, min(audioClockAnchorNs + hopNs, nowNs + MAX_BUFFER_AHEAD_NS))
      }
      val dst = queuedBars[queueWriteIdx]
      for (i in 0 until BAND_COUNT) dst[i] = bandEnergies[i]
      queuedTimestampsNs[queueWriteIdx] = audioClockAnchorNs
      queueWriteIdx = (queueWriteIdx + 1) % RING_CAPACITY
      if (queueCount < RING_CAPACITY) queueCount++
    }
  }

  private fun binDbNorm(bin: Int, fftScale: Float): Float {
    val mag = sqrt(real[bin] * real[bin] + imag[bin] * imag[bin]) / fftScale
    val db = 20f * log10(mag + 1e-5f)
    return ((db + 74f) / 62f).coerceIn(0f, 1f)
  }

  private fun fftRadix2(re: FloatArray, im: FloatArray) {
    val n = re.size
    var j = 0
    for (i in 1 until n) {
      var bit = n shr 1
      while ((j and bit) != 0) {
        j = j xor bit
        bit = bit shr 1
      }
      j = j xor bit
      if (i < j) {
        val tr = re[i]; re[i] = re[j]; re[j] = tr
        val ti = im[i]; im[i] = im[j]; im[j] = ti
      }
    }

    var len = 2
    while (len <= n) {
      val ang = -2.0 * PI / len
      val wlenRe = cos(ang).toFloat()
      val wlenIm = sin(ang).toFloat()
      var i = 0
      while (i < n) {
        var wRe = 1f
        var wIm = 0f
        for (k in 0 until (len shr 1)) {
          val uRe = re[i + k]
          val uIm = im[i + k]
          val idx2 = i + k + (len shr 1)
          val vRe = re[idx2] * wRe - im[idx2] * wIm
          val vIm = re[idx2] * wIm + im[idx2] * wRe
          re[i + k] = uRe + vRe
          im[i + k] = uIm + vIm
          re[idx2] = uRe - vRe
          im[idx2] = uIm - vIm
          val nextWRe = wRe * wlenRe - wIm * wlenIm
          wIm = wRe * wlenIm + wIm * wlenRe
          wRe = nextWRe
        }
        i += len
      }
      len = len shl 1
    }
  }

  override fun onFlush() {
    resetDspState(clearEnvelope = false)
  }

  override fun onReset() {
    resetDspState(clearEnvelope = true)
  }

  private fun resetDspState(clearEnvelope: Boolean) {
    fftRing.fill(0f)
    ringIndex = 0
    samplesSinceFft = 0
    rawTargets.fill(0.02f)
    if (clearEnvelope) {
      panPhaseRad = 0.0
      bandEnergies.fill(0.02f)
    } else {
      for (i in 0 until BAND_COUNT) {
        bandEnergies[i] = max(0.02f, bandEnergies[i] * 0.65f)
      }
    }
    synchronized(latencyLock) {
      queueWriteIdx = 0
      queueCount = 0
      audioClockAnchorNs = 0L
    }
  }
}
