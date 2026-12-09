package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class ArcadeSoundEngine {
    private val executor = Executors.newSingleThreadExecutor()
    @Volatile
    var enabled: Boolean = true

    fun playCrystalPickup(combo: Int) {
        if (!enabled) return
        val baseFreq = 520.0 + (combo.coerceAtMost(10) * 55.0)
        playAsync {
            synthesizeSweep(
                durationMs = 110,
                startFreq = baseFreq,
                endFreq = baseFreq * 1.45,
                volume = 0.22,
                wave = WaveType.SINE
            )
        }
    }

    fun playBolt() {
        if (!enabled) return
        playAsync {
            synthesizeSweep(
                durationMs = 55,
                startFreq = 860.0,
                endFreq = 320.0,
                volume = 0.08,
                wave = WaveType.TRIANGLE
            )
        }
    }

    fun playMeteorPop() {
        if (!enabled) return
        playAsync {
            synthesizeSweep(
                durationMs = 130,
                startFreq = 240.0,
                endFreq = 75.0,
                volume = 0.20,
                wave = WaveType.NOISE_MIX
            )
        }
    }

    fun playPowerUp() {
        if (!enabled) return
        playAsync {
            synthesizeChord(
                durationMs = 240,
                freqs = doubleArrayOf(440.0, 554.37, 659.25, 880.0),
                volume = 0.20
            )
        }
    }

    fun playShieldBreak() {
        if (!enabled) return
        playAsync {
            synthesizeSweep(
                durationMs = 240,
                startFreq = 620.0,
                endFreq = 140.0,
                volume = 0.28,
                wave = WaveType.NOISE_MIX
            )
        }
    }

    fun playHit() {
        if (!enabled) return
        playAsync {
            synthesizeSweep(
                durationMs = 220,
                startFreq = 190.0,
                endFreq = 55.0,
                volume = 0.34,
                wave = WaveType.NOISE_MIX
            )
        }
    }

    fun playNovaBlast() {
        if (!enabled) return
        playAsync {
            synthesizeSweep(
                durationMs = 420,
                startFreq = 360.0,
                endFreq = 48.0,
                volume = 0.36,
                wave = WaveType.NOISE_MIX
            )
        }
    }

    fun playWaveUp() {
        if (!enabled) return
        playAsync {
            synthesizeChord(
                durationMs = 340,
                freqs = doubleArrayOf(523.25, 659.25, 783.99, 1046.5),
                volume = 0.22
            )
        }
    }

    fun playGameOver() {
        if (!enabled) return
        playAsync {
            synthesizeSweep(
                durationMs = 520,
                startFreq = 320.0,
                endFreq = 85.0,
                volume = 0.30,
                wave = WaveType.TRIANGLE
            )
        }
    }

    fun release() {
        executor.shutdownNow()
    }

    private fun playAsync(block: () -> Unit) {
        if (executor.isShutdown) return
        executor.execute {
            runCatching { block() }
        }
    }

    private enum class WaveType { SINE, TRIANGLE, NOISE_MIX }

    private fun synthesizeSweep(
        durationMs: Int,
        startFreq: Double,
        endFreq: Double,
        volume: Double,
        wave: WaveType
    ) {
        val sampleRate = 22050
        val count = (sampleRate * durationMs) / 1000
        if (count <= 0) return
        val samples = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = startFreq + (endFreq - startFreq) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-3.5 * t) * (1.0 - t * 0.35)
            val raw = when (wave) {
                WaveType.SINE -> sin(phase)
                WaveType.TRIANGLE -> {
                    val norm = (phase / (2.0 * PI)) % 1.0
                    4.0 * kotlin.math.abs(norm - 0.5) - 1.0
                }
                WaveType.NOISE_MIX -> 0.6 * sin(phase) + 0.4 * (Random.nextDouble() * 2.0 - 1.0)
            }
            samples[i] = (raw * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        playPcm(sampleRate, samples)
    }

    private fun synthesizeChord(durationMs: Int, freqs: DoubleArray, volume: Double) {
        val sampleRate = 22050
        val count = (sampleRate * durationMs) / 1000
        if (count <= 0) return
        val samples = ShortArray(count)
        val step = 1.0 / freqs.size
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val activeCount = ((t / step).toInt() + 1).coerceAtMost(freqs.size)
            var sum = 0.0
            for (j in 0 until activeCount) {
                sum += sin(2.0 * PI * freqs[j] * (i.toDouble() / sampleRate))
            }
            val env = exp(-2.2 * t)
            val value = (sum / freqs.size) * env * volume * Short.MAX_VALUE
            samples[i] = value.toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        playPcm(sampleRate, samples)
    }

    private fun playPcm(sampleRate: Int, samples: ShortArray) {
        val bufferSize = samples.size * 2
        val track = AudioTrack.Builder()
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
            .setBufferSizeInBytes(bufferSize)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep((samples.size * 1000L / sampleRate) + 15L)
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
        }
    }
}
