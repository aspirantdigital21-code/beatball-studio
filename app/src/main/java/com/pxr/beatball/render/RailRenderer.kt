package com.pxr.beatball.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.engine.Motion
import kotlin.math.hypot

internal class RailRenderer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val path = Path()

    fun draw(c: Canvas, timeline: Timeline, index: Int) {
        val motion = timeline.motionAfter(index)
        val from = timeline.pads[index]
        val to = timeline.pads[index + 1]
        val dx = to.x - from.x
        val dy = to.y - from.y
        val distance = hypot(dx, dy)
        val nx = (-dy / distance).toFloat()
        val ny = (dx / distance).toFloat()
        val arc = if (motion == Motion.LADDER) 0f else timeline.railBend(index).toFloat()
        val x = from.x.toFloat()
        val y = from.y.toFloat()
        val ex = to.x.toFloat()
        val ey = to.y.toFloat()
        paint.style = Paint.Style.FILL
        for (u in supports) {
            val sx = x + (ex - x) * u + nx * 4 * arc * u * (1 - u)
            val sy = y + (ey - y) * u + ny * 4 * arc * u * (1 - u)
            paint.color = 0x44000000
            c.drawOval(sx - 12, sy + 3, sx + 20, sy + 23, paint)
            paint.color = 0xff41484e.toInt()
            c.drawRoundRect(sx - 10, sy - 9, sx + 10, sy + 14, 4f, 4f, paint)
            paint.color = 0xffbec8c8.toInt()
            c.drawCircle(sx, sy, 3f, paint)
        }
        paint.style = Paint.Style.STROKE
        if (motion == Motion.CHUTE) {
            path.reset()
            path.moveTo(x, y)
            path.quadTo((x + ex) / 2 + nx * arc * 2, (y + ey) / 2 + ny * arc * 2, ex, ey)
            paint.color = 0xff263039.toInt()
            paint.strokeWidth = 46f
            c.drawPath(path, paint)
            paint.color = 0xff658993.toInt()
            paint.strokeWidth = 39f
            c.drawPath(path, paint)
            paint.color = 0xff3d5a64.toInt()
            paint.strokeWidth = 30f
            c.drawPath(path, paint)
        }
        if (motion == Motion.LADDER) {
            paint.color = 0xff94785b.toInt()
            paint.strokeWidth = 8f
            for (u in supports) {
                val sx = x + (ex - x) * u
                val sy = y + (ey - y) * u
                c.drawLine(sx - nx * 23, sy - ny * 23, sx + nx * 23, sy + ny * 23, paint)
            }
        }
        val width = if (motion == Motion.LADDER) 2f else if (motion == Motion.CHUTE) 1.6f else 1f
        for (side in rails) {
            val ox = nx * side * width
            val oy = ny * side * width
            path.reset()
            path.moveTo(x + ox, y + oy)
            path.quadTo((x + ex) / 2 + ox + nx * arc * 2, (y + ey) / 2 + oy + ny * arc * 2, ex + ox, ey + oy)
            paint.color = 0xff485258.toInt()
            paint.strokeWidth = 5f
            c.drawPath(path, paint)
            paint.color = 0xffc0cccc.toInt()
            paint.strokeWidth = 1.7f
            c.drawPath(path, paint)
        }
    }

    private companion object {
        val supports = floatArrayOf(.22f, .5f, .78f)
        val rails = floatArrayOf(-11f, 11f)
    }
}
