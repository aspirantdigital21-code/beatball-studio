package com.pxr.beatball.render

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.engine.Timeline
import kotlin.math.hypot

class RailRenderer {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val pathL = Path()
    private val pathR = Path()
    private val ctrl = Timeline.Position()

    fun draw(c: Canvas, timeline: Timeline, i: Int, accent: Int, visibility: Float, active: Boolean) {
        if (i !in timeline.segments.indices || timeline.segments[i] != Timeline.SegmentKind.RAIL) return
        val a = timeline.pads[i]
        val b = timeline.pads[i + 1]
        timeline.railControl(i, ctrl)

        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = hypot(dx, dy).coerceAtLeast(1.0)
        val nx = (-dy / len * 13.0).toFloat()
        val ny = (dx / len * 13.0).toFloat()

        pathL.reset()
        pathL.moveTo(a.x.toFloat() + nx, a.y.toFloat() + ny)
        pathL.quadTo(ctrl.x.toFloat() + nx, ctrl.y.toFloat() + ny, b.x.toFloat() + nx, b.y.toFloat() + ny)

        pathR.reset()
        pathR.moveTo(a.x.toFloat() - nx, a.y.toFloat() - ny)
        pathR.quadTo(ctrl.x.toFloat() - nx, ctrl.y.toFloat() - ny, b.x.toFloat() - nx, b.y.toFloat() - ny)

        val alpha = (255 * visibility).toInt().coerceIn(0, 255)
        p.color = ColorUtils.setAlphaComponent(accent, (alpha * if (active) 0.45f else 0.18f).toInt())
        p.strokeWidth = if (active) 11f else 7f
        c.drawPath(pathL, p)
        c.drawPath(pathR, p)

        p.color = ColorUtils.setAlphaComponent(0xffe6ecf5.toInt(), (alpha * 0.85f).toInt())
        p.strokeWidth = 3.2f
        c.drawPath(pathL, p)
        c.drawPath(pathR, p)
    }
}
