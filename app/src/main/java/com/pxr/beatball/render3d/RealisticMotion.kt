package com.pxr.beatball.render3d

import kotlin.math.*
import com.pxr.beatball.engine.Motion

/** Opt-in first-stage physics prototype. Times are musical constraints, distances are world units. */
internal object RealisticMotion {
    const val GRAVITY = com.pxr.beatball.engine.PhysicsGravity.WALL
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
        val h = WallBounceTiming.ballisticHeight(duration)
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
     * cylindrical envelope. Between rungs a smooth lift follows the slope.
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
        val lift=height*sin(PI*v).toFloat().pow(2)
        return WallMechanics.Point(p.x+nx*lift,p.y+ny*lift)
    }

    /** Distance-parametrized guide, with a mild acceleration along the cleared contact path. */
    class GuideTravel(private val guide: WallMechanics.Guide, private val radius: Float,
                      lowerBore: Boolean = true, refineLadder: Boolean = true,
                      val seconds:Float=0.7f,
                      private val incoming:Velocity?=null, private val outgoing:Velocity?=null) {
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
        private fun tangent(end:Boolean):Velocity {
            // Both smooth rung lift and bore offset have zero endpoint
            // slope. Use the exact centerline tangent, not a finite
            // difference contaminated by the first interior hop.
            val tangent=guide.tangent(if(end)1f else 0f)
            return Velocity(tangent.x,tangent.y)
        }
        private val duration=seconds.coerceAtLeast(.04f)
        private val startTangent=tangent(false)
        private val endTangent=tangent(true)
        private val mean=length/duration
        // A rolling solid sphere accelerates at 5/7 of the gravity component.
        private val gravityAlong=-GRAVITY*(5f/7f)*(guide.b.y-guide.a.y)/length.coerceAtLeast(1e-6f)
        private val halfDelta=(gravityAlong*duration*.5f).coerceIn(-mean*.9f,mean*.9f)
        private val requestedStart=incoming?.normal(startTangent.x,startTangent.y) ?: (mean-halfDelta)
        private val requestedEnd=outgoing?.normal(endTangent.x,endTangent.y) ?: (mean+halfDelta)
        // Sufficient monotonic Hermite bound; never reverse or overshoot the guide.
        private val rawStart=(requestedStart/mean.coerceAtLeast(1e-6f)).coerceAtLeast(0f)
        private val rawEnd=(requestedEnd/mean.coerceAtLeast(1e-6f)).coerceAtLeast(0f)
        private val slopeScale=if(rawStart+rawEnd>3f) 3f/(rawStart+rawEnd) else 1f
        private val m0=rawStart*slopeScale
        private val m1=rawEnd*slopeScale
        val entryVelocity get()=Velocity(startTangent.x*m0*mean,startTangent.y*m0*mean)
        val exitVelocity get()=Velocity(endTangent.x*m1*mean,endTangent.y*m1*mean)
        val boundaryMatched get()=(incoming==null || hypot(incoming.x-entryVelocity.x,incoming.y-entryVelocity.y)<.05f) &&
            (outgoing==null || hypot(outgoing.x-exitVelocity.x,outgoing.y-exitVelocity.y)<.05f)
        fun withBoundary(entry:Velocity,exit:Velocity):GuideTravel =
            GuideTravel(guide,radius,lowerBore=offset>0f,refineLadder=refinedLadder,seconds=seconds,incoming=entry,outgoing=exit)

        fun measuredVelocity(end:Boolean):Velocity {
            val du=.001f
            val a=at(if(end)1f-du else 0f)
            val b=at(if(end)1f else du)
            return Velocity((b.x-a.x)/(du*duration),(b.y-a.y)/(du*duration))
        }
        fun peakSpeed():Float {
            var peak=max(hypot(entryVelocity.x,entryVelocity.y),hypot(exitVelocity.x,exitVelocity.y))
            var prev=at(0f)
            for(i in 1..128){val next=at(i/128f);peak=max(peak,next.distance(prev)*128f/duration);prev=next}
            return peak
        }
        fun distance(u: Float): Float {
            val v=u.coerceIn(0f,1f)
            if(v==0f)return 0f
            if(v==1f)return length
            return length*(v*v*(3f-2f*v)+m0*v*(1f-v)*(1f-v)+m1*v*v*(v-1f))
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
        fun exitOmega(seconds: Float): Float = spin(1f)*m1/seconds.coerceAtLeast(.04f)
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
