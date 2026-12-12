package com.pxr.beatball

import com.pxr.beatball.render3d.StudioCamera
import com.pxr.beatball.theme.styles.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class StudioOptionsTest {
    @Test fun defaultsPreserveLegacyRendering() {
        val o=StudioOptions()
        assertFalse(o.needs3d)
        assertEquals(CameraAngle.AUTO,o.camera.angle)
        assertEquals(PropMode.AUTO,o.props.mode)
        assertFalse(o.wall.active)
    }
    @Test fun catalogsHaveUniqueIdsAndGeometry() {
        assertEquals(50,PropCatalog.all.size)
        assertEquals(50,PropCatalog.all.map { it.id }.toSet().size)
        assertEquals(50,PropCatalog.all.map { p->p.parts.map { it.copy(color=0) } }.toSet().size)
        assertTrue(PropCatalog.all.all { p->p.parts.size in 1..8 && p.parts.all { it.sx>0 && it.sy>0 && it.sz>0 } })
        assertEquals(30,WallFonts.all.size)
        assertEquals(10,WallPlacement.entries.size)
        assertEquals(8,WallFinish.entries.size)
    }
    @Test fun customCameraHasOrthogonalUpAndSafeDistance() {
        for(angle in CameraAngle.entries.filter { it!=CameraAngle.AUTO }) {
            val p=StudioCamera.pose(CameraOptions(angle,60,55,35),2.0,-3.0,.52,10.0,9.0/16,2.0,4.0,1.0)
            val d=StudioCamera.V(p.eye.x-p.target.x,p.eye.y-p.target.y,p.eye.z-p.target.z)
            assertEquals(0.0,d.dot(p.up),1e-9)
            assertTrue(p.eye.z>p.target.z)
            assertTrue(p.distance>=10)
            assertEquals(1.0,p.up.dot(p.up),1e-9)
        }
    }
}
