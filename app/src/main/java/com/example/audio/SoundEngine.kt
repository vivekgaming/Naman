package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural sound synthesizer for Duskblade.
 * Produces crisp, original martial-arts sound effects in memory with zero external audio files.
 */
class SoundEngine(initialEnabled: Boolean = true) {
  private val enabled = AtomicBoolean(initialEnabled)
  private val executor = Executors.newSingleThreadExecutor()

  private val sampleRate = 22_050

  private val whooshPcm: ShortArray by lazy { synthWhoosh(0.14f) }
  private val lightHitPcm: ShortArray by lazy { synthImpact(baseFreq = 190f, dur = 0.12f, punch = 0.9f) }
  private val heavyHitPcm: ShortArray by lazy { synthImpact(baseFreq = 115f, dur = 0.20f, punch = 1.0f) }
  private val blockPcm: ShortArray by lazy { synthBlock(0.13f) }
  private val specialPcm: ShortArray by lazy { synthSpecial(0.38f) }
  private val gongPcm: ShortArray by lazy { synthGong(0.95f) }
  private val uiTapPcm: ShortArray by lazy { synthUiTap(0.055f) }

  fun setEnabled(value: Boolean) {
    enabled.set(value)
  }

  fun isEnabled(): Boolean = enabled.get()

  fun playWhoosh() = play(whooshPcm, 0.35f)
  fun playLightHit() = play(lightHitPcm, 0.72f)
  fun playHeavyHit() = play(heavyHitPcm, 0.85f)
  fun playBlock() = play(blockPcm, 0.65f)
  fun playSpecial() = play(specialPcm, 0.88f)
  fun playGong() = play(gongPcm, 0.75f)
  fun playUiTap() = play(uiTapPcm, 0.32f)

  fun release() {
    runCatching { executor.shutdownNow() }
  }

  private fun play(pcm: ShortArray, gain: Float) {
    if (!enabled.get() || executor.isShutdown) return
    runCatching {
      executor.execute {
        if (!enabled.get()) return@execute
        val track = runCatching {
          AudioTrack.Builder()
            .setAudioAttributes(
              AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            )
            .setAudioFormat(
              AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        }.getOrNull() ?: return@execute

        runCatching {
          track.setVolume(gain.coerceIn(0f, 1f))
          track.write(pcm, 0, pcm.size)
          track.play()
          val sleepMs = (pcm.size * 1000L / sampleRate) + 40L
          Thread.sleep(sleepMs)
        }
        runCatching {
          track.stop()
          track.release()
        }
      }
    }
  }

  private fun synthWhoosh(dur: Float): ShortArray {
    val count = (sampleRate * dur).toInt()
    val out = ShortArray(count)
    val rng = Random(11)
    var lp = 0f
    for (i in 0 until count) {
      val t = i.toFloat() / count
      val env = sin(PI * t).toFloat()
      val cutoff = 0.08f + 0.25f * sin(PI * t).toFloat()
      val noise = rng.nextFloat() * 2f - 1f
      lp += cutoff * (noise - lp)
      out[i] = (lp * env * 18_000f).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
  }

  private fun synthImpact(baseFreq: Float, dur: Float, punch: Float): ShortArray {
    val count = (sampleRate * dur).toInt()
    val out = ShortArray(count)
    val rng = Random(23)
    var phase = 0.0
    for (i in 0 until count) {
      val t = i.toFloat() / sampleRate
      val norm = i.toFloat() / count
      val env = exp(-norm * 6.5f)
      val freq = baseFreq * (1.0 - 0.58 * norm)
      phase += 2.0 * PI * freq / sampleRate
      val body = sin(phase).toFloat() * env
      val crack = (rng.nextFloat() * 2f - 1f) * exp(-norm * 20f) * 0.55f
      val sample = (body * 0.85f + crack) * punch
      out[i] = (sample * 27_000f).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
  }

  private fun synthBlock(dur: Float): ShortArray {
    val count = (sampleRate * dur).toInt()
    val out = ShortArray(count)
    for (i in 0 until count) {
      val norm = i.toFloat() / count
      val t = i.toFloat() / sampleRate
      val env = exp(-norm * 9f)
      val tone1 = sin(2.0 * PI * 520.0 * t).toFloat()
      val tone2 = sin(2.0 * PI * 890.0 * t).toFloat() * 0.55f
      val tone3 = sin(2.0 * PI * 1410.0 * t).toFloat() * 0.25f
      val s = (tone1 + tone2 + tone3) * 0.45f * env
      out[i] = (s * 24_000f).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
  }

  private fun synthSpecial(dur: Float): ShortArray {
    val count = (sampleRate * dur).toInt()
    val out = ShortArray(count)
    val rng = Random(42)
    var phase = 0.0
    var lp = 0f
    for (i in 0 until count) {
      val norm = i.toFloat() / count
      val env = (if (norm < 0.12f) norm / 0.12f else exp(-(norm - 0.12f) * 4.2f))
      val freq = 140.0 + 360.0 * (1.0 - norm)
      phase += 2.0 * PI * freq / sampleRate
      val sub = sin(phase).toFloat()
      val harmonic = sin(phase * 1.5).toFloat() * 0.4f
      val noise = rng.nextFloat() * 2f - 1f
      lp += 0.18f * (noise - lp)
      val s = (sub * 0.6f + harmonic * 0.35f + lp * 0.45f) * env
      out[i] = (s * 28_000f).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
  }

  private fun synthGong(dur: Float): ShortArray {
    val count = (sampleRate * dur).toInt()
    val out = ShortArray(count)
    for (i in 0 until count) {
      val norm = i.toFloat() / count
      val t = i.toFloat() / sampleRate
      val attack = if (norm < 0.02f) norm / 0.02f else 1f
      val env = attack * exp(-norm * 3.1f)
      val f1 = sin(2.0 * PI * 196.0 * t).toFloat()
      val f2 = sin(2.0 * PI * 293.66 * t).toFloat() * 0.55f
      val f3 = sin(2.0 * PI * 415.3 * t).toFloat() * 0.32f
      val f4 = sin(2.0 * PI * 587.3 * t).toFloat() * 0.18f
      val s = (f1 + f2 + f3 + f4) * 0.40f * env
      out[i] = (s * 26_000f).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
  }

  private fun synthUiTap(dur: Float): ShortArray {
    val count = (sampleRate * dur).toInt()
    val out = ShortArray(count)
    for (i in 0 until count) {
      val norm = i.toFloat() / count
      val t = i.toFloat() / sampleRate
      val env = exp(-norm * 14f)
      val s = (sin(2.0 * PI * 680.0 * t).toFloat() + sin(2.0 * PI * 1020.0 * t).toFloat() * 0.3f) * 0.5f * env
      out[i] = (s * 16_000f).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
  }
}
