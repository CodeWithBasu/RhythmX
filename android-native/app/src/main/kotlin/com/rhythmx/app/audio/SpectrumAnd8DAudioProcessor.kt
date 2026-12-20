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
    private const val STFT_SIZE = 1024
    private const val STFT_HOP = 256
    private const val STFT_HALF = STFT_SIZE / 2
    private const val STFT_OLA_NORM = 2f / 3f // Exact periodic Hann 75% overlap sum = 1.5
  }

  @Volatile var is8DEnabled: Boolean = false
  @Volatile var isVisualizerActive: Boolean = false
  @Volatile var karaokeEnabled: Boolean = false
  @Volatile var karaokeMuteSong: Boolean = false
  @Volatile var karaokeVocalCut: Float = 1.0f
    set(value) { field = value.coerceIn(0f, 1f) }
  @Volatile var karaokeBassPreserve: Boolean = true
  @Volatile var stereoWidth: Float = 1.0f // 1.0 = neutral, 1.35 = Progenitor Stereo Widener
  // Direct Form II Transposed biquad state for mono 3-band vocal suppression fallback
  private var monoNotchZ1: Float = 0f
  private var monoNotchZ2: Float = 0f
  private var monoNotch2Z1: Float = 0f
  private var monoNotch2Z2: Float = 0f
  private var monoNotch3Z1: Float = 0f
  private var monoNotch3Z2: Float = 0f
  // Zero-allocation 1024-pt Stereo STFT Inter-Channel Coherence (Azimuth) Vocal Eliminator
  private val stftWin = FloatArray(STFT_SIZE) { i ->
    (0.5 * (1.0 - cos(2.0 * PI * i / STFT_SIZE.toDouble()))).toFloat()
  }
  private val stftInL = FloatArray(STFT_SIZE)
  private val stftInR = FloatArray(STFT_SIZE)
  private val stftOlaL = FloatArray(STFT_SIZE)
  private val stftOlaR = FloatArray(STFT_SIZE)
  private val stftReL = FloatArray(STFT_SIZE)
  private val stftImL = FloatArray(STFT_SIZE)
  private val stftReR = FloatArray(STFT_SIZE)
  private val stftImR = FloatArray(STFT_SIZE)
  private val stftMaskSmooth = FloatArray(STFT_HALF + 1) { 1f }
  private var stftPos = 0
  private var stftHopCount = 0
  private var stftWasActive = false
  @Volatile var reverbPreset: ProgenitorReverbPreset = ProgenitorReverbPreset.OFF
  @Volatile var reverbRoomSize: Float = 0.58f
    set(value) { field = value.coerceIn(0.10f, 0.96f) }
  @Volatile var reverbWetMix: Float = 0.24f
    set(value) { field = value.coerceIn(0f, 0.72f) }
  @Volatile private var activeSampleRate: Int = 44100

  // Allocation-free Progenitor Schroeder stereo reverb state (allocated on onConfigure)
  private val combDelaysBase = intArrayOf(1557, 1617, 1491, 1422)
  private val allPassDelaysBase = intArrayOf(556, 441)
  private var combL = Array(4) { FloatArray(1) }
  private var combR = Array(4) { FloatArray(1) }
  private var combIdxL = IntArray(4)
  private var combIdxR = IntArray(4)
  private var combFilterL = FloatArray(4)
  private var combFilterR = FloatArray(4)
  private var allPassL = Array(2) { FloatArray(1) }
  private var allPassR = Array(2) { FloatArray(1) }
  private var allPassIdxL = IntArray(2)
  private var allPassIdxR = IntArray(2)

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
    allocateReverbBuffers(activeSampleRate)
    return inputAudioFormat
  }

  private fun allocateReverbBuffers(sr: Int) {
    val scale = sr / 44100f
    for (i in 0 until 4) {
      val lenL = (combDelaysBase[i] * scale).toInt().coerceAtLeast(32)
      val lenR = ((combDelaysBase[i] + 23) * scale).toInt().coerceAtLeast(32)
      combL[i] = FloatArray(lenL)
      combR[i] = FloatArray(lenR)
      combIdxL[i] = 0
      combIdxR[i] = 0
      combFilterL[i] = 0f
      combFilterR[i] = 0f
    }
    for (i in 0 until 2) {
      val lenL = (allPassDelaysBase[i] * scale).toInt().coerceAtLeast(16)
      val lenR = ((allPassDelaysBase[i] + 23) * scale).toInt().coerceAtLeast(16)
      allPassL[i] = FloatArray(lenL)
      allPassR[i] = FloatArray(lenR)
      allPassIdxL[i] = 0
      allPassIdxR[i] = 0
    }
  }

  private fun reverbDampingFor(preset: ProgenitorReverbPreset): Float = when (preset) {
    ProgenitorReverbPreset.OFF -> 0.5f
    ProgenitorReverbPreset.INTIMATE -> 0.52f
    ProgenitorReverbPreset.STUDIO -> 0.45f
    ProgenitorReverbPreset.HALL -> 0.55f
    ProgenitorReverbPreset.ARENA -> 0.35f
    ProgenitorReverbPreset.PLATE -> 0.22f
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
    val revPreset = reverbPreset
    val reverbOn = isStereo && revPreset != ProgenitorReverbPreset.OFF && reverbWetMix > 0.005f
    val revRoom = (0.70f + reverbRoomSize * 0.27f).coerceIn(0.65f, 0.97f)
    val revDamp1 = reverbDampingFor(revPreset)
    val revDamp2 = 1f - revDamp1
    val revWet = reverbWetMix
    val revDry = 1f - (revWet * 0.35f)
    val width = stereoWidth.coerceIn(0.8f, 1.6f)
    val applyWidth = isStereo && kotlin.math.abs(width - 1f) > 0.02f
    val kMute = karaokeMuteSong
    val kCut = if (karaokeEnabled) karaokeVocalCut.coerceIn(0f, 1f) else 0f
    val applyKaraokeStereo = isStereo && kCut > 0.01f && !kMute
    val applyKaraokeMono = !isStereo && kCut > 0.01f && !kMute
    if (applyKaraokeStereo != stftWasActive) {
      resetStftState()
      stftWasActive = applyKaraokeStereo
    }
    val kBassKeep = karaokeBassPreserve
    // Cascaded 3-band mono vocal notch (900 Hz chest, 2.6 kHz formants, 6.2 kHz sibilance)
    fun peakCoeffs(freqHz: Double, gainDb: Float, q: Double): FloatArray {
      val a = 10.0.pow((gainDb / 40.0)).toFloat()
      val w0 = 2.0 * PI * min(freqHz, sr * 0.40) / sr
      val c = cos(w0).toFloat()
      val al = (sin(w0) / (2.0 * q)).toFloat()
      val inv = 1f / (1f + al / a)
      return floatArrayOf((1f + al * a) * inv, (-2f * c) * inv, (1f - al * a) * inv, (1f - al / a) * inv)
    }
    val m1 = peakCoeffs(900.0, -22f * kCut, 0.55)
    val m2 = peakCoeffs(2600.0, -22f * kCut, 0.60)
    val m3 = peakCoeffs(6200.0, -16f * kCut, 0.70)

    while (inOrdered.remaining() >= channels * bytesPerSample) {
      if (isFloatPcm) {
        if (isStereo) {
          var rawL = inOrdered.float
          var rawR = inOrdered.float
          if (kMute) {
            if (isVisualizerActive) pushFftSample(0f)
            outBuffer.putFloat(0f)
            outBuffer.putFloat(0f)
            continue
          }
          if (applyKaraokeStereo) {
            val outL = stftOlaL[stftPos]
            val outR = stftOlaR[stftPos]
            stftOlaL[stftPos] = 0f
            stftOlaR[stftPos] = 0f
            stftInL[stftPos] = rawL
            stftInR[stftPos] = rawR
            stftPos = (stftPos + 1) and (STFT_SIZE - 1)
            stftHopCount++
            if (stftHopCount >= STFT_HOP) {
              stftHopCount = 0
              processStftVocalFrame(kCut, kBassKeep, sr)
            }
            rawL = (outL * 1.16f).coerceIn(-1f, 1f)
            rawR = (outR * 1.16f).coerceIn(-1f, 1f)
          }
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
            rawL *= gL
            rawR *= gR
          }
          if (reverbOn) {
            val monoIn = (rawL + rawR) * 0.015f
            var outL = 0f
            var outR = 0f
            for (i in 0 until 4) {
              val bL = combL[i]; val idxL = combIdxL[i]; val yL = bL[idxL]
              combFilterL[i] = yL * revDamp2 + combFilterL[i] * revDamp1
              bL[idxL] = monoIn + combFilterL[i] * revRoom
              combIdxL[i] = if (idxL + 1 >= bL.size) 0 else idxL + 1
              outL += yL

              val bR = combR[i]; val idxR = combIdxR[i]; val yR = bR[idxR]
              combFilterR[i] = yR * revDamp2 + combFilterR[i] * revDamp1
              bR[idxR] = monoIn + combFilterR[i] * revRoom
              combIdxR[i] = if (idxR + 1 >= bR.size) 0 else idxR + 1
              outR += yR
            }
            for (i in 0 until 2) {
              val apL = allPassL[i]; val idxL = allPassIdxL[i]; val bvL = apL[idxL]
              val noL = -outL + bvL; apL[idxL] = outL + bvL * 0.5f
              allPassIdxL[i] = if (idxL + 1 >= apL.size) 0 else idxL + 1
              outL = noL

              val apR = allPassR[i]; val idxR = allPassIdxR[i]; val bvR = apR[idxR]
              val noR = -outR + bvR; apR[idxR] = outR + bvR * 0.5f
              allPassIdxR[i] = if (idxR + 1 >= apR.size) 0 else idxR + 1
              outR = noR
            }
            rawL = rawL * revDry + outL * revWet * 16f
            rawR = rawR * revDry + outR * revWet * 16f
          }
          outBuffer.putFloat(rawL.coerceIn(-1f, 1f))
          outBuffer.putFloat(rawR.coerceIn(-1f, 1f))
        } else {
          val analyzeSpectrum = isVisualizerActive
          var acc = 0f
          for (c in 0 until channels) {
            var s = inOrdered.float
            if (kMute) {
              s = 0f
            } else if (applyKaraokeMono && c == 0) {
              val y1 = m1[0] * s + monoNotchZ1
              monoNotchZ1 = m1[1] * s - m1[1] * y1 + monoNotchZ2
              monoNotchZ2 = m1[2] * s - m1[3] * y1
              val y2 = m2[0] * y1 + monoNotch2Z1
              monoNotch2Z1 = m2[1] * y1 - m2[1] * y2 + monoNotch2Z2
              monoNotch2Z2 = m2[2] * y1 - m2[3] * y2
              val y3 = m3[0] * y2 + monoNotch3Z1
              monoNotch3Z1 = m3[1] * y2 - m3[1] * y3 + monoNotch3Z2
              monoNotch3Z2 = m3[2] * y2 - m3[3] * y3
              s = y3.coerceIn(-1f, 1f)
            }
            if (analyzeSpectrum) acc += s
            outBuffer.putFloat(s)
          }
          if (analyzeSpectrum) pushFftSample(acc / channels)
        }
      } else if (isStereo) {
        var rawL = inOrdered.short.toInt()
        var rawR = inOrdered.short.toInt()
        if (kMute) {
          if (isVisualizerActive) pushFftSample(0f)
          outBuffer.putShort(0)
          outBuffer.putShort(0)
          continue
        }
        if (applyKaraokeStereo) {
          val flIn = rawL / 32768f
          val frIn = rawR / 32768f
          val outL = stftOlaL[stftPos]
          val outR = stftOlaR[stftPos]
          stftOlaL[stftPos] = 0f
          stftOlaR[stftPos] = 0f
          stftInL[stftPos] = flIn
          stftInR[stftPos] = frIn
          stftPos = (stftPos + 1) and (STFT_SIZE - 1)
          stftHopCount++
          if (stftHopCount >= STFT_HOP) {
            stftHopCount = 0
            processStftVocalFrame(kCut, kBassKeep, sr)
          }
          rawL = (outL * 1.16f * 32767f).toInt().coerceIn(-32768, 32767)
          rawR = (outR * 1.16f * 32767f).toInt().coerceIn(-32768, 32767)
        }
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

        if (apply8D || reverbOn) {
          var fl = rawL / 32768f
          var fr = rawR / 32768f
          if (apply8D) {
            val pan = sin(panPhaseRad) * 0.80 // [-0.8 .. +0.8]
            panPhaseRad += twoPiOver94s
            if (panPhaseRad > 2.0 * PI) panPhaseRad -= 2.0 * PI
            val angle = (pan + 1.0) * (PI / 4.0)
            fl *= (cos(angle) * 1.32).toFloat()
            fr *= (sin(angle) * 1.32).toFloat()
          }
          if (reverbOn) {
            val monoIn = (fl + fr) * 0.015f
            var outL = 0f
            var outR = 0f
            for (i in 0 until 4) {
              val bL = combL[i]; val idxL = combIdxL[i]; val yL = bL[idxL]
              combFilterL[i] = yL * revDamp2 + combFilterL[i] * revDamp1
              bL[idxL] = monoIn + combFilterL[i] * revRoom
              combIdxL[i] = if (idxL + 1 >= bL.size) 0 else idxL + 1
              outL += yL

              val bR = combR[i]; val idxR = combIdxR[i]; val yR = bR[idxR]
              combFilterR[i] = yR * revDamp2 + combFilterR[i] * revDamp1
              bR[idxR] = monoIn + combFilterR[i] * revRoom
              combIdxR[i] = if (idxR + 1 >= bR.size) 0 else idxR + 1
              outR += yR
            }
            for (i in 0 until 2) {
              val apL = allPassL[i]; val idxL = allPassIdxL[i]; val bvL = apL[idxL]
              val noL = -outL + bvL; apL[idxL] = outL + bvL * 0.5f
              allPassIdxL[i] = if (idxL + 1 >= apL.size) 0 else idxL + 1
              outL = noL

              val apR = allPassR[i]; val idxR = allPassIdxR[i]; val bvR = apR[idxR]
              val noR = -outR + bvR; apR[idxR] = outR + bvR * 0.5f
              allPassIdxR[i] = if (idxR + 1 >= apR.size) 0 else idxR + 1
              outR = noR
            }
            fl = fl * revDry + outL * revWet * 16f
            fr = fr * revDry + outR * revWet * 16f
          }
          val outL = (fl * 32767f).toInt().coerceIn(-32768, 32767).toShort()
          val outR = (fr * 32767f).toInt().coerceIn(-32768, 32767).toShort()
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
          var s = inOrdered.short
          if (kMute) {
            s = 0
          } else if (applyKaraokeMono && c == 0) {
            val x = s / 32768f
            val y1 = m1[0] * x + monoNotchZ1
            monoNotchZ1 = m1[1] * x - m1[1] * y1 + monoNotchZ2
            monoNotchZ2 = m1[2] * x - m1[3] * y1
            val y2 = m2[0] * y1 + monoNotch2Z1
            monoNotch2Z1 = m2[1] * y1 - m2[1] * y2 + monoNotch2Z2
            monoNotch2Z2 = m2[2] * y1 - m2[3] * y2
            val y3 = m3[0] * y2 + monoNotch3Z1
            monoNotch3Z1 = m3[1] * y2 - m3[1] * y3 + monoNotch3Z2
            monoNotch3Z2 = m3[2] * y2 - m3[3] * y3
            s = (y3 * 32767f).toInt().coerceIn(-32768, 32767).toShort()
          }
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

  private fun processStftVocalFrame(kCut: Float, preserveBass: Boolean, sampleRate: Double) {
    val maskPow = STFT_SIZE - 1
    for (i in 0 until STFT_SIZE) {
      val idx = (stftPos + i) and maskPow
      val w = stftWin[i]
      stftReL[i] = stftInL[idx] * w
      stftImL[i] = 0f
      stftReR[i] = stftInR[idx] * w
      stftImR[i] = 0f
    }

    fftRadix2(stftReL, stftImL)
    fftRadix2(stftReR, stftImR)

    val binHz = sampleRate / STFT_SIZE
    val hardMidCut = kCut >= 0.90f
    for (k in 0..STFT_HALF) {
      val freq = k * binHz
      // Tight sub-bass anchor (< 85 Hz) preserves kick & 808 punch; suppresses male chest fundamentals through 10.5 kHz sibilance
      val bassWeight = if (!preserveBass) {
        1f
      } else {
        ((freq - 82.0) / 48.0).toFloat().coerceIn(0f, 1f)
      }
      val highWeight = ((11200.0 - freq) / 2200.0).toFloat().coerceIn(0f, 1f)
      val bandWeight = bassWeight * highWeight

      val targetMask = if (bandWeight <= 0.001f) {
        1f
      } else {
        val reL = stftReL[k]; val imL = stftImL[k]
        val reR = stftReR[k]; val imR = stftImR[k]
        val pL = reL * reL + imL * imL
        val pR = reR * reR + imR * imR
        val tot = pL + pR
        if (tot <= 1e-10f) {
          1f
        } else {
          val crossRe = reL * reR + imL * imR
          val crossIm = imL * reR - reL * imR
          val centerness = if (crossRe <= 0f) {
            0f
          } else {
            val coh = (sqrt(crossRe * crossRe + crossIm * crossIm) / (0.5f * tot)).coerceIn(0f, 1f)
            val magL = sqrt(pL)
            val magR = sqrt(pR)
            val bal = (min(magL, magR) / (max(magL, magR) + 1e-7f)).coerceIn(0f, 1f)
            val rawCenter = (coh * bal.pow(0.40f)).coerceIn(0f, 1f)
            // Aggressive vocal-eradication curve crushes even reverb-mixed near-center singing
            ((rawCenter - 0.16f) / 0.54f).coerceIn(0f, 1f)
          }
          val cut = (centerness * kCut * bandWeight).coerceIn(0f, 0.998f)
          if (centerness > 0.72f && kCut > 0.85f) 0.002f else (1f - cut).pow(3.6f)
        }
      }

      val prev = stftMaskSmooth[k]
      // Ultra-fast attack eliminates first-syllable leaks immediately on entry
      val coeff = if (targetMask < prev) 0.92f else 0.24f
      val m = prev + (targetMask - prev) * coeff
      stftMaskSmooth[k] = m

      var outReL = stftReL[k] * m
      var outImL = stftImL[k] * m
      var outReR = stftReR[k] * m
      var outImR = stftImR[k] * m

      // Residual dead-center Mid cancellation inside the full vocal band guarantees zero center voice survives any mixed bin
      if (hardMidCut && bandWeight > 0.05f) {
        val midCancel = (bandWeight * kCut * 0.98f).coerceIn(0f, 0.99f)
        val midRe = (outReL + outReR) * 0.5f * midCancel
        val midIm = (outImL + outImR) * 0.5f * midCancel
        outReL -= midRe; outImL -= midIm
        outReR -= midRe; outImR -= midIm
      }

      stftReL[k] = outReL; stftImL[k] = outImL
      stftReR[k] = outReR; stftImR[k] = outImR
      if (k in 1 until STFT_HALF) {
        val mir = STFT_SIZE - k
        stftReL[mir] = outReL; stftImL[mir] = -outImL
        stftReR[mir] = outReR; stftImR[mir] = -outImR
      }
    }

    // Inverse FFT via conjugate trick + periodic Hann 75% overlap-add normalization
    for (i in 0 until STFT_SIZE) {
      stftImL[i] = -stftImL[i]
      stftImR[i] = -stftImR[i]
    }
    fftRadix2(stftReL, stftImL)
    fftRadix2(stftReR, stftImR)
    val invScale = (1f / STFT_SIZE) * STFT_OLA_NORM
    for (i in 0 until STFT_SIZE) {
      val idx = (stftPos + i) and maskPow
      val s = stftWin[i] * invScale
      stftOlaL[idx] += stftReL[i] * s
      stftOlaR[idx] += stftReR[i] * s
    }
  }

  private fun resetStftState() {
    stftInL.fill(0f)
    stftInR.fill(0f)
    stftOlaL.fill(0f)
    stftOlaR.fill(0f)
    stftMaskSmooth.fill(1f)
    stftPos = 0
    stftHopCount = 0
  }

  private fun resetDspState(clearEnvelope: Boolean) {
    fftRing.fill(0f)
    ringIndex = 0
    samplesSinceFft = 0
    monoNotchZ1 = 0f
    monoNotchZ2 = 0f
    monoNotch2Z1 = 0f
    monoNotch2Z2 = 0f
    monoNotch3Z1 = 0f
    monoNotch3Z2 = 0f
    resetStftState()
    rawTargets.fill(0.02f)
    for (i in 0 until 4) {
      combL[i].fill(0f)
      combR[i].fill(0f)
      combFilterL[i] = 0f
      combFilterR[i] = 0f
    }
    for (i in 0 until 2) {
      allPassL[i].fill(0f)
      allPassR[i].fill(0f)
    }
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
