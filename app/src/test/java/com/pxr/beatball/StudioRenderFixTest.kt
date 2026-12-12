package com.pxr.beatball

import com.pxr.beatball.render.OverlayConfig
import com.pxr.beatball.render3d.StudioCamera
import com.pxr.beatball.render3d.StudioDecorLayout
import com.pxr.beatball.theme.styles.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class StudioRenderFixTest {
    @Test fun manualZoomSurvivesAutoFrameAndOldSliderStillWorks() {
        val base=CameraOptions(angle=CameraAngle.FRONT)
        fun pose(o:CameraOptions,legacy:Double=1.0)=StudioCamera.pose(o,0.0,0.0,.52,10.0,9.0/16,1.2,1.8,.8,legacy)
        val d=pose(base).distance
        assertTrue(pose(base.copy(zoom=150)).distance<d)
        assertTrue(pose(base.copy(distance=150)).distance>d)
        assertTrue(pose(base,1.25).distance<d)
        assertTrue(pose(base.copy(fov=24)).distance>pose(base.copy(fov=65)).distance)
        assertFalse(CameraOptions().active)
        assertTrue(CameraOptions(zoom=140).active)
        assertTrue(CameraOptions(autoFrame=false).active)
        assertFalse(OverlayConfig().showCounter)
        assertFalse(OverlayConfig().showProgress)
    }
    @Test fun decorationLayoutIsDeterministicNearPathAndClearInAllDirections() {
        val choice=listOf(PropCatalog.all.first())
        val o=PropOptions(mode=PropMode.MANUAL,ids=setOf(choice.first().id),density=75)
        for((dx,dy) in listOf(1.7f to 0f,0f to -1.7f,0f to 1.7f,1.3f to 1.3f)) {
            val route=List(25) { i->StudioDecorLayout.Point(i*dx,i*dy) }
            val spots=StudioDecorLayout.props(route,o,choice)
            assertTrue(spots.isNotEmpty())
            assertEquals(spots,StudioDecorLayout.props(route,o,choice))
            assertTrue(hypot(spots.first().point.x,spots.first().point.y)<3.5f)
            for(spot in spots) assertTrue(StudioDecorLayout.clear(spot.point,route,.88f+spot.radius))
            val wall=WallOptions(enabled=true,text="Any custom name")
            val signs=StudioDecorLayout.signs(route,wall)
            assertTrue(signs.size>1)
            assertTrue(hypot(signs.first().point.x,signs.first().point.y)<2.5f)
            assertEquals(1,StudioDecorLayout.signs(route,wall.copy(placement=WallPlacement.SINGLE)).size)
            assertTrue(StudioDecorLayout.signs(route,wall.copy(enabled=false)).isEmpty())
            assertTrue(StudioDecorLayout.props(route,PropOptions(),choice).isEmpty())
        }
    }
}
