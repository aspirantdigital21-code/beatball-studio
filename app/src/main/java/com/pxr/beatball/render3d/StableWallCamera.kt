package com.pxr.beatball.render3d

import kotlin.math.*

/** One fixed pose orientation and lens per course; only the vertical dolly target moves. */
internal class StableWallCamera {
    companion object { const val TARGET_Z=0.52 }
    data class Envelope(val x: Double=0.0,val y: Double=0.0,val z: Double=0.0)
    private val point=FloatArray(2)

    fun targetX(time: Double,sample:(Double,FloatArray)->Unit):Double {
        var sum=0.0;var weights=0.0
        for(k in 1 until 24) {
            val u=k/24.0
            val w=.5-.5*cos(2*PI*u)
            sample(time-.85+1.9*u,point)
            sum+=point[0]*w;weights+=w
        }
        return sum/weights
    }

    fun targetY(time: Double, sample: (Double,FloatArray)->Unit): Double {
        var sum=0.0;var weights=0.0
        for(k in 1 until 24) {
            val u=k/24.0
            val w=0.5-0.5*cos(2*PI*u)
            sample(time-0.85+1.9*u,point)
            sum+=point[1]*w;weights+=w
        }
        return sum/weights-0.20
    }

    /** Sample actual geometry once at layout rebuild; do not chase it every frame. */
    fun envelope(beats: DoubleArray,path: (Double,FloatArray)->Unit,ball: (Double,FloatArray)->Unit,
                 followX:Boolean=false): Envelope {
        if(beats.isEmpty()) return Envelope()
        var x=1.42;var y=0.0;var z=0.0
        val p=FloatArray(3)
        fun add(t: Double) {
            ball(t,p)
            x=max(x,abs(p[0].toDouble()-(if(followX) targetX(t,path) else 0.0)))
            y=max(y,abs(p[1]-targetY(t,path)))
            z=max(z,abs(p[2]-TARGET_Z))
        }
        for(k in 0..16) add(beats.first()-0.9+0.9*k/16)
        for(i in 0 until beats.lastIndex) for(k in 0..12)
            add(beats[i]+(beats[i+1]-beats[i])*k/12)
        add(beats.last()+0.75)
        return Envelope(x,y,z)
    }

    fun distance(e: Envelope,zoom: Float,framing: Float,aspect: Double,radius: Float): Double {
        val nominal=(11.4/framing.coerceAtLeast(0.15f)).coerceIn(6.4,22.0)
        val margin=radius.toDouble()+0.35
        var required=6.4
        for(x in doubleArrayOf(-e.x,e.x)) for(y in doubleArrayOf(-e.y,e.y)) for(z in doubleArrayOf(-e.z,e.z))
            required=max(required,CinematicFraming.requiredDistance(x,y,z,margin,aspect))
        // Fit once at 1x. User zoom applies AFTER the fit, rather than being swallowed by it.
        // Tight manual zoom may crop the far edges; it must never change the viewing angle.
        return max(nominal,required).coerceAtMost(45.0)/zoom.coerceIn(.75f,1.25f)
    }
}
