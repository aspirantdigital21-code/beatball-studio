package com.pxr.beatball.engine

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class PathLayoutTest {
    @Test fun allModesKeepBeatContactAndDeterminism() {
        val beats=DoubleArray(180){.5+it*.5}
        for(mode in PathStyle.values()) {
            val a=Timeline(beats,mode); val b=Timeline(beats,mode)
            assertArrayEquals(a.pads,b.pads)
            for(i in beats.indices) {
                val p=a.ballAt(beats[i])
                assertEquals(a.pads[i].x,p.x,0.0)
                assertEquals(a.pads[i].y,p.y,0.0)
                assertEquals(0.0,p.z,0.0)
            }
            if(mode!=PathStyle.CLASSIC) {
                for(i in 1 until a.pads.size) for(j in 0 until i) {
                    val dx=a.pads[i].x-a.pads[j].x
                    val dy=a.pads[i].y-a.pads[j].y
                    assertTrue(hypot(dx,dy)>=107.999)
                    assertTrue(mode.name+" projected spacing "+i+"/"+j,hypot(dx,.6*dy)>=if(i==j+1)89.999 else 115.999)
                }
                // The legacy smooth-turn cap does not apply to explicit stair/compass or new angular family routes.
                // All modes still undergo exact contact, determinism and pairwise clearance checks above.
                if (!DirectionalPaths.supports(mode) && mode.ordinal<30) for(i in 2 until a.pads.size) {
                    val p=a.pads[i-2];val q=a.pads[i-1];val r=a.pads[i]
                    val delta=atan2(r.y-q.y,r.x-q.x)-atan2(q.y-p.y,q.x-p.x)
                    assertTrue(abs(atan2(sin(delta),cos(delta)))<=if(mode==PathStyle.SQUARE) PI/2+0.000001 else 1.200001)
                }
            }
        }
    }
    @Test fun circularAndFreeFlowCanMoveDown() {
        val beats=DoubleArray(100){.5+it*.5}
        for(mode in listOf(PathStyle.CIRCULAR,PathStyle.FREE_FLOW)) {
            val t=Timeline(beats,mode)
            assertTrue(mode.name,t.pads.indices.drop(1).any { t.pads[it].y>t.pads[it-1].y })
            val camera=CameraController(t); val p=Timeline.Position()
            camera.at(3.2,p); val roll=p.z
            camera.at(40.0,p); camera.at(3.2,p)
            assertEquals(roll,p.z,0.0)
        }
    }
}
