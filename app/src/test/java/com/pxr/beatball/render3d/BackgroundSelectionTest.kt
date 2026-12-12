package com.pxr.beatball.render3d

import com.pxr.beatball.theme.BackgroundId
import org.junit.Assert.*
import org.junit.Test

class BackgroundSelectionTest {
    @Test fun explicitChoiceAlwaysOverridesThemeAndAiPlan() {
        for(id in BackgroundId.entries) for(theme in BackgroundId.entries) {
            assertEquals(id,BackgroundAppearance.resolve(id,BackgroundId.SPEAKER_WALL,theme,12))
            assertEquals(id,BackgroundAppearance.resolve(id,null,theme,3))
        }
        assertFalse(BackgroundAppearance.usePlanPalette(BackgroundId.TILES,true))
        assertTrue(BackgroundAppearance.usePlanPalette(null,true))
    }
    @Test fun autoFollowsPlanOrCyclesEveryIdentity() {
        for(theme in BackgroundId.entries) {
            val order=(0 until BackgroundId.entries.size).map{BackgroundAppearance.resolve(null,null,theme,it)}
            assertEquals(theme,order.first())
            assertEquals(BackgroundId.entries.toSet(),order.toSet())
            assertEquals(theme,BackgroundAppearance.resolve(null,null,theme,BackgroundId.entries.size))
            assertEquals(BackgroundId.MARBLE,BackgroundAppearance.resolve(null,BackgroundId.MARBLE,theme,7))
        }
    }
    @Test fun recenteringDoesNotMoveWorldPattern() {
        for(p in listOf(-108.01f,-36.01f,35.99f,107.99f,500f)) {
            val a=BackgroundAppearance.wallCenter(p)
            val b=BackgroundAppearance.wallCenter(p+.03f)
            val u1=(p-a)/144f+.5f+BackgroundAppearance.uvOffset(a)
            val u2=(p-b)/144f+.5f+BackgroundAppearance.uvOffset(b)
            assertEquals(u1,u2,.00001f)
        }
    }
}
