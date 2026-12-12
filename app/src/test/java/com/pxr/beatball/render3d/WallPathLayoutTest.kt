package com.pxr.beatball.render3d

import com.pxr.beatball.engine.PathStyle
import com.pxr.beatball.engine.DirectionalPaths
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class WallPathLayoutTest {
    private val beats=DoubleArray(96){it*0.48}
    @Test fun allPathsAreDistinctDownwardAndSeparated() {
        val signatures=HashSet<String>()
        // FilamentStage routes directional styles through DirectionalPaths, not this legacy downward generator.
        for(style in PathStyle.values().filterNot { DirectionalPaths.supports(it) }) {
            val layout=WallPathLayout.build(beats,style,12345)
            assertTrue(style.name,signatures.add(layout.x.zip(layout.y).joinToString(";")))
            for(i in 1 until beats.size) {
                val dx=layout.x[i]-layout.x[i-1]
                val dy=layout.y[i]-layout.y[i-1]
                assertTrue(style.name,dy<0f && abs(layout.x[i])<=WallPathLayout.LIMIT)
                assertTrue(style.name,abs(dx)>=WallPathLayout.MIN_DX-0.0001f)
                assertTrue(style.name,hypot(dx,dy)>=WallPathLayout.MIN_DISTANCE-0.0001f)
            }
        }
    }
    @Test fun doubleStepKeepsSameSidePairsAndNewSeedChangesCourse() {
        val a=WallPathLayout.build(beats,PathStyle.DOUBLE_STEP,12345)
        for(i in 1 until beats.lastIndex step 2) assertTrue(a.x[i]*a.x[i+1]>0f)
        val b=WallPathLayout.build(beats,PathStyle.DOUBLE_STEP,12346)
        assertFalse(a.x.contentEquals(b.x))
    }
    @Test fun autoHonorsPlanAndManualIgnoresPlan() {
        val auto=WallPathLayout.build(beats,PathStyle.AUTO,12345){PathStyle.WAVE}
        val wave=WallPathLayout.build(beats,PathStyle.WAVE,12345)
        assertArrayEquals(wave.x,auto.x,0f)
        assertArrayEquals(wave.y,auto.y,0f)
        val manual=WallPathLayout.build(beats,PathStyle.ZIGZAG,12345){PathStyle.WAVE}
        assertFalse(wave.x.contentEquals(manual.x))
    }
}
