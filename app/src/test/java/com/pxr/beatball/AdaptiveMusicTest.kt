package com.pxr.beatball

import com.pxr.beatball.audio.*
import com.pxr.beatball.engine.*
import com.pxr.beatball.mechanicsv2.*
import com.pxr.beatball.mechanicsv2.AdaptiveMusicDirector.Feel
import com.pxr.beatball.mechanicsv2.PlanarPhysicsCourse.Mode
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class AdaptiveMusicTest {
    @Test fun distinguishesSoftSilenceSustainAndStrongBeats(){
        fun map(kind:MusicKind,energy:Double,tonal:Double,quiet:Boolean=false)=MusicMap(2.0,
            listOf(MusicalNote(.2,.8,kind),MusicalNote(1.0,.8,kind)),
            (0..20).map{MusicalFrame(it*.1,energy,220.0,tonal,.1,quiet)},
            if(quiet)listOf(QuietSpan(.0,2.0)) else emptyList())
        assertEquals(Feel.SOFT,AdaptiveMusicDirector(map(MusicKind.MELODY,.10,.2)).at(.2,1.0).feel)
        assertEquals(Feel.SUSTAIN,AdaptiveMusicDirector(map(MusicKind.MELODY,.4,.6)).at(.2,1.0).feel)
        assertEquals(Feel.BEAT,AdaptiveMusicDirector(map(MusicKind.PERCUSSION,.8,.1)).at(.2,1.0).feel)
        assertEquals(Feel.DROP,AdaptiveMusicDirector(map(MusicKind.DROP,.8,.1)).at(.2,1.0).feel)
        assertEquals(Feel.SILENCE,AdaptiveMusicDirector(map(MusicKind.MELODY,.0,.0,true)).at(.2,1.0).feel)
    }
    @Test fun adaptiveFloorChangesMechanismsButPreservesSourceTimes(){
        val notes=listOf(.2,.8,1.4,2.0,2.6,3.2,4.6,5.2,5.8).map{
            MusicalNote(it,if(it>=4.6).85 else .55,if(it>=4.6)MusicKind.PERCUSSION else MusicKind.MELODY)
        }
        val times=notes.map{it.time}.toDoubleArray()
        val map=MusicMap(6.5,notes,emptyList(),listOf(QuietSpan(2.75,4.05)),100)
        val tl=Timeline(times,PathStyle.WAVE,music=map)
        val old=PhysicsOptions(enabled=true,musicFirst=true)
        val original=requireNotNull(PlanarPhysicsCourse.build(tl,.17,old))
        assertFalse(original.transfers.any{it.mode==Mode.CURVED_ROLL})
        val course=requireNotNull(PlanarPhysicsCourse.build(tl,.17,old.copy(adaptiveMusic=true)))
        assertTrue(course.transfers.any{it.mode==Mode.CURVED_ROLL})
        assertTrue(course.transfers.any{it.mode==Mode.HOLD_HOP})
        assertTrue(course.transfers.any{it.mode==Mode.HOP && it.a.time>=4.6})
        assertFalse(course.pads.any{it.time in 2.8..4.0})
        for(p in course.pads){
            assertTrue(times.any{abs(it-p.time)<1e-9})
            val pose=course.at(p.time)
            assertEquals(p.x,pose.x,1e-8);assertEquals(p.y,pose.y,1e-8)
            assertEquals(0.0,pose.lift,1e-8)
        }
        val rail=course.transfers.first{it.mode==Mode.CURVED_ROLL}
        assertTrue(PlanarHardware.pieces(rail,1,rail.a.time,.17).size>=48)
        assertEquals(0.0,rail.center((rail.a.time+rail.b.time)*.5).z,1e-8)
        assertEquals(original.pads,requireNotNull(PlanarPhysicsCourse.build(tl,.17,old)).pads)
    }
}
