package com.pxr.beatball.render3d

import kotlin.math.*

/** Deterministic portrait framing from the actual marble path, not the pad centerline. */
internal object CinematicFraming {
    private const val TAPS = 12
    private const val VERTICAL_FOV = 38.0
    private const val SAFE_X = 0.86
    private const val SAFE_Y = 0.80
    private val eyeLength = sqrt(0.15*0.15 + 0.22*0.22 + 0.964*0.964)
    private val ex = -0.15/eyeLength
    private val ey = 0.22/eyeLength
    private val ez = 0.964/eyeLength
    private val rightLength = hypot(ex,ez)
    private val rx = ez/rightLength
    private val rz = -ex/rightLength
    private val ux = ey*rz
    private val uy = ez*rx-ex*rz
    private val uz = -ey*rx

    data class Pose(val x: Double,val y: Double,val z: Double,val distance: Double) {
        val eyeX get()=x+ex*distance
        val eyeY get()=y+ey*distance
        val eyeZ get()=z+ez*distance
    }

    /** Exact conservative projection bound for a sphere in the fixed camera orientation. */
    fun requiredDistance(x: Double,y: Double,z: Double, radius: Double, aspect: Double): Double {
        val depth=x*ex+y*ey+z*ez
        val right=x*rx+z*rz
        val up=x*ux+y*uy+z*uz
        val tangent=tan(VERTICAL_FOV*PI/360.0)
        return depth+radius+max((abs(right)+radius)/(tangent*aspect.coerceAtLeast(.20)*SAFE_X),
            (abs(up)+radius)/(tangent*SAFE_Y))
    }

    /** Hann-weighted tracking with bounded view margins; no history or frame-rate dependence. */
    class Planner {
        private val positions=Array(TAPS+2){FloatArray(3)}
        fun at(time: Double, zoom: Float, framing: Float, aspect: Double, radius: Float,
               sample: (Double,FloatArray)->Unit): Pose {
            var x=0.0; var y=0.0; var z=0.0; var total=0.0
            for(i in 0..TAPS) {
                val u=i.toDouble()/TAPS
                val w=0.5-0.5*cos(2*PI*u)
                val p=positions[i]
                sample(time-0.30+0.78*u,p)
                x+=p[0]*w; y+=p[1]*w; z+=p[2]*w; total+=w
            }
            sample(time,positions.last())
            // Slightly lower aim leaves room for the descending instrument sequence.
            x/=total; y=y/total-0.20; z=z/total
            val nominal=(9.6/(zoom*framing).coerceAtLeast(0.15f)).coerceIn(6.4,22.0)
            var needed=6.4
            val margin=radius.toDouble()+0.18
            for(p in positions) {
                needed=max(needed,requiredDistance(p[0]-x,p[1]-y,p[2]-z,margin,aspect))
            }
            // Smooth maximum avoids the abrupt threshold between close and wide framing.
            val d=(nominal+needed+sqrt((nominal-needed).pow(2)+0.18*0.18))*0.5
            return Pose(x,y,z,d.coerceAtMost(32.0))
        }
    }
}
