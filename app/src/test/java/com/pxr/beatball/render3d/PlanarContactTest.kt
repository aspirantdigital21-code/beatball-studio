package com.pxr.beatball.render3d

import com.pxr.beatball.engine.PathStyle
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.theme.styles.PadShape
import org.junit.Assert.*
import org.junit.Test

class PlanarContactTest {
    @Test fun exactPatternContactsEvenAtShortIntervals() {
        val tl=Timeline(doubleArrayOf(.5,.52,.80,1.1,2.0),PathStyle.CIRCULAR)
        val p=Timeline.Position()
        for(i in tl.beats.indices) {
            PlanarContact.at(tl,tl.beats[i],p)
            assertEquals(tl.pads[i].x,p.x,0.0)
            assertEquals(tl.pads[i].y,p.y,0.0)
            assertEquals(0.0,p.z,0.0)
        }
        PlanarContact.at(tl,.51,p)
        assertTrue(p.z>0.0)
        assertEquals((tl.pads[0].x+tl.pads[1].x)/2,p.x,0.00001)
    }
    @Test fun planarFacesUsePositiveScaledMeshDepth() {
        for(shape in PadShape.values()) assertTrue(PlanarContact.frontHeight(shape)>0f)
        assertEquals(.06f,PlanarContact.frontHeight(PadShape.DRUM_DISC),.00001f)
        assertEquals(.26f,PlanarContact.frontHeight(PadShape.NEON_CYLINDER),.00001f)
    }
}
