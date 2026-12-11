package com.pxr.beatball.render3d

import com.pxr.beatball.theme.styles.PadShape
import kotlin.math.*

/** Conservative oriented bounds in the same scaled coordinates as the rendered wall meshes. */
internal object PadContact {
    data class Spec(val halfX: Float, val top: Float, val bottom: Float, val halfZ: Float)
    fun spec(shape: PadShape): Spec = when (shape) {
        PadShape.PIANO_BAR -> Spec(0.58f * 0.70f, 0.11f * 0.80f, 0.11f * 0.80f, 0.38f * 0.92f)
        PadShape.DRUM_DISC, PadShape.PLATE -> Spec(0.34f, 0.06f, 0.06f, 0.34f)
        PadShape.NEON_CYLINDER -> Spec(0.20f, 0.20f, 0.20f, 0.26f)
        PadShape.BOOMWHACKER, PadShape.TUBE -> Spec(0.58f * 0.68f, 0.22f * 0.72f, 0.22f * 0.72f, 0.22f * 0.72f)
        // Curved key uses conservative bounds after its fixed -82 degree X rotation.
        PadShape.MECHANICAL -> Spec(0.46f * 0.95f, 0.173f, 0.116f, 0.372f)
        PadShape.ROUNDED, PadShape.PILL -> Spec(0.58f * 0.36f, 0.38f * 0.16f, 0.38f * 0.16f, 0.11f * 0.36f)
        PadShape.PETAL -> Spec(0.46f * 0.36f, 0.07f * 0.16f, 0.13f * 0.16f, 0.34f * 0.36f)
        PadShape.HEXAGON, PadShape.ROCK -> Spec(0.36f, 0.08f, 0.08f, 0.36f)
    }

    data class Point(val x: Float, val y: Float, val z: Float = 0f)

    class Pad(val anchor: Point, shape: PadShape, tilt: Float, val radius: Float) {
        val bounds = spec(shape)
        private val angle = tilt * PI.toFloat() / 180f
        private val co = cos(angle)
        private val si = sin(angle)
        val nx = -si
        val ny = co
        val centerX = anchor.x - nx * (radius + bounds.top)
        val centerY = anchor.y - ny * (radius + bounds.top)
        /** Distance from sphere surface to the conservative OBB, negative indicates overlap. */
        fun clearance(p: Point): Float {
            val dx = p.x - centerX
            val dy = p.y - centerY
            val localX = dx * co + dy * si
            val localY = dx * nx + dy * ny
            val ex = max(0f, abs(localX) - bounds.halfX)
            val ey = max(0f, max(localY - bounds.top, -bounds.bottom - localY))
            val ez = max(0f, abs(p.z - anchor.z) - bounds.halfZ)
            return sqrt(ex * ex + ey * ey + ez * ez) - radius
        }
    }

    data class Flight(
        val from: Point, val to: Point, val height: Float,
        val depth: Float = 0f, val c1: Point? = null, val c2: Point? = null,
        val checked: Boolean = false
    ) {
        fun at(u: Float): Point {
            val v = 1f - u
            val lift = 4f * u * v
            val a = c1
            val b = c2
            if (a != null && b != null) {
                val k0 = v*v*v; val k1 = 3f*v*v*u; val k2 = 3f*v*u*u; val k3 = u*u*u
                return Point(k0*from.x+k1*a.x+k2*b.x+k3*to.x,
                    k0*from.y+k1*a.y+k2*b.y+k3*to.y, depth*lift)
            }
            return Point(from.x + (to.x-from.x)*u, from.y + (to.y-from.y)*u + height*lift, depth*lift)
        }
    }

    /** Sample complete ball volume against nearby pad bounds and previous guide. */
    fun minClearance(f: Flight, pads: List<Pad>, previous: WallMechanics.Guide?,
                     extra: MountClearance.Nearby? = null): Float {
        var result = Float.POSITIVE_INFINITY
        for (i in 0..128) {
            val p = f.at(i / 128f)
            for (pad in pads) result = min(result, pad.clearance(p))
            if (extra != null) result = min(result, extra.clearance(p))
            if (previous != null) result = min(result, previous.clearance(WallMechanics.Point(p.x,p.y), p.z))
        }
        return result
    }

    fun plan(from: Point, to: Point, dt: Double, source: Pad?, target: Pad?,
             pads: List<Pad>, previous: WallMechanics.Guide?,
             extra: MountClearance.Nearby? = null): Flight {
        val h = WallMechanics.normalHeight(to.y - from.y, dt)
        var best = Flight(from, to, h)
        var bestClearance = Float.NEGATIVE_INFINITY
        fun consider(f: Flight): Flight? {
            val d = minClearance(f, pads, previous, extra)
            if (d > bestClearance) { best = f; bestClearance = d }
            return if (d >= -0.002f) f.copy(checked = true) else null
        }
        // Prefer the least artificial arc which leaves and approaches the actual surfaces.
        // The old minimum apex was 0.32 world units even for sixteenth-note intervals.
        val preferred=WallBounceTiming.preferredHeight(from,to,dt,source,target)
        val paraFactors=floatArrayOf(1f,1.08f,1.18f,1.32f,1.48f,1.65f)
        val normFactors=floatArrayOf(0.55f,0.75f,0.95f,1.15f,1.35f,1.60f)
        for (factor in paraFactors) {
            val f=Flight(from,to,preferred*factor)
            val d=minClearance(f,pads,previous,extra)
            if (d>bestClearance) { best=f; bestClearance=d }
            if (d>=0.006f) return f.copy(checked=true)
        }
        for (factor in paraFactors) consider(Flight(from,to,preferred*factor))?.let { return it }
        for (factor in normFactors) consider(Flight(from,to,h*factor))?.let { return it }
        // The cubic leaves and approaches along the surface normals instead of cutting corners.
        for (depth in floatArrayOf(0f, 0.25f, 0.45f, 0.65f, 0.85f)) {
            for (handle in floatArrayOf(0.42f, 0.65f, 0.90f, 1.20f, 1.55f)) {
                val a = Point(from.x + (source?.nx ?: 0f)*handle, from.y + (source?.ny ?: 1f)*handle)
                val b = Point(to.x + (target?.nx ?: 0f)*handle, to.y + (target?.ny ?: 1f)*handle)
                consider(Flight(from,to,h,depth,a,b))?.let { return it }
            }
        }
        // Preserve the exact beat endpoints even on an unresolved crowded course.
        return best
    }
}
