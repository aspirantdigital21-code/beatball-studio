package com.pxr.beatball.render3d

import org.junit.Assert.*
import org.junit.Test

class StudioLightingTest {
    @Test fun classicPreservesOriginalSettings() {
        for (headless in listOf(false,true)) for(smooth in listOf(false,true)) {
            val p=StudioLighting.profile(false,headless,smooth)
            assertEquals(92000f,p.key,0f)
            assertEquals(26000f,p.fill,0f)
            assertEquals(34000f,p.indirect,0f)
            assertEquals(headless,p.ao)
            assertEquals(headless,p.bloom)
            assertFalse(p.softShadows)
            assertEquals(48000f,StudioLighting.hitIntensity(p,1f,0f,false),0f)
        }
    }
    @Test fun realisticLightingBalancesExposureAndContactDepth() {
        val p=StudioLighting.profile(true,true,false)
        val classic=StudioLighting.profile(false,true,false)
        assertTrue(p.key>=classic.key && p.fill>=classic.fill && p.indirect>=classic.indirect)
        assertTrue(p.ao && p.softShadows && p.bloom)
        assertTrue(p.bloomStrength<classic.bloomStrength)
        assertTrue(p.aoRadius<classic.aoRadius)
        assertTrue(p.keyZ < classic.keyZ)
    }
    @Test fun previewPerformanceAndImpactLimits() {
        val smooth=StudioLighting.profile(true,false,true)
        val full=StudioLighting.profile(true,false,false)
        assertFalse(smooth.ao)
        assertTrue(full.ao)
        assertFalse(full.softShadows)
        assertFalse(full.bloom)
        assertEquals(0f,StudioLighting.hitIntensity(full,0f,1f,true),0f)
        assertEquals(24000f,StudioLighting.hitIntensity(full,1f,1f,true),0f)
        assertTrue(StudioLighting.hitIntensity(full,1f,0.25f,true)<24000f)
    }
}
