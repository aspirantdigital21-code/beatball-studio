package com.pxr.beatball.engine

import kotlin.math.*
import com.pxr.beatball.theme.styles.CameraStyle

/** A deterministic 60 Hz replay of the reference camera's 0.12 smoothing. */
class CameraController(private val timeline: Timeline, private val style: CameraStyle = CameraStyle.CINEMATIC) {
    private val ball = Timeline.Position()
    private val ahead = Timeline.Position()
    private val start = (timeline.beats.firstOrNull() ?: 0.0) - 0.9
    private val step = 1.0 / 60.0
    private val count = ceil(((timeline.beats.lastOrNull() ?: start) - start + 2) / step).toInt() + 1
    private val xs = DoubleArray(count)
    private val ys = DoubleArray(count)
    private val rolls = DoubleArray(count)

    init {
        var x = timeline.pads.firstOrNull()?.x ?: 0.0
        var y = timeline.pads.firstOrNull()?.y ?: 0.0
        var roll = 0.0
        for (i in 0 until count) {
            val t = start + i * step
            timeline.ballAt(t, ball); timeline.ballAt(t + 0.35, ahead)
            x += (ball.x + (ahead.x - ball.x) * 0.6 - x) * style.follow
            y += (ball.y + (ahead.y - ball.y) * 0.6 - y) * style.follow
            val dx = ahead.x - ball.x
            val dy = ahead.y - ball.y
            val target = if (timeline.pathStyle == PathStyle.CLASSIC || hypot(dx, dy) < 1e-6) 0.0 else -dx / hypot(dx, dy) * style.roll
            roll += (target - roll) * .055
            xs[i] = x; ys[i] = y; rolls[i] = roll
        }
    }

    fun at(time: Double, out: Timeline.Position) {
        val frame = ((time - start) / step).coerceIn(0.0, xs.lastIndex.toDouble())
        val i = frame.toInt(); val j = min(i + 1, xs.lastIndex); val u = frame - i
        out.x = xs[i] + (xs[j] - xs[i]) * u
        out.y = ys[i] + (ys[j] - ys[i]) * u
        out.z = rolls[i] + (rolls[j] - rolls[i]) * u
    }
}
