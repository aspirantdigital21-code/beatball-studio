package com.pxr.beatball.engine

import kotlin.math.*

enum class PathStyle { CLASSIC, AUTO, ZIGZAG, CIRCULAR, SPIRAL, WAVE, FREE_FLOW }

/** Layout changes positions only, never the detected beat timestamps. */
internal object PathLayout {
    private const val TURN = 1.2
    private const val CLEARANCE = 108.0

    fun build(beats: DoubleArray, mode: PathStyle, initialSeed: Long): Array<Timeline.Pad> {
        var seed = initialSeed and 0xffffffffL
        fun random(): Double {
            seed = (seed * 1664525L + 1013904223L) and 0xffffffffL
            return seed / 4294967296.0
        }
        val pads = ArrayList<Timeline.Pad>(beats.size)
        var x = 0.0; var y = 0.0; var angle = -PI / 2
        val style = if (mode == PathStyle.AUTO) PathStyle.FREE_FLOW else mode
        for (i in beats.indices) {
            pads.add(Timeline.Pad(x, y, (random() - .5) * 1.2, (random() * 50).toInt()))
            if (i == beats.lastIndex) break
            val dt = beats[i + 1] - beats[i]
            val distance = (dt * 300).coerceIn(110.0, 380.0)
            val noise = (random() - .5) * 2.4
            if (style == PathStyle.CLASSIC) {
                angle = (angle + noise).coerceIn(-PI / 2 - 1.1, -PI / 2 + 1.1)
                x += cos(angle) * distance; y += sin(angle) * distance
                continue
            }
            val desired = when (style) {
                PathStyle.ZIGZAG -> -PI / 2 + if (i % 2 == 0) .60 else -.60
                PathStyle.CIRCULAR -> angle + .42
                PathStyle.SPIRAL -> angle + (.58 / (1 + i * .018))
                PathStyle.WAVE -> -PI / 2 + 1.1 * sin(i * .42)
                else -> angle + noise * .55 + sin(i * .19) * .42
            }
            val turn = atan2(sin(desired - angle), cos(desired - angle)).coerceIn(-TURN, TURN)
            // Explore nearby headings first; increase the radius only if the path is boxed in.
            var radius = distance
            var placed = false
            while (!placed) {
                for (j in 0..12) {
                    val deviation = if (j == 0) 0.0 else ((j + 1) / 2) * .20 * if (j % 2 == 1) 1 else -1
                    val heading = angle + (turn + deviation).coerceIn(-TURN, TURN)
                    val nx = x + cos(heading) * radius; val ny = y + sin(heading) * radius
                    if (pads.any { (it.x - nx).pow(2) + (it.y - ny).pow(2) < CLEARANCE * CLEARANCE }) continue
                    x = nx; y = ny; angle = heading; placed = true; break
                }
                if (!placed) radius += 36.0
            }
        }
        return pads.toTypedArray()
    }
}
