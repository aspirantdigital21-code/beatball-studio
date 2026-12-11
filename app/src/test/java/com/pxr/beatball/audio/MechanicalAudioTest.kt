package com.pxr.beatball.audio

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class MechanicalAudioTest {
    @Test fun emptyEventsPreserveSourceAndTail() {
        val original=floatArrayOf(.2f,-.7f,.99f)
        val mixed=MechanicalAudio.mix(original,8000,.01,emptyList())
        assertArrayEquals(original,mixed.copyOf(3),0f)
        assertEquals(80,mixed.size)
        assertEquals(0f,mixed.last(),0f)
    }
    @Test fun deterministicTimedImpactAndBoundedOutput() {
        val music=FloatArray(16000){.99f}
        val events=listOf(MechanicalAudio.Event(.1,MechanicalAudio.Kind.METAL,1f),
            MechanicalAudio.Event(.1,MechanicalAudio.Kind.RUNG,1f))
        val a=MechanicalAudio.mix(music,8000,2.0,events)
        val b=MechanicalAudio.mix(music,8000,2.0,events)
        assertArrayEquals(a,b,0f)
        assertArrayEquals(music.copyOf(800),a.copyOf(800),0f)
        assertTrue(a.sliceArray(801..1200).any { abs(it-.99f)>1e-5f })
        assertTrue(a.all { it in -1f..1f })
        assertEquals(.99f,a[5000],0f)
    }
    @Test fun allMaterialsProduceDistinctNonSilentWaveforms() {
        val sounds=MechanicalAudio.Kind.values().map { k ->
            MechanicalAudio.mix(FloatArray(0),16000,.25,listOf(MechanicalAudio.Event(0.0,k,1f)))
        }
        assertTrue(sounds.all { a -> a.any { abs(it)>0.001f } })
        assertFalse(sounds[0].contentEquals(sounds[1]))
        assertFalse(sounds[2].contentEquals(sounds[3]))
    }
    @Test fun clippedEventAtStartAndPastEndAreSafe() {
        val a=MechanicalAudio.mix(FloatArray(0),8000,.1,listOf(
            MechanicalAudio.Event(-.02,MechanicalAudio.Kind.METAL,1f),
            MechanicalAudio.Event(1.0,MechanicalAudio.Kind.RUNG,1f)))
        assertEquals(800,a.size)
        assertTrue(a.any { abs(it)>0.001f })
    }
}
