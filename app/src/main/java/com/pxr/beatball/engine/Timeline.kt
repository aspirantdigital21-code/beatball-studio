package com.pxr.beatball.engine

import kotlin.math.*

class Timeline(input: DoubleArray, val pathStyle: PathStyle = PathStyle.CLASSIC, val seed: Long = 12345L, strengths: DoubleArray? = null, val score: GeneratedScore? = null, val music: com.pxr.beatball.audio.MusicMap? = null, val pathDesign: PathDesign = PathDesign()) {
    val beats = input.copyOf()
    data class Pad(val x: Double, val y: Double, val rotation: Double, val colorIndex: Int)
    class Position(var x: Double = 0.0, var y: Double = 0.0, var z: Double = 0.0)
    val pads: Array<Pad>

    init {
        require(beats.all { it.isFinite() })
        require((1 until beats.size).all { beats[it] > beats[it - 1] })
        pads = if(GenerativePaths.custom(pathStyle,pathDesign)) GenerativePaths.layout(beats,pathStyle,seed,pathDesign,music) else PathLayout.build(beats, pathStyle, seed, score)
    }

    fun motionAfter(index: Int): Motion {
        if(com.pxr.beatball.audio.PianoContactPlan.isPiano(music))return Motion.BOUNCE
        if (DirectionalPaths.supports(pathStyle) || GenerativePaths.custom(pathStyle,pathDesign)) return Motion.BOUNCE
        val hits = score?.hits
        if (hits == null) {
            if (pathStyle != PathStyle.CLASSIC && index in 0 until beats.lastIndex) {
                val dt = beats[index + 1] - beats[index]
                // Mix Chrome Sliders (RAIL), Frosted Glass Pipes (CHUTE) & Stepped Ladders (LADDER) on musical phrases!
                if (dt > 0.72) {
                    return when ((index / 6) % 3) {
                        0 -> Motion.RAIL
                        1 -> Motion.CHUTE
                        else -> Motion.LADDER
                    }
                }
                // Add rhythmic stepped ladders & short slides on every 8th phrase transition when there is breathing room
                if (index > 2 && index % 8 == 7 && dt > 0.36) {
                    return when (((index / 8) + (seed.toInt() and 3)) % 3) {
                        0 -> Motion.LADDER
                        1 -> Motion.RAIL
                        else -> Motion.CHUTE
                    }
                }
            }
            return Motion.BOUNCE
        }
        if (index !in 0 until hits.lastIndex) return Motion.BOUNCE
        val section = hits[index].section
        if (section != hits[index + 1].section) return Motion.RAIL
        return score?.plan?.scenes?.get(section)?.motion ?: Motion.BOUNCE
    }

    fun hasRailAfter(index: Int): Boolean = when (motionAfter(index)) {
        Motion.RAIL, Motion.CHUTE -> true
        else -> false
    }

    fun contactDuration(index: Int): Double {
        if (score == null || index !in beats.indices || hasRailAfter(index)) return 0.0
        val duration = if (index < beats.lastIndex) beats[index + 1] - beats[index] else .4
        return min(.052, duration * .22)
    }

    fun compressionAt(index: Int, age: Double): Double {
        val hold = contactDuration(index)
        if (hold <= 0 || age !in 0.0..hold) return 0.0
        return sin(PI * age / hold) * (.55 + .45 * impactAt(index))
    }

    fun railBend(index: Int): Double {
        val bend = if (motionAfter(index) == Motion.CHUTE) 56.0 else 23.0
        return if (index % 2 == 0) bend else -bend
    }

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
            val dt = beats[i + 1] - beats[i]
            val a = pads[i]
            val b = pads[i + 1]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val rail = hasRailAfter(i)
            val hold = contactDuration(i)
            val u = ((time - beats[i] - hold) / (dt - hold)).coerceIn(0.0, 1.0)
            // Ease horizontal motion near contact so the vertical landing stays readable.
            val progress = if (score != null && !rail) u * u * (3 - 2 * u) else u
            out.x = a.x + dx * progress
            out.y = a.y + dy * progress
            out.z = if (rail) {
                val curve = 4 * railBend(i) * u * (1 - u) / hypot(dx, dy)
                out.x -= dy * curve
                out.y += dx * curve
                0.0
            } else {
                val height = when {
                    score == null -> (dt * 240).coerceIn(22.0, 210.0)
                    motionAfter(i) == Motion.LADDER -> (dt * 105 + abs(dy) * .18).coerceIn(42.0, 120.0)
                    else -> (dt * 160 + abs(dy) * .23).coerceIn(48.0, 200.0)
                }
                4 * height * u * (1 - u)
            }
        }
        return out
    }
}
