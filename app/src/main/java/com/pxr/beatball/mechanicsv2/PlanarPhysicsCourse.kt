package com.pxr.beatball.mechanicsv2

import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.audio.MusicKind
import kotlin.math.*

/** Floor-local coordinates: x/y along the floor, z is elevation above the pad
 * contact plane. Independent from the falling-wall solver. */
internal class PlanarPhysicsCourse private constructor(
    val pads:List<Pad>,val transfers:List<Transfer>,val radius:Double,val sourceNotes:Int,val duration:Double
) {
    data class Pad(val time:Double,val x:Double,val y:Double,val strength:Double,val kind:MusicKind)
    enum class Mode { HOP, ROLL, HOLD_HOP }
    data class Transfer(val a:Pad,val b:Pad,val mode:Mode,val launch:Double)
    data class Pose(val x:Double,val y:Double,val lift:Double,val spinX:Double,val spinY:Double)
    fun index(t:Double):Int {
        val i=pads.binarySearchBy(t){it.time}
        return if(i>=0)i else -i-2
    }
    fun at(t:Double):Pose {
        val i=index(t)
        if(i<0) {
            val a=pads.first()
            val remaining=(a.time-t).coerceIn(0.0,.45)
            val elapsed=.45-remaining
            return Pose(a.x,a.y,4.9*(.45*.45-elapsed*elapsed),-a.y/radius,a.x/radius)
        }
        if(i>=transfers.size) {
            val a=pads.last()
            return Pose(a.x,a.y,0.0,-a.y/radius,a.x/radius)
        }
        val tr=transfers[i];val a=tr.a;val b=tr.b
        val dt=b.time-tr.launch
        val elapsed=(t-tr.launch).coerceIn(0.0,dt)
        val u=elapsed/dt
        val travel=if(tr.mode==Mode.ROLL) u*u*(3-2*u) else u
        val x=a.x+(b.x-a.x)*travel;val y=a.y+(b.y-a.y)*travel
        val lift=if(tr.mode==Mode.ROLL)0.0 else 4.9*elapsed*(dt-elapsed)
        return Pose(x,y,lift,-y/radius,x/radius)
    }
    fun status():String="Planar Physics V2 • ${pads.size}/$sourceNotes music contacts • ${transfers.count{it.mode==Mode.ROLL}} rolling • ${transfers.count{it.mode==Mode.HOLD_HOP}} holds"
    companion object {
        fun build(tl:Timeline,radius:Double,options:PhysicsOptions):PlanarPhysicsCourse? {
            if(!options.enabled || radius<=0)return null
            val map=tl.music
            if(options.musicFirst && map==null)return null
            val music=if(options.musicFirst)map?.let { m -> m.select(options.musicMode,options.noteSensitivity).filter{n->m.silence.none{n.time>it.start+.04 && n.time<it.end-.04}} } else null
            val times=music?.map{it.time}?.toDoubleArray()?:tl.beats
            val weights=music?.map{it.strength}?.toDoubleArray()?:DoubleArray(times.size){tl.impactAt(it)}
            if(times.size<2)return null
            // Use only exact selected musical contacts; never invent a beat in a silent span.
            val anchors=MusicContactClock.contacts(times,weights,radius,true).filter{it.beat>=0}
            if(anchors.size<2)return null
            val pads=ArrayList<Pad>();val transfers=ArrayList<Transfer>()
            val sign=if(tl.seed and 1L==0L)1 else -1
            val path=tl.pathStyle.name
            var y=0.0
            for((i,e) in anchors.withIndex()){
                val prev=pads.lastOrNull()
                val gap=if(prev==null)0.0 else e.t-prev.time
                val kind=music?.get(e.beat)?.kind?:MusicKind.ATTACK
                val pause=prev!=null && (gap>.9 || map?.silence?.any{it.start<e.t-.18 && it.end>prev.time+.12}==true)
                val launch=if(prev==null)e.t else if(pause)max(prev.time,e.t-.55) else prev.time
                val span=e.t-launch
                if(prev!=null)y-=max(.75,span*2.0)
                val x=sign*when {
                    path.contains("STRAIGHT") -> 0.0
                    path.contains("WAVE") || path.contains("SNAKE") -> 1.15*sin(i*.65)
                    path.contains("ZIG") || path.contains("PINBALL") -> if(i%2==0)-.65 else .65
                    else -> .85*sin(i*.88)
                }
                val p=Pad(e.t,x,y,weights.getOrElse(e.beat){1.0},kind)
                if(prev!=null){
                    val rolling=!pause && options.rails && gap>=.38 &&
                        (kind==MusicKind.MELODY || map?.frameAt((prev.time+e.t)/2)?.tonal?.let{it>.30}==true) && i%3==0
                    val mode=when {pause->Mode.HOLD_HOP;rolling->Mode.ROLL;else->Mode.HOP}
                    transfers.add(Transfer(prev,p,mode,launch))
                }
                pads.add(p)
            }
            return PlanarPhysicsCourse(pads,transfers,radius,times.size,map?.duration?:times.last())
        }
    }
}
