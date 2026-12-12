package com.pxr.beatball.render3d

import com.pxr.beatball.engine.PathStyle
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class VerticalPatternsTest {
    @Test fun allThreeAreTrueWallPlanePatternsWithUpAndDownTravel() {
        val signatures=HashSet<String>()
        for(style in listOf(PathStyle.CIRCULAR,PathStyle.SPIRAL,PathStyle.SQUARE)) {
            val a=VerticalPatterns.build(120,style,42L)
            val b=VerticalPatterns.build(120,style,42L)
            assertArrayEquals(a.x,b.x,0f);assertArrayEquals(a.y,b.y,0f)
            assertTrue(signatures.add(a.x.zip(a.y).toString()))
            assertTrue((1 until a.y.size).any{a.y[it]>a.y[it-1]+.1f})
            assertTrue((1 until a.y.size).any{a.y[it]<a.y[it-1]-.1f})
            for(i in a.x.indices) for(j in 0 until i)
                assertTrue("${style.name} $i $j",hypot(a.x[i]-a.x[j],a.y[i]-a.y[j])>=1.30f)
            if(style==PathStyle.SQUARE) for(i in 1 until a.x.size)
                assertTrue(abs(a.x[i]-a.x[i-1])<.0001f || abs(a.y[i]-a.y[i-1])<.0001f)
        }
    }
    @Test fun collisionNeighborhoodIncludesNonAdjacentTurns() {
        val x=floatArrayOf(0f,1f,20f,21f,0.2f)
        val y=floatArrayOf(0f,0f,20f,21f,1f)
        assertEquals(listOf(0,1,4),VerticalPatterns.nearby(x,y,0))
    }
}
