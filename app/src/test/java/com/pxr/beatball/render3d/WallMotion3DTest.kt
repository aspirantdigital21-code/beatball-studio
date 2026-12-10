package com.pxr.beatball.render3d

import com.pxr.beatball.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class WallMotion3DTest {
    @Test fun everyModeHitsEveryTimestampAndLimitsSpeed(){
        for(mode in PathStyle.values()){
            val gaps=doubleArrayOf(.10,.15,.20,.30,.50,.85,1.1)
            val beats=DoubleArray(42)
            for(i in 1 until beats.size)beats[i]=beats[i-1]+gaps[(i-1)%gaps.size]
            val route=WallMotion3D(Timeline(beats,mode))
            val a=Timeline.Position();val b=Timeline.Position()
            for(i in beats.indices){
                route.at(beats[i],a)
                assertEquals(route.xs[i],a.x,1e-9)
                assertEquals(route.ys[i],a.y,1e-9)
                assertEquals(WallTrack3D.DEPTH.toDouble(),a.z,0.0)
                if(i==beats.lastIndex)continue
                val dt=beats[i+1]-beats[i]
                assertTrue(route.ys[i+1]<route.ys[i])
                assertTrue(hypot(route.xs[i+1]-route.xs[i],route.ys[i+1]-route.ys[i])<=WallMotion3D.CRUISE*dt+1e-8)
                for(j in 1..100){
                    route.at(beats[i]+dt*(j-1)/100,a)
                    route.at(beats[i]+dt*j/100,b)
                    val speed=hypot(b.x-a.x,b.y-a.y)/(dt/100)
                    assertTrue("$mode $i speed=$speed",speed<=WallMotion3D.MAX_SPEED)
                }
            }
        }
    }
    @Test fun fastNotesUseCompactKeysAndCameraIsDeterministic(){
        val route=WallMotion3D(Timeline(doubleArrayOf(.5,.65,.8,1.4,2.0),PathStyle.ZIGZAG))
        assertTrue(route.scaleAt(1)<.5f)
        val a=Timeline.Position();val b=Timeline.Position()
        route.cameraAt(.73,a,b);val x=a.x;val y=a.y
        route.cameraAt(2.0,a,b);route.cameraAt(.73,a,b)
        assertEquals(x,a.x,0.0);assertEquals(y,a.y,0.0)
    }
    @Test fun shortBouncesInitiallyRise(){
        val t=Timeline(doubleArrayOf(.5,.7,.9,1.2),PathStyle.CLASSIC)
        val r=WallMotion3D(t);val p=Timeline.Position()
        r.at(.501,p)
        assertTrue(p.y>r.ys[0])
    }
}
