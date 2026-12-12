package com.pxr.beatball.mechanicsv2

import com.pxr.beatball.render3d.CinematicFraming
import kotlin.math.*

/** One deterministic dolly distance for the entire course. Cache invalidates only
 * when the course, lens scale, or viewport changes, never at beat boundaries. */
internal class SteadyPhysicsCamera {
    private val planner=CinematicFraming.Planner()
    private var cached:PhysicsCourse?=null
    private var key=emptyList<Double>()
    private var distance=9.6
    fun at(course:PhysicsCourse,t:Double,zoom:Float,framing:Float,aspect:Double,radius:Float,
        sample:(Double,FloatArray)->Unit,compact:Boolean=false):CinematicFraming.Pose {
        val k=listOf(zoom.toDouble(),framing.toDouble(),aspect,radius.toDouble(),if(compact) 1.0 else 0.0)
        if(compact) {
            // Blend actual ball with a short tracking window; only the current ball
            // needs to be framed, not the widest excursion in the entire song.
            val p=course.at(t).p
            var x=0.0;var y=0.0;var total=0.0
            for(i in 0..12) {val u=i/12.0;val w=.5-.5*cos(2*PI*u);val q=course.at(t-.12+.32*u).p;x+=q.x*w;y+=q.y*w;total+=w}
            val tx=p.x*.55+x/total*.45
            val ty=p.y*.55+y/total*.45-.28
            val z=FloatArray(3);sample(t,z)
            val nominal=(7.1/(zoom*framing).coerceAtLeast(.15f)).coerceIn(4.6,19.0)
            val bound=CinematicFraming.requiredDistance(p.x-tx,p.y-ty,0.0,radius+.10,aspect)
            return CinematicFraming.Pose(tx,ty,z[2].toDouble(),max(nominal,bound+.15))
        }
        if(cached!==course || k!=key) {
            cached=course;key=k
            val nominal=(9.6/(zoom*framing).coerceAtLeast(.15f)).coerceIn(6.4,22.0)
            var bound=nominal
            val count=ceil((course.last-course.first)/.16).toInt().coerceAtLeast(1)
            for(i in 0..count) {
                val time=course.first+(course.last-course.first)*i/count
                val pose=planner.at(time,zoom,framing,aspect,radius,sample)
                bound=max(bound,pose.distance)
            }
            distance=(bound+.12).coerceAtMost(32.0)
        }
        return planner.at(t,zoom,framing,aspect,radius,sample).copy(distance=distance)
    }
}
