package com.pxr.beatball.mechanicsv2

import kotlin.math.*

/** Stable world-space object IDs and conservative swept bounds. Visibility depends
 * on the camera region, never the active beat or current mechanism priority. */
internal class PersistentHardware(course:PhysicsCourse) {
    data class Piece(val id:String,val wire:MechanicalRendererBridge.Wire?=null,val pin:V2?=null)
    private data class Group(val minX:Double,val maxX:Double,val minY:Double,val maxY:Double,
                             val pieces:(Double)->List<Piece>)
    private val groups=ArrayList<Group>()
    private fun group(points:List<V2>,margin:Double,pieces:(Double)->List<Piece>) {
        if(points.isEmpty()) return
        groups.add(Group(points.minOf{it.x}-margin,points.maxOf{it.x}+margin,
            points.minOf{it.y}-margin,points.maxOf{it.y}+margin,pieces))
    }
    init {
        for((index,r) in course.rails.withIndex()) {
            val id="rail:$index";val n=if(r is LoopRail) 36 else 18
            val pieces=ArrayList<Piece>();val points=ArrayList<V2>()
            for(i in 0 until n) {
                val a=r.wire(r.start+(r.end-r.start)*i/n,course.radius,.105)
                val b=r.wire(r.start+(r.end-r.start)*(i+1)/n,course.radius,.105)
                points.add(a);points.add(b)
                for(side in 0..1) {
                    val z=if(side==0) -.105f else .105f
                    pieces.add(Piece("$id:wire:$i:$side",MechanicalRendererBridge.Wire(a,b,z)))
                }
                if(i%4==0) pieces.add(Piece("$id:pin:$i",pin=a))
            }
            group(points,.5){pieces}
        }
        for((i,r) in course.carriers.withIndex()) {
            val id="rotary:$i"
            group(listOf(r.pivot),r.armRadius+1.0){ t->
                r.geometry(t).mapIndexed{k,b->Piece("$id:bar:$k",MechanicalRendererBridge.Wire(b.a,b.b,b.z.toFloat(),b.radius.toFloat(),b.endZ.toFloat()))}+
                    Piece("$id:pin",pin=r.pivot)
            }
        }
        for((i,m) in course.linear.withIndex()) {
            val id="linear:$i"
            group(listOf(m.entry.p,m.stopped,m.dock,m.release,m.pivot),1.0){t->
                m.geometry(t).mapIndexed{k,b->Piece("$id:bar:$k",MechanicalRendererBridge.Wire(b.a,b.b,b.z.toFloat(),b.radius.toFloat(),b.endZ.toFloat()))}+
                    Piece("$id:pin",pin=m.pivot)
            }
        }
        for((i,p) in course.pads.withIndex()) if(p.kind==ElementKind.SPRING) {
            val id="spring:$i"
            group(listOf(p.center,p.pivot),.7){t->
                val moving=p.centerAt(t);val base=p.pivot;val axis=moving-base
                val tangent=V2(p.normal.y,-p.normal.x)
                val result=ArrayList<Piece>()
                result.add(Piece("$id:pin",pin=base))
                result.add(Piece("$id:piston",MechanicalRendererBridge.Wire(base,moving,-.08f,.045f)))
                var prev=base+axis*.10
                for(k in 1..6) {
                    val next=base+axis*(.10+.72*k/6)+tangent*(if(k==6) 0.0 else if(k%2==0) -.066 else .066)
                    result.add(Piece("$id:coil:$k",MechanicalRendererBridge.Wire(prev,next,-.08f,.023f)))
                    prev=next
                }
                result
            }
        }
    }
    fun visible(t:Double,cx:Double,cy:Double,distance:Double):List<Piece> {
        // Generous margins account for perspective, oblique camera and preloading.
        val x=max(8.0,distance*.65+4.0);val y=max(10.0,distance*.75+4.0)
        return groups.asSequence().filter{it.maxX>=cx-x && it.minX<=cx+x && it.maxY>=cy-y && it.minY<=cy+y}
            .flatMap{it.pieces(t).asSequence()}.toList()
    }
}
