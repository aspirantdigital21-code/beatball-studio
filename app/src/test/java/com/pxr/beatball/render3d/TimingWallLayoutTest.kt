package com.pxr.beatball.render3d

import com.pxr.beatball.engine.PathStyle
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class TimingWallLayoutTest {
    @Test fun improvesKinematicFeasibilityAtFastBeats() {
        val beats=DoubleArray(80){it*.30}
        val old=WallPathLayout.build(beats,PathStyle.WAVE,42)
        val fitted=TimingWallLayout.fit(beats,old){true}
        val before=(0 until beats.lastIndex).count{TimingWallLayout.canDepart(old.y[it]-old.y[it+1],.30)}
        assertTrue(fitted.feasible>before)
        assertEquals(beats.size-1,fitted.candidates)
        assertEquals(fitted.candidates,fitted.feasible+fitted.fallback)
        assertTrue(fitted.feasible>0)
    }
    @Test fun allStylesMaintainSpacingAndDeterminism() {
        val beats=DoubleArray(100)
        for(i in 1 until beats.size) beats[i]=beats[i-1]+listOf(.145,.22,.30,.48,.72,1.2)[i%6]
        for(style in PathStyle.entries) {
            val old=WallPathLayout.build(beats,style,12345L)
            val a=TimingWallLayout.fit(beats,old){it%5!=0}
            val b=TimingWallLayout.fit(beats,old){it%5!=0}
            assertArrayEquals(a.layout.x,b.layout.x,0f)
            assertArrayEquals(a.layout.y,b.layout.y,0f)
            assertEquals(a.feasible,b.feasible)
            for(i in 1 until beats.size) {
                val dx=a.layout.x[i]-a.layout.x[i-1]
                val dy=a.layout.y[i]-a.layout.y[i-1]
                assertTrue(abs(a.layout.x[i])<=WallPathLayout.LIMIT+.0001f)
                assertTrue(abs(dx)>=WallPathLayout.MIN_DX-.0001f)
                assertTrue(dy<=-.659f)
                assertTrue(hypot(dx,dy)>=WallPathLayout.MIN_DISTANCE-.0001f)
                if(i>1) assertTrue(a.layout.y[i-2]-a.layout.y[i]>=1.319f)
            }
        }
    }
    @Test fun impossibleIntervalsRemainExplicitFallback() {
        val beats=DoubleArray(8){it*.10}
        val old=WallPathLayout.build(beats,PathStyle.ZIGZAG,7)
        val fit=TimingWallLayout.fit(beats,old){true}
        assertEquals(0,fit.feasible)
        assertEquals(7,fit.fallback)
    }
}
