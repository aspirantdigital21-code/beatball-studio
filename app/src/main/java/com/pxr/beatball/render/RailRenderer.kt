package com.pxr.beatball.render

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.engine.Motion
import com.pxr.beatball.engine.Timeline
import kotlin.math.hypot

/** Renders reference-grade chrome wire rails with wall pins, frosted glass tubes, and stepped neon ladders. */
internal class RailRenderer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val path = Path()

    fun draw(c: Canvas, timeline: Timeline, index: Int, accent: Int = 0xff7ce4dc.toInt(), active: Boolean = false) {
        val motion = timeline.motionAfter(index)
        val from = timeline.pads[index]
        val to = timeline.pads[index + 1]
        val dx = to.x - from.x
        val dy = to.y - from.y
        val distance = hypot(dx, dy).coerceAtLeast(1.0)
        val nx = (-dy / distance).toFloat()
        val ny = (dx / distance).toFloat()
        val arc = if (motion == Motion.LADDER) 0f else timeline.railBend(index).toFloat()
        val x = from.x.toFloat()
        val y = from.y.toFloat()
        val ex = to.x.toFloat()
        val ey = to.y.toFloat()

        val pins = if (motion == Motion.LADDER) ladderRungs else wirePins
        for (u in pins) {
            val px = x + (ex - x) * u + nx * 4 * arc * u * (1 - u)
            val py = y + (ey - y) * u + ny * 4 * arc * u * (1 - u)
            if (motion != Motion.CHUTE) {
                paint.style = Paint.Style.STROKE; paint.strokeWidth = 3.5f
                paint.color = 0x35000000
                c.drawLine(px + 6f, py + 6f, px + 16f, py + 30f, paint)
                paint.strokeWidth = 2.6f
                paint.color = 0xff8d97a6.toInt()
                c.drawLine(px, py, px + 8f, py + 24f, paint)
                paint.style = Paint.Style.FILL
                paint.color = 0xff2b303b.toInt()
                c.drawCircle(px + 8f, py + 24f, 3.6f, paint)
                paint.color = 0xffe4eaf2.toInt()
                c.drawCircle(px, py, 2.6f, paint)
            }
        }

        paint.style = Paint.Style.STROKE
        when (motion) {
            Motion.CHUTE -> {
                path.reset()
                path.moveTo(x, y)
                path.quadTo((x + ex) / 2 + nx * arc * 2, (y + ey) / 2 + ny * arc * 2, ex, ey)

                c.save(); c.translate(10f, 18f)
                paint.color = 0x38000000; paint.strokeWidth = 48f
                c.drawPath(path, paint)
                c.restore()

                val glassTint = ColorUtils.blendARGB(accent, 0xff5a7d8a.toInt(), 0.55f)
                paint.color = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(glassTint, Color.BLACK, .42f), 200)
                paint.strokeWidth = 48f
                c.drawPath(path, paint)
                paint.color = ColorUtils.setAlphaComponent(glassTint, 125)
                paint.strokeWidth = 40f
                c.drawPath(path, paint)
                paint.color = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(glassTint, Color.WHITE, .28f), 90)
                paint.strokeWidth = 26f
                c.drawPath(path, paint)

                paint.style = Paint.Style.STROKE; paint.strokeWidth = 5f
                for (u in floatArrayOf(0.05f, 0.50f, 0.95f)) {
                    val cx = x + (ex - x) * u + nx * 4 * arc * u * (1 - u)
                    val cy = y + (ey - y) * u + ny * 4 * arc * u * (1 - u)
                    paint.color = 0xff2b323e.toInt()
                    c.drawLine(cx - nx * 24f, cy - ny * 24f, cx + nx * 24f, cy + ny * 24f, paint)
                    paint.strokeWidth = 2f; paint.color = 0xffdce4f0.toInt()
                    c.drawLine(cx - nx * 23f, cy - ny * 23f, cx + nx * 23f, cy + ny * 23f, paint)
                    paint.strokeWidth = 5f
                }
            }
            Motion.LADDER -> {
                for ((idx, u) in ladderRungs.withIndex()) {
                    val sx = x + (ex - x) * u
                    val sy = y + (ey - y) * u
                    paint.color = 0x45000000; paint.strokeWidth = 11f
                    c.drawLine(sx - nx * 24f + 5f, sy - ny * 24f + 9f, sx + nx * 24f + 5f, sy + ny * 24f + 9f, paint)
                    val rungCol = if (active) ColorUtils.blendARGB(accent, Color.WHITE, (idx % 2) * 0.25f) else 0xff626d7d.toInt()
                    paint.color = rungCol; paint.strokeWidth = 9.5f
                    c.drawLine(sx - nx * 24f, sy - ny * 24f, sx + nx * 24f, sy + ny * 24f, paint)
                    paint.color = if (active) 0xd8ffffff.toInt() else 0x70ffffff
                    paint.strokeWidth = 2.4f
                    c.drawLine(sx - nx * 22f, sy - ny * 22f - 2f, sx + nx * 22f, sy + ny * 22f - 2f, paint)
                }
                for (side in floatArrayOf(-24f, 24f)) {
                    val ox = nx * side; val oy = ny * side
                    paint.color = 0xff3b424d.toInt(); paint.strokeWidth = 6f
                    c.drawLine(x + ox, y + oy, ex + ox, ey + oy, paint)
                    paint.color = 0xffe0e8f2.toInt(); paint.strokeWidth = 2f
                    c.drawLine(x + ox, y + oy, ex + ox, ey + oy, paint)
                }
            }
            else -> {
                for (side in rails) {
                    val ox = nx * side
                    val oy = ny * side
                    path.reset()
                    path.moveTo(x + ox, y + oy)
                    path.quadTo((x + ex) / 2 + ox + nx * arc * 2, (y + ey) / 2 + oy + ny * arc * 2, ex + ox, ey + oy)
                    c.save(); c.translate(4f, 8f)
                    paint.color = 0x35000000; paint.strokeWidth = 5.5f
                    c.drawPath(path, paint)
                    c.restore()
                    paint.color = 0xff39404a.toInt(); paint.strokeWidth = 5.2f
                    c.drawPath(path, paint)
                    paint.color = if (active) ColorUtils.blendARGB(accent, Color.WHITE, .55f) else 0xffeef4fa.toInt()
                    paint.strokeWidth = 2.0f
                    c.drawPath(path, paint)
                }
            }
        }
    }

    /** Translucent glossy glass sheen drawn OVER the ball so the marble visibly rolls inside pipes! */
    fun drawPipeOverlay(c: Canvas, timeline: Timeline, index: Int) {
        if (timeline.motionAfter(index) != Motion.CHUTE) return
        val from = timeline.pads[index]
        val to = timeline.pads[index + 1]
        val dx = to.x - from.x
        val dy = to.y - from.y
        val distance = hypot(dx, dy).coerceAtLeast(1.0)
        val nx = (-dy / distance).toFloat()
        val ny = (dx / distance).toFloat()
        val arc = timeline.railBend(index).toFloat()
        val x = from.x.toFloat(); val y = from.y.toFloat()
        val ex = to.x.toFloat(); val ey = to.y.toFloat()

        paint.style = Paint.Style.STROKE
        path.reset()
        path.moveTo(x - nx * 11f, y - ny * 11f)
        path.quadTo((x + ex) / 2 - nx * 11f + nx * arc * 2, (y + ey) / 2 - ny * 11f + ny * arc * 2, ex - nx * 11f, ey - ny * 11f)
        paint.color = 0x62ffffff
        paint.strokeWidth = 7.5f
        c.drawPath(path, paint)
        paint.color = 0x99ffffff.toInt()
        paint.strokeWidth = 2.4f
        c.drawPath(path, paint)
    }

    private companion object {
        val wirePins = floatArrayOf(.14f, .32f, .50f, .68f, .86f)
        val ladderRungs = floatArrayOf(.12f, .28f, .44f, .60f, .76f, .90f)
        val rails = floatArrayOf(-11.5f, 11.5f)
    }
}
