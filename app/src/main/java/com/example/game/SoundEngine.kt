package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Crisp procedural marble & crystal sound effects tailored for Color Lines 98 (Риядиум).
 */
class SoundEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var enabled: Boolean = true

    fun playSelect() {
        if (!enabled) return
        playTone(freq = 640.0, endFreq = 720.0, durationMs = 45, volume = 0.16f, decay = 28.0)
    }

    fun playStep() {
        if (!enabled) return
        playTone(freq = 360.0, endFreq = 680.0, durationMs = 62, volume = 0.14f, decay = 22.0)
    }

    fun playBlocked() {
        if (!enabled) return
        scope.launch {
            val count = (sampleRate * 0.13).toInt()
            val samples = ShortArray(count)
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                val pulse = if (t < 0.055) t else t - 0.065
                val env = if (pulse >= 0.0 && pulse < 0.05) exp(-pulse * 38.0) else 0.0
                val v = sin(2.0 * PI * 185.0 * t) * env * 0.22
                samples[i] = (v.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
            writePcm(samples)
        }
    }

    fun playPop(lineLength: Int) {
        if (!enabled) return
        val extra = (lineLength - 5).coerceIn(0, 4)
        val root = 523.25 * Math.pow(2.0, extra / 12.0)
        val freqs = doubleArrayOf(root, root * 1.25, root * 1.5, root * 2.0, root * 2.5)
        scope.launch {
            val count = (sampleRate * 0.42).toInt()
            val samples = ShortArray(count)
            var seed = 9173
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                // Punchy bass boom + crisp sparkle noise burst at impact
                val boomEnv = exp(-t * 14.0) * (1.0 - exp(-t * 320.0))
                val boomFreq = 155.0 - (95.0 * (t / 0.42)).coerceAtMost(95.0)
                val boom = sin(2.0 * PI * boomFreq * t) * boomEnv * 0.62

                seed = seed * 1664525 + 1013904223
                val noise = ((seed shr 16) and 0x7FFF) / 16384.0 - 1.0
                val burst = noise * exp(-t * 24.0) * 0.22

                // Rising crystalline chime shimmer
                var chime = 0.0
                for (j in freqs.indices) {
                    val delay = j * 0.025
                    if (t >= delay) {
                        val lt = t - delay
                        val env = exp(-lt * 8.5) * (1.0 - exp(-lt * 260.0))
                        chime += sin(2.0 * PI * freqs[j] * lt) * env
                    }
                }
                val v = (boom + burst + (chime / 3.8)) * 0.42
                samples[i] = (v.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
            writePcm(samples)
        }
    }

    fun playSpawn() {
        if (!enabled) return
        playTone(freq = 300.0, endFreq = 460.0, durationMs = 70, volume = 0.14f, decay = 18.0)
    }

    fun playUndo() {
        if (!enabled) return
        playTone(freq = 540.0, endFreq = 360.0, durationMs = 95, volume = 0.18f, decay = 14.0)
    }

    fun playGameOver() {
        if (!enabled) return
        scope.launch {
            val notes = doubleArrayOf(392.0, 349.23, 311.13, 261.63)
            val count = (sampleRate * 0.65).toInt()
            val samples = ShortArray(count)
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                var sum = 0.0
                for (j in notes.indices) {
                    val delay = j * 0.11
                    if (t >= delay) {
                        val lt = t - delay
                        val env = exp(-lt * 6.5) * (1.0 - exp(-lt * 180.0))
                        sum += sin(2.0 * PI * notes[j] * lt) * env
                    }
                }
                val v = (sum / 2.2) * 0.26
                samples[i] = (v.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
            writePcm(samples)
        }
    }

    private fun playTone(
        freq: Double,
        endFreq: Double,
        durationMs: Int,
        volume: Float,
        decay: Double,
    ) {
        scope.launch {
            val count = (sampleRate * durationMs) / 1000
            val samples = ShortArray(count)
            var phase = 0.0
            for (i in 0 until count) {
                val frac = i.toDouble() / count
                val f = freq + (endFreq - freq) * frac
                phase += 2.0 * PI * f / sampleRate
                val t = i.toDouble() / sampleRate
                val env = exp(-t * decay) * (1.0 - exp(-t * 280.0))
                val v = sin(phase) * env * volume
                samples[i] = (v.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
            writePcm(samples)
        }
    }

    private fun writePcm(samples: ShortArray) {
        val byteSize = samples.size * 2
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(byteSize.coerceAtLeast(2048))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull() ?: return

        try {
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep((samples.size * 1000L / sampleRate) + 40L)
        } catch (_: Throwable) {
            // Audio unavailable in test/headless environment
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
        }
    }
}
