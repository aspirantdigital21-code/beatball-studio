package com.pxr.beatball.render3d

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class CinematicFramingTest {
    private fun path(t:Double,out:FloatArray) {
        out[0]=(1.42*sin(t*8)).toFloat()
        out[1]=(-t*3.0+0.4*sin(t*10)).toFloat()
        out[2]=(0.96+0.4*sin(t*4)).toFloat()
    }

    @Test fun deterministicRegardlessOfSeekOrder() {
        val planner=CinematicFraming.Planner()
        val a=planner.at(4.0,1f,1f,9.0/16,0.195f,::path)
        planner.at(20.0,1f,1f,9.0/16,0.195f,::path)
        assertEquals(a,planner.at(4.0,1f,1f,9.0/16,0.195f,::path))
    }

    @Test fun keepsSampledMarbleInsideConservativeProjectionBounds() {
        val planner=CinematicFraming.Planner()
        val p=FloatArray(3)
        for(aspect in listOf(9.0/16,3.0/4,16.0/9)) for(i in 0..120) {
            val t=i/60.0
            val pose=planner.at(t,1.5f,1.1f,aspect,.195f,::path)
            for(k in 0..13) {
                val ts=if(k==13)t else t-.30+.78*k/12
                path(ts,p)
                val required=CinematicFraming.requiredDistance(p[0]-pose.x,p[1]-pose.y,p[2]-pose.z,.375,aspect)
                assertTrue("aspect=$aspect time=$t",pose.distance>=required-0.0001)
            }
        }
    }

    @Test fun closerStationaryCompositionAndForwardLookAhead() {
        val planner=CinematicFraming.Planner()
        val still=planner.at(1.0,1f,1f,9.0/16,.16f) { _,out ->
            out[0]=1f; out[1]=-2f; out[2]=.96f
        }
        assertTrue(still.distance in 9.6..10.0)
        assertEquals(1.0,still.x,0.0001)
        val falling=planner.at(1.0,1f,1f,9.0/16,.16f) { t,out ->
            out[0]=0f; out[1]=(-3*t).toFloat(); out[2]=.96f
        }
        assertTrue(falling.y< -3.0)
        assertTrue(falling.eyeZ>falling.z)
    }
}
