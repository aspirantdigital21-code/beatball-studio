package com.pxr.beatball

import com.pxr.beatball.theme.styles.LightFxCatalog
import com.pxr.beatball.theme.styles.StudioOptions
import org.junit.Assert.*
import org.junit.Test

class LightFx141Test {
    @Test fun fiftyModes() {
        val effects=LightFxCatalog.all
        assertEquals(50,effects.size)
        assertEquals((1..50).toList(),effects.map{it.mode})
        assertEquals(50,effects.map{it.id}.distinct().size)
        assertEquals(10,effects.groupBy{it.category}.size)
        assertTrue(effects.groupBy{it.category}.values.all{it.size==5})
        for(fx in effects) {
            assertTrue(fx.speed in .1f..2f && fx.light in 0f..2f)
            assertTrue(StudioOptions(lightFx=fx.id).needs3d)
            assertFalse(StudioOptions(lightFx=fx.id,lightFxStrength=0).needs3d)
        }
        assertEquals(LightFxCatalog.OFF,LightFxCatalog.normalize("invalid"))
        assertFalse(StudioOptions().needs3d)
    }
}
