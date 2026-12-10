package com.pxr.beatball.audio

import com.pxr.beatball.engine.GeneratedScore
import com.pxr.beatball.engine.Instrument
import java.io.File
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/** Renders the same impact events used by the scene as an offline PCM track. */
object ScoreAudio {
    private data class Resonance(val ratio: Double, val level: Double, val decay: Double)
    private val voices = mapOf(
        Instrument.WOOD to listOf(Resonance(1.0, .66, .09), Resonance(3.99, .24, .028), Resonance(9.1, .10, .012)),
        Instrument.STEEL to listOf(Resonance(1.0, .53, .24), Resonance(2.74, .27, .12), Resonance(5.13, .13, .06)),
        Instrument.GLASS to listOf(Resonance(1.0, .52, .32), Resonance(2.39, .29, .17), Resonance(4.44, .14, .11)),
        Instrument.TUBE to listOf(Resonance(1.0, .72, .16), Resonance(3.0, .16, .085), Resonance(5.0, .07, .04))
    )

    fun write(score: GeneratedScore, file: File, checkCancelled: () -> Unit = {}) {
        val rate = GeneratedScore.SAMPLE_RATE
        val frames = score.seconds * rate
        val tail = rate / 2
        val ring = DoubleArray(tail)
        file.outputStream().buffered(32768).use { out ->
            header(out, frames, rate)
            val bytes = ByteArray(8192)
            var used = 0
            var hit = 0
            for (i in 0 until frames) {
                if (i % 4096 == 0) checkCancelled()
                if (hit < score.hits.size && score.hits[hit].sample == i) {
                    val note = score.hits[hit++]
                    val hz = 440.0 * 2.0.pow((note.midi - 69) / 12.0)
                    for (mode in voices.getValue(note.instrument)) {
                        val omega = 2 * PI * hz * mode.ratio / rate
                        val loss = exp(-1.0 / (rate * mode.decay))
                        var amplitude = mode.level * note.velocity * .68
                        val length = minOf(tail, (mode.decay * rate * 6).toInt())
                        for (n in 0 until length) {
                            val attack = minOf(n / 42.0, 1.0)
                            val release = minOf((length - n) / 512.0, 1.0)
                            ring[(i + n) % tail] += sin(omega * n) * amplitude * attack * release
                            amplitude *= loss
                        }
                    }
                }
                val slot = i % tail
                val sample = (ring[slot].coerceIn(-.97, .97) * 32767).toInt()
                ring[slot] = 0.0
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
