package com.pxr.beatball.render3d

import com.pxr.beatball.engine.Motion
import org.junit.Assert.*
import org.junit.Test

class RealisticMotionTest {
    private fun p(x: Float,y: Float)=PadContact.Point(x,y)
    @Test fun fixedGravityAndExactEndpoints() {
        for (dt in listOf(0.35,0.45,0.55)) {
            val a=p(-1f,0f); val b=p(1f,-0.7f)
            val f=RealisticMotion.ballistic(a,b,dt,emptyList(),null)!!
            assertEquals(a,f.at(0f)); assertEquals(b,f.at(1f))
            val y0=f.at(0.4f).y; val y1=f.at(0.5f).y; val y2=f.at(0.6f).y
            assertEquals(-RealisticMotion.GRAVITY.toDouble(),(y0-2*y1+y2)/(dt*dt*0.01),0.01)
        }
    }
    @Test fun impossibleBounceRejectsRatherThanChangingGravity() {
        assertNull(RealisticMotion.ballistic(p(0f,0f),p(1f,-1f),0.12,emptyList(),null))
    }
    @Test fun introductionAcceleratesTowardsContact() {
        val a=RealisticMotion.introHeight(0.3f)
        val b=RealisticMotion.introHeight(0.2f)
        val c=RealisticMotion.introHeight(0.1f)
        assertTrue(a-b<c*-1+b)
        assertEquals(0.0,RealisticMotion.introHeight(0f).toDouble(),0.00001)
    }
    @Test fun guideDistanceAndSpinAreMonotoneAndEndAtContact() {
        val guide=WallMechanics.Guide(Motion.CHUTE,0,WallMechanics.Point(-1f,0f),WallMechanics.Point(1f,-1f))
        val travel=RealisticMotion.GuideTravel(guide,0.16f)
        assertEquals(0.0,travel.parameter(0f).toDouble(),0.0)
        assertEquals(1.0,travel.parameter(1f).toDouble(),0.0)
        assertTrue(travel.distance(0.75f)-travel.distance(0.5f)>travel.distance(0.25f))
        assertEquals(-travel.length/0.16*180/Math.PI,travel.spin(1f).toDouble(),0.001)
    }
    @Test fun boreOffsetIsDownwardAndMaintainsEndpoints() {
        for (direction in listOf(-1f,1f)) {
            val guide=WallMechanics.Guide(Motion.CHUTE,0,WallMechanics.Point(0f,0f),WallMechanics.Point(direction*2f,-1f))
            for (r in listOf(0.145f,0.16f,0.195f)) {
                val travel=RealisticMotion.GuideTravel(guide,r)
                val mid=(guide.start+guide.end)*0.5f
                val center=guide.center(mid)
                val p=travel.point(mid)
                assertTrue(travel.offset>0f)
                assertTrue(p.y<center.y)
                assertTrue(kotlin.math.hypot(p.x-center.x,p.y-center.y)+r < WallMechanics.PIPE_RADIUS*WallMechanics.PIPE_INNER_RATIO)
                assertEquals(guide.a,travel.at(0f))
                assertEquals(guide.b,travel.at(1f))
                assertEquals(guide.center(guide.start),travel.point(guide.start))
                assertEquals(guide.center(guide.end),travel.point(guide.end))
            }
        }
    }
    @Test fun airborneSpinContinuesAcrossReversingFlight() {
        val guide=WallMechanics.Guide(Motion.CHUTE,0,WallMechanics.Point(-1f,0f),WallMechanics.Point(1f,-1f))
        val travel=RealisticMotion.GuideTravel(guide,0.16f)
        val rolling=RealisticMotion.spin(0f,p(-1f,0f),p(1f,-1f),0.7,0.16f,travel)
        val airborne=RealisticMotion.spin(rolling.at(1f),p(1f,-1f),p(-1f,-2f),0.4,0.16f,null,rolling.exitOmega)
        assertEquals(rolling.at(1f).toDouble(),airborne.at(0f).toDouble(),0.0001)
        assertEquals(rolling.exitOmega.toDouble(),airborne.exitOmega.toDouble(),0.0001)
        assertTrue(airborne.at(1f)<airborne.at(0f))
    }
    @Test fun reboundNormalMatchesMomentumAndRestitution() {
        val incoming=RealisticMotion.Velocity(2f,-6f)
        val outgoing=RealisticMotion.Velocity(0f,3f)
        val tilt=RealisticMotion.reboundTilt(incoming,outgoing)!!
        val rad=tilt*Math.PI/180.0
        val nx=-kotlin.math.sin(rad).toFloat(); val ny=kotlin.math.cos(rad).toFloat()
        assertTrue(tilt in 0f..22f)
        assertTrue(incoming.normal(nx,ny)<0f)
        assertTrue(outgoing.normal(nx,ny)>0f)
        assertEquals((incoming.x*ny-incoming.y*nx).toDouble(),(outgoing.x*ny-outgoing.y*nx).toDouble(),0.0001)
        assertNull(RealisticMotion.reboundTilt(RealisticMotion.Velocity(0f,-1f),RealisticMotion.Velocity(0f,4f)))
    }
    @Test fun individualRungsAreTangentAndHopsClearEveryRung() {
        for (direction in listOf(-1f,1f)) for (variant in listOf(0,8,16)) {
            val guide=WallMechanics.Guide(Motion.LADDER,variant,WallMechanics.Point(0f,0f),WallMechanics.Point(direction*2f,-1f))
            val radius=0.16f
            val rungs=(0..guide.rungCount).map { guide.surface(guide.rungU(it),radius) }
            for (i in 0..guide.rungCount) {
                val p=RealisticMotion.ladderPoint(guide,radius,guide.rungU(i))
                val rung=rungs[i]
                assertEquals((radius+guide.rungRadius).toDouble(),kotlin.math.hypot(p.x-rung.x,p.y-rung.y).toDouble(),0.0001)
            }
            for (i in 0..128) {
                val p=RealisticMotion.ladderPoint(guide,radius,i/128f)
                for(rung in rungs) assertTrue(kotlin.math.hypot(p.x-rung.x,p.y-rung.y)>=radius+guide.rungRadius-0.0001f)
            }
            assertEquals(guide.a,RealisticMotion.ladderPoint(guide,radius,0f))
            assertEquals(guide.b,RealisticMotion.ladderPoint(guide,radius,1f))
        }
    }
    @Test fun impactDeflectionOnlyMovesAwayFromBall() {
        assertEquals(0.0,RealisticMotion.deflection(0.0,1.0).toDouble(),0.0)
        for(i in 0..200) assertTrue(RealisticMotion.deflection(i/1000.0,1.0)>=0f)
    }
}
