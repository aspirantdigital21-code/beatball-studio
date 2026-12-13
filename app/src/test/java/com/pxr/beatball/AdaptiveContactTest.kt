package com.pxr.beatball

import com.pxr.beatball.audio.*
import com.pxr.beatball.engine.*
import com.pxr.beatball.mechanicsv2.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class AdaptiveContactTest {
    @Test fun articulatedMelodyIsNotClassifiedAsContinuousGuide(){
        val notes=(0..9).map{MusicalNote(.2+it*.4,.85,MusicKind.MELODY)}
        val map=MusicMap(4.5,notes,emptyList(),emptyList())
        val director=AdaptiveMusicDirector(map)
        assertEquals(AdaptiveMusicDirector.Feel.BEAT,director.at(.2,.6).feel)
        assertFalse(director.canJoinGuide(.2,1.8))
        val course=requireNotNull(PlanarPhysicsCourse.build(Timeline(notes.map{it.time}.toDoubleArray(),PathStyle.WAVE,music=map),.17,PhysicsOptions(enabled=true,adaptiveMusic=true)))
        assertTrue(course.transfers.all{it.mode==PlanarPhysicsCourse.Mode.HOP})
        assertEquals(notes.size,course.pads.size)
        assertTrue(course.pads.indices.all{course.isScoredImpact(it)})
        for(i in course.pads.indices) for(j in 0 until i){
            val a=course.pads[i];val b=course.pads[j]
            assertTrue(hypot(a.x-b.x,a.y-b.y)>=.62-1e-8)
        }
    }
    @Test fun softPhraseUsesPadsWithoutRailsOrFalseLanding(){
        val notes=(0..7).map{MusicalNote(.2+it*.6,.50,MusicKind.MELODY)}
        val map=MusicMap(5.0,notes,emptyList(),emptyList())
        val course=requireNotNull(PlanarPhysicsCourse.build(Timeline(notes.map{it.time}.toDoubleArray(),PathStyle.WAVE,music=map),.17,PhysicsOptions(enabled=true,adaptiveMusic=true)))
        assertTrue(course.transfers.all{it.mode==PlanarPhysicsCourse.Mode.HOP || it.mode==PlanarPhysicsCourse.Mode.HOLD_HOP})
        assertEquals(notes.size,course.pads.size)
        assertTrue(course.pads.indices.all{course.isScoredImpact(it)})
        for(tr in course.transfers)assertEquals(0.0,course.at(tr.b.time).lift,1e-9)
    }
}
