package com.pxr.beatball.render3d

import kotlin.math.*

/** Contact-aware authored correction, with exact beat positions and sampled clearance.
 * Only flat, checked pad-to-pad flights are eligible; guide/depth transitions need a separate solver.
 */
internal object ContactRebound {
    data class Velocity(val x:Float,val y:Float) {
        val speed get()=hypot(x,y)
        fun normal(p:PadContact.Pad)=x*p.nx+y*p.ny
        fun tangent(p:PadContact.Pad)=x*p.ny-y*p.nx
    }

    fun velocity(f:PadContact.Flight,dt:Double,end:Boolean):Velocity {
        if(!dt.isFinite() || dt<=0.0) return Velocity(0f,0f)
        val t=dt.toFloat()
        val a=f.c1;val b=f.c2
        return if(a!=null && b!=null) {
            if(end) Velocity(3f*(f.to.x-b.x)/t,3f*(f.to.y-b.y)/t)
            else Velocity(3f*(a.x-f.from.x)/t,3f*(a.y-f.from.y)/t)
        } else Velocity((f.to.x-f.from.x)/t,
            (f.to.y-f.from.y+(if(end) -4f else 4f)*f.height)/t)
    }
    fun eligible(previous:PadContact.Flight,current:PadContact.Flight,inDt:Double,outDt:Double):Boolean =
        previous.checked && current.checked && previous.to==current.from &&
            previous.depth==0f && current.depth==0f &&
            inDt.isFinite() && outDt.isFinite() && inDt>=.04 && outDt>=.04

    fun consistent(incoming:Velocity,outgoing:Velocity,pad:PadContact.Pad):Boolean {
        val before=incoming.normal(pad);val after=outgoing.normal(pad)
        if(before>=-.05f || after<=.05f) return false
        return after/-before in .15f..1.0f &&
            abs(incoming.tangent(pad)-outgoing.tangent(pad))<=max(.10f,incoming.speed*.08f)
    }

    fun correct(previous:PadContact.Flight,current:PadContact.Flight,inDt:Double,outDt:Double,
                source:PadContact.Pad,obstacles:List<PadContact.Pad>,
                extra:MountClearance.Nearby?):PadContact.Flight? {
        if(!eligible(previous,current,inDt,outDt)) return null
        val incoming=velocity(previous,inDt,true)
        val departure=velocity(current,outDt,false)
        val arrival=velocity(current,outDt,true)
        if(consistent(incoming,departure,source)) return null
        val normal=incoming.normal(source)
        if(normal>=-.05f) return null
        val t=outDt.toFloat()
        val limit=max(WallBounceTiming.peakSpeed(current,outDt)*1.05f,incoming.speed)
        var best:PadContact.Flight?=null
        var bestCost=Float.POSITIVE_INFINITY
        val desired=(departure.normal(source)/-normal).coerceIn(.25f,.90f)
        for(e in floatArrayOf(desired,.35f,.55f,.75f,.90f)) {
            // A passive impact reverses the normal component with restitution and keeps
            // tangential velocity, instead of assigning an unrelated velocity at the next beat.
            val impulse=-(1f+e)*normal
            val vx=incoming.x+impulse*source.nx
            val vy=incoming.y+impulse*source.ny
            if(!consistent(incoming,Velocity(vx,vy),source)) continue
            val a=PadContact.Point(current.from.x+vx*t/3f,current.from.y+vy*t/3f)
            val b=PadContact.Point(current.to.x-arrival.x*t/3f,current.to.y-arrival.y*t/3f)
            val minX=min(current.from.x,current.to.x)-1f
            val maxX=max(current.from.x,current.to.x)+1f
            val minY=min(current.from.y,current.to.y)-1.5f
            val maxY=max(current.from.y,current.to.y)+1.5f
            if(a.x !in minX..maxX || b.x !in minX..maxX || a.y !in minY..maxY || b.y !in minY..maxY) continue
            val cost=hypot(vx-departure.x,vy-departure.y)
            if(cost>=bestCost) continue
            val f=PadContact.Flight(current.from,current.to,current.height,c1=a,c2=b)
            if(WallBounceTiming.peakSpeed(f,outDt)>limit) continue
            if(PadContact.minClearance(f,obstacles,null,extra)<-.002f) continue
            best=f.copy(checked=true);bestCost=cost
        }
        return best
    }
}
