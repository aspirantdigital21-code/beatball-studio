package com.pxr.beatball.render3d

import com.pxr.beatball.engine.Timeline
import kotlin.math.*

/**
 * Presentation-only flight timing for the wall stage.
 * Never changes pad anchors, song tempo, beat times, mesh sizes or path styles.
 */
internal object WallFlight3D {
    private const val LIFT_SCALE = .72
    fun at(timeline:Timeline,time:Double,out:Timeline.Position):Timeline.Position {
        val i=timeline.beatIndex(time)
        if(i<0 || i>=timeline.beats.lastIndex || timeline.hasRailAfter(i)){
            timeline.ballAt(time,out)
            if(i<0)out.z*=.42
            return out
        }
        val dt=timeline.beats[i+1]-timeline.beats[i]
        val u=((time-timeline.beats[i])/dt).coerceIn(0.0,1.0)
        val a=timeline.pads[i];val b=timeline.pads[i+1]
        // Use the full musical interval; no dwell or smoothstep speed surge.
        out.x=a.x+(b.x-a.x)*u
        out.y=a.y+(b.y-a.y)*u
        val direction=WallTrack3D.direction(timeline.pads.first().y,timeline.pads.last().y)
        val descent=(b.y-a.y)*direction/LIFT_SCALE
        if(descent>0.0){
            // Early recoil arc: starts upward, then progressively settles into a
            // near-constant fall. Unlike a symmetric parabola, its lift derivative
            // is zero at arrival, so it doesn't add a last-frame downward surge.
            val amplitude=max(descent*1.55,min(90.0,dt*100.0))
            out.z=amplitude*u*(1-u)*(1-u)
        }else{
            val height=min(80.0,dt*75.0)
            out.z=4*height*u*(1-u)
        }
        return out
    }
}
