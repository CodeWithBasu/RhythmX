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
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Lock-free ExoPlayer PCM audio processor that computes a live 64-band logarithmic
 * FFT spectrum (zero microphone permissions needed) and optional 8D stereo panning orbit.
 */
@OptIn(UnstableApi::class)
class SpectrumAnd8DAudioProcessor : BaseAudioProcessor() {

  companion object {
    const val BAND_COUNT = 64
    private const val FFT_SIZE = 1024
  }

  @Volatile var is8DEnabled: Boolean = false
  @Volatile private var activeSampleRate: Int = 44100

  private val bandEnergies = FloatArray(BAND_COUNT) { 0.02f }
  private val fftRing = FloatArray(FFT_SIZE)
  private var ringIndex = 0
  private var samplesSinceFft = 0
  private var panPhaseRad = 0.0

  // Reusable FFT scratch buffers on the audio render thread only
  private val real = FloatArray(FFT_SIZE)
  private val imag = FloatArray(FFT_SIZE)
  private val hann = FloatArray(FFT_SIZE) { i ->
    (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
  }

  /** Copies the latest 64 normalized frequency band bars for 120fps Compose rendering. */
  fun copyBandsInto(out: FloatArray) {
    val len = min(out.size, BAND_COUNT)
    for (i in 0 until len) {
      out[i] = bandEnergies[i]
    }
  }

  fun decayIdle() {
    for (i in 0 until BAND_COUNT) {
      bandEnergies[i] = max(0.02f, bandEnergies[i] * 0.88f)
    }
  }

  override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
    if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
      return AudioFormat.NOT_SET
    }
    activeSampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
    return inputAudioFormat
  }

  override fun queueInput(inputBuffer: ByteBuffer) {
    val remaining = inputBuffer.remaining()
    if (remaining == 0) return

    val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
    val outBuffer = replaceOutputBuffer(remaining).order(ByteOrder.LITTLE_ENDIAN)
    val inOrdered = inputBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)

    val sr = activeSampleRate.toDouble()
    val twoPiOver94s = (2.0 * PI) / (9.42 * sr) // Smooth 8D orbit ~9.4s period matching Web Audio
    val isStereo16 = channels == 2
    val apply8D = is8DEnabled && isStereo16

    while (inOrdered.remaining() >= channels * 2) {
      if (isStereo16) {
        val rawL = inOrdered.short.toInt()
        val rawR = inOrdered.short.toInt()
        val mono = (rawL + rawR) * (0.5f / 32768f)
        pushFftSample(mono)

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
        var acc = 0f
        for (c in 0 until channels) {
          val s = inOrdered.short
          acc += s / 32768f
          outBuffer.putShort(s)
        }
        pushFftSample(acc / channels)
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
    if (samplesSinceFft >= 512) {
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
    val minFreq = 26.0
    val maxFreq = min(13500.0, nyquist * 0.85)
    val ratio = maxFreq / minFreq

    for (i in 0 until BAND_COUNT) {
      val f0 = minFreq * ratio.pow(i.toDouble() / BAND_COUNT)
      val f1 = minFreq * ratio.pow((i + 1).toDouble() / BAND_COUNT)
      val exact0 = (f0 / nyquist) * halfBins
      val exact1 = (f1 / nyquist) * halfBins
      val b0 = exact0.toInt().coerceIn(1, halfBins - 1)
      val b1 = kotlin.math.ceil(exact1).toInt().coerceIn(b0, halfBins - 1)

      var peak = 0f
      var sum = 0f
      for (b in b0..b1) {
        val mag = sqrt(real[b] * real[b] + imag[b] * imag[b]) / (FFT_SIZE * 0.14f)
        val db = (ln(1f + mag * 14f) / ln(15f)).coerceIn(0f, 1f)
        if (db > peak) peak = db
        sum += db
      }
      val avg = sum / (b1 - b0 + 1)
      val norm = peak * 0.65f + avg * 0.35f
      val pos = i.toFloat() / max(1, BAND_COUNT - 1)
      val weight = if (pos < 0.36f) 1.32f - pos * 0.35f else if (pos > 0.68f) 1f + (pos - 0.68f) * 0.36f else 1.04f
      val target = (tanh(((max(0f, norm - 0.06f) / 0.94f) * weight).pow(0.84f) * 1.55) * 0.97).toFloat()
        .coerceIn(0.02f, 0.98f)

      val prev = bandEnergies[i]
      val alpha = if (target > prev) 0.68f else 0.28f
      bandEnergies[i] = prev + (target - prev) * alpha
    }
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

  override fun onReset() {
    fftRing.fill(0f)
    ringIndex = 0
    samplesSinceFft = 0
    panPhaseRad = 0.0
    bandEnergies.fill(0.02f)
  }
}
