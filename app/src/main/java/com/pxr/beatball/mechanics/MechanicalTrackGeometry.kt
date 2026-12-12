package com.pxr.beatball.mechanics

import com.pxr.beatball.render3d.PadContact
import com.pxr.beatball.render3d.WallMechanics

/** Draws the actual sampled motion centerline, never a separate decorative curve. */
internal object MechanicalTrackGeometry {
    data class Tube(val from:PadContact.Point,val to:PadContact.Point,val radius:Float,val pipe:Boolean)
    fun tubes(segment:MechanicalCourse.Segment,ballRadius:Float):List<Tube> {
        if(!segment.guide) return emptyList()
        val out=ArrayList<Tube>(segment.steps*2)
        val start=if(segment.pipe) .07f else .025f
        val end=1f-start
        for(i in 0 until segment.steps) {
            val a=segment.trackAt(start+(end-start)*i/segment.steps,ballRadius)
            val b=segment.trackAt(start+(end-start)*(i+1)/segment.steps,ballRadius)
            if(segment.pipe) out.add(Tube(a,b,WallMechanics.PIPE_RADIUS,true))
            else for(z in floatArrayOf(-WallMechanics.RAIL_OFFSET,WallMechanics.RAIL_OFFSET)) {
                out.add(Tube(a.copy(z=a.z+z),b.copy(z=b.z+z),.020f,false))
            }
        }
        return out
    }
}
