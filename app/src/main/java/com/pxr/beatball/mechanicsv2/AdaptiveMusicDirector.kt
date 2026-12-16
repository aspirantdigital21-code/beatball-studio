package com.pxr.beatball.mechanicsv2

import com.pxr.beatball.audio.*
import com.pxr.beatball.engine.PathStyle
import kotlin.math.*

/** Local music evidence, independent of renderer and the source audio clock.
 * Silence and soft sustained audio are deliberately different states. */
internal class AdaptiveMusicDirector(private val map:MusicMap) {
    enum class Feel { SILENCE, SOFT, MELODY, SUSTAIN, BEAT, DROP }
    data class Decision(val feel:Feel,val family:PathStyle,val motion:Double,val trend:Double=0.0,val phrase:Double=0.0,val curvature:Double=1.0) {
        val guide get()=feel==Feel.SOFT || feel==Feel.MELODY || feel==Feel.SUSTAIN
        val impact get()=feel==Feel.BEAT || feel==Feel.DROP
    }
    private val notes=map.notes.sortedBy{it.time}
    private val times=notes.map{it.time}.toDoubleArray()
    private val phrases=notes.filter{it.kind==MusicKind.PHRASE}.map{it.time}.toDoubleArray()
    fun phraseWeight(t:Double):Double {
        val k=phrases.binarySearch(t);if(k>=0)return 1.0
        val i=-k-1
        val distance=min(if(i>0)abs(t-phrases[i-1]) else Double.POSITIVE_INFINITY,
            if(i<phrases.size)abs(t-phrases[i]) else Double.POSITIVE_INFINITY)
        if(distance>=.65)return 0.0
        val u=1-distance/.65
        return u*u*(3-2*u)
    }
    /** Auto framing only widens gently; manual zoom remains unchanged. */
    fun cameraScale(t:Double):Float {
        val e=map.energyAround(t-.45,t+.45)
        return (1.0+.045*phraseWeight(t)+.035*e.trend.coerceIn(0.0,1.0)).toFloat()
    }
    fun holdLaunch(a:Double,b:Double):Double {
        val normal=max(a,b-.55)
        val end=map.silence.filter{it.start<b && it.end>a}.maxOfOrNull{it.end}?:return normal
        // Hold through the rest when at least a safe minimum launch window remains.
        return if(b-end>=.26)max(normal,end) else normal
    }
    fun at(a:Double,b:Double):Decision {
        val end=max(a,b)
        if(map.silence.any{min(end,it.end)-max(a,it.start)>=min(.10,(end-a)*.50) && min(end,it.end)>max(a,it.start)})
            return Decision(Feel.SILENCE,PathStyle.WAVE,.25)
        val frames=(0..8).mapNotNull{map.frameAt(a+(end-a)*it/8)}
        val energy=if(frames.isEmpty()) .45 else frames.map{it.energy}.average()
        val tonal=if(frames.isEmpty()) .0 else frames.map{it.tonal}.average()
        val quiet=frames.isNotEmpty() && frames.count{it.quiet}>=6
        if(quiet)return Decision(Feel.SILENCE,PathStyle.WAVE,.25)
        val k=times.binarySearch(a-.035)
        val start=if(k>=0)k else -k-1
        val local=ArrayList<MusicalNote>()
        var i=start
        while(i<notes.size && notes[i].time<=end+.035){local.add(notes[i]);i++}
        val strong=local.filter{it.strength>=.62 && it.kind in listOf(MusicKind.BASS,MusicKind.PERCUSSION,MusicKind.ATTACK,MusicKind.DROP)}
        val attackRate=local.count{it.kind!=MusicKind.PHRASE && it.strength>=.50}/max(.30,end-a+.10)
        val rhythm=if(frames.isEmpty()) 0.0 else frames.map{it.rhythm}.average()
        val distinctMelody=local.count{it.kind==MusicKind.MELODY && it.strength>=.70}
        val articulated=local.count{it.kind!=MusicKind.PHRASE && it.strength>=.72}
        val midAttacks=local.count{it.time>a+.035 && it.time<end-.035 && it.kind!=MusicKind.PHRASE && it.strength>=.65}
        val base=when {
            strong.any{it.kind==MusicKind.DROP}->Decision(Feel.DROP,PathStyle.BASS_DROP,1.0)
            strong.isNotEmpty()->Decision(Feel.BEAT,PathStyle.ZIGZAG,.95)
            frames.isNotEmpty() && (rhythm>.35 || energy>.32) && (attackRate>=4.0 || distinctMelody>=2 && energy>.52)->Decision(Feel.BEAT,PathStyle.DOUBLE_STEP,.85)
            energy<.16 && frames.isNotEmpty()->Decision(Feel.SOFT,PathStyle.RIVER,.45)
            tonal>.22 && end-a>=.60 && midAttacks==0 && local.size<=2 && rhythm<.30->Decision(Feel.SUSTAIN,PathStyle.BEZIER,.58)
            articulated>=2 && (end-a<.85 || midAttacks>0) -> Decision(Feel.BEAT,PathStyle.WAVE,.80)
            local.any{it.kind==MusicKind.MELODY} || tonal>.24->Decision(Feel.MELODY,PathStyle.WAVE,.68)
            else->Decision(Feel.BEAT,PathStyle.DOUBLE_STEP,.80)
        }
        val e=map.energyAround(a,end)
        val phrase=max(phraseWeight(a),phraseWeight(end))
        val intensity=(base.motion*(1.0+.30*e.trend.coerceIn(-.65,.65))).coerceIn(.20,1.0)
        return base.copy(motion=intensity,trend=e.trend,phrase=phrase,curvature=(1.0+.25*phrase+.22*e.trend).coerceIn(.65,1.35))
    }
    // Reserve a continuous guide only across a soft phrase with no protected
    // accent or silence. Musical notes remain in the audio and source map.
    fun priority(n:MusicalNote):Double = n.strength + when(n.kind){
        MusicKind.DROP -> .8
        MusicKind.PERCUSSION,MusicKind.BASS -> .45
        MusicKind.ATTACK -> .25
        else -> 0.0
    }
    fun protectedBetween(a:Double,b:Double):Boolean=notes.any{it.time>a+.035 && it.time<b-.035 && (it.kind==MusicKind.PHRASE || it.kind==MusicKind.DROP || it.strength>=.72 || (it.kind in listOf(MusicKind.BASS,MusicKind.PERCUSSION,MusicKind.ATTACK) && it.strength>=.62))}
    fun canJoinGuide(a:Double,b:Double):Boolean {
        if(b-a>2.4 || b<=a || map.silence.any{it.start<b-.025 && it.end>a+.025})return false
        if(!at(a,b).guide || protectedBetween(a,b))return false
        return notes.none{it.time>a+.035 && it.time<b-.035 &&
            (it.kind==MusicKind.PHRASE || it.kind==MusicKind.DROP ||
            (map.frames.isNotEmpty() && it.kind==MusicKind.MELODY && it.strength>=.72 && (map.frameAt(it.time)?.energy?:0.0)>.25) ||
            it.strength>=.62 && it.kind in listOf(MusicKind.BASS,MusicKind.PERCUSSION,MusicKind.ATTACK))}
    }
    fun isQuiet(t:Double)=map.quietAt(t)
    fun usable(note:MusicalNote)=!isQuiet(note.time)
}
