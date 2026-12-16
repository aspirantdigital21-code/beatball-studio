package com.pxr.beatball

import com.pxr.beatball.audio.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class PianoOptimization129Test {
    @Test fun strongShortRetriggersSurviveDecoderCleanerAndScore(){
        val frames=Array(80){FloatArray(88)}
        val onsets=Array(80){FloatArray(88)}
        for(i in 10..15)frames[i][39]=.85f
        onsets[10][39]=.95f;onsets[12][39]=.93f;onsets[14][39]=.91f
        val raw=PianoPosteriorDecoder.decode(frames,onsets,.9,60)
        val expected=listOf(10,12,14).map{it*256/22050.0}
        assertEquals(expected,raw.map{it.start})
        val score=PianoArrangement.arrange(raw,.9,PianoArrangement.Mode.PURE)
        assertEquals(expected.map{(it*44100).roundToLong()},score.notes.map{it.startSample})
        assertTrue(score.notes.zipWithNext().all{(a,b)->a.endSample<=b.startSample})
        val stem=raw.map{MultiStemPiano.Detected("piano",it,90)}
        val combined=MultiStemPiano.arrange(stem,listOf(MultiStemPiano.Selection("piano",100)),39690,MultiStemPiano.Mode.SELECTIVE)
        assertEquals(score.notes.map{it.startSample},combined.notes.map{it.startSample})
    }
    @Test fun contourRejectsWeakOctaveLeakageButPreservesRealOctaveChord(){
        val f=Array(50){FloatArray(88)};val o=Array(50){FloatArray(88)}
        val contour=Array(50){ByteArray(88)}
        for(i in 8..24){
            f[i][39]=.90f;f[i][51]=.62f
            contour[i][39]=230.toByte();contour[i][51]=40
        }
        o[8][39]=.95f;o[8][51]=.30f
        assertEquals(listOf(60),PianoPosteriorDecoder.decode(f,o,.6,60,contour).map{it.pitch})
        o[8][51]=.90f
        for(i in 8..24)contour[i][51]=200.toByte()
        assertEquals(setOf(60,72),PianoPosteriorDecoder.decode(f,o,.6,60,contour).map{it.pitch}.toSet())
    }
    @Test fun streamingModelSamplerMatchesWeightedSourceClock(){
        val pcm=FloatArray(44100){i->sin(i*.05).toFloat()}
        val a=BasicPitchPiano.ModelAudio(pcm,44100)
        assertEquals(22050,a.size)
        for(i in listOf(0,1,200,22049))assertEquals((pcm[2*i]+pcm[2*i+1])*.5f,a.at(i),1e-6f)
        assertEquals(0f,a.at(-1),0f)
        assertEquals(0f,a.at(a.size),0f)
        val max=BasicPitchPiano.ModelAudio(FloatArray(22050*300),22050)
        assertEquals(22050*300,max.size)
        assertEquals(0f,max.at(max.size-1),0f)
    }
    @Test fun rollingHarmonicFilterPreservesDurationAndSignal(){
        val pcm=FloatArray(22050){i->(.3*sin(i*2*PI*440/22050)).toFloat()}
        val out=PianoHarmonicFocus.filter(AudioDecoder.Pcm(pcm,22050),PianoHarmonicFocus.Mode.HARMONIC)
        assertEquals(pcm.size,out.samples.size)
        assertTrue(out.samples.all{it.isFinite()})
        assertTrue(out.samples.drop(4096).take(8192).maxOf{abs(it)}>.20f)
    }
    @Test fun dynamicsExcludeSilenceAndRespectNoteAttackWindow(){
        val pcm=FloatArray(22050){i->when(i){in 2205..4409->.06f;in 11025..13229->.4f;else->0f}}
        val d=PianoMelodyCleaner.Dynamics(AudioDecoder.Pcm(pcm,22050))
        assertTrue(d.velocity(.5,.56)>d.velocity(.1,.16))
    }
}
