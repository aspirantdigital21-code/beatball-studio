package com.pxr.beatball.mechanicsv2

import kotlin.math.*

/** Render descriptors are derived exclusively from the independent physical course.
 * The Filament host supplies shared meshes/materials, never legacy pad positions.
 */
internal object MechanicalRendererBridge {
    data class Wire(val a:V2,val b:V2,val z:Float)
    data class Frame(val pads:List<ContactPad>,val wires:List<Wire>,val pins:List<V2>)
    fun frame(course:PhysicsCourse,t:Double,cx:Double,cy:Double):Frame {
        val pads=course.pads.asSequence()
            .filter{abs(it.center.x-cx)<7 && abs(it.center.y-cy)<10}
            .sortedBy{abs(it.time-t)}.take(26).toList()
        val rails=course.rails.asSequence()
            .filter{val mid=it.at((it.start+it.end)*.5).p;abs(mid.x-cx)<7 && abs(mid.y-cy)<11}
            .sortedBy{if(t in it.start..it.end) 0.0 else min(abs(t-it.start),abs(t-it.end))}
            .take(2).toList()
        val wires=ArrayList<Wire>();val pins=ArrayList<V2>()
        for(r in rails) {
            val n=14
            for(i in 0 until n) {
                val a=r.wire(r.start+(r.end-r.start)*i/n,course.radius,.105)
                val b=r.wire(r.start+(r.end-r.start)*(i+1)/n,course.radius,.105)
                wires.add(Wire(a,b,-.105f));wires.add(Wire(a,b,.105f))
                if(i%4==0) {
                    pins.add(a)
                    // Transverse bar is behind the rolling sphere and joins the two wires.
                }
            }
        }
        return Frame(pads,wires,pins)
    }
}
