package com.pxr.beatball.render3d

import com.pxr.beatball.theme.BackgroundId
import org.junit.Assert.*
import org.junit.Test

class BackgroundAppearanceTest {
    @Test fun allBackgroundsHaveIndependentVisualIdentities() {
        val styles=BackgroundId.values().map { BackgroundAppearance.of(it) }
        assertEquals(BackgroundId.values().size,styles.toSet().size)
        assertEquals(BackgroundId.values().size,styles.map{it.a to it.b}.toSet().size)
        for(s in styles) {
            assertTrue(s.scale>0f)
            assertTrue(s.rough in 0f..1f)
            assertEquals(255,s.a ushr 24)
        }
        val ids=listOf(BackgroundId.STARFIELD,BackgroundId.SOFT_WAVES,BackgroundId.RANGOLI,BackgroundId.BUBBLES,
            BackgroundId.STUDIO_WALL,BackgroundId.SPEAKER_WALL,BackgroundId.TOY_WALL)
        assertEquals(ids.size,ids.map{BackgroundAppearance.of(it).mode}.toSet().size)
    }
}
