package com.pxr.beatball.engine

import org.junit.Assert.*
import org.junit.Test

class TimelineTest {
    @Test fun hitsExactlyAndSeeksDeterministically() {
        val timeline = Timeline(doubleArrayOf(0.5, 1.0, 1.7, 2.2))
        timeline.beats.forEachIndexed { i, time ->
            val ball = timeline.ballAt(time)
            assertEquals(0.0, ball.z, 0.0)
            assertEquals(timeline.pads[i].x, ball.x, 0.0)
            assertEquals(timeline.pads[i].y, ball.y, 0.0)
        }
        assertEquals(120.0, timeline.ballAt(0.75).z, 1e-9)
        val camera = CameraController(timeline); val p = Timeline.Position()
        camera.at(1.1, p); val x = p.x; val y = p.y
        camera.at(2.1, p); camera.at(1.1, p)
        assertEquals(x, p.x, 0.0); assertEquals(y, p.y, 0.0)
    }
}
