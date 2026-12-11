package com.pxr.beatball.render3d

import com.pxr.beatball.engine.Instrument
import com.pxr.beatball.theme.styles.PadShape
import org.junit.Assert.*
import org.junit.Test

class RealisticMaterialsTest {
    @Test fun profilesDifferentiateWoodMetalAndPolymer() {
        val wood=RealisticMaterials.pad(PadShape.PIANO_BAR,Instrument.WOOD)
        val metal=RealisticMaterials.pad(PadShape.PIANO_BAR,Instrument.STEEL)
        val plastic=RealisticMaterials.pad(PadShape.BOOMWHACKER,null)
        assertEquals(0f,wood.metallic,0f)
        assertTrue(metal.metallic>0.65f && metal.metallic<0.9f)
        assertEquals(0f,plastic.metallic,0f)
        assertTrue(wood.roughness>metal.roughness)
        assertNotEquals(wood.pattern,plastic.pattern)
    }
    @Test fun allProfilesBoundedAndFlashSubtle() {
        for(shape in PadShape.values()) {
            val p=RealisticMaterials.pad(shape,null)
            for(v in listOf(p.metallic,p.roughness,p.coat,p.reflectance,p.neutralMix)) assertTrue(v in 0f..1f)
        }
        assertTrue(RealisticMaterials.flash(1f) in 0.35f..0.50f)
        assertTrue(RealisticMaterials.emissive(1f) in 0.45f..0.65f)
        assertEquals(0f,RealisticMaterials.flash(0f),0f)
    }
    @Test fun neutralTintPreservesChannelOrderingAndOpacity() {
        val red=0xffdd2211.toInt()
        val out=RealisticMaterials.tint(red,0.42f)
        assertEquals(255,out ushr 24)
        assertTrue((out ushr 16 and 255)>(out ushr 8 and 255))
        assertTrue((out ushr 8 and 255)>(out and 255))
        assertEquals(red,RealisticMaterials.tint(red,0f))
    }
}
