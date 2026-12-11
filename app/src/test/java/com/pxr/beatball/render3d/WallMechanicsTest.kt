package com.pxr.beatball.render3d

import com.pxr.beatball.engine.Motion
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class WallMechanicsTest {
    private fun point(x: Float, y: Float) = WallMechanics.Point(x, y)

    @Test fun pipeBoreHasRoomAndCenterlineMatchesMarble() {
        assertTrue(WallMechanics.PIPE_RADIUS * WallMechanics.PIPE_INNER_RATIO > WallMechanics.MAX_BALL_RADIUS + 0.025f)
        val guide = WallMechanics.Guide(Motion.CHUTE, 0, point(-1f, 0f), point(1f, -1f), point(-1f, -2f))
        for (i in 0..WallMechanics.SEGMENTS) {
            val u = guide.segmentU(i)
            assertEquals(guide.surface(u, 0.195f), guide.marble(u, 0.195f, 0.195f))
        }
        assertEquals(guide.a, guide.marble(0f, 0.195f, 0.195f))
        assertEquals(guide.b, guide.marble(1f, 0.195f, 0.195f))
        assertTrue(guide.end < 1f)
    }

    @Test fun ladderRungsContactAndIntermediateHops() {
        for (index in listOf(0, 8, 16)) {
            val guide = WallMechanics.Guide(Motion.LADDER, index, point(-1f, 0f), point(1f, -1f))
            for (i in 0..guide.rungCount) {
                val u = guide.rungU(i)
                val p = guide.marble(u, 0.195f, 0.195f)
                val q = guide.surface(u, 0.195f)
                assertEquals((0.195f + guide.rungRadius).toDouble(), hypot(p.x-q.x, p.y-q.y).toDouble(), 0.0001)
                if (i < guide.rungCount) {
                    val mid = (u + guide.rungU(i+1)) * 0.5f
                    val m = guide.marble(mid, 0.195f, 0.195f)
                    val s = guide.surface(mid, 0.195f)
                    assertTrue(hypot(m.x-s.x, m.y-s.y) > 0.195f + guide.rungRadius + 0.04f)
                }
            }
        }
    }

    @Test fun consecutiveGuidesUseClearanceOrCanBeOmitted() {
        val a = point(-1f, 0f); val b = point(1f, -1f); val c = point(-1f, -2f)
        val next = WallMechanics.Guide(Motion.LADDER, 1, b, c)
        val prior = WallMechanics.Guide(Motion.CHUTE, 0, a, b, c)
        if (prior.hasClearExit(c, next)) {
            for (i in 0..96) {
                assertTrue(prior.clearance(next.marble(i / 96f, 0.145f, 0.195f)) >= 0f)
            }
        } else {
            assertTrue(prior.end <= prior.start + 0.101f)
        }
    }

    @Test fun ordinaryBounceUnchangedAndReversingExitClearsGuide() {
        val a = point(-1f, 0f); val b = point(1f, -1f); val c = point(-1f, -2f)
        val normal = WallMechanics.flight(b, c, 0.45, null)
        assertEquals(WallMechanics.normalHeight(-1f, 0.45).toDouble(), normal.height.toDouble(), 0.0)
        for (motion in listOf(Motion.CHUTE, Motion.LADDER, Motion.RAIL)) {
            val guide = WallMechanics.Guide(motion, 0, a, b, c)
            val flight = WallMechanics.flight(b, c, 0.45, guide)
            assertTrue(motion.name, guide.clearFlight(b, c, flight.height, flight.depth))
            assertTrue(flight.height <= normal.height)
        }
    }
}
