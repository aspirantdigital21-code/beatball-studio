package com.pxr.beatball

import com.pxr.beatball.audio.*
import com.pxr.beatball.engine.OutwardPlacement
import com.pxr.beatball.theme.styles.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.hypot

class Stabilization126Test {
    @Test fun demucsSourceChunksKeepAbsoluteFrameClock(){
        for(seconds in listOf(30,90,120,180,300)){
            val frames=seconds*44100
            val chunks=DemucsSeparator.sourceRanges(frames)
            assertEquals(0,chunks.first().first)
            assertEquals(frames-1,chunks.last().last)
            assertTrue(chunks.all{it.last-it.first+1<=30*44100})
            assertTrue(chunks.zipWithNext().all{(a,b)->a.last+1==b.first})
        }
    }
    @Test fun stereoFoleyDoesNotCollapseChannels(){
        val source=floatArrayOf(.2f,-.3f,.5f,-.6f)
        val out=MechanicalAudio.mixChannels(source,8000,2.0/8000,emptyList(),2)
        assertArrayEquals(source,out,0f)
    }
    @Test fun gaplessMetadataHasSampleClockUnits(){
        for(rate in listOf(44100,48000)){
            val origin=AudioTiming.audibleOrigin(100000L,1024,rate)
            assertEquals(1024,AudioTiming.frameIndex(origin,100000L,rate))
            assertEquals(0,AudioTiming.frameIndex(origin,origin,rate))
        }
    }
    @Test fun sessionOverrideDoesNotModifyBase(){
        val original=StudioOptions()
        val active=SessionStudioOptions.effective(original,true)
        assertFalse(original.physicsV2.enabled)
        assertTrue(active.physicsV2.enabled && active.physicsV2.musicFirst)
        assertEquals(original,SessionStudioOptions.effective(original,false))
    }
    @Test fun outwardFallbackAlwaysClearsDenseCourse(){
        val points=(-10..10).flatMap{x->(-10..10).map{y->x*20.0 to y*20.0}}
        val p=OutwardPlacement.choose(points,0.0,0.0,1.0,145.0,.6)
        assertEquals(p,OutwardPlacement.choose(points,0.0,0.0,1.0,145.0,.6))
        assertTrue(points.all{hypot(p.first-it.first,(p.second-it.second)*.6)>145.0})
    }
}
