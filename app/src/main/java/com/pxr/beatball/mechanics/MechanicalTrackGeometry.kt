package com.pxr.beatball.mechanics

import com.pxr.beatball.render3d.PadContact
import com.pxr.beatball.render3d.WallMechanics

/** Draws the actual sampled motion centerline, never a separate decorative curve. */
internal object MechanicalTrackGeometry {
    data class Tube(val from:PadContact.Point,val to:PadContact.Point,val radius:Float,val pipe:Boolean)
    fun tubes(segment:MechanicalCourse.Segment,ballRadius:Float,phase:Float=0f):List<Tube> {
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
        if(segment.kind==Mechanism.CONVEYOR) {
            // Traveling transverse slats make the powered track direction visible.
            val shift=phase.coerceIn(0f,1f)
            for(i in 0 until 8) {
                val u=.07f+.86f*((i+shift*8f)%8f)/8f
                val rail=segment.trackAt(u,ballRadius)
                val marble=segment.at(u)
                val dx=rail.x-marble.x;val dy=rail.y-marble.y
                val length=kotlin.math.hypot(dx,dy).coerceAtLeast(.001f)
                val offset=(ballRadius+.032f)/length
                val p=rail.copy(x=marble.x+dx*offset,y=marble.y+dy*offset)
                out.add(Tube(p.copy(z=p.z-.14f),p.copy(z=p.z+.14f),.028f,false))
            }
        }
        return out
    }
}
