package com.pxr.beatball.mechanicsv2

import kotlin.math.*

internal data class PhysicsOptions(val enabled:Boolean=false,val rails:Boolean=true,val hinges:Boolean=true)

internal class PhysicsCourse(
    val travels:List<Travel>,val pads:List<ContactPad>,val rails:List<CurvedRail>,
    val radius:Double,val sourceBeats:Int,val scoredContacts:Int
) {
    val first get()=travels.first().start
    val last get()=travels.last().end
    private val starts=travels.map{it.start}.toDoubleArray()
    private val spins=DoubleArray(travels.size+1)
    init {
        for(i in travels.indices) {
            val s=travels[i]
            val a=s.at(s.start);val b=s.at(s.end)
            var dist=0.0;var prev=a.p
            for(k in 1..32) {val p=s.at(s.start+(s.end-s.start)*k/32).p;dist+=(p-prev).length;prev=p}
            spins[i+1]=spins[i]+(if(b.p.x>=a.p.x) -1 else 1)*dist/radius*180/PI
        }
    }
    private fun index(t:Double):Int {
        val k=starts.binarySearch(t)
        return (if(k>=0) k else -k-2).coerceIn(0,travels.lastIndex)
    }
    fun at(t:Double):BallState {
        val s=travels[index(t)]
        if(t>last) return PhysicsIntegrator.flight(s.at(last),(t-last).coerceAtMost(.9))
        return s.at(t)
    }
    fun spin(t:Double):Float {
        val i=index(t);val s=travels[i]
        val u=((t-s.start)/(s.end-s.start)).coerceIn(0.0,1.0)
        return (spins[i]+(spins[i+1]-spins[i])*u).rem(360.0).toFloat()
    }
    fun status()="${pads.size} physical contacts • ${pads.count{it.kind==ElementKind.HINGE_PAD}} hinges • ${rails.size} curved rails • ${scoredContacts}/${sourceBeats} music beats used"
}

/** Plans surfaces from ballistic motion, NOT a flight spline from legacy pad positions.
 * Dense notes are grouped into a physically viable impact cadence; audio is untouched.
 */
internal object MechanicalCourseBuilder {
    private data class Event(val t:Double,val beat:Int)
    private fun events(beats:DoubleArray):List<Event> {
        val out=ArrayList<Event>()
        for(i in beats.indices) {
            val t=beats[i]
            if(!t.isFinite()) continue
            if(out.isEmpty()) {out.add(Event(t,i));continue}
            val dt=t-out.last().t
            if(dt<.43) continue
            val start=out.last().t
            val n=ceil(dt/.88).toInt().coerceAtLeast(1)
            for(k in 1 until n) out.add(Event(start+dt*k/n,-1))
            out.add(Event(t,i))
        }
        return out
    }
    private fun clear(travel:Travel,pads:List<ContactPad>):Boolean {
        for(k in 0..96) {
            val t=travel.start+(travel.end-travel.start)*k/96
            val p=travel.at(t).p
            if(pads.any{it.clearance(p,t)<-.0015}) return false
        }
        return true
    }
    private fun separated(pad:ContactPad,others:List<ContactPad>):Boolean =
        others.none{(it.center-pad.center).length<.78}

    fun build(beats:DoubleArray,radius:Double,seed:Long,options:PhysicsOptions):PhysicsCourse? {
        if(!options.enabled || beats.size<2 || radius<=0) return null
        val events=events(beats)
        if(events.size<2) return null
        val travels=ArrayList<Travel>();val pads=ArrayList<ContactPad>();val rails=ArrayList<CurvedRail>()
        val first=events.first().t
        val dir=if(seed and 1L==0L) 1.0 else -1.0
        val initial=BallState(V2(-dir*.65,0.0),V2(dir*2.7,-6.8))
        val introDt=.38
        val introStart=PhysicsIntegrator.flight(initial,-introDt)
        travels.add(GravityFlight(first-introDt,first,introStart))
        var incoming=initial
        var railExit=false
        var sinceRail=0
        for(i in events.indices) {
            val e=events[i]
            val dt=if(i<events.lastIndex) events[i+1].t-e.t else .48
            val end=e.t+dt
            val nearby=pads.takeLast(10)
            if(railExit) {
                val f=GravityFlight(e.t,end,incoming)
                if(!clear(f,nearby)) return null
                travels.add(f);incoming=f.at(end);railExit=false;sinceRail++
                continue
            }
            // A rail is a real guide rather than a bounce. Its exit velocity is used unchanged.
            if(options.rails && i<events.lastIndex-1 && sinceRail>=3 &&
                (abs(incoming.p.x)<1.4 || incoming.p.x*incoming.v.x<0)) {
                val r=CurvedRail.create(e.t,end,incoming)
                if(r!=null && clear(r,nearby) && abs(r.at(end).p.x)<5.0) {
                    val next=GravityFlight(end,events[i+2].t,r.at(end))
                    if(clear(next,nearby) && abs(next.at(next.end).p.x)<6.5) {
                        travels.add(r);rails.add(r);incoming=r.at(end);railExit=true;sinceRail=0
                        continue
                    }
                }
            }
            val aim=if(abs(incoming.p.x)>1.55) -sign(incoming.p.x)
                else if((i+Math.floorMod(seed,3L).toInt())%4==1) sign(incoming.v.x) else -sign(incoming.v.x)
            var best:Pair<ContactPad,GravityFlight>?=null
            var cost=Double.POSITIVE_INFINITY
            for(side in doubleArrayOf(aim,-aim)) for(vx in doubleArrayOf(2.4,2.0,2.8,1.6,3.2,3.7,1.25)) {
                for(vy in doubleArrayOf(.75,1.15,.4,1.5,1.9,2.25)) {
                    if(vy>PhysicsIntegrator.G*dt*.29) continue
                    val impact=SurfaceContactSolver.solve(incoming.v,V2(side*vx,vy)) ?: continue
                    val f=GravityFlight(e.t,end,BallState(incoming.p,impact.out))
                    val next=f.at(end)
                    if(next.p.y>incoming.p.y-.35 || (next.p-incoming.p).length<.80 || next.v.y>=-1.0) continue
                    val kind=if(options.hinges && i%3==1) ElementKind.HINGE_PAD else ElementKind.ANGLED_PAD
                    val base=ContactPad(e.t,incoming.p,impact.normal,radius,kind,e.beat)
                    if(!separated(base,nearby) || !clear(travels.last(),listOf(base)) || !clear(f,nearby+base)) continue
                    var pad=base.copy(kind=ElementKind.ANGLED_PAD)
                    if(kind==ElementKind.HINGE_PAD) {
                        for(amp in doubleArrayOf(.62,.40,.24)) {
                            val h=base.copy(hingeAmplitude=-side*amp)
                            if(clear(f,listOf(h))) {pad=h;break}
                        }
                    }
                    val c=abs(next.p.x)*.25+abs(vx-2.4)*.18+abs(vy-1.15)*.12+
                        (if(side!=aim) 2.0 else 0.0)+abs(impact.normal.x)*.15
                    if(c<cost) {cost=c;best=pad to f}
                }
            }
            // Never silently replace an impossible physical course with an authored spline.
            val (pad,f)=best ?: return null
            pads.add(pad);travels.add(f);incoming=f.at(end);sinceRail++
        }
        if(pads.isEmpty()) return null
        return PhysicsCourse(travels,pads,rails,radius,beats.size,pads.count{it.beat>=0}+rails.count{r->events.any{it.beat>=0 && abs(it.t-r.start)<1e-7}})
    }
}
