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
        return after/-before in .15f.. .98f && outgoing.speed<=incoming.speed+.001f &&
            abs(incoming.tangent(pad)-outgoing.tangent(pad))<=.002f
    }

    data class Pass(val candidates:Int,val corrected:Int,val unresolved:Int)
    /** Production wall-layout pass, shared with pure JVM regression fixtures.
     * A correction cannot alter musical times, endpoints, or the next arrival. */
    fun correctCourse(flights:Array<PadContact.Flight>,beats:DoubleArray,
        isGuide:(Int)->Boolean, pad:(Int)->PadContact.Pad?, obstacles:(Int)->List<PadContact.Pad>,
        extra:(Int)->MountClearance.Nearby?, priorGuide:(Int)->WallMechanics.Guide?,
        onCorrected:(Int)->Unit={}):Pass {
        require(beats.size==flights.size+1)
        var candidates=0;var corrected=0;var unresolved=0
        for(i in 1 until flights.size){
            if(isGuide(i-1)||isGuide(i))continue
            val p=pad(i)?:continue
            if(pad(i+1)==null)continue
            val before=flights[i-1];val after=flights[i]
            val a=beats[i]-beats[i-1];val b=beats[i+1]-beats[i]
            if(!eligible(before,after,a,b)){unresolved++;continue}
            if(consistent(velocity(before,a,true),velocity(after,b,false),p))continue
            candidates++
            val f=correct(before,after,a,b,p,obstacles(i),extra(i),priorGuide(i))
            if(f==null)unresolved++ else {flights[i]=f;corrected++;onCorrected(i)}
        }
        return Pass(candidates,corrected,unresolved)
    }

    data class Joint(val positionError:Float,val velocityError:Float) {
        val continuous get()=positionError<=.002f && velocityError<=.05f
    }
    fun joint(left:RealisticMotion.GuideTravel,right:RealisticMotion.GuideTravel):Joint {
        val a=left.exitVelocity;val b=right.entryVelocity
        return Joint(left.at(1f).distance(right.at(0f)),hypot(a.x-b.x,a.y-b.y))
    }
    /** Reprofile only the shared derivative, retaining the outer derivatives.
     * A sharp bend is not a continuous unpowered joint; never pretend it is. */
    fun joinGuides(left:RealisticMotion.GuideTravel,right:RealisticMotion.GuideTravel):Pair<RealisticMotion.GuideTravel,RealisticMotion.GuideTravel>? {
        val before=joint(left,right)
        if(before.continuous)return if(left.peakSpeed()<=20f && right.peakSpeed()<=20f) left to right else null
        if(before.positionError>.002f)return null
        val a=left.exitVelocity;val b=right.entryVelocity
        val sa=hypot(a.x,a.y);val sb=hypot(b.x,b.y)
        if(sa<.05f || sb<.05f)return null
        val speed=min(sa,sb)
        val av=RealisticMotion.Velocity(a.x/sa*speed,a.y/sa*speed)
        val bv=RealisticMotion.Velocity(b.x/sb*speed,b.y/sb*speed)
        if(hypot(av.x-bv.x,av.y-bv.y)>.035f)return null
        val l=left.withBoundary(left.entryVelocity,av)
        val r=right.withBoundary(bv,right.exitVelocity)
        if(!l.boundaryMatched || !r.boundaryMatched || !joint(l,r).continuous || l.peakSpeed()>20f || r.peakSpeed()>20f)return null
        return l to r
    }

    /** Match a continuous guide joint without modifying the opposite derivative.
     * Authored cubic fallback, not a constant-gravity flight. */
    fun matchBoundary(f:PadContact.Flight,dt:Double,desired:Velocity,atEnd:Boolean,
        pads:List<PadContact.Pad>,priorGuide:WallMechanics.Guide?,extra:MountClearance.Nearby?):PadContact.Flight? {
        if(!f.checked || f.depth!=0f || dt<.04 || !dt.isFinite() || desired.speed>20f)return null
        val a=if(atEnd)velocity(f,dt,false) else desired
        val b=if(atEnd)desired else velocity(f,dt,true)
        val k=dt.toFloat()/3f
        val result=f.copy(c1=PadContact.Point(f.from.x+a.x*k,f.from.y+a.y*k),
            c2=PadContact.Point(f.to.x-b.x*k,f.to.y-b.y*k))
        if(WallBounceTiming.peakSpeed(result,dt)>20f || PadContact.minClearance(result,pads,priorGuide,extra)<-.002f)return null
        return result
    }

    fun correct(previous:PadContact.Flight,current:PadContact.Flight,inDt:Double,outDt:Double,
                source:PadContact.Pad,obstacles:List<PadContact.Pad>,
                extra:MountClearance.Nearby?, priorGuide:WallMechanics.Guide?=null):PadContact.Flight? {
        if(!eligible(previous,current,inDt,outDt)) return null
        val incoming=velocity(previous,inDt,true)
        val departure=velocity(current,outDt,false)
        val arrival=velocity(current,outDt,true)
        if(consistent(incoming,departure,source)) return null
        val normal=incoming.normal(source)
        if(normal>=-.05f) return null
        val t=outDt.toFloat()
        val limit=min(20f,max(WallBounceTiming.peakSpeed(current,outDt)*1.05f,incoming.speed))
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
            if(PadContact.minClearance(f,obstacles,priorGuide,extra)<-.002f) continue
            best=f.copy(checked=true);bestCost=cost
        }
        return best
    }
}
