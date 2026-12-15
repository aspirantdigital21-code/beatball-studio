package com.pxr.beatball

import com.pxr.beatball.audio.*
import org.junit.Assert.*
import org.junit.Test

class PianoIntelligenceTest {
    private fun note(a:Long,b:Long,p:Int,v:Int=90,role:PocketRole=PocketRole.MELODY)=
        PocketNote(a,b,p,v,"piano",if(role==PocketRole.BASS)2 else if(role==PocketRole.HARMONY)1 else 0,role,0.0,0.0)
    private fun score(notes:List<PocketNote>)=PocketScore("Song to Piano",120,0L,44100,132300,notes,emptyList(),false,"")
    @Test fun faithfulKeepsEverySourceNoteAndClock(){
        val original=score(listOf(note(100,9000,60),note(100,9000,64,80,PocketRole.HARMONY),note(60000,69000,66)))
        val result=PianoIntelligence.arrange(original,PianoIntelligence.Preset.FAITHFUL)
        assertEquals(original.notes,result.notes)
        assertEquals(original.samples,result.samples)
        assertEquals(2,result.sections.size)
    }
    @Test fun chordEvidenceCreatesBassOnlyAtObservedOnset(){
        val original=score(listOf(note(1000,13000,72),note(1000,13000,64,90,PocketRole.HARMONY),
            note(1000,13000,67,90,PocketRole.HARMONY),note(60000,74000,74)))
        val analysis=PianoIntelligence.analyze(original)
        assertEquals("C",analysis.chords.first().label)
        val result=PianoIntelligence.arrange(original,PianoIntelligence.Preset.FULL)
        val bass=result.notes.filter{it.generated}
        assertEquals(1,bass.size)
        assertEquals(36,bass.single().pitch)
        assertEquals(1000L,bass.single().startSample)
        assertTrue(bass.single().endSample<=13000)
        assertTrue(result.notes.any{it.pitch==72 && it.startSample==1000L && it.role==PocketRole.MELODY})
        assertTrue(result.notes.any{it.pitch==74 && it.startSample==60000L && it.role==PocketRole.MELODY})
        assertTrue(result.notes.none{it.startSample in 13001L until 60000L})
    }
    @Test fun sparseEvidenceDoesNotInventHarmonyOrForceKey(){
        val original=score(listOf(note(100,12000,61),note(18000,28000,61)))
        val analysis=PianoIntelligence.analyze(original)
        assertNull(analysis.key)
        assertTrue(analysis.chords.isEmpty())
        assertTrue(PianoIntelligence.arrange(original,PianoIntelligence.Preset.FULL).notes.none{it.generated})
    }
    @Test fun pedalNeverCrossesRestAndMidiHasControllerEvents(){
        val original=score(listOf(note(1000,12000,60),note(13000,20000,62),note(70000,82000,64)))
        val result=PianoIntelligence.arrange(original,PianoIntelligence.Preset.ROMANTIC)
        assertTrue(result.pedals.isNotEmpty())
        assertTrue(result.pedals.none{it.startSample<20000 && it.endSample>20000})
        val ends=PianoIntelligence.effectiveEnds(result)
        val first=result.notes.first{it.pitch==60}
        assertEquals(20000L,ends[first]!!)
        val midi=PianoArrangement.midi(result)
        assertTrue(midi.indices.dropLast(2).any{i->(midi[i].toInt() and 255)==0xb0 && midi[i+1].toInt()==64 && midi[i+2].toInt()==127})
        assertTrue(midi.indices.dropLast(2).any{i->(midi[i].toInt() and 255)==0xb0 && midi[i+1].toInt()==64 && midi[i+2].toInt()==0})
    }
}
