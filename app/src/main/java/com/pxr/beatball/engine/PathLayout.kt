package com.pxr.beatball.engine

import kotlin.math.*

enum class PathStyle { CLASSIC, AUTO, ZIGZAG, CIRCULAR, SPIRAL, WAVE, FREE_FLOW, SWITCHBACK, BRAID, FALL_ZIGZAG }

/** Work in world and projected ground coordinates; camera roll preserves projected distances. */
internal object PathLayout {
    private const val TURN = 1.2
    private const val WORLD_GAP = 108.0
    private const val NEAR_GAP = 90.0
    private const val OTHER_GAP = 116.0
    private const val TILT = .6

    fun build(beats: DoubleArray, mode: PathStyle, initialSeed: Long, score: GeneratedScore? = null): Array<Timeline.Pad> {
        var seed = initialSeed and 0xffffffffL
        fun random(): Double {
            seed = (seed * 1664525L + 1013904223L) and 0xffffffffL
            return seed / 4294967296.0
        }
        val pads = ArrayList<Timeline.Pad>(beats.size)
        var x = 0.0; var y = 0.0; var angle = if (mode == PathStyle.FALL_ZIGZAG) PI / 2 else -PI / 2
        val phase = (if (score == null) initialSeed - 12345L else initialSeed and 0xffff).toDouble() * .37
        for (i in beats.indices) {
            val rotation = (random() - .5) * 1.2
            val color = pitches?.getOrNull(i)?.rem(12) ?: (random() * 50).toInt()
            if (i == beats.lastIndex) {
                pads.add(Timeline.Pad(x, y, if (mode == PathStyle.CLASSIC) rotation else angle + PI / 2, color))
                break
            }
            val distance = ((beats[i + 1] - beats[i]) * 300).coerceIn(110.0, 380.0)
            val noise = (random() - .5) * 2.4

            if (mode == PathStyle.CLASSIC) {
                pads.add(Timeline.Pad(x, y, rotation, color))
                angle = (angle + noise).coerceIn(-PI / 2 - 1.1, -PI / 2 + 1.1)
                x += cos(angle) * distance
                y += sin(angle) * distance
                continue
            }
            if (mode == PathStyle.FALL_ZIGZAG) {
                val heading = PI / 2 + if (i % 2 == 0) 0.50 else -0.50
                val ux = cos(heading); val uy = sin(heading)
                val minStep = max(WORLD_GAP, max(NEAR_GAP / hypot(ux, TILT * uy), OTHER_GAP / (2.0 * TILT * abs(uy))))
                val step = max(distance, minStep + 4.0)
                val nx = x + ux * step; val ny = y + uy * step
                val inX = cos(angle); val inY = sin(angle)
                val bisX = ux - inX; val bisY = uy - inY
                val padRot = if (i == 0 || hypot(bisX, bisY) < 1e-4) {
                    if (i % 2 == 0) 0.35 else -0.35
                } else atan2(bisY, bisX) + PI / 2
                pads.add(Timeline.Pad(x, y, padRot, color))
                x = nx; y = ny; angle = heading
                continue
            }
            val instrument = if (mode == PathStyle.AUTO) score?.hits?.get(i)?.instrument else null
            val scene = if (mode == PathStyle.AUTO && score != null) score.plan?.scenes?.get(score.hits[i].section) else null
            val profile = scene?.path ?: when (instrument) {
                Instrument.WOOD -> PathStyle.ZIGZAG
                Instrument.STEEL -> PathStyle.WAVE
                Instrument.GLASS -> PathStyle.BRAID
                Instrument.TUBE -> PathStyle.CIRCULAR
                null -> mode
            }
            val desired = if (scene?.motion == Motion.LADDER) {
                -PI / 2 + if (i % 2 == 0) .23 else -.23
            } else when(profile) {
                PathStyle.ZIGZAG -> -PI/2 + if(i%2==0) .47 else -.47
                PathStyle.FALL_ZIGZAG -> PI/2 + if(i%2==0) .50 else -.50
                PathStyle.SWITCHBACK -> -PI/2 + if ((i / 3) % 2 == 0) .88 else -.88
                PathStyle.BRAID -> -PI/2 + .82*sin(i*.7+phase)
                PathStyle.WAVE -> -PI/2 + .56*sin(i*.38+phase)
                PathStyle.CIRCULAR -> angle + if((i/13)%2==0) .28 else -.28
                PathStyle.SPIRAL -> angle + .40/(1+i*.017)
                PathStyle.FREE_FLOW -> angle + .22 + .30*sin(i*.21+phase) + noise*.14
                else -> angle + .17 + .32*sin(i*.19+phase) + noise*.12
            }
            val turn=atan2(sin(desired-angle),cos(desired-angle)).coerceIn(-TURN,TURN)
            var bestScore=Double.POSITIVE_INFINITY
            var bestX=x;var bestY=y;var bestAngle=angle
            // At the first valid radius, explore nearby headings to keep the composition legible.
            var extra=0.0
            while(!bestScore.isFinite()) {
                for(j in 0..12) {
                    val delta=if(j==0)0.0 else ((j+1)/2)*.17*(if(j%2==1)1 else -1)
                    val heading=angle+(turn+delta).coerceIn(-TURN,TURN)
                    val ux=cos(heading);val uy=sin(heading)
                    val radius=max(distance,NEAR_GAP/hypot(ux,TILT*uy))+extra
                    val nx=x+ux*radius;val ny=y+uy*radius
                    if(!clear(pads,nx,ny,x,y))continue
                    val error=abs(atan2(sin(heading-desired),cos(heading-desired)))
                    val score=radius+error*58+crossPenalty(pads,x,y,nx,ny)
                    if(score<bestScore){bestScore=score;bestX=nx;bestY=ny;bestAngle=heading}
                }
                pads.add(Timeline.Pad(x, y, padRot, color))
                x = nx
                y = ny
                angle = heading
                continue
            }

            val desired = when (mode) {
                PathStyle.ZIGZAG -> -PI / 2 + if (i % 2 == 0) .47 else -.47
                PathStyle.WAVE -> -PI / 2 + .56 * sin(i * .38 + phase)
                PathStyle.CIRCULAR -> angle + if ((i / 13) % 2 == 0) .28 else -.28
                PathStyle.SPIRAL -> angle + .40 / (1 + i * .017)
                PathStyle.FREE_FLOW -> angle + .22 + .30 * sin(i * .21 + phase) + noise * .14
                else -> angle + .17 + .32 * sin(i * .19 + phase) + noise * .12
            }
            val turn = atan2(sin(desired - angle), cos(desired - angle)).coerceIn(-TURN, TURN)
            var bestScore = Double.POSITIVE_INFINITY
            var bestX = x
            var bestY = y
            var bestAngle = angle
            var extra = 0.0
            while (!bestScore.isFinite()) {
                for (j in 0..12) {
                    val delta = if (j == 0) 0.0 else ((j + 1) / 2) * .17 * (if (j % 2 == 1) 1 else -1)
                    val heading = angle + (turn + delta).coerceIn(-TURN, TURN)
                    val ux = cos(heading)
                    val uy = sin(heading)
                    val radius = max(distance, NEAR_GAP / hypot(ux, TILT * uy)) + extra
                    val nx = x + ux * radius
                    val ny = y + uy * radius
                    if (!clear(pads, nx, ny, x, y)) continue
                    val error = abs(atan2(sin(heading - desired), cos(heading - desired)))
                    val score = radius + error * 58 + crossPenalty(pads, x, y, nx, ny)
                    if (score < bestScore) {
                        bestScore = score
                        bestX = nx
                        bestY = ny
                        bestAngle = heading
                    }
                }
                extra += 24
            }
            pads.add(Timeline.Pad(x, y, bestAngle + PI / 2, color))
            x = bestX
            y = bestY
            angle = bestAngle
        }
        return pads.toTypedArray()
    }

    private fun clear(pads: List<Timeline.Pad>, nx: Double, ny: Double, x: Double, y: Double): Boolean {
        if (hypot(nx - x, ny - y) < WORLD_GAP - .00001 || hypot(nx - x, (ny - y) * TILT) < NEAR_GAP - .00001) return false
        for (p in pads) {
            val dx = p.x - nx
            val dy = p.y - ny
            if (dx * dx + dy * dy < WORLD_GAP * WORLD_GAP || dx * dx + dy * dy * TILT * TILT < OTHER_GAP * OTHER_GAP) return false
        }
        return true
    }

    private fun crossPenalty(pads: List<Timeline.Pad>, x: Double, y: Double, nx: Double, ny: Double): Double {
        val dx = nx - x
        val dy = (ny - y) * TILT
        val denom = dx * dx + dy * dy
        var cost = 0.0
        for (i in max(0, pads.size - 12) until pads.size) {
            val p = pads[i]
            val px = p.x - x
            val py = (p.y - y) * TILT
            val u = ((px * dx + py * dy) / denom).coerceIn(0.0, 1.0)
            val gap = hypot(px - u * dx, py - u * dy)
            if (gap < 76) cost += (76 - gap) * 3
        }
        return cost
    }
}
