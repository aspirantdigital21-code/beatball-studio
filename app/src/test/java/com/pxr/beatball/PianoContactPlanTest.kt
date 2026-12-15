package com.pxr.beatball

import com.pxr.beatball.audio.*
import com.pxr.beatball.engine.*
import com.pxr.beatball.mechanicsv2.*
import org.junit.Assert.*
import org.junit.Test

class PianoContactPlanTest {
    private fun n(t:Double,p:Int,role:PocketRole=PocketRole.MELODY,v:Int=85)=
        PocketNote((t*44100).toLong(),(t*44100).toLong()+4410,p,v,"piano",0,role,0.0,0.0)
    private fun score(notes:List<PocketNote>)=PocketScore("Song to Piano",120,0L,44100,44100L*5,notes,emptyList(),false,"")
    @Test fun chordsGroupAndLeadWinsDenseCompetition(){
        val s=score(listOf(n(.1,60),n(.1,64,PocketRole.HARMONY),n(.42,48,PocketRole.BASS,120),n(.49,67),n(.90,69),n(1.4,71)))
        val all=PianoContactPlan.cues(s)
        assertEquals(5,all.size)
        assertEquals(listOf(60,64),all.first().pitches)
        val chosen=PianoContactPlan.choose(s,.26)
        assertTrue(chosen.any{it.sample==s.notes[3].startSample})
        assertFalse(chosen.any{it.sample==s.notes[2].startSample})
        assertTrue(chosen.zipWithNext().all{(a,b)->b.sample-a.sample>=11466})
        assertTrue(chosen.all{it in all})
        assertEquals(6,s.notes.size)
    }
    @Test fun planarPianoNeverCreatesRailOrSyntheticOnset(){
        val s=score(listOf(.2,.6,1.0,2.2,2.6,3.0).mapIndexed{i,t->n(t,60+i)})
        val map=PianoArrangement.map(s)
        val tl=PianoArrangement.timeline(map,PathStyle.WAVE,123,PathDesign())
        val options=PhysicsOptions(enabled=true,rails=true,hinges=true,advanced=true,rotary=true,machines=true,musicFirst=true,adaptiveMusic=true)
        val course=PlanarPhysicsCourse.build(tl,.17,options)
        assertNotNull(course)
        val c=course!!
        assertTrue(c.piano)
        assertTrue(c.transfers.all{it.mode==PlanarPhysicsCourse.Mode.HOP || it.mode==PlanarPhysicsCourse.Mode.HOLD_HOP})
        assertEquals(PianoContactPlan.choose(s,.26).map{PianoContactPlan.time(it)},c.pads.map{it.time})
        assertTrue(c.pads.indices.all{c.isScoredImpact(it)})
        assertEquals(5.0,c.duration,0.0)
        for(p in c.pads){val pose=c.at(p.time);assertEquals(p.x,pose.x,1e-8);assertEquals(p.y,pose.y,1e-8);assertEquals(0.0,pose.lift,1e-8)}
    }
    @Test fun geometrySelectionNeverInventsOnsets(){
        val s=score((0..18).map{n(.12+it*.14,60+it%8)})
        val all=PianoContactPlan.cues(s).map{it.sample}.toSet()
        for(radius in listOf(.10,.17,.30))for(planar in listOf(false,true)){
            val gap=PianoContactPlan.gap(radius,planar)
            val chosen=PianoContactPlan.choose(s,gap)
            assertTrue(chosen.all{it.sample in all})
            assertTrue(chosen.zipWithNext().all{(a,b)->(b.sample-a.sample)/44100.0>=gap-1e-9})
        }
    }
}
