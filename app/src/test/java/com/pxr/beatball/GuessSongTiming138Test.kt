package com.pxr.beatball

import com.pxr.beatball.render.GuessSongTiming
import org.junit.Assert.*
import org.junit.Test

class GuessSongTiming138Test {
    @Test fun normalClip() {
        val start=GuessSongTiming.at(0.0,12.0)
        assertFalse(start.revealed); assertEquals(9,start.secondsLeft)
        assertFalse(GuessSongTiming.at(8.999,12.0).revealed)
        val answer=GuessSongTiming.at(9.0,12.0)
        assertTrue(answer.revealed); assertEquals(0,answer.secondsLeft); assertEquals(1f,answer.progress,0f)
    }
    @Test fun shortClipAndLongClip() {
        assertFalse(GuessSongTiming.at(1.49,2.0).revealed)
        assertTrue(GuessSongTiming.at(1.5,2.0).revealed)
        assertTrue(GuessSongTiming.at(9.0,30.0).revealed)
    }
    @Test fun seeksAndInvalidInput() {
        assertTrue(GuessSongTiming.at(15.0,12.0).revealed)
        assertFalse(GuessSongTiming.at(-1.0,12.0).revealed)
        assertEquals(0f,GuessSongTiming.at(Double.NaN,Double.NaN).progress,0f)
    }
}
