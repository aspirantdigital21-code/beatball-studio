package com.pxr.beatball

import com.pxr.beatball.audio.*
import org.junit.Assert.*
import org.junit.Test

class MultiStemPianoTest {
    private fun d(stem:String,a:Double,b:Double,p:Int,c:Double=.85,v:Int=100)=
        MultiStemPiano.Detected(stem,BasicPitchPiano.Note(a,b,p,c),v)
    @Test fun crossStemDuplicateUsesObservedOnset(){
        val a=d("vocals",.10,.30,60,.85)
        val b=d("guitar",.12,.31,60,.89)
        val c=d("guitar",.40,.60,60)
        val result=MultiStemPiano.deduplicate(listOf(a,b,c))
        assertEquals(listOf(a,c),result)
    }
    @Test fun fullArrangementPreservesRolesAndSourceClock(){
        val raw=listOf(d("vocals",.1,.32,64),d("guitar",.11,.30,64,.75),
            d("bass",.1,.4,40),d("piano",.1,.4,67),d("vocals",.6,.85,65),d("drums",.4,.7,50))
        val selected=DemucsSeparator.SOURCES.map{MultiStemPiano.Selection(it,100)}
        val score=MultiStemPiano.arrange(raw,selected,44100,MultiStemPiano.Mode.FULL)
        assertEquals(44100L,score.samples)
        assertEquals(4,score.notes.size)
        assertEquals(setOf(PocketRole.MELODY,PocketRole.HARMONY,PocketRole.BASS),score.notes.map{it.role}.toSet())
        assertEquals(4410L,score.notes.first{it.pitch==64}.startSample)
        assertEquals(26460L,score.notes.first{it.pitch==65}.startSample)
        assertFalse(score.notes.any{it.pitch==50})
        val solo=MultiStemPiano.arrange(raw,selected,44100,MultiStemPiano.Mode.SOLO)
        assertEquals(listOf(64,65),solo.notes.map{it.pitch})
    }
    @Test fun zeroGainExcludesStemAndOtherGainsAffectVelocity(){
        val raw=listOf(d("vocals",.1,.3,60),d("bass",.1,.3,40))
        val score=MultiStemPiano.arrange(raw,listOf(MultiStemPiano.Selection("vocals",50),MultiStemPiano.Selection("bass",0)),44100,MultiStemPiano.Mode.SELECTIVE)
        assertEquals(1,score.notes.size)
        assertEquals(50,score.notes.single().velocity)
    }
    @Test fun posteriorRecoversChordAndMissingOnset(){
        val frames=Array(120){FloatArray(88)}
        val onsets=Array(120){FloatArray(88)}
        for(i in 10..32){frames[i][39]=.85f;frames[i][43]=.80f}
        onsets[10][39]=.92f;onsets[10][43]=.89f
        for(i in 70..92)frames[i][48]=.75f
        val result=PianoPosteriorDecoder.decode(frames,onsets,1.4,60)
        assertEquals(setOf(60,64,69),result.map{it.pitch}.toSet())
        assertEquals(10*256/22050.0,result.first().start,1e-9)
        assertTrue(result.last().start>.75)
    }
    @Test fun posteriorSilenceDoesNotInventNotes(){
        val frames=Array(100){FloatArray(88)}
        assertTrue(PianoPosteriorDecoder.decode(frames,frames,1.0,100).isEmpty())
    }
}
