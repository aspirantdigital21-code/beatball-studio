package com.pxr.beatball

import com.pxr.beatball.audio.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class SoundFontClockTest {
    @Test fun eventsUseExactSamplesAndRetriggerOrdering(){
        val notes=listOf(PocketNote(100,600,60,90,"piano",0,PocketRole.MELODY,0.0,0.0),PocketNote(400,900,60,80,"piano",0,PocketRole.MELODY,0.0,0.0))
        val score=PocketScore("Song to Piano",120,0L,44100,44100,notes,emptyList(),false,"",listOf(PianoPedal(100,400)))
        val e=SoundFontBank.events(score)
        assertEquals(listOf(100L,100L,400L,400L,400L,900L),e.map{it.sample})
        assertEquals(listOf(2,3,0,1,3,1),e.map{it.kind})
        assertEquals(90,e[1].velocity)
    }
    @Test fun rejectsInvalidBankWithoutNativeLoader(){
        val file=File.createTempFile("bad-soundfont",".sf2")
        try{file.writeBytes(ByteArray(256));try{SoundFontBank.validate(file);fail("Invalid bank accepted")}catch(_:IllegalArgumentException){}}
        finally{file.delete()}
    }
}
