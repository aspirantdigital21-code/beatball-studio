package com.pxr.beatball

import com.pxr.beatball.ai.GeminiMusicComposer
import com.pxr.beatball.audio.*
import org.junit.Assert.*
import org.junit.Test

class GeminiFullScoreTest {
    @Test fun everyGenreHasDistinctInstrumentalBrief() {
        val profiles=NativeMusicComposer.profiles
        assertEquals(27,profiles.size)
        val briefs=profiles.map{GenreMusicBriefs.brief(it.name)}
        assertEquals(27,briefs.distinct().size)
        assertTrue(briefs.all{it.contains("no vocals")})
    }
    @Test fun exactMultiInstrumentTimingAndDynamics() {
        val c=GeminiMusicComposer
        val melody=GeminiMusicComposer.Track("santoor","MELODY",
            listOf(GeminiMusicComposer.TickNote(13,51,67,91,-30,15)))
        val drums=GeminiMusicComposer.Track("dholak","PERCUSSION",
            listOf(GeminiMusicComposer.TickNote(13,24,40,105,10,0)))
        val notes=c.decodeTracks(listOf(melody,drums),384,384,120,44100*8L,GeminiMusicComposer.Part.FULL)
        assertEquals(2,notes.size)
        assertEquals(c.sample(397,120),notes[0].startSample)
        assertEquals(c.sample(448,120),notes[0].endSample)
        assertEquals(notes[0].startSample,notes[1].startSample)
        assertEquals(91,notes[0].velocity)
        assertEquals(-.3,notes[0].pan,1e-9)
        assertEquals(15.0,notes[0].bendCents,1e-9)
        assertEquals(PocketRole.PERCUSSION,notes[1].role)
    }
    @Test(expected=IllegalArgumentException::class) fun rejectOutOfSectionEvent() {
        GeminiMusicComposer.decodeTracks(listOf(GeminiMusicComposer.Track("kalimba","MELODY",
            listOf(GeminiMusicComposer.TickNote(384,20,60,80,0,0)))),0,384,120,44100*8L,GeminiMusicComposer.Part.FULL)
    }
    @Test(expected=IllegalArgumentException::class) fun rejectWrongRegenerationLayer() {
        GeminiMusicComposer.decodeTracks(listOf(GeminiMusicComposer.Track("tabla","PERCUSSION",
            listOf(GeminiMusicComposer.TickNote(0,20,60,80,0,0)))),0,384,120,44100*8L,GeminiMusicComposer.Part.MELODY)
    }
    @Test fun instrumentsHaveDifferentTimbres() {
        val names=listOf("santoor","kalimba","bansuri","sitar","harmonium","tabla","dholak","dholki","chenda")
        val samples=names.map{InstrumentVoices.sample(it,1.23,.031,.23)}
        assertEquals(names.size,samples.distinct().size)
        assertTrue(samples.all{it.isFinite()})
    }
}
