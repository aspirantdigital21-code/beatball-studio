package com.pxr.beatball.render

import android.graphics.*
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.theme.themes.Diwali
import kotlin.math.max

class TrailRenderer {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
    private val sample = Timeline.Position()
    fun draw(c: Canvas, timeline: Timeline, t: Double, ball: Timeline.Position, s: Float, ox: Float, oy: Float, length: Int = 46) {
        var px = ox + ball.x.toFloat() * s; var py = oy + (ball.y * .6 - ball.z * .9).toFloat() * s
        for (k in 1..length) {
            timeline.ballAt(max(0.0, t - k * .011), sample)
            val x = ox + sample.x.toFloat() * s; val y = oy + (sample.y * .6 - sample.z * .9).toFloat() * s
            val f = 1 - k / length.toFloat()
            p.color = Diwali.trail[k - 1]; p.alpha = (f * .85f * 255).toInt(); p.strokeWidth = max(1f, f * 17 * s)
            c.drawLine(px, py, x, y, p); px = x; py = y
        }
    }
}
