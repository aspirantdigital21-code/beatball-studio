package com.pxr.beatball.mechanicsv2

import com.pxr.beatball.render3d.CinematicFraming
import kotlin.math.*

/** The user owns dolly distance. Only the target follows the marble; no auto-fit
 * or per-mechanism lens changes. Deterministic for seeks and video export. */
internal object ManualPhysicsCamera {
    fun at(course:PhysicsCourse,t:Double,zoom:Float,z:Double):CinematicFraming.Pose {
        var x=0.0;var y=0.0;var total=0.0
        for(i in 1..12) {
            val u=i/13.0;val w=.5-.5*cos(2*PI*u)
            val p=course.at(t-.17+.30*u).p
            x+=p.x*w;y+=p.y*w;total+=w
        }
        return CinematicFraming.Pose(x/total,y/total-.12,z,7.1/zoom.coerceIn(.5f,3f))
    }
}
