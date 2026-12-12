package com.pxr.beatball.render3d

import com.pxr.beatball.theme.styles.PadShape
import org.junit.Assert.*
import org.junit.Test

class PadContactTest {
    private fun p(x: Float,y: Float) = PadContact.Point(x,y)
    @Test fun allShapesShareTangentAnchorWithRendererBounds() {
        for (shape in PadShape.values()) for (tilt in listOf(-22f,0f,22f)) {
            val pad = PadContact.Pad(p(1f,-2f),shape,tilt,0.195f)
            assertEquals(shape.name,0.0,pad.clearance(pad.anchor).toDouble(),0.00001)
            val inside = p(pad.anchor.x-pad.nx*0.05f,pad.anchor.y-pad.ny*0.05f)
            assertTrue(pad.clearance(inside)<-0.04f)
        }
    }
    @Test fun actualScaledDimensions() {
        assertEquals(0.088,PadContact.spec(PadShape.PIANO_BAR).top.toDouble(),0.00001)
        assertEquals(0.20,PadContact.spec(PadShape.NEON_CYLINDER).top.toDouble(),0.00001)
        assertEquals(0.06,PadContact.spec(PadShape.DRUM_DISC).top.toDouble(),0.00001)
    }
    @Test fun zigzagAvoidsOlderPadAndKeepsBeatEndpoints() {
        val from=p(-1f,-1f); val to=p(1f,-2f)
        val older=PadContact.Pad(p(1f,0f),PadShape.PIANO_BAR,-20f,0.195f)
        val source=PadContact.Pad(from,PadShape.PIANO_BAR,-20f,0.195f)
        val target=PadContact.Pad(to,PadShape.NEON_CYLINDER,20f,0.195f)
        val pads=listOf(older,source,target)
        val flight=PadContact.plan(from,to,0.48,source,target,pads,null)
        assertEquals(from,flight.at(0f)); assertEquals(to,flight.at(1f))
        assertTrue(flight.checked)
        assertTrue(PadContact.minClearance(flight,pads,null)>=-0.002f)
    }
}
