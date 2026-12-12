package com.pxr.beatball

import com.pxr.beatball.audio.*
import com.pxr.beatball.mechanicsv2.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class MusicFirstEngineTest {
    @Test fun audioAnalysisFindsMelodyAndActualQuietSpan() {
        val rate=16000
        val pcm=FloatArray(rate*3){i->
            val t=i.toDouble()/rate
            when {
                t in .25..1.0 -> (.45*sin(2*PI*220*t)).toFloat()
                t in 1.50..2.60 -> (.45*sin(2*PI*330*t)).toFloat()
                else -> 0f
            }
        }
        val map=MusicIntelligence.analyze(pcm,rate)
        assertEquals(3.0,map.duration,1e-9)
        assertTrue(map.silence.any{it.start in .95..1.08 && it.end in 1.43..1.56})
        assertTrue(map.frameAt(1.25)!!.quiet)
        assertTrue(abs(map.frameAt(.55)!!.pitchHz-220)<25)
        assertTrue(abs(map.frameAt(1.85)!!.pitchHz-330)<25)
        assertTrue(map.notes.any{it.kind==MusicKind.PHRASE && abs(it.time-1.50)<.05})
        assertTrue(map.notes.none{it.time in 1.10..1.40})
        val notes=map.select(MusicMode.COMBINED,75)
        assertTrue(notes.zipWithNext().all{(a,b)->b.time>a.time})
    }
    @Test fun musicFirstUsesScoredTimestampsAndCanAttemptDenserContacts() {
        val beats=DoubleArray(96){it*.25}
        val weights=DoubleArray(beats.size){.8}
        val map=MusicIntelligence.fromScore(beats,weights,24.0)
        val c=requireNotNull(MechanicalCourseBuilder.build(beats,.17,2L,
            PhysicsOptions(enabled=true,rails=false,hinges=true,musicFirst=true),weights,map))
        assertTrue(c.musicalMap===map)
        assertTrue(c.musicCues.isNotEmpty())
        assertTrue(c.pads.size>10)
        assertTrue(c.musicCues.filter{it.scored}.all{MusicContactClock.isBeat(beats,it.t)})
        assertTrue(c.musicCues.filter{it.scored}.map{it.t}.distinct().size>beats.size/3)
        val dense=DoubleArray(30){it*.30}
        assertTrue(MusicContactClock.contacts(dense,DoubleArray(30){1.0},.17,true).count{it.beat>=0}>
            MusicContactClock.contacts(dense,DoubleArray(30){1.0},.17,false).count{it.beat>=0})
    }
    @Test fun endingCatchSettlesWithoutManufacturedRelease() {
        val state=BallState(V2(0.0,0.0),V2(2.4,-5.7))
        val end=requireNotNull(LinearCarrier.ending(1.0,2.0,state,.17))
        assertEquals(state,end.at(1.0))
        assertTrue(end.at(1.4).v.length<1e-8)
        assertEquals(end.at(1.4),end.at(2.0))
        assertEquals(0.0,end.gap(2.5),1e-9)
        val c=PhysicsCourse(listOf(end),emptyList(),emptyList(),.17,1,1,linear=listOf(end))
        assertEquals(end.at(2.0),c.at(3.0))
        assertTrue(MusicContactClock.cues(c,doubleArrayOf(1.0),doubleArrayOf(1.0)).none{it.kind=="release"})
    }
    @Test fun manualZoomNeverChangesWithTimeAndLoopHardwareDoesNotPopAtEntry() {
        val initial=BallState(V2(0.0,0.0),V2(3.0,-9.0))
        val loop=requireNotNull(LoopRail.create(1.0,1.5,initial,.17))
        val c=PhysicsCourse(listOf(loop),emptyList(),listOf(loop),.17,2,2)
        val world=PersistentHardware(c)
        val before=world.visible(.9,0.0,0.0,7.1)
        val during=world.visible(1.2,0.0,0.0,7.1)
        val after=world.visible(1.6,0.0,0.0,7.1)
        assertTrue(before.size>64)
        assertEquals(before.map{it.id},during.map{it.id})
        assertEquals(before.map{it.id},after.map{it.id})
        for(z in listOf(.5f,1f,2f,3f)) {
            val a=ManualPhysicsCamera.at(c,1.0,z,.52)
            val b=ManualPhysicsCamera.at(c,1.4,z,.52)
            assertEquals(7.1/z,a.distance,1e-9)
            assertEquals(a.distance,b.distance,1e-9)
        }
    }
}
