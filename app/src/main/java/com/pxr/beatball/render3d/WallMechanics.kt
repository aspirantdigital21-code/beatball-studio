package com.pxr.beatball.render3d

import com.pxr.beatball.engine.Motion
import kotlin.math.*

/** Pure, deterministic wall-guide geometry. Both the marble and rendered supports use these points. */
internal object WallMechanics {
    const val PIPE_RADIUS = 0.30f
    const val PIPE_INNER_RATIO = 0.78f
    const val MAX_BALL_RADIUS = 0.195f
    const val SEGMENTS = 6
    const val RAIL_OFFSET = 0.105f
    const val LADDER_OFFSET = 0.22f

    data class Point(val x: Float, val y: Float) {
        fun distance(other:Point)=hypot(x-other.x,y-other.y)
    }

    class Guide(
        val motion: Motion, val index: Int, val a: Point, val b: Point,
        next: Point? = null
    ) {
        private val dx = b.x - a.x
        private val dy = b.y - a.y
        private val length = hypot(dx, dy).coerceAtLeast(0.01f)
        private val bend = if (motion == Motion.LADDER) 0f else if (dx >= 0f) -0.18f else 0.18f
        val start = if (motion == Motion.CHUTE) min(0.14f, 0.22f / length) else 0f
        val rungCount = if ((index / 8) % 3 == 2) 4 else 5
        val rungRadius = when ((index / 8) % 3) {
            0 -> 0.044f
            1 -> 0.038f
            else -> 0.052f
        }
        var end = if (motion == Motion.CHUTE) 0.78f else 0.84f
            private set
        private val envelope = when (motion) {
            // Conservative swept-centerline bounds; includes the largest squashed/stretched normal bounce.
            Motion.CHUTE -> PIPE_RADIUS + MAX_BALL_RADIUS * 1.08f + 0.025f
            Motion.LADDER -> hypot(MAX_BALL_RADIUS + rungRadius, LADDER_OFFSET) + 0.052f + MAX_BALL_RADIUS * 1.08f + 0.025f
            else -> hypot(MAX_BALL_RADIUS + 0.020f, RAIL_OFFSET) + 0.020f + MAX_BALL_RADIUS * 1.08f + 0.025f
        }

        init {
            // Leave an open exit and room for the following downward departure. Shorten only as needed.
            while (end > start + 0.10f && !clearFlight(b, next ?: b, 0f)) {
                end = max(start + 0.10f, end - 0.025f)
            }
        }

        /** A guide that cannot leave safe clearance is not placed; its beat pair uses normal bounce. */
        fun hasClearExit(next: Point?, nextGuide: Guide?): Boolean {
            if (!clearFlight(b, next ?: b, 0f)) return false
            if (nextGuide == null) return true
            fun clearNext(): Boolean {
                for (i in 0..96) {
                    val u = i / 96f
                    for (radius in floatArrayOf(0.145f, MAX_BALL_RADIUS)) {
                        if (clearance(nextGuide.marble(u, radius, MAX_BALL_RADIUS)) < 0f) return false
                    }
                }
                return true
            }
            while (end > start + 0.10f && !clearNext()) {
                end = max(start + 0.10f, end - 0.025f)
            }
            return clearNext()
        }

        fun center(u: Float): Point {
            val v = u.coerceIn(0f, 1f)
            if(v==0f)return a
            if(v==1f)return b
            val k = 4f * bend * v * (1f - v) / length
            return Point(a.x + dx * v - dy * k, a.y + dy * v + dx * k)
        }

        /** Centerline derivative normalized to a unit tangent. Smooth support
         * offsets and ladder lifts have zero derivative at both endpoints. */
        fun tangent(u:Float):Point {
            val k=4f*bend*(1f-2f*u.coerceIn(0f,1f))/length
            val tx=dx-dy*k;val ty=dy+dx*k
            val norm=hypot(tx,ty).coerceAtLeast(1e-6f)
            return Point(tx/norm,ty/norm)
        }

        /** Smooth nonnegative lift, tangent to the support at each rung. */
        fun rungLift(u:Float,height:Float):Float {
            if(u<=start || u>=end)return 0f
            val spacing=(end-start)/(rungCount+1)
            val cell=(u-start)/spacing
            val phase=cell-floor(cell)
            return height*sin(PI*phase).toFloat().pow(2)
        }

        private fun up(u: Float): Point {
            val k = 4f * bend * (1f - 2f * u) / length
            val tx = dx - dy * k
            val ty = dy + dx * k
            val d = hypot(tx, ty).coerceAtLeast(0.01f)
            val sign = if (tx >= 0f) 1f else -1f
            return Point(-ty / d * sign, tx / d * sign)
        }

        private fun supportDrop(radius: Float): Float = when (motion) {
            Motion.CHUTE -> 0f
            Motion.LADDER -> radius + rungRadius
            else -> sqrt(((radius + 0.020f).pow(2) - RAIL_OFFSET.pow(2)).coerceAtLeast(0f))
        }

        fun surface(u: Float, supportRadius: Float): Point {
            val p = center(u)
            val n = up(u)
            val drop = supportDrop(supportRadius)
            return Point(p.x - n.x * drop, p.y - n.y * drop)
        }

        fun marble(u: Float, radius: Float, supportRadius: Float): Point {
            val p = center(u)
            if (motion == Motion.CHUTE) return p
            val n = up(u)
            // Follow the actual support normal, with a small hop between (not through) ladder rungs.
            val fade = min(1f, min(u / 0.08f, (1f - u) / (1f - end).coerceAtLeast(0.02f))).coerceIn(0f, 1f)
            val adjust = (supportDrop(radius) - supportDrop(supportRadius)) * fade
            val hop = if (motion == Motion.LADDER && u <= end) {
                rungLift(u,.055f)
            } else 0f
            return Point(p.x + n.x * (adjust + hop), p.y + n.y * (adjust + hop))
        }

        fun segmentU(i: Int): Float = start + (end - start) * i / SEGMENTS
        fun rungU(i: Int): Float = start + (end - start) * i / (rungCount + 1)

        /** Conservative clearance from the previous guide's six centerline chords. */
        fun clearance(p: Point, depth: Float = 0f): Float {
            var d = Float.POSITIVE_INFINITY
            for (i in 0 until SEGMENTS) {
                val q = center(segmentU(i))
                val r = center(segmentU(i + 1))
                val vx = r.x - q.x; val vy = r.y - q.y
                val u = (((p.x - q.x) * vx + (p.y - q.y) * vy) /
                    (vx * vx + vy * vy).coerceAtLeast(1e-9f)).coerceIn(0f, 1f)
                d = min(d, hypot(hypot(p.x - q.x - u * vx, p.y - q.y - u * vy), depth))
            }
            return d - envelope
        }

        fun clearFlight(from: Point, to: Point, arc: Float, depth: Float = 0f): Boolean {
            for (i in 0..96) {
                val u = i / 96f
                val lift = 4f * u * (1f - u)
                val p = Point(from.x + (to.x - from.x) * u, from.y + (to.y - from.y) * u + arc * lift)
                if (clearance(p, depth * lift) < 0f) return false
            }
            return true
        }
    }

    data class Flight(val height: Float, val depth: Float = 0f)

    fun normalHeight(dy: Float, dt: Double): Float {
        val apex = (dt * 0.92).coerceIn(0.32, 0.85).toFloat()
        val s = sqrt(abs(dy) + apex) + sqrt(apex)
        return s * s * 0.25f
    }

    /** Only departures immediately after a guide are changed. Normal bounces keep the original parabola. */
    fun flight(from: Point, to: Point, dt: Double, previous: Guide?): Flight {
        val h = normalHeight(to.y - from.y, dt)
        if (previous == null) return Flight(h)
        for (factor in floatArrayOf(1f, 0.8f, 0.6f, 0.4f, 0.2f, 0f)) {
            val arc = h * factor
            if (previous.clearFlight(from, to, arc)) return Flight(arc)
        }
        // If the next direction doubles back, try a shallow forward-of-wall escape, keeping both contacts.
        for (depth in floatArrayOf(0.25f, 0.45f, 0.65f, 0.85f)) {
            if (previous.clearFlight(from, to, 0f, depth)) return Flight(0f, depth)
        }
        // Conservative fallback, not a claim of a fully swept-mesh collision solver.
        return Flight(0f)
    }
}
