package com.pxr.beatball

import com.pxr.beatball.audio.*
import com.pxr.beatball.engine.*
import com.pxr.beatball.mechanicsv2.*
import org.junit.Assert.*
import org.junit.Test

class AdaptiveStabilityTest {
    @Test fun strongRhythmWinsNarrowContactSelectionWindow(){
        val notes=listOf(MusicalNote(0.0,.9,MusicKind.MELODY),MusicalNote(.30,.85,MusicKind.MELODY),
            MusicalNote(.35,.75,MusicKind.PERCUSSION),MusicalNote(.85,.8,MusicKind.MELODY))
        val map=MusicMap(1.2,notes,emptyList(),emptyList())
        val director=AdaptiveMusicDirector(map)
        val selected=MusicContactClock.contacts(notes.map{it.time}.toDoubleArray(),notes.map{director.priority(it)}.toDoubleArray(),.17,true)
        assertTrue(selected.any{it.t==.35})
        assertFalse(selected.any{it.t==.30})
    }
    @Test fun staticFloorRailsAreCachedWithStableGeometry(){
        val times=DoubleArray(10){.2+it*.6}
        val map=MusicMap(6.5,times.map{MusicalNote(it,.55,MusicKind.MELODY)},emptyList(),emptyList())
        val course=requireNotNull(PlanarPhysicsCourse.build(Timeline(times,PathStyle.WAVE,music=map),.17,PhysicsOptions(enabled=true,musicFirst=true,rails=true)))
        val cache=PlanarHardware.Cache(course)
        val rail=course.transfers.indexOfFirst{it.mode==PlanarPhysicsCourse.Mode.ROLL}
        assertTrue(rail>=0)
        val prefix="floor:$rail:rail:"
        val a=cache.visible(.1,0.0,0.0,10.0).filter{it.id.startsWith(prefix)}
        val b=cache.visible(2.1,0.0,0.0,10.0).filter{it.id.startsWith(prefix)}
        assertTrue(a.isNotEmpty())
        assertEquals(a,b)
        assertSame(a.first(),b.first())
    }
}
