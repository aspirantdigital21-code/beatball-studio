package com.pxr.beatball.engine

import kotlin.math.*

class Timeline(input: DoubleArray, val pathStyle: PathStyle = PathStyle.CLASSIC, val seed: Long = 12345L, strengths: DoubleArray? = null, val score: GeneratedScore? = null) {
    val beats = input.copyOf()
    data class Pad(val x: Double, val y: Double, val rotation: Double, val colorIndex: Int)
    class Position(var x: Double = 0.0, var y: Double = 0.0, var z: Double = 0.0)
    val pads: Array<Pad>

    init {
        require(beats.all { it.isFinite() })
        require((1 until beats.size).all { beats[it] > beats[it - 1] })
        pads = PathLayout.build(beats, pathStyle, seed, score)
    }

    fun hasRailAfter(index: Int): Boolean {
        val hits = score?.hits ?: return false
        return index in 0 until hits.lastIndex && hits[index].section != hits[index + 1].section
    }

    fun railBend(index: Int): Double = if (index % 2 == 0) 34.0 else -34.0

    private val impacts = DoubleArray(beats.size) { i -> strengths?.getOrNull(i)?.coerceIn(.25, 1.0) ?: 1.0 }
    fun impactAt(index: Int): Double = if (index in impacts.indices) impacts[index] else 0.0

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
            if (hasRailAfter(i)) {
                val dx = b.x - a.x
                val dy = b.y - a.y
                val curve = 4 * railBend(i) * u * (1 - u) / hypot(dx, dy)
                out.x -= dy * curve
                out.y += dx * curve
                out.z = 0.0
            } else {
                out.z = 4 * (dt * 240).coerceIn(22.0, 210.0) * u * (1 - u)
            }
        }
        return out
    }
}
