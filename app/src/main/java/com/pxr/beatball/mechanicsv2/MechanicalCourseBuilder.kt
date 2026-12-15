package com.pxr.beatball.mechanicsv2

import kotlin.math.*
import com.pxr.beatball.audio.*
import com.pxr.beatball.engine.*

data class PhysicsOptions(val enabled:Boolean=false,val rails:Boolean=true,val hinges:Boolean=true,val advanced:Boolean=false,val rotary:Boolean=false,val machines:Boolean=false,val steady:Boolean=false,val musicSync:Boolean=false,val compact:Boolean=false,val musicFirst:Boolean=false,val musicMode:MusicMode=MusicMode.COMBINED,val noteSensitivity:Int=75,val manualZoom:Boolean=false,val adaptiveMusic:Boolean=false)

internal class PhysicsCourse(
    val travels:List<Travel>,val pads:List<ContactPad>,val rails:List<RollingGuide>,
    val radius:Double,val sourceBeats:Int,val scoredContacts:Int,val advanced:Boolean=false,
    val carriers:List<RotaryCarrier> = emptyList(),val linear:List<LinearCarrier> = emptyList(),val musicCues:List<MusicContactClock.Cue> = emptyList(),val compactCadence:Boolean=false,val musicalMap:MusicMap?=null,val directorStatus:String=""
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
            if(advanced && s is RollingGuide) dist=s.travelled(s.end)
            if(s is RotaryCarrier || s is LinearCarrier) dist=0.0 // held in gripper, not rolling on a surface
            spins[i+1]=spins[i]+(if(b.p.x>=a.p.x) -1 else 1)*dist/radius*180/PI
        }
    }
    private fun index(t:Double):Int {
        val k=starts.binarySearch(t)
        return (if(k>=0) k else -k-2).coerceIn(0,travels.lastIndex)
    }
    fun at(t:Double):BallState {
        val s=travels[index(t)]
        if(t>last && s is LinearCarrier && s.terminal) return s.at(last)
        if(t>last) return PhysicsIntegrator.flight(s.at(last),(t-last).coerceAtMost(.9))
        return s.at(t)
    }
    fun spin(t:Double):Float {
        val i=index(t);val s=travels[i]
        val u=((t-s.start)/(s.end-s.start)).coerceIn(0.0,1.0)
        val fraction=if(advanced && s is RollingGuide) s.travelled(t)/s.travelled(s.end).coerceAtLeast(1e-9) else u
        return (spins[i]+(spins[i+1]-spins[i])*fraction).rem(360.0).toFloat()
    }
    fun lastMusicCue(t:Double):MusicContactClock.Cue? {
        var lo=0;var hi=musicCues.size
        while(lo<hi) { val m=(lo+hi)/2;if(musicCues[m].t<=t+1e-9) lo=m+1 else hi=m }
        return musicCues.getOrNull(lo-1)
    }
    fun status():String {
        val types=pads.groupingBy{it.kind}.eachCount().entries.joinToString { "${it.key.name}=${it.value}" }
        val guides=rails.groupingBy{it.label}.eachCount().entries.joinToString { "${it.key}=${it.value}" }
        val sync=if(musicCues.isNotEmpty()) " • Sync ${musicCues.count{it.scored}}/${musicCues.size} cues • ${if(compactCadence) "compact" else "standard"} cadence" else ""
        return "${if(advanced) "Advanced" else "V2"} • $types • $guides • ROTARY=${carriers.count{!it.fullTurn}} WHEEL=${carriers.count{it.fullTurn}} ${linear.groupingBy{it.kind}.eachCount()} • $scoredContacts/$sourceBeats music beats used$sync $directorStatus"
    }
    fun lastCapture(t:Double):Travel?=listOfNotNull(carriers.lastOrNull { it.start<=t+1e-9 },linear.lastOrNull { it.start<=t+1e-9 }).maxByOrNull { it.start }
    fun lastContact(t:Double):ContactPad? {
        var lo=0;var hi=pads.size
        while(lo<hi) { val m=(lo+hi)/2;if(pads[m].time<=t+1e-9) lo=m+1 else hi=m }
        return pads.getOrNull(lo-1)
    }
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
        others.none{(it.center-pad.center).length<.78*(it.sizeScale+pad.sizeScale)*.5}

    /** A rolling guide is admitted only if its exit can land on a subsequent passive pad.
     * Test the actual prospective pad and both adjacent flights, not just endpoint distance. */
    private fun canLand(incoming:BallState,previous:Travel,dt:Double,near:List<ContactPad>,radius:Double):Boolean {
        val aim=if(incoming.p.x>=0) -1.0 else 1.0
        for(side in doubleArrayOf(aim,-aim)) for(vx in doubleArrayOf(2.4,2.0,2.8,1.6,3.2,3.7,1.25))
            for(vy in doubleArrayOf(.75,1.15,.4,1.5,1.9,2.25,2.6,3.0)) {
                if(vy>PhysicsIntegrator.G*dt*.36) continue
                val impact=SurfaceContactSolver.solve(incoming.v,V2(side*vx,vy)) ?: continue
                val p=ContactPad(previous.end,incoming.p,impact.normal,radius,ElementKind.ANGLED_PAD,-1)
                val f=GravityFlight(previous.end,previous.end+dt,BallState(incoming.p,impact.out))
                val end=f.at(f.end)
                if(end.p.y>incoming.p.y-.35 || (end.p-incoming.p).length<.80 || end.v.y>=-1.0) continue
                if(separated(p,near) && clear(previous,listOf(p)) && clear(f,near+p)) return true
            }
        return false
    }
    fun build(beats:DoubleArray,radius:Double,seed:Long,options:PhysicsOptions,weights:DoubleArray=DoubleArray(beats.size){1.0},music:MusicMap?=null,path:PathStyle?=null,design:PathDesign=PathDesign()):PhysicsCourse? {
        if(options.enabled && PianoContactPlan.isPiano(music)){
            val map=requireNotNull(music);val score=requireNotNull(map.pocketScore)
            // No synthetic impact times. Try two feasible cadences and alternate layouts.
            for(gap in listOf(PianoContactPlan.gap(radius,false),.43,.50).distinct()){
                val selected=PianoContactPlan.choose(score,gap)
                if(selected.size<2)continue
                val times=selected.map{PianoContactPlan.time(it)}.toDoubleArray()
                val energy=selected.map{it.strength}.toDoubleArray()
                val tuned=options.copy(musicFirst=true,musicSync=true,compact=true,advanced=true,adaptiveMusic=false,machines=true)
                for(candidate in listOf(seed,seed xor 1L,seed+17L)){
                    val c=attempt(times,radius,candidate,tuned,energy,map,true,false,path,design,true)
                        ?:continue
                    val scored=c.musicCues.filter{it.scored}.distinctBy{it.t}
                    val impacts=c.pads.count{it.beat>=0}
                    return PhysicsCourse(c.travels,c.pads,c.rails,c.radius,PianoContactPlan.cues(score).size,scored.size,c.advanced,
                        c.carriers,c.linear,scored,c.compactCadence,map,
                        "Piano Wall • $impacts pad impacts • ${scored.size}/${selected.size} selected onset contacts • ${PianoContactPlan.cues(score).size} total onset groups")
                }
            }
            return null
        }
        if(options.adaptiveMusic && options.enabled && (!options.musicFirst || !options.musicSync || !options.rails || !options.machines || !options.advanced))
            return build(beats,radius,seed,options.copy(musicFirst=true,musicSync=true,rails=true,machines=true,advanced=true),weights,music,path,design)
        if(options.musicFirst && options.enabled && music==null) return null
        if(options.musicFirst && options.enabled && music!=null) {
            val adaptive=if(options.adaptiveMusic)AdaptiveMusicDirector(music) else null
            val selected=music.select(options.musicMode,options.noteSensitivity).filter{adaptive?.usable(it)!=false}
            if(selected.size<2) return null
            val times=selected.map{it.time}.toDoubleArray()
            val energy=selected.map{it.strength}.toDoubleArray()
            val tuned=options.copy(musicSync=true,compact=true)
            var recovery="primary"
            val c=attempt(times,radius,seed,tuned,energy,music,true,true,path,design)
                ?: attempt(times,radius,seed,tuned,energy,music,true,false,path,design)
                ?: (if(options.adaptiveMusic) {
                    recovery="adaptive alternate layout"
                    sequenceOf(seed xor 1L,seed+17L).mapNotNull{candidate->
                        attempt(times,radius,candidate,tuned,energy,music,true,false,path,design)
                    }.firstOrNull()
                } else attempt(times,radius,seed,tuned,energy,music,false,false,path,design))
                ?: (if(options.adaptiveMusic) {
                    recovery="reduced-complexity adaptive layout"
                    sequenceOf(seed,seed+41L).mapNotNull{candidate->
                        attempt(times,radius,candidate,tuned.copy(rotary=false,hinges=false),energy,music,true,false,path,design,true)
                    }.firstOrNull()
                } else attempt(times,radius,seed,tuned.copy(compact=false),energy,music,false,false,path,design))
                ?: return null
            val matched=c.musicCues.filter{it.scored}.map{it.t}.distinct().size
            val innerPauses=music.silence.filter{it.start>0.05 && it.end<music.duration-.05}
            val pauses=innerPauses.count{q->c.linear.any{m->m.kind==TransferKind.GATE &&
                m.start+m.brake<=q.start+.18 && m.end>=q.end && m.end-m.launch>=q.end-.20}}
            return PhysicsCourse(c.travels,c.pads,c.rails,c.radius,c.sourceBeats,c.scoredContacts,c.advanced,
                c.carriers,c.linear,c.musicCues,c.compactCadence,music,
                "${if(options.adaptiveMusic) "Music Adaptive" else "Music-first"}: $matched/${times.size} selected cues • BPM ${music.tempoBpm.takeIf{it>0} ?: "?"} • $pauses/${innerPauses.size} internal pauses held • ${c.pads.count{it.sizeScale<1.0}} fast pads${if(options.adaptiveMusic) " • rails ${c.rails.size} • carriers ${c.carriers.size+c.linear.size} • $recovery" else ""}")
        }
        val first=attempt(beats,radius,seed,options,weights,path=path,design=design)
        if(first!=null || !options.musicSync || !options.compact) return first
        // Keep music sync and release timing on; retry the proven physical contact cadence.
        return attempt(beats,radius,seed,options.copy(compact=false),weights,path=path,design=design)
    }
    private fun attempt(beats:DoubleArray,radius:Double,seed:Long,options:PhysicsOptions,weights:DoubleArray,music:MusicMap?=null,strictQuiet:Boolean=false,fast:Boolean=false,path:PathStyle?=null,design:PathDesign=PathDesign(),conservative:Boolean=false):PhysicsCourse? {
        if(!options.enabled || beats.size<2 || radius<=0) return null
        val director=if(options.adaptiveMusic && music!=null)AdaptiveMusicDirector(music) else null
        val priorities=if(director!=null && music!=null){
            val byTime=music.notes.groupBy{it.time}
            DoubleArray(beats.size){i->byTime[beats[i]]?.maxOfOrNull{director.priority(it)} ?: weights.getOrElse(i){1.0}}
        } else weights
        val piano=PianoContactPlan.isPiano(music)
        val rawEvents=if(piano)beats.mapIndexed{i,t->Event(t,i)} else if(options.musicSync && options.compact) MusicContactClock.contacts(beats,priorities,radius,fast).map{Event(it.t,it.beat)} else events(beats)
        val events=if(director!=null) rawEvents.filter{!director.isQuiet(it.t)} else if(strictQuiet && music!=null) rawEvents.filter{e->e.beat>=0 || music.silence.none{e.t in it.start..it.end}} else rawEvents
        if(events.size<2) return null
        val travels=ArrayList<Travel>();val pads=ArrayList<ContactPad>();val rails=ArrayList<RollingGuide>()
        val first=events.first().t
        val dir=if(seed and 1L==0L) 1.0 else -1.0
        val initial=BallState(V2(-dir*.65,0.0),V2(dir*2.7,-6.8))
        val introDt=.38
        val introStart=PhysicsIntegrator.flight(initial,-introDt)
        travels.add(GravityFlight(first-introDt,first,introStart))
        var incoming=initial
        val carriers=ArrayList<RotaryCarrier>()
        val linear=ArrayList<LinearCarrier>()
        var machineCycle=0
        var skipBefore=0
        var sinceCarrier=0
        var sinceRail=0
        var nextGuide=0
        var poweredCount=0
        for(i in events.indices) {
            if(Thread.currentThread().isInterrupted)throw java.util.concurrent.CancellationException()
            if(i<skipBefore) continue
            val e=events[i]
            val dt=if(i<events.lastIndex) events[i+1].t-e.t else .48
            val end=e.t+dt
            val nearby=pads.takeLast(10)
            if(music!=null && i==events.lastIndex) {
                val rest=LinearCarrier.ending(e.t,music.duration,incoming,radius)
                if(rest!=null && clear(rest,nearby) && listOf(travels.last(),rest).all{travel->(0..96).all{k->
                    val time=travel.start+(travel.end-travel.start)*k/96
                    rest.clearance(travel.at(time).p,time)>=-.0015}}) {
                    travels.add(rest);linear.add(rest);break
                }
            }
            val note=music?.notes?.asSequence()?.filter{abs(it.time-e.t)<.035}?.maxByOrNull{it.strength+(if(it.kind==MusicKind.DROP) .3 else if(it.kind==MusicKind.PHRASE) .15 else 0.0)}
            val musicalFrame=music?.frameAt(e.t)
            val decision=director?.at(e.t,end)
            val pause=music?.silence?.firstOrNull{
                if(piano)it.start<end-.025 && it.end>e.t+.10 && it.end<music.duration-.04
                else if(director!=null)it.start<end-.025 && it.end>e.t+.10 && it.end<music.duration-.04
                else it.start>=e.t-.08 && it.start<=end+.06 && it.end>e.t+.24 && it.end<(music?.duration ?: 0.0)-.04
            }
            if(pause!=null && e.beat>=0 && options.machines) {
                var held=false
                for(j in (i+1..min(i+8,events.lastIndex)).filter{events[it].beat>=0 && (if(piano)it==i+1 && events[it].t>=pause.end-.001 else events[it].t>pause.end+.20)}) {
                    val landingTime=events[j].t
                    val scoredReleases=MusicContactClock.releases(beats,e.t,landingTime,.48,8.0,.22,pause.end).filter{it>=pause.end-.02}
                    // A silent mechanical release need not produce a scored
                    // impact. The following landing still uses a real note.
                    val releases=if(piano) listOf(.24,.32,.42,.54).map{landingTime-it}.filter{it-e.t in .48..8.0} else if(director!=null) (scoredReleases+
                        listOf(.24,.32,.42,.54).map{landingTime-it}.filter{it>=pause.end+.17 && it-e.t in .48..8.0}).distinct() else scoredReleases
                    for(release in releases) {
                        val gate=LinearCarrier.create(e.t,release,incoming,radius,TransferKind.GATE,longHold=true) ?: continue
                        if(director!=null && (gate.start+gate.brake>pause.start+.16 || gate.end-gate.launch<pause.end-.025))continue
                        val next=GravityFlight(release,landingTime,gate.at(release))
                        val landing=next.at(landingTime)
                        val nextDt=if(j+1<events.size) events[j+1].t-landingTime else .48
                        if(!clear(gate,nearby)||!clear(next,nearby)||abs(landing.p.x)>5.0 ||
                            !canLand(landing,next,nextDt,nearby,radius)) continue
                        if(listOf(travels.last(),gate,next).any{travel->(0..96).any{k->
                            val time=travel.start+(travel.end-travel.start)*k/96
                            gate.clearance(travel.at(time).p,time)<-.0015}}) continue
                        travels.add(gate);travels.add(next);linear.add(gate)
                        incoming=landing;skipBefore=j;sinceRail=0;sinceCarrier=0;held=true;break
                    }
                    if(held) break
                }
                if(held) continue
                if(strictQuiet && dt>.85) return null
            }
            if(strictQuiet && dt>1.0 && !(director!=null && conservative && decision?.feel!=AdaptiveMusicDirector.Feel.SILENCE && dt<=1.35)) return null
            if(decision?.feel==AdaptiveMusicDirector.Feel.SILENCE && music?.quietBetween(e.t,end)==true) return null
            val musicWantsRail=decision?.guide ?: (music==null || (musicalFrame?.tonal ?: 0.0)>.24 ||
                note?.kind==MusicKind.MELODY)
            val musicWantsMachine=if(conservative)false else if(decision!=null) decision.feel==AdaptiveMusicDirector.Feel.SUSTAIN && !director!!.protectedBetween(e.t,end) else music==null || note?.kind==MusicKind.PHRASE ||
                (musicalFrame?.energy ?: 0.0)<.22 || dt>.62
            // Adaptive soft phrases may use a continuous open guide ending
            // exactly at the next scored note, without requiring an extra release cue.
            if(decision?.guide==true && i<events.lastIndex && e.beat>=0 && events[i+1].beat>=0 && dt in .25.. .85){
                val nextDt=if(i+2<events.size)events[i+2].t-end else .48
                val guides=listOfNotNull(ShapedRail.create(e.t,end,incoming,GuideProfile.SCOOP),
                    ShapedRail.create(e.t,end,incoming,GuideProfile.S_BEND),CurvedRail.create(e.t,end,incoming))
                val chosen=guides.firstOrNull{r->
                    val landing=r.at(end)
                    abs(landing.p.x)<4.6 && landing.p.y<incoming.p.y-.35 &&
                        clear(r,nearby) && canLand(landing,r,nextDt,nearby,radius)
                }
                if(chosen!=null){
                    travels.add(chosen);rails.add(chosen);incoming=chosen.at(end)
                    sinceRail=0;sinceCarrier++;nextGuide++;continue
                }
            }
            // Machine mode plans a longer contact interval around a complete powered transfer.
            if(!piano && (!options.musicSync || e.beat>=0) && musicWantsMachine && options.advanced && options.machines && machineCycle%4!=3 && sinceCarrier>=4 && i+2<events.size) {
                val desired=TransferKind.entries[machineCycle%4]
                var admitted=false
                for(j in listOf(i+2,i+3).filter{it<events.size && (!options.musicSync || events[it].beat>=0)}) {
                    val landingTime=events[j].t
                    val span=landingTime-e.t
                    val releases=if(options.musicSync) MusicContactClock.releases(beats,e.t,landingTime,.48,1.40,.25,e.t+span*.55)
                        else doubleArrayOf(.55,.62,.48).map{e.t+(span*it).coerceIn(.48,1.40)}
                    for(release in releases) {
                        if(release>landingTime-.25) continue
                        val transfer=LinearCarrier.create(e.t,release,incoming,radius,desired) ?: continue
                        val next=GravityFlight(release,landingTime,transfer.at(release))
                        val landing=next.at(landingTime)
                        val nextDt=if(j+1<events.size) events[j+1].t-landingTime else .48
                        if(abs(landing.p.x)>4.6 || landing.p.y>incoming.p.y-.85 ||
                            !clear(transfer,nearby) || !clear(next,nearby) ||
                            !canLand(landing,next,nextDt,nearby,radius)) continue
                        if(nearby.any { (it.center-transfer.pivot).length<.70 }) continue
                        if(listOf(travels.last(),transfer,next).any { travel ->
                            (0..96).any { k ->
                                val time=travel.start+(travel.end-travel.start)*k/96
                                transfer.clearance(travel.at(time).p,time)<-.0015
                            }
                        }) continue
                        travels.add(transfer);travels.add(next);linear.add(transfer)
                        incoming=landing;skipBefore=j;sinceCarrier=0;sinceRail=0
                        machineCycle++;admitted=true;break
                    }
                    if(admitted) break
                }
                if(admitted) continue
                machineCycle++
            }
            // Rotary transfer reserves a complete contact interval (or two for dense notes).
            // The same gripper geometry is driven by the constrained motion, not an airborne spline.
            if((!options.musicSync || e.beat>=0) && musicWantsMachine && options.advanced && options.rotary && sinceCarrier>=4 && i<events.lastIndex) {
                var admitted=false
                val wheelRequested=options.machines && machineCycle%4==3
                val destinations=if(wheelRequested) listOf(i+3,i+2,i+1).filter{it<events.size}
                    else if(i+2<events.size && dt<.70) listOf(i+2,i+1) else listOf(i+1)
                for(j in destinations) {
                    if(options.musicSync && events[j].beat<0) continue
                    val landingTime=events[j].t
                    val span=landingTime-e.t
                    val releases=if(options.musicSync) MusicContactClock.releases(beats,e.t,landingTime,.30,if(wheelRequested) 1.25 else .72,.12,e.t+span*.58)
                        else doubleArrayOf(.58,.48,.68).map{e.t+(span*it).coerceIn(.30,if(wheelRequested) 1.25 else .72)}
                    for(release in releases) {
                        if(release>landingTime-.12) continue
                        val wantWheel=wheelRequested
                        val variant=if(options.musicSync) (if(wantWheel) "DRUM" else "PENDULUM") else "ROTARY"
                        val carrier=(if(wantWheel) RotaryCarrier.create(e.t,release,incoming,radius,fullTurn=true,variant=variant) else null)
                            ?: RotaryCarrier.create(e.t,release,incoming,radius,variant=if(variant=="DRUM") "PENDULUM" else variant) ?: continue
                        val next=GravityFlight(release,landingTime,carrier.at(release))
                        val landing=next.at(landingTime)
                        val nextDt=if(j+1<events.size) events[j+1].t-landingTime else .48
                        if(abs(landing.p.x)>5.0 || landing.p.y>incoming.p.y-.65 ||
                            !clear(carrier,nearby) || !clear(next,nearby) ||
                            !canLand(landing,next,nextDt,nearby,radius)) continue
                        if(nearby.any { (it.center-carrier.pivot).length<.65 }) continue
                        // Check the entire swept grip, including arrival and release.
                        if(listOf(travels.last(),carrier,next).any { travel ->
                            (0..96).any { k ->
                                val time=travel.start+(travel.end-travel.start)*k/96
                                carrier.clearance(travel.at(time).p,time)<-.0015
                            }
                        }) continue
                        travels.add(carrier);travels.add(next);carriers.add(carrier)
                        incoming=landing;skipBefore=j;sinceCarrier=0;sinceRail=0
                        if(wheelRequested) machineCycle++
                        admitted=true;break
                    }
                    if(admitted) break
                }
                if(admitted) continue
            }
            // Music mode may reserve an extra beat for a loop or rolling guide.
            if(!piano && options.musicSync && musicWantsRail && options.rails && e.beat>=0 && i<events.lastIndex && sinceRail>=(if(director!=null) 0 else 3) &&
                (abs(incoming.p.x)<1.4 || incoming.p.x*incoming.v.x<0 || director!=null && abs(incoming.p.x)<2.0)) {
                var admitted=false
                val destinations=(if(director!=null)listOf(i+1,i+2,i+3) else listOf(i+1,i+2)).filter{it<events.size && events[it].beat>=0 && (director==null || (director.at(e.t,events[it].t).guide && !director.protectedBetween(e.t,events[it].t)))}
                for(j in destinations) {
                    val landingTime=events[j].t
                    val nextDt=if(j+1<events.size) events[j+1].t-landingTime else .48
                    val scoredReleases=MusicContactClock.releases(beats,e.t,landingTime,.25,.95,.14,e.t+(landingTime-e.t)*.58)
                    // Release is a mechanical transition, not an invented musical impact.
                    // Only the destination is a required scored landing.
                    val releases=if(director!=null) (scoredReleases+listOf(.25,.32,.40,.48,.58,.68).map{e.t+it}.filter{it<=landingTime-.14}).distinct().sortedBy{abs(it-(e.t+(landingTime-e.t)*.58))} else scoredReleases
                    for(release in releases) {
                        val primary=if(decision?.feel==AdaptiveMusicDirector.Feel.SOFT) GuideProfile.SCOOP else GuideProfile.entries[nextGuide%GuideProfile.entries.size]
                        val guides=if(options.advanced) listOfNotNull(
                            if(director==null && nextGuide%3==2) LoopRail.create(e.t,release,incoming,radius) else null,
                            ShapedRail.create(e.t,release,incoming,primary),
                            CurvedRail.create(e.t,release,incoming))
                        else listOfNotNull(CurvedRail.create(e.t,release,incoming))
                        for(r in guides) {
                            val next=GravityFlight(release,landingTime,r.at(release))
                            val landing=next.at(landingTime)
                            if(abs(landing.p.x)>4.6 || landing.p.y>incoming.p.y-.40 || landing.v.y>=-1.5 ||
                                !clear(r,nearby) || !clear(next,nearby) || !canLand(landing,next,nextDt,nearby,radius)) continue
                            travels.add(r);travels.add(next);rails.add(r);incoming=landing
                            skipBefore=j;sinceRail=0;sinceCarrier++;nextGuide++;admitted=true;break
                        }
                        if(admitted) break
                    }
                    if(admitted) break
                }
                if(admitted) continue
            }
            // A rail occupies only part of this impact interval; its exact exit velocity
            // drives the remaining free flight to the next scored contact.
            if(!options.musicSync && options.rails && i<events.lastIndex && sinceRail>=3 &&
                (abs(incoming.p.x)<1.4 || incoming.p.x*incoming.v.x<0)) {
                val preferred=e.t+(dt*.60).coerceIn(.25,.52)
                val railEnd=preferred
                val choices=if(options.advanced) {
                    val primary=GuideProfile.entries[nextGuide%GuideProfile.entries.size]
                    val secondary=GuideProfile.entries[(nextGuide+1)%GuideProfile.entries.size]
                    listOfNotNull(ShapedRail.create(e.t,railEnd,incoming,primary),
                        ShapedRail.create(e.t,railEnd,incoming,secondary),CurvedRail.create(e.t,railEnd,incoming))
                } else listOfNotNull(CurvedRail.create(e.t,railEnd,incoming))
                var added=false
                for(r in choices) if(railEnd<end-.10 && clear(r,nearby)) {
                    val next=GravityFlight(railEnd,end,r.at(railEnd))
                    val landing=next.at(end)
                    val nextDt=if(i+2<events.size) events[i+2].t-end else .48
                    if(clear(next,nearby) && abs(landing.p.x)<5.2 && landing.v.y< -1.5 &&
                        (!options.advanced || canLand(landing,next,nextDt,nearby,radius))) {
                        travels.add(r);travels.add(next);rails.add(r);incoming=next.at(end);sinceRail=0
                        nextGuide++;sinceCarrier++;added=true;break
                    }
                }
                if(added) continue
            }
            val steer=(if(conservative)null else decision?.family ?: path)?.let{GenerativePaths.steer(it,design,seed,i,e.t,music)}
            val pathTarget=steer?.let{(incoming.p.x+cos(it.angle)*it.intensity*1.15).coerceIn(-2.8,2.8)}
            val aim=if(abs(incoming.p.x)>1.55) -sign(incoming.p.x)
                else if((i+Math.floorMod(seed,3L).toInt())%4==1) sign(incoming.v.x) else -sign(incoming.v.x)
            var best:Pair<ContactPad,GravityFlight>?=null
            var cost=Double.POSITIVE_INFINITY
            val small=fast && (dt<.36 || (i>0 && e.t-events[i-1].t<.36))
            val wantPower=!conservative && !small && options.advanced && (decision?.impact!=false) && (if(music!=null) (note?.kind==MusicKind.BASS || note?.kind==MusicKind.PERCUSSION || note?.kind==MusicKind.DROP) && (note?.strength ?: 0.0)>.68 else i%4==2)
            val kinds=if(wantPower) listOf(if(options.musicSync) listOf(ElementKind.SPRING,ElementKind.FLIPPER,ElementKind.SEESAW)[poweredCount%3] else if(poweredCount%2==0) ElementKind.SPRING else ElementKind.FLIPPER,ElementKind.ANGLED_PAD)
                else listOf(ElementKind.ANGLED_PAD)
            val targetVx=if(decision!=null) 1.25+1.3*decision.motion else if(music!=null) (if(note?.kind==MusicKind.MELODY) 1.6 else 1.7+.8*(musicalFrame?.rhythm ?: 0.0)) else if(options.compact) 1.7 else if(options.advanced) doubleArrayOf(1.65,2.4,3.1,2.0,2.8)[i%5] else 2.4
            val targetVy=if(decision!=null) .40+1.25*decision.motion else if(music!=null && note?.kind==MusicKind.MELODY) .65+(.65*(note?.strength ?: .5)) else if(options.musicSync && e.beat>=0) .65+1.45*weights.getOrElse(e.beat){1.0}.coerceIn(.25,1.0) else if(options.advanced) doubleArrayOf(.60,1.55,2.4,.85,1.8)[i%5] else 1.15
            val upcomingGuide=director!=null && i+2<events.size && director.at(end,events[i+2].t).guide
            for(power in kinds) for(side in doubleArrayOf(aim,-aim)) for(vx in doubleArrayOf(2.4,2.0,2.8,1.6,3.2,3.7,1.25)) {
                for(vy in doubleArrayOf(.75,1.15,.4,1.5,1.9,2.25,2.6,3.0)) {
                    if(vy>PhysicsIntegrator.G*dt*(if(options.advanced) .36 else .29)) continue
                    if(!options.advanced && vy>2.25) continue
                    val powered=power==ElementKind.SPRING || power==ElementKind.FLIPPER || power==ElementKind.SEESAW
                    val motor=if(powered) .85 else 0.0
                    val target=V2(side*vx,vy)
                    val passive=if(!powered) SurfaceContactSolver.solve(incoming.v,target) else null
                    val driven=if(powered) PoweredContact.solve(incoming.v,target,motor) else null
                    val normal=passive?.normal ?: driven?.normal ?: continue
                    val out=passive?.out ?: driven?.velocity ?: continue
                    val f=GravityFlight(e.t,end,BallState(incoming.p,out))
                    val next=f.at(end)
                    if(next.p.y>incoming.p.y-(if(small) .17 else .35) || (next.p-incoming.p).length<(if(small) .52 else .80) || next.v.y>=-1.0) continue
                    val kind=if(powered) power else if(!small && options.hinges && i%3==1) ElementKind.HINGE_PAD else ElementKind.ANGLED_PAD
                    val base=ContactPad(e.t,incoming.p,normal,radius,kind,e.beat,motorSpeed=motor,sizeScale=if(small) .70 else 1.0)
                    if(!separated(base,nearby) || !clear(travels.last(),listOf(base)) || !clear(f,nearby+base)) continue
                    var pad=if(powered) base else base.copy(kind=ElementKind.ANGLED_PAD)
                    if(kind==ElementKind.HINGE_PAD) {
                        for(amp in doubleArrayOf(.62,.40,.24)) {
                            val h=base.copy(hingeAmplitude=-side*amp)
                            if(clear(f,listOf(h))) {pad=h;break}
                        }
                    }
                    val railEntryPenalty=if(upcomingGuide) abs(next.p.x)*.25+ (if(abs(next.v.x)<.7) 2.0 else 0.0) else 0.0
                    val c=railEntryPenalty+abs(next.p.x-(pathTarget?:0.0))*(if(steer!=null) .85 else if(options.compact) .55 else .25)+ (steer?.let{abs(vy-(1.5+.9*sin(it.angle)))*.25}?:0.0)+abs(vx-targetVx)*(if(options.compact) .40 else .18)+abs(vy-targetVy)*(if(options.advanced) .32 else .12)+
                        (if(side!=aim) 2.0 else 0.0)+abs(normal.x)*.15+(if(wantPower && !powered) 4.0 else 0.0)
                    if(c<cost) {cost=c;best=pad to f}
                }
            }
            // Never silently replace an impossible physical course with an authored spline.
            val (pad,f)=best ?: return null
            pads.add(pad);travels.add(f);incoming=f.at(end);sinceRail++;sinceCarrier++
            if(pad.kind==ElementKind.SPRING || pad.kind==ElementKind.FLIPPER || pad.kind==ElementKind.SEESAW) poweredCount++
        }
        if(pads.isEmpty()) return null
        val course=PhysicsCourse(travels,pads,rails,radius,beats.size,pads.count{it.beat>=0}+rails.count{r->events.any{it.beat>=0 && abs(it.t-r.start)<1e-7}}+carriers.count{r->events.any{it.beat>=0 && abs(it.t-r.start)<1e-7}}+linear.count{r->events.any{it.beat>=0 && abs(it.t-r.start)<1e-7}},options.advanced,carriers,linear)
        if(!options.musicSync) return course
        return PhysicsCourse(travels,pads,rails,radius,beats.size,course.scoredContacts,options.advanced,carriers,linear,MusicContactClock.cues(course,beats,weights),options.compact)
    }
}
