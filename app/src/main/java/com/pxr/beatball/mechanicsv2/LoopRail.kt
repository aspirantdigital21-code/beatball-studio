package com.pxr.beatball.mechanicsv2

import kotlin.math.*

/** An unpowered complete circular guide. Admission requires positive normal force
 * even at the top. Entry and exit velocities are integrated, never teleported. */
internal class LoopRail private constructor(
    override val start:Double,override val end:Double,
    private val entry:BallState,private val r:Double,private val direction:Double,
    private val theta:Double,private val s:DoubleArray,private val speeds:DoubleArray
):RollingGuide {
    override val label="FULL_LOOP"
    override fun travelled(t:Double):Double {
        val f=((t-start)/(end-start)).coerceIn(0.0,1.0)*s.lastIndex
        val i=f.toInt().coerceAtMost(s.lastIndex-1)
        return TravelHermite.sample(s[i],s[i+1],speeds[i],speeds[i+1],(end-start)/s.lastIndex,f-i).position
    }
    override fun at(t:Double):BallState {
        val f=((t-start)/(end-start)).coerceIn(0.0,1.0)*s.lastIndex
        val i=f.toInt().coerceAtMost(s.lastIndex-1)
        val sample=TravelHermite.sample(s[i],s[i+1],speeds[i],speeds[i+1],(end-start)/s.lastIndex,f-i)
        val speed=sample.velocity
        val a=theta+sample.position/r
        return BallState(entry.p+V2(direction*r*(sin(a)-sin(theta)),r*(cos(theta)-cos(a))),
            V2(direction*cos(a)*speed,sin(a)*speed))
    }
    override fun wire(t:Double,ballRadius:Double,zOffset:Double):V2 {
        val b=at(t);val q=b.v.unit()
        val n=V2(-q.y*direction,q.x*direction)
        return b.p-n*sqrt(((ballRadius+.020).pow(2)-zOffset*zOffset).coerceAtLeast(.001))
    }
    companion object {
        fun create(start:Double,end:Double,entry:BallState,ballRadius:Double):LoopRail? {
            val dt=end-start;val v0=entry.v.length
            if(dt !in .35..1.1 || v0<5.8 || v0>14 || abs(entry.v.x)<.7 || entry.v.y>=-.5) return null
            val dir=if(entry.v.x>=0) 1.0 else -1.0
            val theta=atan2(entry.v.y,abs(entry.v.x));val count=384;val h=dt/count
            fun run(r:Double):Triple<DoubleArray,DoubleArray,Boolean> {
                val s=DoubleArray(count+1);val v=DoubleArray(count+1);v[0]=v0
                var safe=true
                fun acceleration(d:Double)=-PhysicsIntegrator.G*5/7*sin(theta+d/r)
                for(i in 0 until count) {
                    val mid=v[i]+acceleration(s[i])*h*.5
                    val ds=mid*h
                    val a=theta+(s[i]+ds*.5)/r
                    if(mid<.1 || mid*mid/r+PhysicsIntegrator.G*cos(a)<.25) safe=false
                    s[i+1]=s[i]+ds
                    v[i+1]=v[i]+acceleration(s[i]+ds*.5)*h
                }
                return Triple(s,v,safe)
            }
            var lo=max(.40,ballRadius*2.35);var hi=1.30
            repeat(40) {val r=(lo+hi)*.5;if(run(r).first.last()/r>2*PI) lo=r else hi=r}
            val r=(lo+hi)*.5;val (s,v,safe)=run(r)
            if(!safe || abs(s.last()/r-2*PI)>.005) return null
            return LoopRail(start,end,entry,r,dir,theta,s,v)
        }
    }
}
