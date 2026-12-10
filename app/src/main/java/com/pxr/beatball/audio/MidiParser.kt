package com.pxr.beatball.audio

import android.content.Context
import android.net.Uri
import kotlin.math.max

object MidiParser {
    data class TrackData(
        val beats: DoubleArray,
        val pitches: IntArray,
        val strengths: DoubleArray,
        val bpm: Int,
        val duration: Double
    )

    private data class RawNote(val tick: Long, val pitch: Int, val velocity: Int)
    private data class TempoChange(val tick: Long, val usPerQuarter: Int)

    fun isMidi(context: Context, uri: Uri): Boolean {
        val type = context.contentResolver.getType(uri).orEmpty().lowercase()
        val path = uri.toString().lowercase()
        if (type.contains("midi") || path.endsWith(".mid") || path.endsWith(".midi")) {
            return true
        }
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(4)
                stream.read(header) == 4 && String(header) == "MThd"
            } ?: false
        }.getOrDefault(false)
    }

    fun parse(context: Context, uri: Uri): TrackData {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Could not read MIDI file")
        return parse(bytes)
    }

    fun parse(data: ByteArray): TrackData {
        var pos = 0
        fun u8(): Int = data[pos++].toInt() and 0xff
        fun u16(): Int = (u8() shl 8) or u8()
        fun u32(): Int = (u8() shl 24) or (u8() shl 16) or (u8() shl 8) or u8()
        fun vlq(): Long {
            var v = 0L
            while (true) {
                val b = u8()
                v = (v shl 7) or (b and 0x7f).toLong()
                if ((b and 0x80) == 0) return v
            }
        }

        require(data.size >= 14 && String(data, 0, 4) == "MThd") { "Invalid MIDI header" }
        pos = 4
        val headerLen = u32()
        u16()
        val trackCount = u16()
        val division = u16()
        require((division and 0x8000) == 0 && division > 0) { "SMPTE MIDI timing unsupported" }
        pos = 8 + headerLen

        val notes = ArrayList<RawNote>()
        val tempos = ArrayList<TempoChange>().apply { add(TempoChange(0L, 500_000)) }

        repeat(trackCount) {
            if (pos + 8 > data.size) return@repeat
            val chunkId = String(data, pos, 4)
            pos += 4
            val chunkLen = u32()
            val end = (pos + chunkLen).coerceAtMost(data.size)
            if (chunkId != "MTrk") {
                pos = end
                return@repeat
            }
            var tick = 0L
            var runningStatus = 0
            while (pos < end) {
                tick += vlq()
                if (pos >= end) break
                val peek = data[pos].toInt() and 0xff
                val status = if (peek >= 0x80) {
                    pos++
                    if (peek < 0xf0) runningStatus = peek
                    peek
                } else {
                    runningStatus
                }
                when {
                    status == 0xff -> {
                        val metaType = u8()
                        val len = vlq().toInt()
                        if (metaType == 0x51 && len == 3 && pos + 3 <= end) {
                            val us = (u8() shl 16) or (u8() shl 8) or u8()
                            tempos.add(TempoChange(tick, max(1, us)))
                        } else {
                            pos = (pos + len).coerceAtMost(end)
                        }
                    }
                    status == 0xf0 || status == 0xf7 -> {
                        val len = vlq().toInt()
                        pos = (pos + len).coerceAtMost(end)
                    }
                    (status and 0xf0) in listOf(0x80, 0x90, 0xa0, 0xb0, 0xe0) -> {
                        if (pos + 2 > end) break
                        val d1 = u8()
                        val d2 = u8()
                        if ((status and 0xf0) == 0x90 && d2 > 0) {
                            notes.add(RawNote(tick, d1, d2))
                        }
                    }
                    (status and 0xf0) in listOf(0xc0, 0xd0) -> {
                        if (pos < end) pos++
                    }
                    else -> { pos = end }
                }
            }
            pos = end
        }

        tempos.sortBy { it.tick }
        notes.sortWith(compareBy<RawNote> { it.tick }.thenByDescending { it.pitch })

        fun tickToSeconds(targetTick: Long): Double {
            var sec = 0.0
            var lastTick = 0L
            var curTempo = 500_000
            for (tc in tempos) {
                if (tc.tick >= targetTick) break
                sec += (tc.tick - lastTick).toDouble() / division * (curTempo / 1_000_000.0)
                lastTick = tc.tick
                curTempo = tc.usPerQuarter
            }
            sec += (targetTick - lastTick).toDouble() / division * (curTempo / 1_000_000.0)
            return sec
        }

        val beatList = ArrayList<Double>()
        val pitchList = ArrayList<Int>()
        val strengthList = ArrayList<Double>()
        for (note in notes) {
            val sec = tickToSeconds(note.tick) + 0.9
            if (beatList.isNotEmpty() && sec - beatList.last() < 0.03) continue
            beatList.add(sec)
            pitchList.add(note.pitch)
            strengthList.add((0.35 + 0.65 * (note.velocity / 127.0)).coerceIn(0.35, 1.0))
        }

        val beats = beatList.toDoubleArray()
        val duration = ((beats.lastOrNull() ?: 0.0) + 1.5).coerceAtMost(180.0)
        return TrackData(
            beats = beats,
            pitches = pitchList.toIntArray(),
            strengths = strengthList.toDoubleArray(),
            bpm = BeatDetector.bpm(beats).coerceAtLeast(100),
            duration = duration
        )
    }
}
