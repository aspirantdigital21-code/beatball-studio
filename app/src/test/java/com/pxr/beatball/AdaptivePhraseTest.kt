package com.pxr.beatball

import com.pxr.beatball.audio.*
import com.pxr.beatball.engine.*
import com.pxr.beatball.mechanicsv2.*
import com.pxr.beatball.mechanicsv2.PlanarPhysicsCourse.Mode
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class AdaptivePhraseTest {
    @Test fun softPhraseGroupsInteriorNotesWithoutSwallowingStrongAccents(){
        val notes=(0..8).map{MusicalNote(.2+it*.5,.55,MusicKind.MELODY)}+
            (0..4).map{MusicalNote(4.7+it*.5,.9,MusicKind.PERCUSSION)}
        val map=MusicMap(7.0,notes,emptyList(),emptyList(),120)
        val d=AdaptiveMusicDirector(map)
        assertTrue(d.canJoinGuide(.2,2.2))
        assertFalse(d.canJoinGuide(3.2,5.2))
        val times=notes.map{it.time}.toDoubleArray()
        val c=requireNotNull(PlanarPhysicsCourse.build(Timeline(times,PathStyle.WAVE,music=map),.17,
            PhysicsOptions(enabled=true,adaptiveMusic=true)))
        assertTrue(c.transfers.any{it.mode==Mode.CURVED_ROLL && it.b.time-it.a.time>=1.0})
        assertTrue(c.pads.size<notes.size)
        assertTrue(c.transfers.any{it.mode==Mode.HOP && it.a.time>=4.7})
        assertTrue(c.pads.all{p->times.any{abs(it-p.time)<1e-8}})
    }
    @Test fun guideClassificationDoesNotEraseSilenceOrArticulatedRhythm(){
        val notes=(0..8).map{MusicalNote(it*.25,.85,MusicKind.MELODY)}
        val frames=(0..20).map{MusicalFrame(it*.1,.75,440.0,.55,.65,false)}
        val map=MusicMap(2.1,notes,frames,listOf(QuietSpan(1.25,1.5)),120)
        val d=AdaptiveMusicDirector(map)
        assertEquals(AdaptiveMusicDirector.Feel.BEAT,d.at(.0,1.0).feel)
        assertFalse(d.canJoinGuide(.75,1.75))
    }
    @Test fun joinedRailsHaveMatchingVelocity(){
        val a=PlanarPhysicsCourse.Pad(0.0,0.0,0.0,.5,MusicKind.MELODY)
        val b=PlanarPhysicsCourse.Pad(1.5,1.3,0.4,.5,MusicKind.MELODY)
        val c=PlanarPhysicsCourse.Pad(3.0,2.7,.2,.5,MusicKind.MELODY)
        val angle=.10
        val speed=.60
        val left=PlanarPhysicsCourse.Transfer(a,b,Mode.CURVED_ROLL,0.0,exitAngle=angle,exitSpeed=speed)
        val right=PlanarPhysicsCourse.Transfer(b,c,Mode.CURVED_ROLL,1.5,entryAngle=angle,entrySpeed=speed)
        val h=1e-5
        val p=left.center(1.5-h);val q=right.center(1.5+h)
        assertEquals((b.x-p.x)/h,(q.x-b.x)/h,1e-3)
        assertEquals((b.y-p.y)/h,(q.y-b.y)/h,1e-3)
        assertEquals(speed,hypot((q.x-b.x)/h,(q.y-b.y)/h),1e-3)
    }
}
