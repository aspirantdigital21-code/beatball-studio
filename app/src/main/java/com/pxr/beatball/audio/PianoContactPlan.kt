package com.pxr.beatball.audio

import kotlin.math.*

/** Piano-only contact policy. Every selected time is an original score onset.
 * Weighted interval scheduling avoids greedily dropping a nearby lead note.
 * No resampling, fabricated beats, or changes to the rendered score. */
internal object PianoContactPlan {
    data class Cue(val sample:Long,val strength:Double,val kind:MusicKind,val priority:Double,val pitches:List<Int>)
    fun isPiano(map:MusicMap?)=map?.pocketScore?.style=="Song to Piano"
    fun cues(score:PocketScore):List<Cue>{
        require(score.sampleRate==44100)
        return score.notes.filter{it.startSample in 0 until score.samples}.groupBy{it.startSample}.toSortedMap().map{(sample,chord)->
            val lead=chord.filter{it.role==PocketRole.MELODY && !it.generated}
            val observed=chord.filter{!it.generated}
            val representative=lead.ifEmpty{observed}.ifEmpty{chord}.maxByOrNull{it.velocity}!!
            val kind=when(representative.role){PocketRole.BASS->MusicKind.BASS;PocketRole.PERCUSSION->MusicKind.PERCUSSION;else->MusicKind.MELODY}
            val strength=representative.velocity/127.0
            val priority=1.0+strength+if(lead.isNotEmpty())1.35 else if(observed.isNotEmpty()).25 else -.45
            Cue(sample,strength,kind,priority,chord.map{it.pitch}.distinct().sorted())
        }
    }
    /** All exact rendered onset groups, including notes omitted by physical scheduling. */
    fun visualNotes(score:PocketScore):List<MusicalNote> =
        cues(score).map{MusicalNote(time(it),it.strength,it.kind)}

    fun choose(score:PocketScore,minGap:Double):List<Cue>{
        val all=cues(score)
        if(all.size<2)return all
        val gap=ceil(minGap*score.sampleRate-1e-8).toLong().coerceAtLeast(1)
        val previous=IntArray(all.size)
        var k=-1
        for(i in all.indices){
            while(k+1<i && all[i].sample-all[k+1].sample>=gap)k++
            previous[i]=k
        }
        val best=DoubleArray(all.size+1);val take=BooleanArray(all.size)
        for(i in all.indices){
            val phraseStart=i==0 || all[i].sample-all[i-1].sample>=score.sampleRate*.7
            val weight=all[i].priority+if(phraseStart)2.0 else 0.0
            val candidate=best[previous[i]+1]+weight
            if(candidate>=best[i]){best[i+1]=candidate;take[i]=true}else best[i+1]=best[i]
        }
        val result=ArrayList<Cue>();var i=all.lastIndex
        while(i>=0){if(take[i]){result.add(all[i]);i=previous[i]}else i--}
        return result.asReversed()
    }
    fun gap(radius:Double,planar:Boolean):Double =
        (if(planar).26 else .36)+(radius-.17).coerceIn(0.0,.13)*.5
    fun time(cue:Cue)=cue.sample/44100.0
}
