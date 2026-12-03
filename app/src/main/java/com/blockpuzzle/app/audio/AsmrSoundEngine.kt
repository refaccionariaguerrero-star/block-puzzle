package com.blockpuzzle.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Motor de audio táctil estilo ASMR (thocky / creamy).
 * Sintetiza en memoria sonidos cálidos de fichas lisas deslizándose y encajando en su riel,
 * con ligerísima variación natural de tono para una sensación idéntica al juguete físico.
 */
class AsmrSoundEngine {

    private val sampleRate = 44100
    private val executor = Executors.newSingleThreadExecutor()

    /**
     * Sonido suave de roce + "thock/clack" cálido al deslizar una o varias fichas.
     */
    fun playTileSlide(movedCount: Int = 1) {
        val count = movedCount.coerceIn(1, 5)
        executor.execute {
            try {
                val pcm = buildSlideCascadePcm(count)
                playPcm(pcm)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Ráfaga corta y satisfactoria estilo barajar fichas físicas al mezclar el tablero.
     */
    fun playShuffle() {
        executor.execute {
            try {
                val pcm = buildSlideCascadePcm(count = 5, spacingMs = 34, volume = 0.65f)
                playPcm(pcm)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Acorde cálido tipo marimba/kalimba suave al completar el rompecabezas.
     */
    fun playVictory() {
        executor.execute {
            try {
                val notes = doubleArrayOf(523.25, 659.25, 783.99, 987.77, 1174.66) // C5 E5 G5 B5 D6
                val noteOffsetSamples = (sampleRate * 0.085).toInt()
                val noteDurationSamples = (sampleRate * 0.42).toInt()
                val totalSamples = noteOffsetSamples * (notes.size - 1) + noteDurationSamples
                val mix = DoubleArray(totalSamples)

                notes.forEachIndexed { idx, freq ->
                    val start = idx * noteOffsetSamples
                    for (i in 0 until noteDurationSamples) {
                        val t = i.toDouble() / sampleRate
                        // Ataque suave de madera + decaimiento cálido
                        val attack = (t / 0.006).coerceAtMost(1.0)
                        val decay = exp(-t * 9.5)
                        val body = sin(2.0 * PI * freq * t) + 0.22 * sin(2.0 * PI * (freq * 2.0) * t) * exp(-t * 18.0)
                        mix[start + i] += body * attack * decay * 0.28
                    }
                }

                val pcm = ShortArray(totalSamples) { i ->
                    (mix[i].coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                }
                playPcm(pcm)
            } catch (_: Exception) {
            }
        }
    }

    private fun buildSlideCascadePcm(
        count: Int,
        spacingMs: Int = 24,
        volume: Float = 0.85f
    ): ShortArray {
        val singleMs = 68
        val singleSamples = (sampleRate * singleMs) / 1000
        val spacingSamples = (sampleRate * spacingMs) / 1000
        val totalSamples = (count - 1) * spacingSamples + singleSamples
        val mix = DoubleArray(totalSamples)

        for (c in 0 until count) {
            val start = c * spacingSamples
            // Pequeña variación orgánica por ficha (±4.5%)
            val pitchVar = 0.955 + Random.nextDouble() * 0.09
            val baseFreq = 215.0 * pitchVar
            val woodyHarmonic = 540.0 * pitchVar
            val snapFreq = 1150.0 * pitchVar

            // Filtro paso-bajo simple sobre ruido para simular roce suave de plástico mate
            var smoothNoise = 0.0
            for (i in 0 until singleSamples) {
                val t = i.toDouble() / sampleRate
                val rawNoise = Random.nextDouble() * 2.0 - 1.0
                smoothNoise = smoothNoise * 0.84 + rawNoise * 0.16

                // 1) Micro-roce inicial (0 a 16ms)
                val slideEnv = if (t < 0.018) sin(PI * (t / 0.018)) * 0.16 else 0.0

                // 2) "Thock" cálido al encajar en el riel (empieza a los 10ms)
                val hitT = t - 0.010
                val thock = if (hitT >= 0.0) {
                    val attack = (hitT / 0.0018).coerceAtMost(1.0)
                    val lowBody = sin(2.0 * PI * baseFreq * hitT) * exp(-hitT * 62.0) * 0.72
                    val midWood = sin(2.0 * PI * woodyHarmonic * hitT) * exp(-hitT * 115.0) * 0.34
                    val softSnap = sin(2.0 * PI * snapFreq * hitT) * exp(-hitT * 260.0) * 0.14
                    val clickTexture = smoothNoise * exp(-hitT * 190.0) * 0.25
                    (lowBody + midWood + softSnap + clickTexture) * attack
                } else {
                    0.0
                }

                mix[start + i] += (slideEnv * smoothNoise + thock) * volume
            }
        }

        return ShortArray(totalSamples) { i ->
            (mix[i].coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun playPcm(pcm: ShortArray) {
        val byteSize = pcm.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferSize = maxOf(byteSize, minBuf)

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
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(bufferSize)
            .build()

        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            val durationMs = (pcm.size * 1000L) / sampleRate + 25L
            Thread.sleep(durationMs)
        } finally {
            try {
                track.stop()
            } catch (_: Exception) {
            }
            track.release()
        }
    }

    fun release() {
        executor.shutdownNow()
    }
}

