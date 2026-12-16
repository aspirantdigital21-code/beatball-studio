package com.pxr.beatball.mechanicsv2

import kotlin.math.*

/** A circular guide in a vertical plane. Arc speed comes from gravity projected along
 * the tangent (solid sphere rolling inertia), not an interpolation between beat points. */
internal class CurvedRail private constructor(override val start:Double,override val end:Double,
    val entry:BallState,val radius:Double,val direction:Double,private val theta0:Double,
    private val distances:DoubleArray,private val speeds:DoubleArray):RollingGuide {
    override val label="CURVED_RAIL"
    override fun travelled(t:Double):Double {
        val f=((t-start)/(end-start)).coerceIn(0.0,1.0)*distances.lastIndex
        val i=f.toInt().coerceAtMost(distances.lastIndex-1)
        return TravelHermite.sample(distances[i],distances[i+1],speeds[i],speeds[i+1],duration/distances.lastIndex,f-i).position
    }
    private val duration=end-start
    private fun theta(s:Double)=theta0+s/radius
    private fun point(s:Double):V2 {
        val a=theta(s)
        return entry.p+V2(direction*radius*(sin(a)-sin(theta0)),radius*(cos(theta0)-cos(a)))
    }
    override fun at(t:Double):BallState {
        val f=((t-start)/duration).coerceIn(0.0,1.0)*distances.lastIndex
        val i=f.toInt().coerceAtMost(distances.lastIndex-1);val u=f-i
        val sample=TravelHermite.sample(distances[i],distances[i+1],speeds[i],speeds[i+1],duration/distances.lastIndex,u)
        val s=sample.position;val v=sample.velocity
        val a=theta(s)
        return BallState(point(s),V2(direction*cos(a)*v,sin(a)*v))
    }
    override fun wire(t:Double,ballRadius:Double,zOffset:Double):V2 {
        val b=at(t);val tangent=b.v.unit()
        val normal=V2(-tangent.y*direction,tangent.x*direction)
        val separation=sqrt(((ballRadius+.020).pow(2)-zOffset*zOffset).coerceAtLeast(.001))
        return b.p-normal*separation
    }
    companion object {
        fun create(start:Double,end:Double,entry:BallState):CurvedRail? {
            val dt=end-start;val speed=entry.v.length
            if(dt !in .25.. .90 || speed !in 2.0..14.0 || abs(entry.v.x)<.7 || entry.v.y>=-.7) return null
            val dir=if(entry.v.x>=0) 1.0 else -1.0
            val a=atan2(entry.v.y,abs(entry.v.x))
            val turn=(-.25-a).coerceAtMost(.95)
            if(turn<.20) return null
            val count=128;val h=dt/count
            fun integrate(r:Double):Pair<DoubleArray,DoubleArray> {
                val s=DoubleArray(count+1);val v=DoubleArray(count+1);v[0]=speed
                fun acc(d:Double)=-PhysicsIntegrator.G*(5.0/7.0)*sin(a+d/r)
                for(i in 0 until count) {
                    val midV=v[i]+acc(s[i])*h*.5
                    s[i+1]=s[i]+midV*h
                    v[i+1]=v[i]+acc(s[i]+midV*h*.5)*h
                }
                return s to v
            }
            var lo=.35;var hi=60.0
            repeat(36) {
                val r=(lo+hi)*.5
                if(integrate(r).first.last()/r>turn) lo=r else hi=r
            }
            val r=(lo+hi)*.5;val (s,v)=integrate(r)
            if(v.any{it<=0 || !it.isFinite()} || s.last()/r>turn+.015 || s.last()>6.5) return null
            return CurvedRail(start,end,entry,r,dir,a,s,v)
        }
    }
}
