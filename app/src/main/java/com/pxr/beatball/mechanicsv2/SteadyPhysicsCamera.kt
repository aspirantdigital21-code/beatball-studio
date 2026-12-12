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
        sample:(Double,FloatArray)->Unit):CinematicFraming.Pose {
        val k=listOf(zoom.toDouble(),framing.toDouble(),aspect,radius.toDouble())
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
