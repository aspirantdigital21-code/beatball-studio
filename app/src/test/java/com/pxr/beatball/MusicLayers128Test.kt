package com.pxr.beatball

import com.pxr.beatball.audio.*
import com.pxr.beatball.engine.*
import com.pxr.beatball.mechanicsv2.*
import org.junit.Assert.*
import org.junit.Test

class MusicLayers128Test {
    @Test fun fastOnsetsKeepExactVisualTimesAndFeasiblePhysicalSpacing(){
        for(interval in listOf(.125,.0625)){
            val times=DoubleArray(48){.2+it*interval}
            val map=MusicMap(4.0+times.last(),times.map{MusicalNote(it,.8,MusicKind.PERCUSSION)},emptyList(),emptyList())
            val primary=MusicContactClock.contacts(times,DoubleArray(times.size){.8},.17,true,fillGaps=false).map{it.t}.toDoubleArray()
            assertTrue(primary.asList().zipWithNext().all{(a,b)->b-a>=.26-1e-9})
            val track=MusicContactClock.visualTrack(map,primary,primary)
            assertEquals(times.toList(),track.events.map{it.t})
            val secondary=track.events.filter{!it.primary}
            assertTrue(secondary.isNotEmpty())
            assertTrue(secondary.all{it.padTime in primary.toList() && !it.muted})
            for(e in secondary){
                assertTrue(track.padGlow(requireNotNull(e.padTime),e.t)>0f)
                assertFalse(MusicContactClock.isBeat(primary,e.t,1e-8))
            }
            assertEquals(times.size,track.events.size)
        }
    }
    @Test fun pianoOrnamentsUseExactSampleClock(){
        val notes=(0..20).map{i->PocketNote(4410L+i*2756L,4410L+i*2756L+1000,60+i%5,90,"piano",0,PocketRole.MELODY,0.0,0.0)}
        val score=PocketScore("Song to Piano",120,0L,44100,44100L*3,notes,emptyList(),false,"")
        val map=PianoArrangement.map(score)
        val primary=PianoContactPlan.choose(score,.26).map{PianoContactPlan.time(it)}.toDoubleArray()
        val track=MusicContactClock.visualTrack(map,primary,primary)
        assertEquals(PianoContactPlan.cues(score).map{PianoContactPlan.time(it)},track.events.map{it.t})
        assertTrue(track.events.any{!it.primary})
    }
    @Test fun silentSpansHoldAndSuppressFalseVisualHits(){
        val notes=listOf(.2,.8,1.6,2.0,3.0,3.6,4.2).map{MusicalNote(it,.8,MusicKind.PERCUSSION)}
        val map=MusicMap(5.0,notes,emptyList(),listOf(QuietSpan(1.1,2.5)))
        val c=requireNotNull(PlanarPhysicsCourse.build(Timeline(notes.map{it.time}.toDoubleArray(),PathStyle.WAVE,music=map),.17,
            PhysicsOptions(enabled=true,adaptiveMusic=true)))
        assertTrue(c.pads.none{map.quietAt(it.time)})
        val hold=c.transfers.first{it.a.time<1.1 && it.b.time>=2.5}
        assertEquals(PlanarPhysicsCourse.Mode.HOLD_HOP,hold.mode)
        assertTrue(hold.flightLaunch>=2.5)
        assertEquals(hold.center(hold.a.time),hold.center(2.0))
        val primary=c.pads.map{it.time}.toDoubleArray()
        val track=MusicContactClock.visualTrack(map,primary,primary)
        assertTrue(track.events.filter{map.quietAt(it.t)}.all{it.muted})
        assertEquals(0f,track.pulse(2.0),0f)
        assertEquals(0f,track.pulse(1.1),0f)
    }
    @Test fun phraseAndEnergyTrendChangeChoreographyDeterministically(){
        fun map(trend:Double)=MusicMap(3.0,listOf(MusicalNote(.8,.8,MusicKind.PERCUSSION),MusicalNote(1.0,1.0,MusicKind.PHRASE)),
            (0..30).map{MusicalFrame(it*.1,.5,220.0,.15,.3,false,trend)},emptyList())
        val rising=AdaptiveMusicDirector(map(.5));val falling=AdaptiveMusicDirector(map(-.5))
        val a=rising.at(.8,1.2);val b=falling.at(.8,1.2)
        assertTrue(a.motion>b.motion)
        assertTrue(a.curvature>b.curvature)
        assertEquals(a,rising.at(.8,1.2))
        assertTrue(rising.cameraScale(1.0)>rising.cameraScale(2.0))
        assertTrue(rising.cameraScale(1.0)>=1f)
    }
}
