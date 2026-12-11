package com.pxr.beatball.render3d

import kotlin.math.*

/** Opt-in first-stage physics prototype. Times are musical constraints, distances are world units. */
internal object RealisticMotion {
    const val GRAVITY = 32f
    const val INTRO_SECONDS = 0.9f
    private const val SAMPLES = 64

    fun introHeight(remaining: Float): Float {
        val fallTime = sqrt(2f*2.1f/GRAVITY)
        val elapsed = (fallTime-remaining).coerceIn(0f,fallTime)
        // Hold at release height until the gravity-consistent release time.
        return (2.1f - 0.5f*GRAVITY*elapsed*elapsed).coerceAtLeast(0f)
    }

    /** Fixed-gravity ballistic trajectory with both musical contact endpoints fixed. */
    fun ballistic(from: PadContact.Point, to: PadContact.Point, duration: Double,
                  pads: List<PadContact.Pad>, previous: WallMechanics.Guide?): PadContact.Flight? {
        if (duration < 0.04 || !duration.isFinite()) return null
        val t = duration.toFloat()
        val h = GRAVITY * t*t / 8f
        val vy = (to.y-from.y)/t + GRAVITY*t/2f
        val landingVy = vy - GRAVITY*t
        // A rebound must leave upwards, approach downwards and stay in the existing camera/layout.
        if (vy <= 0f || landingVy >= 0f || vy*vy/(2f*GRAVITY) > 1.1f) return null
        val flight = PadContact.Flight(from,to,h)
        return if (PadContact.minClearance(flight,pads,previous) >= -0.002f)
            flight.copy(checked=true) else null
    }

    /** Distance-parametrized guide, with a mild acceleration along the existing cleared center path. */
    class GuideTravel(private val guide: WallMechanics.Guide, private val radius: Float) {
        private val lengths = FloatArray(SAMPLES+1)
        private val sign = if (guide.b.x >= guide.a.x) -1f else 1f
        init {
            var last = guide.marble(0f,radius,radius)
            for (i in 1..SAMPLES) {
                val p = guide.marble(i.toFloat()/SAMPLES,radius,radius)
                lengths[i] = lengths[i-1] + hypot(p.x-last.x,p.y-last.y)
                last=p
            }
        }
        val length: Float get() = lengths.last()
        fun distance(u: Float): Float {
            val v=u.coerceIn(0f,1f)
            return length * v * (0.55f+0.45f*v)
        }
        fun parameter(u: Float): Float {
            val d=distance(u)
            if (d<=0f || length<=1e-6f) return 0f
            if (d>=length) return 1f
            var lo=0; var hi=SAMPLES
            while (hi-lo>1) {
                val m=(lo+hi)/2
                if (lengths[m]<d) lo=m else hi=m
            }
            val f=(d-lengths[lo])/(lengths[hi]-lengths[lo]).coerceAtLeast(1e-6f)
            return (lo+f)/SAMPLES
        }
        fun spin(u: Float): Float = sign*distance(u)/radius*180f/PI.toFloat()
    }

    class Spin(val start: Float, private val delta: Float, private val guide: GuideTravel?) {
        fun at(u: Float): Float = start + (guide?.spin(u) ?: delta*u.coerceIn(0f,1f))
    }

    /** Plane-axis approximation: guide roll follows path distance; flight keeps angular speed constant. */
    fun spin(start: Float, from: PadContact.Point, to: PadContact.Point,
             seconds: Double, radius: Float, guide: GuideTravel?): Spin {
        val dt=seconds.coerceAtLeast(0.04).toFloat()
        val omega=(-(to.x-from.x)/dt/radius*0.35f).coerceIn(-18f,18f)
        return Spin(start,omega*dt*180f/PI.toFloat(),guide)
    }

    /** Small one-sided mechanical deflection; never drives the pad upward into the marble. */
    fun deflection(age: Double, strength: Double): Float {
        if (age < 0.0 || age > 0.20) return 0f
        return (0.018 * strength.coerceIn(0.0,1.0) * exp(-age*23.0) * abs(sin(age*82.0))).toFloat()
    }
}
