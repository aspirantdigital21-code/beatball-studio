package com.pxr.beatball

import com.pxr.beatball.audio.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class PocketHybridMusicTest {
    @Test fun sampleClockUsesRendererRounding() {
        assertEquals(22050L,PocketScoreImporter.sample(1.0,120,44100))
        assertEquals(11025L,PocketScoreImporter.sample(.5,120,44100))
        assertEquals(PocketRole.PERCUSSION,PocketScoreImporter.role(9))
        assertEquals(PocketRole.HARMONY,PocketScoreImporter.role(1))
    }
    @Test fun hybridKeepsSimultaneousNotesAndActualSilence() {
        val a=PocketNote(22050,33075,60,100,"kalimba",0,PocketRole.MELODY,0.0,0.0)
        val b=a.copy(pitch=36,instrument="bass",channel=2,role=PocketRole.BASS)
        val score=PocketScore("ASMR / Marble",120,7,44100,88200,listOf(a,b),
            listOf(PocketSection("Hook",0,88200)),false,"")
        val pcmMap=MusicMap(2.0,emptyList(),emptyList(),listOf(QuietSpan(1.0,1.5)))
        val map=HybridMusicMapBuilder.build(score,pcmMap)
        assertEquals(2,map.pocketScore!!.notes.size)
        assertEquals(120,map.tempoBpm)
        assertTrue(map.notes.all { it.time==.5 })
        assertEquals(pcmMap.silence,map.silence)
    }
    @Test fun nativeComposerIsSeededAndStereoWavHasExactDuration() {
        val profile=NativeMusicComposer.profiles.first()
        val score=NativeMusicComposer.compose(profile,120,8,42)
        assertEquals(score,NativeMusicComposer.compose(profile,120,8,42))
        assertEquals(352800L,score.samples)
        assertTrue(score.notes.isNotEmpty())
        assertTrue(score.notes.none { it.role==PocketRole.PERCUSSION })
        assertTrue(score.notes.all { it.startSample<it.endSample && it.endSample<=score.samples })
        val file=File.createTempFile("pocket-test-",".wav")
        try {
            val mono=NativeMusicComposer.render(score,file)
            assertEquals(352800,mono.samples.size)
            assertEquals(44L+352800L*4,file.length())
            val stereo=PocketScoreImporter.readWav(file,stereo=true)
            assertEquals(705600,stereo.samples.size)
            assertTrue(stereo.samples.any{it!=0f})
        } finally { file.delete() }
    }
}
