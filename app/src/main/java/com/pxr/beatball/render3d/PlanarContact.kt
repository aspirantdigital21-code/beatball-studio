package com.pxr.beatball.render3d

import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.theme.styles.PadShape
import kotlin.math.*

/** Planar bounce mode uses +Z as lift, with every pad face on a common contact plane. */
internal object PlanarContact {
    fun frontHeight(shape: PadShape): Float = when(shape) {
        PadShape.PIANO_BAR -> .38f*.92f
        PadShape.DRUM_DISC,PadShape.PLATE -> .12f*.5f
        PadShape.NEON_CYLINDER -> .52f*.5f
        PadShape.BOOMWHACKER,PadShape.TUBE -> .22f*.72f
        PadShape.MECHANICAL -> .13f*1.05f
        PadShape.ROUNDED,PadShape.PILL -> .38f*.16f
        PadShape.PETAL -> .13f*.16f
        PadShape.HEXAGON,PadShape.ROCK -> .16f*.5f
    }

    // XY in timeline units; Z is lift in world units. No guide curves or timestamp stretching.
    fun at(tl: Timeline,t: Double,out: Timeline.Position) {
        val beats=tl.beats
        if(beats.isEmpty()) { out.x=0.0;out.y=0.0;out.z=0.0;return }
        val i=tl.beatIndex(t)
        if(i<0) {
            out.x=tl.pads[0].x;out.y=tl.pads[0].y
            val u=((t-beats.first()+.45)/.45).coerceIn(0.0,1.0)
            out.z=2.1*(1-u*u)
        } else if(i>=beats.lastIndex) {
            out.x=tl.pads.last().x;out.y=tl.pads.last().y;out.z=0.0
        } else {
            val dt=beats[i+1]-beats[i]
            val u=((t-beats[i])/dt).coerceIn(0.0,1.0)
            val a=tl.pads[i];val b=tl.pads[i+1]
            out.x=a.x+(b.x-a.x)*u;out.y=a.y+(b.y-a.y)*u
            out.z=4.0*u*(1-u)*min(1.5,32.0*dt*dt/8.0)
        }
    }
}
