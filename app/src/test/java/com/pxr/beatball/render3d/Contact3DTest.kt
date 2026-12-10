package com.pxr.beatball.render3d

import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.theme.styles.PadShape
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class Contact3DTest {
    @Test fun allInstrumentMeshesHaveCommonContactSurface() {
        for(shape in PadShape.values()){
            val key=Contact3D.key(shape)
            for(recoil in listOf(0f,.02f,.065f)){
                val top=key.center(recoil)+key.upper
                assertEquals(shape.name,Contact3D.SURFACE-recoil,top,1e-6f)
                assertTrue(key.base(recoil)>=0f)
                for(radius in listOf(.17f,.23f,.26f)){
                    val center=Contact3D.centerHeight(radius,0f,recoil)
                    assertEquals(shape.name,top,center-radius,1e-6f)
                }
            }
        }
    }
    @Test fun pianoKeyHasBroadPlayableTopNotVerticalBlock(){
        val ring=InstrumentGeometry.barRing()
        val key=Contact3D.key(PadShape.PIANO_BAR)
        val w=(ring.maxOf{it[0]}-ring.minOf{it[0]})*key.sx
        val depth=(ring.maxOf{it[1]}-ring.minOf{it[1]})*key.sy
        val thickness=2*InstrumentGeometry.BAR_HALF_THICKNESS*key.sz
        assertTrue(w>1.1f)
        assertTrue(depth>.40f)
        assertTrue(depth/thickness>3f)
        // The actual top cap is centered on the beat anchor.
        val real=key.withMeshBounds(-InstrumentGeometry.BAR_HALF_THICKNESS,InstrumentGeometry.BAR_HALF_THICKNESS)
        assertEquals(Contact3D.SURFACE,real.center(0f)+InstrumentGeometry.BAR_HALF_THICKNESS*key.sz,1e-6f)
    }
    @Test fun actualMeshBoundsOverrideAssumedContactDimensions(){
        val key=Contact3D.key(PadShape.MECHANICAL).withMeshBounds(-.08f,.17f)
        assertEquals(Contact3D.SURFACE,key.center(0f)+.17f*key.sz,1e-6f)
        assertEquals(.88f-(.17f+.08f)*key.sz,key.base(0f),1e-6f)
    }
    @Test fun cameraRevealsVerticalMotionAtAnyZoom(){
        val tilt=atan2(hypot(InstrumentGeometry.CAMERA_X,InstrumentGeometry.CAMERA_Y),InstrumentGeometry.CAMERA_Z)*180/PI
        assertTrue(tilt in 35.0..48.0)
    }
    @Test fun bounceIsRealHeightAndContactsEveryBeat() {
        val beats=doubleArrayOf(.5,1.0,1.5,2.0)
        val t=Timeline(beats)
        val radius=.23f
        for(i in beats.indices){
            val p=t.ballAt(beats[i])
            assertEquals(t.pads[i].x,p.x,0.0)
            assertEquals(t.pads[i].y,p.y,0.0)
            assertEquals(Contact3D.SURFACE,Contact3D.centerHeight(radius,(p.z*.0125).toFloat(),0f)-radius,1e-6f)
            if(i<beats.lastIndex){
                val mid=t.ballAt((beats[i]+beats[i+1])/2)
                assertTrue(Contact3D.centerHeight(radius,(mid.z*.0125).toFloat(),0f)>Contact3D.SURFACE+radius+.5f)
            }
        }
    }
    @Test fun crystalHasVertexAtPhysicalBottom(){
        val phi=(1+sqrt(5.0))/2
        val n=sqrt(1+phi*phi)
        val a=Contact3D.CRYSTAL_TIP_X*PI/180
        val y=(-cos(a)+phi*sin(a))/n
        val z=(-sin(a)-phi*cos(a))/n
        assertEquals(0.0,y,1e-6)
        assertEquals(-1.0,z,1e-6)
    }
    @Test fun recoilIsContinuousAtDepartureAndRailIsTangent(){
        val hold=.052
        assertEquals(0f,Contact3D.recoil(0.0,1.0,hold,false),1e-6f)
        assertEquals(0f,Contact3D.recoil(hold,1.0,hold,false),1e-6f)
        assertTrue(Contact3D.recoil(hold/2,1.0,hold,false)>0f)
        for(radius in listOf(.17f,.23f,.26f)){
            val z=Contact3D.railDepth(radius,.12f,.026f)
            assertEquals(radius+.026f,hypot(.12f,Contact3D.SURFACE+radius-z),1e-6f)
        }
    }
}
