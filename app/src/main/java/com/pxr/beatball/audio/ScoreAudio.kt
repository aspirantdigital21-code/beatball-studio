package com.pxr.beatball.audio

import com.pxr.beatball.engine.GeneratedScore
import com.pxr.beatball.engine.Instrument
import java.io.File
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Renders musical instrument hits, warm chord roots, and subtle room reverb into offline PCM WAV. */
object ScoreAudio {
    private data class Resonance(val ratio: Double, val level: Double, val decay: Double)
    private val voices = mapOf(
        Instrument.WOOD to listOf(
            Resonance(1.0, .68, .18),
            Resonance(2.0, .14, .09),
            Resonance(3.98, .18, .035),
            Resonance(9.05, .06, .012)
        ),
        Instrument.STEEL to listOf(
            Resonance(1.0, .54, .46),
            Resonance(2.0, .28, .28),
            Resonance(3.0, .15, .17),
            Resonance(4.0, .09, .10),
            Resonance(6.0, .04, .05)
        ),
        Instrument.GLASS to listOf(
            Resonance(1.0, .50, .55),
            Resonance(1.003, .16, .48),
            Resonance(2.39, .22, .24),
            Resonance(4.44, .10, .12)
        ),
        Instrument.TUBE to listOf(
            Resonance(1.0, .64, .34),
            Resonance(2.0, .24, .18),
            Resonance(3.0, .12, .09),
            Resonance(5.0, .05, .04)
        )
    )

    fun write(score: GeneratedScore, file: File, checkCancelled: () -> Unit = {}) {
        val rate = GeneratedScore.SAMPLE_RATE
        val frames = score.seconds * rate
        val tail = rate
        val ring = DoubleArray(tail)

        val d1Len = (rate * 0.037).toInt()
        val d2Len = (rate * 0.061).toInt()
        val d1 = DoubleArray(d1Len)
        val d2 = DoubleArray(d2Len)
        var p1 = 0
        var p2 = 0

        file.outputStream().buffered(32768).use { out ->
            header(out, frames, rate)
            val bytes = ByteArray(8192)
            var used = 0
            var hit = 0
            for (i in 0 until frames) {
                if (i % 4096 == 0) checkCancelled()
                while (hit < score.hits.size && score.hits[hit].sample == i) {
                    val note = score.hits[hit++]
                    val hz = 440.0 * 2.0.pow((note.midi - 69) / 12.0)

                    val clickLen = minOf(tail, 110)
                    val clickAmp = note.velocity * 0.14
                    for (n in 0 until clickLen) {
                        val env = exp(-n / 26.0)
                        ring[(i + n) % tail] += sin(2 * PI * hz * 4.5 * n / rate) * clickAmp * env
                    }

                    for (mode in voices.getValue(note.instrument)) {
                        val omega = 2 * PI * hz * mode.ratio / rate
                        val loss = exp(-1.0 / (rate * mode.decay))
                        var amplitude = mode.level * note.velocity * .58
                        val length = minOf(tail, (mode.decay * rate * 5.5).toInt())
                        for (n in 0 until length) {
                            val attack = minOf((n + 1) / 36.0, 1.0)
                            val release = minOf((length - n) / 512.0, 1.0)
                            ring[(i + n) % tail] += sin(omega * n) * amplitude * attack * release
                            amplitude *= loss
                        }
                    }

                    if (note.chordRoot > 0) {
                        val rootHz = 440.0 * 2.0.pow((note.chordRoot - 69) / 12.0)
                        val padLen = minOf(tail, (rate * 0.72).toInt())
                        val omega1 = 2 * PI * rootHz / rate
                        val omega5 = 2 * PI * (rootHz * 1.4983) / rate
                        val loss = exp(-1.0 / (rate * 0.42))
                        var amp = 0.16 * note.velocity
                        for (n in 0 until padLen) {
                            val attack = minOf((n + 1) / 600.0, 1.0)
                            val release = minOf((padLen - n) / 1024.0, 1.0)
                            ring[(i + n) % tail] += (sin(omega1 * n) + 0.42 * sin(omega5 * n)) * amp * attack * release
                            amp *= loss
                        }
                    }
                }
                val slot = i % tail
                val dry = ring[slot]
                ring[slot] = 0.0

                val wet1 = d1[p1]
                val wet2 = d2[p2]
                d1[p1] = dry + wet1 * 0.32
                d2[p2] = dry + wet2 * 0.28
                if (++p1 == d1Len) p1 = 0
                if (++p2 == d2Len) p2 = 0

                val mixed = dry + (wet1 + wet2) * 0.18
                val limited = tanh(mixed * 1.15) * 0.94
                val sample = (limited.coerceIn(-.98, .98) * 32767).toInt()
                bytes[used++] = sample.toByte()
                bytes[used++] = (sample shr 8).toByte()
                if (used == bytes.size) { out.write(bytes); used = 0 }
            }
            out.write(bytes, 0, used)
        }
    }

    private fun header(out: OutputStream, frames: Int, rate: Int) {
        val data = frames * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray()).putInt(36 + data).put("WAVEfmt ".toByteArray())
        header.putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2)
        header.putShort(2).putShort(16).put("data".toByteArray()).putInt(data)
        out.write(header.array())
    }
}
