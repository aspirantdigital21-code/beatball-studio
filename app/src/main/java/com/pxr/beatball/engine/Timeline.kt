package com.pxr.beatball.engine

import kotlin.math.*

class Timeline(input: DoubleArray) {
    val beats = input.copyOf()
    data class Pad(val x: Double, val y: Double, val rotation: Double, val colorIndex: Int)
    class Position(var x: Double = 0.0, var y: Double = 0.0, var z: Double = 0.0)
    val pads: Array<Pad>

    init {
        require(beats.all { it.isFinite() })
        require((1 until beats.size).all { beats[it] > beats[it - 1] })
        var seed = 12345L
        fun random(): Double {
            seed = (seed * 1664525L + 1013904223L) and 0xffffffffL
            return seed / 4294967296.0
        }
        var x = 0.0; var y = 0.0; var angle = -PI / 2
        pads = Array(beats.size) { i ->
            val pad = Pad(x, y, (random() - 0.5) * 1.2, (random() * 50).toInt())
            val dt = if (i + 1 < beats.size) beats[i + 1] - beats[i] else 0.4
            val distance = (dt * 300).coerceIn(110.0, 380.0)
            // Preserve both the reference's 1.2-radian turn and absolute heading clamp.
            angle = (angle + (random() - 0.5) * 2.4).coerceIn(-PI / 2 - 1.1, -PI / 2 + 1.1)
            x += cos(angle) * distance; y += sin(angle) * distance
            pad
        }
    }

    fun beatIndex(time: Double): Int {
        if (beats.isEmpty() || time < beats[0]) return -1
        var lo = 0; var hi = beats.lastIndex
        while (lo < hi) {
            val mid = (lo + hi + 1) ushr 1
            if (beats[mid] <= time) lo = mid else hi = mid - 1
        }
        return lo
    }

    /** Pass a reusable Position from the renderer to avoid frame allocations. */
    fun ballAt(time: Double, out: Position = Position()): Position {
        if (beats.isEmpty()) { out.x = 0.0; out.y = 0.0; out.z = 0.0; return out }
        val i = beatIndex(time)
        if (i < 0) {
            val u = max(0.0, (time - (beats[0] - 0.9)) / 0.9)
            out.x = pads[0].x; out.y = pads[0].y; out.z = 340 * (1 - u) * (1 - u)
        } else if (i == pads.lastIndex) {
            out.x = pads[i].x; out.y = pads[i].y; out.z = 0.0
        } else {
            val dt = beats[i + 1] - beats[i]; val u = (time - beats[i]) / dt
            val a = pads[i]; val b = pads[i + 1]
            out.x = a.x + (b.x - a.x) * u; out.y = a.y + (b.y - a.y) * u
            out.z = 4 * (dt * 240).coerceIn(50.0, 210.0) * u * (1 - u)
        }
        return out
    }
}
