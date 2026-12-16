package com.pxr.beatball.render3d

import com.pxr.beatball.engine.Motion
import org.junit.Assert.*
import org.junit.Test

class GuideJoint127Test {
    private fun line(a:WallMechanics.Point,b:WallMechanics.Point,seconds:Float)=
        RealisticMotion.GuideTravel(WallMechanics.Guide(Motion.LADDER,0,a,b),.16f,refineLadder=false,seconds=seconds)
    @Test fun guideJointRetainsAnchorsAndMatchesVelocityWhenFeasible(){
        val a=WallMechanics.Point(0f,0f);val b=WallMechanics.Point(2f,-1f);val c=WallMechanics.Point(4f,-2f)
        // Use an explicit compatible shared tangent velocity.
        val v=RealisticMotion.Velocity(1f,-.5f)
        val left=line(a,b,.7f).withBoundary(v,v)
        val right=line(b,c,.7f).withBoundary(v,v)
        val pair=requireNotNull(ContactRebound.joinGuides(left,right))
        assertEquals(a,pair.first.at(0f));assertEquals(b,pair.first.at(1f))
        assertEquals(b,pair.second.at(0f));assertEquals(c,pair.second.at(1f))
        assertTrue(ContactRebound.joint(pair.first,pair.second).continuous)
    }
    @Test fun discontinuousGeometryIsNotSilentlyAccepted(){
        val left=line(WallMechanics.Point(0f,0f),WallMechanics.Point(2f,-1f),.7f)
        val right=line(WallMechanics.Point(2.2f,-1f),WallMechanics.Point(4f,-2f),.7f)
        assertTrue(ContactRebound.joint(left,right).positionError>.002f)
        assertNull(ContactRebound.joinGuides(left,right))
    }
}
