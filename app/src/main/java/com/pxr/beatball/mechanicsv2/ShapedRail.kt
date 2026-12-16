package com.pxr.beatball.mechanicsv2

import kotlin.math.*

internal interface RollingGuide:Travel {
    val label:String
    fun wire(t:Double,ballRadius:Double,zOffset:Double):V2
    fun travelled(t:Double):Double
}
internal enum class GuideProfile { S_BEND, SCOOP }

/** Geometry is parameterized by arc length; gravity determines speed along it.
 * Positive normal reaction is required throughout the open, unpowered track. */
internal class ShapedRail private constructor(
    override val start:Double,override val end:Double,val profile:GuideProfile,
    private val nodes:List<BallState>,private val distances:DoubleArray,
    private val direction:Double
):RollingGuide {
    override val label get()=profile.name
    override fun at(t:Double):BallState {
        val f=((t-start)/(end-start)).coerceIn(0.0,1.0)*nodes.lastIndex
        val i=f.toInt().coerceAtMost(nodes.lastIndex-1);val u=f-i
        val a=nodes[i];val b=nodes[i+1]
        return TravelHermite.state(a,b,(end-start)/nodes.lastIndex,u)
    }
    override fun travelled(t:Double):Double {
        val f=((t-start)/(end-start)).coerceIn(0.0,1.0)*distances.lastIndex
        val i=f.toInt().coerceAtMost(distances.lastIndex-1)
        return TravelHermite.sample(distances[i],distances[i+1],nodes[i].v.length,nodes[i+1].v.length,(end-start)/distances.lastIndex,f-i).position
    }
    override fun wire(t:Double,ballRadius:Double,zOffset:Double):V2 {
        val b=at(t);val q=b.v.unit()
        val normal=V2(-q.y*direction,q.x*direction)
        val separation=sqrt(((ballRadius+.020).pow(2)-zOffset*zOffset).coerceAtLeast(.001))
        return b.p-normal*separation
    }
    companion object {
        fun create(start:Double,end:Double,entry:BallState,profile:GuideProfile):ShapedRail? {
            val dt=end-start;val speed=entry.v.length
            if(dt !in .25.. .85 || speed !in 2.0..13.0 || abs(entry.v.x)<.7 || entry.v.y>-.8) return null
            val dir=if(entry.v.x>0) 1.0 else -1.0
            val theta0=atan2(entry.v.y,abs(entry.v.x))
            val turn=when(profile) {
                GuideProfile.S_BEND -> (-.68-theta0).coerceIn(.22,.62)
                GuideProfile.SCOOP -> (-.38-theta0).coerceIn(.35,.90)
            }
            val count=192;val h=dt/count
            // S-bend reverses curvature gently near its exit. Scoop progressively flattens while retaining a downward exit.
            fun theta(s:Double,l:Double):Double {
                val q=(s/l).coerceIn(0.0,1.0)
                val shape=if(profile==GuideProfile.S_BEND) q+.36*sin(PI*q) else q
                return theta0+turn*shape
            }
            fun run(l:Double,record:Boolean):Pair<Double,ShapedRail?> {
                var s=0.0;var v=speed;var p=entry.p
                val nodes=if(record) ArrayList<BallState>(count+1) else null
                val distances=if(record) DoubleArray(count+1) else null
                nodes?.add(entry)
                var safe=true
                for(i in 0 until count) {
                    val a=theta(s,l)
                    val midV=v-PhysicsIntegrator.G*(5.0/7.0)*sin(a)*h*.5
                    val ds=midV*h
                    val midTheta=theta(s+ds*.5,l)
                    val nextTheta=theta(s+ds,l)
                    val curvature=(nextTheta-a)/ds.coerceAtLeast(1e-8)
                    val reaction=midV*midV*curvature+PhysicsIntegrator.G*cos(midTheta)
                    if(reaction<.15 || midV<.1 || abs(midTheta)>1.52) safe=false
                    p+=V2(dir*cos(midTheta)*ds,sin(midTheta)*ds)
                    v-=PhysicsIntegrator.G*(5.0/7.0)*sin(midTheta)*h
                    s+=ds
                    nodes?.add(BallState(p,V2(dir*cos(nextTheta)*v,sin(nextTheta)*v)))
                    if(distances!=null) distances[i+1]=s
                }
                val result=if(record && safe && s<6.0 && v>0 && nodes!=null && distances!=null)
                    ShapedRail(start,end,profile,nodes,distances,dir) else null
                return s to result
            }
            var lo=.2;var hi=15.0
            repeat(34) {
                val l=(lo+hi)*.5
                if(run(l,false).first>l) lo=l else hi=l
            }
            return run((lo+hi)*.5,true).second
        }
    }
}
