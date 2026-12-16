package com.pxr.beatball.mechanicsv2

import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.engine.GenerativePaths
import com.pxr.beatball.audio.MusicKind
import com.pxr.beatball.audio.PianoContactPlan
import kotlin.math.*

/** Floor-local coordinates: x/y along the floor, z elevation above the pad
 * contact plane. Powered transfers carry the ball on the same sampled head
 * that is rendered; free flight is ballistic, not a wall rotation. */
internal class PlanarPhysicsCourse private constructor(
    val pads:List<Pad>,val transfers:List<Transfer>,val radius:Double,val sourceNotes:Int,val duration:Double,val adaptive:Boolean=false,val piano:Boolean=false
) {
    data class Pad(val time:Double,val x:Double,val y:Double,val strength:Double,val kind:MusicKind)
    enum class Mode { HOP, ROLL, HOLD_HOP, HINGE, ROTARY, ELEVATOR, CONVEYOR, WHEEL, CURVED_ROLL }
    data class Transfer(val a:Pad,val b:Pad,val mode:Mode,val launch:Double,val bend:Double=.12,val entryAngle:Double?=null,val exitAngle:Double?=null,val entrySpeed:Double=0.0,val exitSpeed:Double=0.0) {
        val length get()=hypot(b.x-a.x,b.y-a.y)
        val powered get()=mode in setOf(Mode.HINGE,Mode.ROTARY,Mode.ELEVATOR,Mode.CONVEYOR,Mode.WHEEL)
        // A long musical interval is a hold plus a finite ballistic flight, not a
        // many-metre leap. The score contact time remains exactly b.time.
        val flightLaunch get()=if(mode==Mode.HOP || mode==Mode.HOLD_HOP)max(launch,b.time-.85) else launch
        fun progress(t:Double)=((t-flightLaunch)/(b.time-flightLaunch)).coerceIn(0.0,1.0)
        fun curveAt(q:Double):Point {
            val dx=b.x-a.x;val dy=b.y-a.y
            val side=bend*sin(PI*q).pow(2)
            if(entryAngle==null && exitAngle==null)return Point(a.x+dx*q-dy/length*side,a.y+dy*q+dx/length*side,0.0)
            val angle=atan2(dy,dx)
            val h10=q*(1-q)*(1-q);val h11=q*q*(q-1)
            val h01=q*q*(3-2*q)
            val start=entryAngle?:angle;val end=exitAngle?:angle
            return Point(a.x+dx*h01+length*(h10*cos(start)+h11*cos(end))-dy/length*side,
                a.y+dy*h01+length*(h10*sin(start)+h11*sin(end))+dx/length*side,0.0)
        }
        fun center(t:Double):Point {
            val u=progress(t)
            val q=u*u*(3-2*u)
            val dx=b.x-a.x;val dy=b.y-a.y
            val midX=(a.x+b.x)*.5;val midY=(a.y+b.y)*.5
            val half=length*.5
            val dt=b.time-flightLaunch
            return when(mode){
                Mode.HINGE -> {
                    // Horizontal hinged swing arm about a fixed floor pivot.
                    val angle=(q-.5)*PI/3
                    val d=length*sin(angle);val side=length*(cos(angle)-cos(PI/6))
                    Point(midX+dx/length*d-dy/length*side,midY+dy/length*d+dx/length*side,0.0)
                }
                Mode.ROTARY -> {
                    // Raised half-turn wheel in the vertical travel plane.
                    val angle=PI*q
                    Point(midX-dx*.5*cos(angle),midY-dy*.5*cos(angle),half*sin(angle))
                }
                Mode.WHEEL -> {
                    // Floor-parallel wheel: one full turn plus a half turn,
                    // with a raised retaining cup during its circuit.
                    val angle=3*PI*q
                    val ramp=sin(PI*q).pow(2)
                    Point(midX-dx*.5*cos(angle)-dy*.5*sin(angle),
                        midY-dy*.5*cos(angle)+dx*.5*sin(angle),.22*ramp)
                }
                Mode.ELEVATOR -> {
                    // Lift, translate on the raised shuttle, then lower to dock.
                    val h=min(.62,length*.45)
                    fun ease(v:Double):Double {val p=v.coerceIn(0.0,1.0);return p*p*(3-2*p)}
                    val travel=ease((u-.25)/.5)
                    val lift=h*min(ease(u/.25),ease((1-u)/.25))
                    Point(a.x+dx*travel,a.y+dy*travel,lift)
                }
                Mode.CURVED_ROLL -> {
                    val m0=(entrySpeed*dt/length).coerceAtLeast(0.0)
                    val m1=(exitSpeed*dt/length).coerceAtLeast(0.0)
                    val scale=if(m0+m1>3.0)3.0/(m0+m1) else 1.0
                    curveAt((q+u*(1-u)*(1-u)*m0*scale+u*u*(u-1)*m1*scale).coerceIn(0.0,1.0))
                }
                Mode.CONVEYOR,Mode.ROLL -> Point(a.x+dx*q,a.y+dy*q,0.0)
                else -> Point(a.x+dx*u,a.y+dy*u,(.5*com.pxr.beatball.engine.PhysicsGravity.PLANAR)*(u*dt)*(dt-u*dt))
            }
        }
    }
    data class Point(val x:Double,val y:Double,val z:Double)
    data class Pose(val x:Double,val y:Double,val lift:Double,val spinX:Double,val spinY:Double)
    // Rotation is accumulated only when rolling relative to the support. A
    // powered cup transports the marble without spinning it artificially.
    private val sx=DoubleArray(pads.size)
    private val sy=DoubleArray(pads.size)
    init {
        for(i in transfers.indices){
            val tr=transfers[i];val rolling=tr.mode==Mode.ROLL || tr.mode==Mode.CURVED_ROLL
            sx[i+1]=sx[i]+if(rolling) -(tr.b.y-tr.a.y)/radius else 0.0
            sy[i+1]=sy[i]+if(rolling) (tr.b.x-tr.a.x)/radius else 0.0
        }
    }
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
            return Pose(a.x,a.y,(.5*com.pxr.beatball.engine.PhysicsGravity.PLANAR)*(.45*.45-elapsed*elapsed),0.0,0.0)
        }
        if(i>=transfers.size) {
            val a=pads.last()
            return Pose(a.x,a.y,0.0,sx.last(),sy.last())
        }
        val tr=transfers[i];val p=tr.center(t)
        val f=if(tr.mode==Mode.ROLL || tr.mode==Mode.CURVED_ROLL) tr.progress(t).let{it*it*(3-2*it)} else 0.0
        if(tr.mode==Mode.CURVED_ROLL)return Pose(p.x,p.y,p.z,sx[i]-(p.y-tr.a.y)/radius,sy[i]+(p.x-tr.a.x)/radius)
        return Pose(p.x,p.y,p.z,sx[i]+(sx[i+1]-sx[i])*f,sy[i]+(sy[i+1]-sy[i])*f)
    }
    // A rolling docking point is not a striking pad. Keep actual bounce
    // and retaining-gate supports; avoid discs at guide-to-guide joints.
    fun isScoredImpact(i:Int):Boolean = i in pads.indices && (i==0 || transfers[i-1].mode in listOf(Mode.HOP,Mode.HOLD_HOP))
    fun isImpactPad(i:Int):Boolean {
        if(!adaptive)return true
        if(i<=0 || i>=pads.lastIndex)return true
        val before=transfers[i-1].mode
        val after=transfers[i].mode
        return before!=Mode.CURVED_ROLL || after!=Mode.CURVED_ROLL || transfers[i-1].exitSpeed<=0.0
    }
    fun status():String="${if(piano) "Planar Piano • exact onset pads" else if(adaptive) "Planar Music Adaptive" else "Planar V2"} • ${pads.size}/$sourceNotes music contacts • "+
        (if(adaptive) "${pads.indices.count{isScoredImpact(it)}} landings • ${pads.indices.count{isImpactPad(it)}} impact/dock pads • " else "") + transfers.groupingBy{it.mode}.eachCount().entries.joinToString(" • "){ "${it.key}=${it.value}" }
    companion object {
        fun build(tl:Timeline,radius:Double,options:PhysicsOptions):PlanarPhysicsCourse? {
            if(!options.enabled || radius !in .10.. .30)return null
            if(options.adaptiveMusic && !options.musicFirst)
                return build(tl,radius,options.copy(musicFirst=true))
            val map=tl.music
            val piano=PianoContactPlan.isPiano(map)
            val pianoScore=map?.pocketScore?.takeIf{piano}
            val director=if(!piano && options.adaptiveMusic && map!=null)AdaptiveMusicDirector(map) else null
            if(options.musicFirst && map==null)return null
            val music=if(pianoScore!=null)PianoContactPlan.choose(pianoScore,PianoContactPlan.gap(radius,true)).map{com.pxr.beatball.audio.MusicalNote(PianoContactPlan.time(it),it.strength,it.kind)} else if(options.musicFirst)map?.let { m -> m.select(options.musicMode,options.noteSensitivity).filter{n->!m.quietAt(n.time)} } else null
            val selected=music?.filter{director?.usable(it)!=false}
            val times=selected?.map{it.time}?.toDoubleArray()?:tl.beats
            val weights=selected?.map{it.strength}?.toDoubleArray()?:DoubleArray(times.size){tl.impactAt(it)}
            if(times.size<2)return null
            val priorities=if(director!=null && selected!=null)selected.map{director.priority(it)}.toDoubleArray() else weights
            val raw=if(piano)times.mapIndexed{i,t->MusicContactClock.Note(t,i)} else MusicContactClock.contacts(times,priorities,radius,options.compact||options.musicFirst,fillGaps=false)
            if(raw.size<2)return null
            fun quiet(a:Double,b:Double)=map?.silence?.any{min(b,it.end)-max(a,it.start)>=.10}==true || director?.at(a,b)?.feel==AdaptiveMusicDirector.Feel.SILENCE
            // Reserve occasional longer machine windows on existing note times.
            // Do not skip strong rhythmic accents or any quiet-span boundary.
            val anchors=ArrayList<MusicContactClock.Note>()
            var cursor=0
            while(cursor<raw.size){
                if(Thread.currentThread().isInterrupted)throw java.util.concurrent.CancellationException()
                val a=raw[cursor];anchors.add(a)
                // Combine consecutive soft intervals into one physical slider.
                // Interior notes stay in the soundtrack, not fabricated impacts.
                // Adaptive Planar retains selected note anchors; no rail phrase merging.
                val middle=raw.getOrNull(cursor+1);val end=raw.getOrNull(cursor+2)
                val midKind=middle?.let{selected?.get(it.beat)?.kind}
                val canReserve=!piano && director==null && options.advanced && options.machines && anchors.size%5==1 && middle!=null && end!=null &&
                    end.t-a.t in .85..1.6 && midKind!=MusicKind.DROP && midKind!=MusicKind.PERCUSSION &&
                    weights[middle.beat]<.92 && !quiet(a.t,end.t)
                cursor+=if(canReserve)2 else 1
            }
            val pads=ArrayList<Pad>();val transfers=ArrayList<Transfer>()
            val minClearance=max(.62,radius*2+.20)
            fun planRoute():List<GenerativePaths.Point>? {
                // Try the actual family first. If a closed loop traps the route,
                // progressively open its headings towards a free travel corridor.
                // No contact is moved in time and the distance cap never grows.
                for(blend in doubleArrayOf(0.0,.20,.40,.60,.80,1.0)){
                    val points=ArrayList<GenerativePaths.Point>()
                    for((i,e) in anchors.withIndex()){
                        if(Thread.currentThread().isInterrupted)throw java.util.concurrent.CancellationException()
                        val prev=anchors.getOrNull(i-1)
                        val gap=if(prev==null)0.0 else e.t-prev.t
                        val pause=prev!=null && (quiet(prev.t,e.t) || (gap>.9 && (!options.advanced || map==null || map.frameAt((prev.t+e.t)/2)?.quiet==true)))
                        val span=if(pause || (piano && gap>1.0))min(.55,gap) else gap
                        val decision=prev?.let{director?.at(it.t,e.t)}
                        val steer=GenerativePaths.steer(decision?.family ?: tl.pathStyle,if(decision?.guide==true) com.pxr.beatball.engine.PathDesign() else tl.pathDesign,tl.seed,i,e.t,map)
                        val step=max(.76,min(if(decision?.guide==true) 2.4 else 1.6,span*1.55*steer.intensity*(decision?.motion ?: 1.0)))
                        val heading=if(decision?.guide==true && points.size>=2){
                            val last=points.last();val before=points[points.lastIndex-1]
                            val old=atan2(last.y-before.y,last.x-before.x)
                            val turn=.45*decision.curvature
                            old+atan2(sin(steer.angle-old),cos(steer.angle-old)).coerceIn(-turn,turn)
                        } else steer.angle
                        val corridor=-PI/2+.42*sin(steer.angle)+.16*cos(i*.47)
                        val delta=atan2(sin(corridor-heading),cos(corridor-heading))
                        val q=GenerativePaths.next(points,heading+blend*delta,step,minClearance,max(1.7,span*4.0))
                        if(!q.x.isFinite())break
                        points.add(q)
                    }
                    if(points.size==anchors.size)return points
                }
                return null
            }
            val route=planRoute()?:return null
            var machineIndex=0
            for((i,e) in anchors.withIndex()){
                if(Thread.currentThread().isInterrupted)throw java.util.concurrent.CancellationException()
                val prev=pads.lastOrNull()
                val gap=if(prev==null)0.0 else e.t-prev.time
                val kind=selected?.get(e.beat)?.kind?:MusicKind.ATTACK
                val pause=prev!=null && (quiet(prev.time,e.t) || (gap>.9 && (!options.advanced || map==null || (map.frameAt((prev.time+e.t)/2)?.quiet==true))))
                val launch=if(prev==null)e.t else if(pause)max(prev.time,e.t-.55) else prev.time
                val span=e.t-launch
                val q=route[i]
                val p=Pad(e.t,q.x,q.y,weights.getOrElse(e.beat){1.0},kind)
                if(prev!=null){
                    val length=hypot(p.x-prev.x,p.y-prev.y)
                    val rolling=!pause && options.rails && gap>=.38 &&
                        (kind==MusicKind.MELODY || map?.frameAt((prev.time+e.t)/2)?.tonal?.let{it>.30}==true) && i%3==0
                    val feasible=ArrayList<Mode>()
                    if(options.advanced && options.hinges && gap>=.55 && length/gap<2.8)feasible.add(Mode.HINGE)
                    if(options.advanced && options.rotary && gap>=.85 && length/gap<2.0)feasible.add(Mode.ROTARY)
                    if(options.advanced && options.machines && gap>=.95 && length/gap<2.0)feasible.add(Mode.ELEVATOR)
                    if(options.advanced && options.machines && gap>=.48 && length/gap<2.8)feasible.add(Mode.CONVEYOR)
                    if(options.advanced && options.rotary && options.machines && gap>=2.8 && length/gap<.65)feasible.add(Mode.WHEEL)
                    val decision=director?.at(prev.time,e.t)
                    var mode=when{
                        piano -> if(pause || gap>.85) Mode.HOLD_HOP else Mode.HOP
                        decision?.feel==AdaptiveMusicDirector.Feel.SILENCE -> Mode.HOLD_HOP
                        director!=null -> when{
                            pause->Mode.HOLD_HOP
                            // Require measured tonal evidence; preserve existing note-only and piano impact policy.
                            options.rails && map?.frames?.isNotEmpty()==true && decision?.guide==true && gap in .38..1.35 &&
                                map.energyAround(prev.time,e.t).tonal>.25 && director.canJoinGuide(prev.time,e.t)->Mode.CURVED_ROLL
                            gap>.85->Mode.HOLD_HOP
                            else->Mode.HOP
                        }
                        pause->Mode.HOLD_HOP
                        feasible.isNotEmpty() && (i%2==0 || gap>.9)->{
                            val all=listOf(Mode.ROTARY,Mode.ELEVATOR,Mode.HINGE,Mode.CONVEYOR,Mode.WHEEL)
                            val choice=(all.drop(machineIndex%all.size)+all.take(machineIndex%all.size)).first{it in feasible}
                            machineIndex=all.indexOf(choice)+1
                            choice
                        }
                        rolling->Mode.ROLL
                        gap>1.0->Mode.HOLD_HOP
                        else->Mode.HOP
                    }
                    if(mode==Mode.HOP && span>.85)mode=Mode.HOLD_HOP
                    fun holdLaunch()=if(pause && director!=null)director.holdLaunch(prev.time,e.t) else max(prev.time,e.t-.55)
                    var tr=Transfer(prev,p,mode,if(mode==Mode.HOLD_HOP)holdLaunch() else launch,if(mode==Mode.CURVED_ROLL) min(.32,length*.18*(decision?.curvature?:1.0)) else .12)
                    // Reject swept powered excursions near other contact pads.
                    if((tr.powered || tr.mode==Mode.CURVED_ROLL) && (1..39).any{k->
                        val h=tr.center(tr.launch+(p.time-tr.launch)*k/40)
                        if(director!=null) route.indices.any{j->j!=i-1 && j!=i && hypot(h.x-route[j].x,h.y-route[j].y)<minClearance} else pads.dropLast(1).any{old->hypot(h.x-old.x,h.y-old.y)<minClearance}
                    }) {
                        mode=if(gap>.85)Mode.HOLD_HOP else Mode.HOP
                        tr=Transfer(prev,p,mode,if(mode==Mode.HOLD_HOP)holdLaunch() else launch)
                    }
                    transfers.add(tr)
                }
                pads.add(p)
            }
            if(director!=null){
                // Smooth consecutive curved rails only when their shared
                // tangent and swept clearance can be retained. The two
                // curves meet with the same position and velocity.
                fun clearCurve(tr:Transfer,index:Int):Boolean = (1..48).all{k->
                    val p=tr.curveAt(k/49.0)
                    pads.indices.all{j->j==index || j==index+1 ||
                        hypot(p.x-pads[j].x,p.y-pads[j].y)>=minClearance}
                }
                for(i in 1 until transfers.size){
                    if(Thread.currentThread().isInterrupted)throw java.util.concurrent.CancellationException()
                    val left=transfers[i-1];val right=transfers[i]
                    if(left.mode!=Mode.CURVED_ROLL || right.mode!=Mode.CURVED_ROLL)continue
                    val a=atan2(left.b.y-left.a.y,left.b.x-left.a.x)
                    val b=atan2(right.b.y-right.a.y,right.b.x-right.a.x)
                    val turn=atan2(sin(b-a),cos(b-a))
                    if(abs(turn)>PI*.55)continue
                    val angle=a+turn*.5
                    val speed=.75*min(left.length/(left.b.time-left.launch),right.length/(right.b.time-right.launch))
                    val l=left.copy(exitAngle=angle,exitSpeed=speed)
                    val r=right.copy(entryAngle=angle,entrySpeed=speed)
                    if(clearCurve(l,i-1) && clearCurve(r,i)){
                        transfers[i-1]=l;transfers[i]=r
                    }
                }
            }
            return PlanarPhysicsCourse(pads,transfers,radius,if(pianoScore!=null)PianoContactPlan.cues(pianoScore).size else times.size,map?.duration?:times.last(),options.adaptiveMusic||piano,piano)
        }
    }
}
