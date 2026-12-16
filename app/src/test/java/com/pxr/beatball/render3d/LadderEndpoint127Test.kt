package com.pxr.beatball.render3d

import com.pxr.beatball.engine.Motion
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class LadderEndpoint127Test {
    @Test fun refinedAndFallbackLiftsShareEndpointTangent(){
        for(direction in listOf(-1f,1f))for(refined in listOf(false,true)){
            val a=WallMechanics.Point(0f,0f)
            val b=WallMechanics.Point(direction*2f,-1f)
            val c=WallMechanics.Point(direction*4f,-2f)
            val v=RealisticMotion.Velocity(direction,-.5f)
            val first=RealisticMotion.GuideTravel(WallMechanics.Guide(Motion.LADDER,0,a,b),.16f,
                refineLadder=refined,seconds=.7f,incoming=v,outgoing=v)
            val second=RealisticMotion.GuideTravel(WallMechanics.Guide(Motion.LADDER,0,b,c),.16f,
                refineLadder=refined,seconds=.7f,incoming=v,outgoing=v)
            assertTrue(first.boundaryMatched)
            assertTrue(second.boundaryMatched)
            val joined=requireNotNull(ContactRebound.joinGuides(first,second))
            assertTrue(ContactRebound.joint(joined.first,joined.second).continuous)
            assertEquals(b,joined.first.at(1f))
            assertEquals(b,joined.second.at(0f))
            val end=first.measuredVelocity(true);val start=second.measuredVelocity(false)
            assertTrue("Rendered derivatives must agree",hypot(end.x-start.x,end.y-start.y)<.08f)
        }
    }
    @Test fun smoothLadderLiftsClearEachRung(){
        val radius=.16f
        val g=WallMechanics.Guide(Motion.LADDER,0,WallMechanics.Point(0f,0f),WallMechanics.Point(2f,-1f))
        for(refined in listOf(false,true)){
            val tr=RealisticMotion.GuideTravel(g,radius,refineLadder=refined)
            val rungs=(0..g.rungCount).map{g.surface(g.rungU(it),radius)}
            for(k in 0..256){
                val p=tr.point(k/256f)
                for(r in rungs)assertTrue(p.distance(r)>=radius+g.rungRadius-.0001f)
            }
        }
    }
}
