package com.pxr.beatball

import com.pxr.beatball.audio.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import java.io.File

class PianoQualityTest {
    @Test fun continuityRejectsIsolatedLargePitchJump(){
        val raw=listOf(BasicPitchPiano.Note(.1,.3,60,.85),BasicPitchPiano.Note(.4,.6,62,.80),
            BasicPitchPiano.Note(.4,.6,96,.95),BasicPitchPiano.Note(.7,.9,64,.85))
        assertEquals(listOf(60,62,64),PianoMelodyCleaner.clean(raw,true).map{it.pitch})
    }
    @Test fun velocityUsesActualAmplitude(){
        val pcm=FloatArray(22050){i->(sin(i*2*PI*440/22050)*(if(i<11025).08 else .60)).toFloat()}
        val dynamics=PianoMelodyCleaner.Dynamics(AudioDecoder.Pcm(pcm,22050))
        assertTrue(dynamics.velocity(.7,.8)>dynamics.velocity(.2,.3))
    }
    @Test fun harmonicFocusKeepsClockAndFiniteOutput(){
        val pcm=FloatArray(4410){i->(.3*sin(i*2*PI*440/22050)).toFloat()}
        val filtered=PianoHarmonicFocus.filter(AudioDecoder.Pcm(pcm,22050),PianoHarmonicFocus.Mode.HARMONIC)
        assertEquals(pcm.size,filtered.samples.size)
        assertEquals(22050,filtered.sampleRate)
        assertTrue(filtered.samples.all{it.isFinite()})
        assertTrue(filtered.samples.any{abs(it)>.03f})
    }
    @Test fun sampleVoiceUsesRecordedSignalAndExactStart(){
        val sample=FloatArray(22050){i->(.4*sin(i*2*PI*261.626/22050)).toFloat()}
        val bank=SampledPiano(mapOf(60 to sample))
        assertEquals(.5,bank.voice(60).step,1e-9)
        val score=PianoArrangement.arrange(listOf(BasicPitchPiano.Note(.1,.4,60,.8),BasicPitchPiano.Note(.65,.85,60,.8)),1.2,PianoArrangement.Mode.PURE)
        val f=File.createTempFile("sampled-piano",".wav")
        try{
            PianoArrangement.render(score,f,PianoArrangement.Voice.GRAND,PianoArrangement.Mode.PURE,bank=bank)
            val pcm=PocketScoreImporter.readWav(f).samples
            assertTrue(pcm.take(4410).all{it==0f})
            assertTrue(pcm.drop(4410).take(4410).any{abs(it)>.05f})
        }finally{f.delete()}
    }
}
