package com.pxr.beatball.render3d

import kotlin.math.*
import com.pxr.beatball.engine.Motion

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

    data class Velocity(val x: Float, val y: Float) {
        fun normal(nx: Float, ny: Float): Float = x*nx+y*ny
    }

    fun ballisticVelocity(from: PadContact.Point, to: PadContact.Point, seconds: Double,
                          atEnd: Boolean): Velocity {
        val t=seconds.coerceAtLeast(0.04).toFloat()
        return Velocity((to.x-from.x)/t,(to.y-from.y)/t +
            (if (atEnd) -1f else 1f)*GRAVITY*t/2f)
    }

    /**
     * Choose a physically meaningful surface normal from the required change in momentum.
     * Keep the old tilt when the beat-constrained velocities do not describe a feasible rebound.
     * Restitution is evaluated along the normal; tangential impulse is zero in this model.
     */
    fun reboundTilt(incoming: Velocity, outgoing: Velocity): Float? {
        val ix=outgoing.x-incoming.x; val iy=outgoing.y-incoming.y
        val length=hypot(ix,iy)
        if (iy<=0f || length<1e-5f) return null
        val nx=ix/length; val ny=iy/length
        val before=incoming.normal(nx,ny); val after=outgoing.normal(nx,ny)
        if (before >= -0.05f || after <= 0.05f) return null
        val restitution=after/-before
        if (restitution !in 0.15f..0.98f) return null
        val degrees=atan2(-nx,ny)*180f/PI.toFloat()
        return degrees.takeIf { abs(it)<=22f }
    }

    /** Fixed-gravity ballistic trajectory with both musical contact endpoints fixed. */
    fun ballistic(from: PadContact.Point, to: PadContact.Point, duration: Double,
                  pads: List<PadContact.Pad>, previous: WallMechanics.Guide?,
                  source: PadContact.Pad? = null, target: PadContact.Pad? = null,
                  extra: MountClearance.Nearby? = null): PadContact.Flight? {
        if (duration < 0.04 || !duration.isFinite()) return null
        val t = duration.toFloat()
        val h = GRAVITY * t*t / 8f
        val vy = (to.y-from.y)/t + GRAVITY*t/2f
        val landingVy = vy - GRAVITY*t
        // A rebound must leave upwards, approach downwards and stay in the existing camera/layout.
        if (vy <= 0f || landingVy >= 0f || vy*vy/(2f*GRAVITY) > 1.1f) return null
        val departure=ballisticVelocity(from,to,duration,false)
        val arrival=ballisticVelocity(from,to,duration,true)
        if (source != null && departure.normal(source.nx,source.ny)<=0f) return null
        if (target != null && arrival.normal(target.nx,target.ny)>=0f) return null
        val flight = PadContact.Flight(from,to,h)
        return if (PadContact.minClearance(flight,pads,previous,extra) >= -0.002f)
            flight.copy(checked=true) else null
    }

    /**
     * Approximate lower bore support. Reserve clearance for the 24-sided bore,
     * six straight chords, and joints; never offset farther than the available gap.
     */
    fun pipeOffset(guide: WallMechanics.Guide, radius: Float): Float {
        if (guide.motion != Motion.CHUTE) return 0f
        val span = (guide.end-guide.start)/WallMechanics.SEGMENTS
        val chordError = 0.18f*span*span
        val bore = WallMechanics.PIPE_RADIUS*WallMechanics.PIPE_INNER_RATIO*cos(PI.toFloat()/24f)
        return (bore-radius-chordError-0.012f).coerceAtLeast(0f)
    }

    /**
     * Rung-to-rung contact path. At each rendered rung the marble is tangent to its
     * cylindrical envelope. Between rungs a short parabolic hop follows the slope.
     * Beyond the last rung, taper the final hop to the original landing anchor.
     */
    fun ladderPoint(guide: WallMechanics.Guide, radius: Float, parameter: Float): WallMechanics.Point {
        val u=parameter.coerceIn(0f,1f)
        val p=guide.center(u)
        if (guide.motion!=Motion.LADDER || u<=0f || u>=guide.end) return p
        val dx=guide.b.x-guide.a.x; val dy=guide.b.y-guide.a.y
        val length=hypot(dx,dy).coerceAtLeast(1e-6f)
        val sign=if(dx>=0f) 1f else -1f
        val nx=-dy/length*sign; val ny=dx/length*sign
        val spacing=guide.rungU(1)-guide.rungU(0)
        val cell=(u-guide.start)/spacing
        val r=floor(cell).toInt().coerceIn(0,guide.rungCount)
        val lo=guide.rungU(r)
        val hi=if(r<guide.rungCount) guide.rungU(r+1) else guide.end
        val v=((u-lo)/(hi-lo).coerceAtLeast(1e-6f)).coerceIn(0f,1f)
        val distance=(hi-lo)*length
        val height=min(0.095f,min(radius*0.55f,distance*0.30f))
        val lift=4f*height*v*(1f-v)
        return WallMechanics.Point(p.x+nx*lift,p.y+ny*lift)
    }

    /** Distance-parametrized guide, with a mild acceleration along the cleared contact path. */
    class GuideTravel(private val guide: WallMechanics.Guide, private val radius: Float,
                      lowerBore: Boolean = true, refineLadder: Boolean = true) {
        val offset = if (lowerBore) pipeOffset(guide,radius) else 0f
        val refinedLadder = refineLadder && guide.motion==Motion.LADDER
        val refined = offset>0f || refinedLadder

        fun point(parameter: Float): WallMechanics.Point {
            val u = parameter.coerceIn(0f,1f)
            if (refinedLadder) return ladderPoint(guide,radius,u)
            val p = guide.marble(u,radius,radius)
            if (offset <= 0f || u <= guide.start || u >= guide.end) return p
            val width = min(0.055f,(guide.end-guide.start)*0.25f)
            val edge = min((u-guide.start)/width,(guide.end-u)/width).coerceIn(0f,1f)
            val fade = edge*edge*(3f-2f*edge)
            val a = guide.center((u-0.001f).coerceAtLeast(0f))
            val b = guide.center((u+0.001f).coerceAtMost(1f))
            val dx=b.x-a.x; val dy=b.y-a.y
            val length=hypot(dx,dy).coerceAtLeast(1e-6f)
            // Choose the perpendicular pointing down in world Y, not toward the camera.
            val s=if (dx>=0f) 1f else -1f
            return WallMechanics.Point(p.x+dy/length*s*offset*fade,p.y-dx/length*s*offset*fade)
        }

        fun at(u: Float): WallMechanics.Point = point(parameter(u))
        private val lengths = FloatArray(SAMPLES+1)
        private val sign = if (guide.b.x >= guide.a.x) -1f else 1f
        init {
            var last = point(0f)
            for (i in 1..SAMPLES) {
                val p = point(i.toFloat()/SAMPLES)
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
        fun exitOmega(seconds: Float): Float = spin(1f)*1.45f/seconds
    }

    class Spin(val start: Float, private val delta: Float, private val guide: GuideTravel?,
               val exitOmega: Float) {
        fun at(u: Float): Float = start + (guide?.spin(u) ?: delta*u.coerceIn(0f,1f))
    }

    /** Plane-axis approximation: guide contact can change spin; free flight conserves incoming spin. */
    fun spin(start: Float, from: PadContact.Point, to: PadContact.Point,
             seconds: Double, radius: Float, guide: GuideTravel?, incomingOmega: Float? = null): Spin {
        val dt=seconds.coerceAtLeast(0.04).toFloat()
        val initial=(-(to.x-from.x)/dt/radius*0.35f).coerceIn(-18f,18f)*180f/PI.toFloat()
        val omega=incomingOmega ?: initial
        return Spin(start,omega*dt,guide,guide?.exitOmega(dt) ?: omega)
    }

    /** Small one-sided mechanical deflection; never drives the pad upward into the marble. */
    fun deflection(age: Double, strength: Double): Float {
        if (age < 0.0 || age > 0.20) return 0f
        return (0.018 * strength.coerceIn(0.0,1.0) * exp(-age*23.0) * abs(sin(age*82.0))).toFloat()
    }
}
