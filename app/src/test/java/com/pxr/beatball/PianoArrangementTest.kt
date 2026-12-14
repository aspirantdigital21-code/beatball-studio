package com.pxr.beatball

import com.pxr.beatball.audio.*
import com.pxr.beatball.engine.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.abs

class PianoArrangementTest {
    @Test fun decoderRecoversSimultaneousNotesAndRest(){
        val frames=Array(130){FloatArray(88)}
        val onsets=Array(130){FloatArray(88)}
        for(i in 10..30){frames[i][39]=.87f;frames[i][43]=.80f}
        onsets[10][39]=.9f;onsets[10][43]=.9f
        for(i in 85..110)frames[i][46]=.9f
        onsets[85][46]=.9f
        val notes=BasicPitchPiano.decode(frames,onsets,1.5,60)
        assertEquals(3,notes.size)
        assertEquals(setOf(60,64),notes.take(2).map{it.pitch}.toSet())
        assertEquals(10*256/22050.0,notes.first().start,1e-9)
        assertEquals(85*256/22050.0,notes.last().start,1e-9)
    }
    @Test fun exactClockRetainedAcrossModesAndPaths(){
        val raw=listOf(BasicPitchPiano.Note(.12345,.28,60,.90),BasicPitchPiano.Note(.12345,.31,64,.75),
            BasicPitchPiano.Note(.65,.9,67,.88),BasicPitchPiano.Note(1.55,1.7,72,.92))
        val score=PianoArrangement.arrange(raw,2.0,PianoArrangement.Mode.FULL)
        assertEquals(4,score.notes.size)
        val map=PianoArrangement.map(score)
        assertEquals(3,map.notes.size)
        assertEquals(score.notes.first().startSample/44100.0,map.notes.first().time,0.0)
        val a=PianoArrangement.timeline(map,PathStyle.WAVE,1,PathDesign())
        val b=PianoArrangement.timeline(map,PathStyle.LEAF,5,PathDesign(PathMode.PROCEDURAL))
        assertArrayEquals(a.beats,b.beats,0.0)
        assertTrue(map.silence.any{it.start<=.91 && it.end>=1.54})
        assertEquals(3,PianoArrangement.arrange(raw,2.0,PianoArrangement.Mode.PURE).notes.size)
    }
    @Test fun wavAndMidiHaveCorrectDurationAndNoteData(){
        val score=PianoArrangement.arrange(listOf(BasicPitchPiano.Note(.1,.30,60,.9),
            BasicPitchPiano.Note(.65,.82,67,.8)),1.2,PianoArrangement.Mode.PURE)
        val file=File.createTempFile("piano-test",".wav")
        try{
            PianoArrangement.render(score,file,PianoArrangement.Voice.GRAND,PianoArrangement.Mode.PURE)
            assertEquals(44+score.samples*4,file.length())
            val pcm=PocketScoreImporter.readWav(file)
            assertEquals(score.samples.toInt(),pcm.samples.size)
            assertTrue(pcm.samples.take(4000).all{it==0f})
            assertTrue(pcm.samples.any{abs(it)>.05})
            val midi=PianoArrangement.midi(score)
            assertEquals("MThd",String(midi,0,4,Charsets.US_ASCII))
            // Existing legacy MIDI parser has a documented 0.9 s intro.
            val parsed=MidiParser.parse(midi)
            assertArrayEquals(doubleArrayOf(1.0,1.55),parsed.beats,.001)
            assertArrayEquals(intArrayOf(60,67),parsed.pitches)
        }finally{file.delete()}
    }
}
