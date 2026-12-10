package com.pxr.beatball.render3d

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class Contact3DTest {
    @Test fun sphereTouchesEveryInstrumentNormal() {
        for (raw in -720..720 step 5) {
            val a=Contact3D.angle(raw.toFloat())
            val nx=Contact3D.nx(a);val ny=Contact3D.ny(a)
            assertTrue(ny>=.49999f)
            for (half in listOf(.11f,.27f,.231f,.34f,.357f,.0462f,.1428f,.3637307f)) {
                val radius=.23f
                val offset=Contact3D.padOffset(radius,half,Contact3D.recoil(0.0,1.0))
                val surfaceX=-nx*offset+nx*half
                val surfaceY=-ny*offset+ny*half
                assertEquals(radius,hypot(surfaceX,surfaceY),1e-6f)
            }
        }
    }
    @Test fun crystalUsesActualProjectedRadius() {
        for(a in 0..360 step 5){
            val r=Contact3D.support(.25f,true,a.toFloat(),0f,1f)
            assertTrue(r in .19f.. .250001f)
        }
    }
    @Test fun recoilStartsAtContactAndRailSupportsSphere() {
        assertEquals(0f,Contact3D.recoil(0.0,1.0),0f)
        val z=Contact3D.railDepth(.24f,.12f,.026f)
        assertEquals(.24f,hypot(.12f,Contact3D.DEPTH-z-.026f),1e-6f)
    }
}
