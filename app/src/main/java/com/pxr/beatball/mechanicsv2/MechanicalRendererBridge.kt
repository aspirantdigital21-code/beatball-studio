package com.pxr.beatball.mechanicsv2

import kotlin.math.*

/** Render descriptors are derived exclusively from the independent physical course.
 * The Filament host supplies shared meshes/materials, never legacy pad positions.
 */
internal object MechanicalRendererBridge {
    data class Wire(val a:V2,val b:V2,val z:Float,val radius:Float=.020f,val endZ:Float=z)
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
        val carriers=course.carriers.asSequence()
            .filter { abs(it.pivot.x-cx)<8 && abs(it.pivot.y-cy)<11 }
            .sortedBy { if(t in it.start..it.end) 0.0 else min(abs(t-it.start),abs(t-it.end)) }
            .take(2).toList()
        // Current moving mechanism has priority over distant static rail segments.
        for(carrier in carriers) {
            if(rails.any{it is LoopRail && t in it.start..it.end} && t !in carrier.start..carrier.end) continue
            if(course.linear.any {t in it.start..it.end} && t !in carrier.start..carrier.end) continue
            if(t !in carrier.start-.4..carrier.end+.4 && wires.isNotEmpty()) continue
            val bars=carrier.geometry(t)
            if(wires.size+bars.size>64 || pins.size>=36) break
            for(b in bars) wires.add(Wire(b.a,b.b,b.z.toFloat(),b.radius.toFloat(),b.endZ.toFloat()))
            pins.add(carrier.pivot)
        }
        val machines=course.linear.asSequence()
            .filter { abs(it.pivot.x-cx)<8 && abs(it.pivot.y-cy)<11 }
            .sortedBy { if(t in it.start..it.end) 0.0 else min(abs(t-it.start),abs(t-it.end)) }
            .take(2).toList()
        for(machine in machines) {
            if(rails.any{it is LoopRail && t in it.start..it.end} && t !in machine.start..machine.end) continue
            val bars=machine.geometry(t)
            if(wires.size+bars.size>64 || pins.size>=36) break
            for(b in bars) wires.add(Wire(b.a,b.b,b.z.toFloat(),b.radius.toFloat(),b.endZ.toFloat()))
            pins.add(machine.pivot)
        }
        for(r in rails) {
            val n=if(r is LoopRail) 28 else 14
            if(wires.size+2*n>64 || pins.size+(n+3)/4>36) continue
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
        if(course.advanced) for(pad in pads.filter{it.kind==ElementKind.SPRING}.sortedBy{abs(it.time-t)}) {
            if(wires.size+1>64 || pins.size>=36) break
            val base=pad.pivot;val moving=pad.centerAt(t)
            val tangent=V2(pad.normal.y,-pad.normal.x)
            val axis=moving-base
            pins.add(base)
            // Fixed cylinder plus moving plunger. A small coil is drawn only with spare rail capacity.
            wires.add(Wire(base,moving,-.08f,.045f))
            if(wires.size+6<=64) {
                var prev=base+axis*.10
                for(k in 1..6) {
                    val next=base+axis*(.10+.72*k/6)+tangent*(if(k==6) 0.0 else if(k%2==0) -.066 else .066)
                    wires.add(Wire(prev,next,-.08f,.023f));prev=next
                }
            }
        }
        return Frame(pads,wires,pins)
    }
}
