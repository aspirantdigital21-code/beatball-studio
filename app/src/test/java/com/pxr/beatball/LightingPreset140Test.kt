package com.pxr.beatball

import com.pxr.beatball.render3d.StudioLighting
import com.pxr.beatball.theme.styles.LightingCatalog
import com.pxr.beatball.theme.styles.StudioOptions
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.sqrt

class LightingPreset140Test {
    @Test fun fiftyDistinctRigsInTenGroups() {
        val all=LightingCatalog.all
        assertEquals(50,all.size)
        assertEquals(50,all.map{it.id}.distinct().size)
        assertEquals(50,all.map{it.rig}.distinct().size)
        assertEquals(10,all.map{it.category}.distinct().size)
        assertTrue(all.groupBy{it.category}.values.all{it.size==5})
        for(p in all) {
            val r=p.rig
            assertTrue(r.key in 1f..200000f && r.fill in 0f..100000f && r.ambient in 0f..100000f)
            for(d in listOf(r.keyDirection,r.fillDirection))
                assertEquals(1f,sqrt(d.x*d.x+d.y*d.y+d.z*d.z),.0001f)
            for(c in listOf(r.keyColor,r.fillColor))
                assertTrue(listOf(c.r,c.g,c.b).all{it in 0f..1f})
            assertTrue(r.ev in -2f..2f && r.bloom in 0f..1f && r.penumbra>0f)
            assertEquals(p.id,LightingCatalog.normalize(p.id))
            assertTrue(StudioOptions(lightingPreset=p.id).needs3d)
        }
    }
    @Test fun defaultExactAndNoSilentFallback() {
        assertFalse(StudioOptions().needs3d)
        assertEquals(LightingCatalog.AUTO,LightingCatalog.normalize("unknown"))
        for(real in listOf(false,true)) for(head in listOf(false,true)) for(smooth in listOf(false,true))
            assertEquals(StudioLighting.profile(real,head,smooth),StudioLighting.resolve(real,head,smooth,LightingCatalog.AUTO))
    }
    @Test fun previewExportAndReactiveScale() {
        for(p in LightingCatalog.all) {
            val fast=StudioLighting.resolve(true,false,true,p.id)
            val still=StudioLighting.resolve(true,false,false,p.id)
            val export=StudioLighting.resolve(true,true,false,p.id)
            assertEquals(still,export)
            assertEquals(export.key,fast.key,0f)
            assertEquals(export.keyColor,fast.keyColor)
            assertEquals(export.fillDirection,fast.fillDirection)
            assertFalse(fast.ao);assertFalse(fast.bloom)
            assertTrue(export.ao);assertTrue(export.bloom)
            assertEquals(p.rig.impact,export.impactScale,0f)
            assertEquals(0f,StudioLighting.hitIntensity(export,0f,1f,true),0f)
        }
    }
}
