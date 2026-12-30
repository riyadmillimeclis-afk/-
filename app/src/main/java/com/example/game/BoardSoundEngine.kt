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
 * Tactile wooden piece, capture, dice rattle, check chime, and fanfare synthesizer.
 */
class BoardSoundEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var enabled: Boolean = true

    fun playMove() {
        if (!enabled) return
        scope.launch {
            val count = (sampleRate * 0.08).toInt()
            val samples = ShortArray(count)
            var seed = 1013
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                seed = seed * 1664525 + 1013904223
                val noise = ((seed shr 16) and 0x7FFF) / 16384.0 - 1.0
                val knock = sin(2.0 * PI * 320.0 * t) * exp(-t * 48.0) * 0.65
                val tap = noise * exp(-t * 85.0) * 0.35
                val v = (knock + tap) * 0.42
                samples[i] = (v.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
            writePcm(samples)
        }
    }

    fun playCapture() {
        if (!enabled) return
        scope.launch {
            val count = (sampleRate * 0.14).toInt()
            val samples = ShortArray(count)
            var seed = 4391
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                seed = seed * 1664525 + 1013904223
                val noise = ((seed shr 16) and 0x7FFF) / 16384.0 - 1.0
                val clack = sin(2.0 * PI * (480.0 - t * 900.0) * t) * exp(-t * 32.0) * 0.62
                val click = noise * exp(-t * 55.0) * 0.48
                val v = (clack + click) * 0.45
                samples[i] = (v.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
            writePcm(samples)
        }
    }

    fun playDiceRoll() {
        if (!enabled) return
        scope.launch {
            val count = (sampleRate * 0.36).toInt()
            val samples = ShortArray(count)
            var seed = 7717
            val hitTimes = doubleArrayOf(0.01, 0.065, 0.125, 0.19, 0.27)
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                seed = seed * 1664525 + 1013904223
                val noise = ((seed shr 16) and 0x7FFF) / 16384.0 - 1.0
                var sum = 0.0
                for (h in hitTimes.indices) {
                    val lt = t - hitTimes[h]
                    if (lt >= 0.0 && lt < 0.05) {
                        val f = 780.0 + h * 95.0
                        val env = exp(-lt * 88.0)
                        sum += (sin(2.0 * PI * f * lt) * 0.55 + noise * 0.45) * env
                    }
                }
                val v = sum * 0.36
                samples[i] = (v.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
            writePcm(samples)
        }
    }

    fun playAlert() {
        if (!enabled) return
        scope.launch {
            val count = (sampleRate * 0.22).toInt()
            val samples = ShortArray(count)
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                val v = (sin(2.0 * PI * 659.25 * t) * 0.55 + sin(2.0 * PI * 987.77 * t) * 0.35) * exp(-t * 14.0) * 0.28
                samples[i] = (v.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
            writePcm(samples)
        }
    }

    fun playWin() {
        if (!enabled) return
        scope.launch {
            val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.5)
            val count = (sampleRate * 0.56).toInt()
            val samples = ShortArray(count)
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                var sum = 0.0
                for (j in notes.indices) {
                    val delay = j * 0.09
                    if (t >= delay) {
                        val lt = t - delay
                        sum += sin(2.0 * PI * notes[j] * lt) * exp(-lt * 6.5)
                    }
                }
                val v = (sum / 2.2) * 0.28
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
            Thread.sleep((samples.size * 1000L / sampleRate) + 35L)
        } catch (_: Throwable) {
            // Audio unavailable in headless tests
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
        }
    }
}
