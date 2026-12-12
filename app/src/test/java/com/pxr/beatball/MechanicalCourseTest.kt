package com.pxr.beatball

import com.pxr.beatball.mechanics.*
import com.pxr.beatball.render3d.PadContact
import com.pxr.beatball.render3d.WallMechanics
import com.pxr.beatball.theme.styles.PadShape
import com.pxr.beatball.theme.styles.StudioOptions
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class MechanicalCourseTest {
    private val beats=DoubleArray(12){it*1.2}
    private val points=List(beats.size){i->PadContact.Point(i*1.65f,-i*1.5f)}
    private val radius=.16f
    private val tilts=FloatArray(beats.size)
    private val shapes=List(beats.size){PadShape.PIANO_BAR}
    private val pads=Array<PadContact.Pad?>(beats.size){i->PadContact.Pad(points[i],shapes[i],0f,radius)}
    private val guides=arrayOfNulls<WallMechanics.Guide>(beats.size-1)
    private fun legacy(i:Int,u:Float)=PadContact.Flight(points[i],points[i+1],.75f).at(u)
    private fun build(o:MechanicalOptions,seed:Long=2L)=MechanicalCourse.build(beats,points,pads,tilts,shapes,guides,radius,seed,o,::legacy)
    @Test fun originalModeIsDefaultAndDisabledLabDoesNotPlan() {
        assertFalse(StudioOptions().mechanical.active)
        assertFalse(StudioOptions().needs3d)
        assertNull(build(MechanicalOptions()))
        assertNull(build(MechanicalOptions(enabled=true,density=0)))
        assertNull(build(MechanicalOptions(enabled=true,mechanisms=emptySet())))
        assertTrue(StudioOptions(mechanical=MechanicalOptions(enabled=true)).needs3d)
    }
    @Test fun springContactsRetainBeatAnchorsAndMoveBetweenNotes() {
        val o=MechanicalOptions(true,setOf(Mechanism.SPRING),70,100)
        val a=requireNotNull(build(o));val b=requireNotNull(build(o))
        assertTrue("At least one safe spring must be admitted",a.accepted>0)
        assertEquals(a.accepted,b.accepted)
        for(i in 0 until beats.lastIndex) {
            val s=a.segment(i) ?: continue
            assertEquals(points[i],s.at(0f));assertEquals(points[i+1],s.at(1f))
            assertEquals(s.at(.5f),b.segment(i)?.at(.5f))
            assertTrue(s.at(.5f).y>legacy(i,.5f).y)
            val pose=requireNotNull(a.pose(i,beats[i]))
            assertEquals(pads[i]!!.centerX,pose.x,1e-5f)
            assertEquals(pads[i]!!.centerY,pose.y,1e-5f)
            assertTrue(requireNotNull(a.pose(i,beats[i]+.25)).y<pose.y)
            for(k in 0..128) {
                val p=s.at(k/128f)
                assertTrue(p.x.isFinite()&&p.y.isFinite()&&p.z.isFinite())
                assertTrue(pads.all{it==null || it.clearance(p)>=-.0021f})
            }
        }
        for(i in 0 until beats.lastIndex-1) assertEquals(a.spin(i,1f),a.spin(i+1,0f),.001f)
    }
    @Test fun railGeometryUsesSameMotionCenterline() {
        val a=requireNotNull(build(MechanicalOptions(true,setOf(Mechanism.CURVED_RAIL),55,100)))
        assertTrue("At least one safe curved track must be admitted",a.accepted>0)
        for(i in 0 until beats.lastIndex) {
            val s=a.segment(i) ?: continue
            val tubes=MechanicalTrackGeometry.tubes(s,radius)
            assertEquals(s.steps*2,tubes.size)
            assertTrue(tubes.all{!it.pipe && it.radius>0 && it.from!=it.to})
            assertEquals(points[i],s.at(0f))
            assertEquals(points[i+1],s.at(1f))
        }
    }
    @Test fun allSelectedMechanismsRemainFiniteAndDeterministic() {
        for(kind in Mechanism.entries) {
            val o=MechanicalOptions(true,setOf(kind),65,100)
            val a=requireNotNull(build(o));val b=requireNotNull(build(o))
            assertEquals(a.accepted,b.accepted)
            for(i in 0 until beats.lastIndex) {
                val s=a.segment(i) ?: continue
                assertEquals(kind,s.kind)
                assertEquals(points[i],s.at(0f));assertEquals(points[i+1],s.at(1f))
                for(k in 0..32) {
                    val p=s.at(k/32f)
                    assertEquals(p,b.segment(i)?.at(k/32f))
                    assertTrue(p.x.isFinite()&&p.y.isFinite()&&p.z.isFinite())
                }
            }
        }
    }
}
