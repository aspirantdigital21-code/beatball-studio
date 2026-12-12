package com.pxr.beatball.mechanicsv2

import kotlin.math.*

/** Real detected beat times are never warped. Dense notes remain in the score;
 * physical contacts select feasible anchors, and machine releases prefer exact notes. */
internal object MusicContactClock {
    data class Note(val t:Double,val beat:Int)
    fun contacts(beats:DoubleArray,weights:DoubleArray,radius:Double,fast:Boolean=false):List<Note> {
        val out=ArrayList<Note>()
        if(beats.isEmpty()) return out
        val minGap=if(fast) (.26+(radius-.17).coerceAtLeast(0.0)*.5).coerceIn(.26,.34)
            else (.36+(radius-.17).coerceAtLeast(0.0)*.5).coerceIn(.36,.43)
        out.add(Note(beats[0],0))
        var i=1
        while(i<beats.size) {
            val last=out.last().t
            while(i<beats.size && beats[i]-last<minGap) i++
            if(i>=beats.size) break
            var best=i
            // Prefer a stronger onset only within a narrow feasible window.
            for(j in i+1 until beats.size) {
                if(beats[j]-beats[i]>.075 || beats[j]-last>.64) break
                if(weights.getOrElse(j){1.0}>weights.getOrElse(best){1.0}+.18) best=j
            }
            val dt=beats[best]-last
            val n=ceil(dt/.80).toInt().coerceAtLeast(1)
            for(k in 1 until n) out.add(Note(last+dt*k/n,-1))
            out.add(Note(beats[best],best))
            i=best+1
        }
        return out
    }
    fun releases(beats:DoubleArray,start:Double,end:Double,minHold:Double,maxHold:Double,minFlight:Double,ideal:Double):List<Double> {
        val low=start+minHold;val high=min(start+maxHold,end-minFlight)
        if(high<low) return emptyList()
        return beats.filter{it>=low-1e-8 && it<=high+1e-8}.sortedBy{abs(it-ideal)}
    }
    fun isBeat(beats:DoubleArray,t:Double,tolerance:Double=.00001):Boolean {
        val i=beats.binarySearch(t)
        if(i>=0) return true
        val j=-i-1
        return (j<beats.size && abs(beats[j]-t)<=tolerance) || (j>0 && abs(beats[j-1]-t)<=tolerance)
    }
    data class Cue(val t:Double,val strength:Double,val kind:String,val scored:Boolean=false)
    fun cues(course:PhysicsCourse,beats:DoubleArray,weights:DoubleArray):List<Cue> {
        fun weight(t:Double):Double {
            val i=beats.binarySearch(t)
            return if(i>=0) weights.getOrElse(i){1.0}.coerceIn(.25,1.0) else .35
        }
        val cues=ArrayList<Cue>()
        for(p in course.pads) cues.add(Cue(p.time,weight(p.time),"impact"))
        for(r in course.rails) {cues.add(Cue(r.start,weight(r.start),"rail entry"));cues.add(Cue(r.end,weight(r.end),"rail exit"))}
        val machines:List<Travel> = course.carriers+course.linear
        for(m in machines) {
            cues.add(Cue(m.start,weight(m.start),"capture"))
            if(m !is LinearCarrier || !m.terminal) cues.add(Cue(m.end,weight(m.end),"release"))
        }
        return cues.map{it.copy(scored=isBeat(beats,it.t))}.sortedBy{it.t}
    }
}
