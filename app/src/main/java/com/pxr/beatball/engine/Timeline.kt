package com.pxr.beatball.engine

import kotlin.math.*

class Timeline(
    input: DoubleArray,
    val pathStyle: PathStyle = PathStyle.CLASSIC,
    val seed: Long = 12345L,
    strengths: DoubleArray? = null,
    pitches: IntArray? = null
) {
    companion object {
        const val RAIL_THRESHOLD = 0.75
    }

    enum class SegmentKind { BOUNCE, RAIL }
    data class Pad(val x: Double, val y: Double, val rotation: Double, val colorIndex: Int)
    class Position(var x: Double = 0.0, var y: Double = 0.0, var z: Double = 0.0)

    val beats = input.copyOf()
    val pads: Array<Pad>
    val segments: Array<SegmentKind>

    init {
        require(beats.all { it.isFinite() })
        require((1 until beats.size).all { beats[it] > beats[it - 1] })
        pads = PathLayout.build(beats, pathStyle, seed, pitches)
        segments = if (beats.size <= 1) emptyArray() else Array(beats.size - 1) { i ->
            if (pathStyle != PathStyle.CLASSIC && beats[i + 1] - beats[i] > RAIL_THRESHOLD) {
                SegmentKind.RAIL
            } else {
                SegmentKind.BOUNCE
            }
        }
    }

    private val impacts = DoubleArray(beats.size) { i -> strengths?.getOrNull(i)?.coerceIn(.25, 1.0) ?: 1.0 }
    fun impactAt(index: Int): Double = if (index in impacts.indices) impacts[index] else 0.0

    fun railControl(i: Int, out: Position): Position {
        val a = pads[i]
        val b = pads[i + 1]
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = hypot(dx, dy).coerceAtLeast(1.0)
        val side = if (i % 2 == 0) 1.0 else -1.0
        val bow = (len * 0.28).coerceIn(30.0, 95.0) * side
        out.x = (a.x + b.x) * 0.5 - (dy / len) * bow
        out.y = (a.y + b.y) * 0.5 + (dx / len) * bow
        out.z = 0.0
        return out
    }

    fun beatIndex(time: Double): Int {
        if (beats.isEmpty() || time < beats[0]) return -1
        var lo = 0
        var hi = beats.lastIndex
        while (lo < hi) {
            val mid = (lo + hi + 1) ushr 1
            if (beats[mid] <= time) lo = mid else hi = mid - 1
        }
        return lo
    }

    private val railCtrl = Position()

    fun ballAt(time: Double, out: Position = Position()): Position {
        if (beats.isEmpty()) {
            out.x = 0.0; out.y = 0.0; out.z = 0.0
            return out
        }
        val i = beatIndex(time)
        if (i < 0) {
            val u = max(0.0, (time - (beats[0] - 0.9)) / 0.9)
            out.x = pads[0].x; out.y = pads[0].y; out.z = 340 * (1 - u) * (1 - u)
        } else if (i == pads.lastIndex) {
            out.x = pads[i].x; out.y = pads[i].y; out.z = 0.0
        } else {
            val dt = beats[i + 1] - beats[i]
            val u = (time - beats[i]) / dt
            val a = pads[i]
            val b = pads[i + 1]
            if (segments[i] == SegmentKind.RAIL) {
                railControl(i, railCtrl)
                val inv = 1.0 - u
                out.x = inv * inv * a.x + 2 * inv * u * railCtrl.x + u * u * b.x
                out.y = inv * inv * a.y + 2 * inv * u * railCtrl.y + u * u * b.y
                out.z = 0.0
            } else {
                out.x = a.x + (b.x - a.x) * u
                out.y = a.y + (b.y - a.y) * u
                out.z = 4 * (dt * 240).coerceIn(50.0, 210.0) * u * (1 - u)
            }
        }
        return out
    }
}
