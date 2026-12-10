package com.pxr.beatball.render

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.theme.ThemeRegistry
import com.pxr.beatball.theme.styles.*
import kotlin.math.*

class PadRenderer(private val style: PadStyle = ThemeRegistry.default.pad) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val mechanical = if (style.shape == PadShape.MECHANICAL) MechanicalPad(style) else null
    private val top = Array(style.colors.size) { i -> gradient(style.colors[i], .45f, .22f) }
    private val side = Array(style.colors.size) { i -> gradient(style.colors[i], .05f, .62f) }
    private val add = PorterDuffXfermode(PorterDuff.Mode.ADD)

    private fun gradient(color: Int, light: Float, dark: Float) = LinearGradient(
        -30f, -24f, 38f, 32f,
        intArrayOf(ColorUtils.blendARGB(color, Color.WHITE, light), color, ColorUtils.blendARGB(color, Color.BLACK, dark)),
        null, Shader.TileMode.CLAMP
    )

    private fun shape(c: Canvas, dy: Float, inset: Float = 0f) {
        val w = 40f - inset
        val h = 28f - inset
        when (style.shape) {
            PadShape.TUBE -> c.drawRoundRect(-w, -h + dy, w, h + dy, h, h, p)
            PadShape.PLATE -> c.drawOval(-w, -h + dy, w, h + dy, p)
            PadShape.PILL, PadShape.ROUNDED, PadShape.MECHANICAL, PadShape.PIANO_BAR, PadShape.NEON_CYLINDER, PadShape.DRUM_DISC, PadShape.BOOMWHACKER ->
                c.drawRoundRect(-w, -h + dy, w, h + dy, if (style.shape == PadShape.PILL) h else style.corner, if (style.shape == PadShape.PILL) h else style.corner, p)
            PadShape.HEXAGON, PadShape.ROCK -> {
                path.reset()
                for (i in 0..5) {
                    val a = PI * i / 3
                    val factor = if (style.shape == PadShape.ROCK && i % 2 == 0) .78 else 1.0
                    val x = (cos(a) * w * factor).toFloat()
                    val y = (sin(a) * h * factor).toFloat() + dy
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close(); c.drawPath(path, p)
            }
            PadShape.PETAL -> {
                path.reset(); path.moveTo(0f, -h + dy); path.cubicTo(w, -h + dy, w, h + dy, 0f, h + dy)
                path.cubicTo(-w, h + dy, -w, -h + dy, 0f, -h + dy); path.close(); c.drawPath(path, p)
            }
        }
    }

    fun draw(c: Canvas, pad: Timeline.Pad, age: Double, strength: Double = 1.0, visibility: Float = 1f) {
        val x = pad.x.toFloat()
        val y = pad.y.toFloat()
        if (age >= 0 && age < .48) {
            p.color = style.edge
            p.alpha = (110 * strength * (1 - age / .48) * visibility).toInt().coerceIn(0, 255)
            p.style = Paint.Style.STROKE
            p.strokeWidth = (2.0 * (1 - age / .48) + .6).toFloat()
            c.drawCircle(x, y, (24 + age * 135).toFloat(), p)
        }
        val sp = if (age >= 0 && age < .45) exp(-age * 9) * cos(age * 28) * strength else 0.0
        val flash = if (age >= 0) exp(-age * 7.5) * strength else 0.0
        val k = Math.floorMod(pad.colorIndex, style.colors.size)
        val aScale = visibility.coerceIn(0f, 1f)

        c.save()
        c.translate(x, y)
        c.rotate((pad.rotation * 180 / PI).toFloat())

        if (mechanical != null) {
            mechanical.draw(c, k, sp, flash, aScale)
            c.restore()
            return
        }
        if (style.shape == PadShape.PIANO_BAR) {
            drawPianoBar(c, k, sp, flash, aScale)
            c.restore()
            return
        }
        if (style.shape == PadShape.NEON_CYLINDER) {
            drawNeonCylinder(c, k, sp, flash, aScale)
            c.restore()
            return
        }
        if (style.shape == PadShape.DRUM_DISC) {
            drawDrumDisc(c, k, sp, flash, aScale)
            c.restore()
            return
        }
        if (style.shape == PadShape.BOOMWHACKER) {
            drawBoomwhacker(c, k, sp, flash, aScale)
            c.restore()
            return
        }

        p.style = Paint.Style.FILL; p.color = 0x44000000; p.alpha = (68 * aScale).toInt()
        c.drawOval(-48f, 5f, 52f, 42f, p)
        c.scale((1 + style.squash * sp * .55).toFloat(), (1 - style.squash * sp).toFloat())
        p.color = Color.WHITE; p.alpha = (style.alpha * aScale).toInt(); p.shader = side[k]
        shape(c, style.thickness); p.shader = null
        p.color = Color.WHITE; p.alpha = (style.alpha * aScale).toInt(); p.shader = top[k]; shape(c, 0f); p.shader = null
        p.style = Paint.Style.STROKE; p.color = style.edge; p.alpha = (style.alpha * .75f * aScale).toInt(); p.strokeWidth = 2.4f; shape(c, 0f, 1.5f)
        p.color = 0x55ffffff; p.strokeWidth = 1f; shape(c, 0f, 5f)
        if (style.etched) {
            p.color = if (style.shape == PadShape.ROCK) style.edge else 0x8895acb8.toInt(); p.alpha = (140 * aScale).toInt(); p.strokeWidth = 1.3f
            c.drawLine(-23f, -10f, -7f, -2f, p); c.drawLine(-7f, -2f, 1f, -13f, p); c.drawLine(-7f, -2f, 18f, 10f, p)
            p.color = 0x77ffffff; p.alpha = (85 * aScale).toInt(); c.drawCircle(-23f, 0f, 2.2f, p); c.drawCircle(23f, 0f, 2.2f, p)
        }
        if (style.shape == PadShape.TUBE) {
            p.style = Paint.Style.FILL; p.color = 0xff101620.toInt(); p.alpha = (255 * aScale).toInt()
            c.drawOval(14f, -20f, 38f, 20f, p)
            p.style = Paint.Style.STROKE; p.color = style.edge; p.alpha = (230 * aScale).toInt(); p.strokeWidth = 2.8f
            c.drawOval(14f, -20f, 38f, 20f, p)
        }
        if (style.shape == PadShape.PLATE) { p.color = 0x44ffffff; c.drawArc(-30f, -21f, 30f, 21f, 205f, 125f, false, p) }
        if (flash > .02) { p.style = Paint.Style.FILL; p.color = Color.WHITE; p.alpha = (flash * 95 * aScale).toInt(); shape(c, 0f, 3f) }
        p.style = Paint.Style.FILL
        c.restore()
    }

    private fun drawPianoBar(c: Canvas, k: Int, sp: Double, flash: Double, v: Float) {
        val accent = style.colors[k]
        p.style = Paint.Style.FILL
        p.color = ColorUtils.setAlphaComponent(0xff000000.toInt(), (72 * v).toInt())
        c.drawRoundRect(-46f, 10f, 56f, 32f, 8f, 8f, p)

        p.strokeWidth = 3.2f
        p.style = Paint.Style.STROKE
        p.color = ColorUtils.setAlphaComponent(0xffadb8c7.toInt(), (210 * v).toInt())
        c.drawLine(-26f, 4f, -16f, 22f, p)
        c.drawLine(26f, 4f, 36f, 22f, p)
        p.style = Paint.Style.FILL
        p.color = ColorUtils.setAlphaComponent(0xff424956.toInt(), (230 * v).toInt())
        c.drawCircle(-16f, 22f, 3.6f, p)
        c.drawCircle(36f, 22f, 3.6f, p)

        c.translate(0f, (sp * 6.5).toFloat())
        c.scale((1 + .08 * sp).toFloat(), (1 - .14 * sp).toFloat())

        p.color = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(accent, Color.BLACK, .58f), (255 * v).toInt())
        c.drawRoundRect(-46f, -6f, 46f, 16f, 7f, 7f, p)

        val faceColor = if (flash > .03) ColorUtils.blendARGB(accent, Color.WHITE, (flash * 0.55).toFloat().coerceIn(0f, 1f)) else accent
        p.color = ColorUtils.setAlphaComponent(faceColor, (255 * v).toInt())
        c.drawRoundRect(-46f, -15f, 46f, 7f, 7f, 7f, p)

        p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f
        p.color = ColorUtils.setAlphaComponent(Color.WHITE, (110 * v).toInt())
        c.drawRoundRect(-45f, -14f, 45f, 6f, 6f, 6f, p)

        if (flash > .02) {
            p.style = Paint.Style.FILL
            p.xfermode = add
            p.color = ColorUtils.setAlphaComponent(style.edge, (195 * flash * v).toInt().coerceIn(0, 255))
            c.drawRoundRect(-50f, -19f, 50f, 12f, 10f, 10f, p)
            p.color = ColorUtils.setAlphaComponent(Color.WHITE, (170 * flash * v).toInt().coerceIn(0, 255))
            c.drawRoundRect(-44f, -14f, 44f, 4f, 5f, 5f, p)
            p.xfermode = null
        }
        p.style = Paint.Style.FILL
    }

    private fun drawNeonCylinder(c: Canvas, k: Int, sp: Double, flash: Double, v: Float) {
        val neon = style.colors[k]
        p.style = Paint.Style.FILL
        p.color = ColorUtils.setAlphaComponent(Color.BLACK, (78 * v).toInt())
        c.drawOval(-32f, 6f, 46f, 38f, p)

        p.style = Paint.Style.STROKE; p.strokeWidth = 4.2f
        p.color = ColorUtils.setAlphaComponent(0xff9aa5b5.toInt(), (220 * v).toInt())
        c.drawLine(0f, 6f, 12f, 28f, p)
        p.style = Paint.Style.FILL
        p.color = ColorUtils.setAlphaComponent(0xff2a2f3a.toInt(), (240 * v).toInt())
        c.drawCircle(12f, 28f, 4.5f, p)

        c.scale((1 + .14 * sp).toFloat(), (1 - .14 * sp).toFloat())

        if (flash > .02) {
            p.xfermode = add
            p.color = ColorUtils.setAlphaComponent(neon, (165 * flash * v).toInt().coerceIn(0, 255))
            c.drawCircle(0f, 0f, (38 + flash * 16).toFloat(), p)
            p.xfermode = null
        }

        val idleBody = ColorUtils.blendARGB(neon, 0xff161a24.toInt(), 0.72f)
        val bodyCol = ColorUtils.blendARGB(idleBody, neon, (0.28 + flash * 0.72).toFloat().coerceIn(0f, 1f))
        p.color = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(bodyCol, Color.BLACK, .42f), (255 * v).toInt())
        c.drawRoundRect(-30f, -14f, 30f, 20f, 16f, 16f, p)

        val capCol = ColorUtils.blendARGB(bodyCol, Color.WHITE, (flash * 0.55).toFloat().coerceIn(0f, 1f))
        p.color = ColorUtils.setAlphaComponent(capCol, (255 * v).toInt())
        c.drawCircle(0f, -4f, 24f, p)

        p.style = Paint.Style.STROKE; p.strokeWidth = 3.2f
        p.color = ColorUtils.setAlphaComponent(if (flash > .05) Color.WHITE else neon, ((160 + 95 * flash) * v).toInt().coerceIn(0, 255))
        c.drawCircle(0f, -4f, 21f, p)
        p.style = Paint.Style.FILL
    }

    private fun drawDrumDisc(c: Canvas, k: Int, sp: Double, flash: Double, v: Float) {
        val accent = style.colors[k]
        p.style = Paint.Style.FILL
        p.color = ColorUtils.setAlphaComponent(Color.BLACK, (74 * v).toInt())
        c.drawOval(-34f, 6f, 44f, 36f, p)

        p.style = Paint.Style.STROKE; p.strokeWidth = 4f
        p.color = ColorUtils.setAlphaComponent(0xffc0c8d6.toInt(), (215 * v).toInt())
        c.drawLine(0f, 8f, 16f, 28f, p)
        p.style = Paint.Style.FILL
        c.drawCircle(16f, 28f, 4f, p)

        c.scale((1 + .12 * sp).toFloat(), (1 - .16 * sp).toFloat())

        p.color = ColorUtils.setAlphaComponent(0xff4c5563.toInt(), (255 * v).toInt())
        c.drawOval(-34f, -12f, 34f, 18f, p)
        p.color = ColorUtils.setAlphaComponent(0xff8e99a8.toInt(), (255 * v).toInt())
        c.drawOval(-34f, -20f, 34f, 10f, p)
        p.color = ColorUtils.setAlphaComponent(0xff232833.toInt(), (255 * v).toInt())
        c.drawOval(-24f, -15f, 24f, 5f, p)

        p.color = ColorUtils.setAlphaComponent(0xffe5eaf2.toInt(), (230 * v).toInt())
        c.drawCircle(-14f, -5f, 2.6f, p)
        c.drawCircle(14f, -5f, 2.6f, p)

        if (flash > .02) {
            p.xfermode = add
            p.style = Paint.Style.STROKE; p.strokeWidth = 6.5f
            p.color = ColorUtils.setAlphaComponent(accent, (220 * flash * v).toInt().coerceIn(0, 255))
            c.drawOval(-34f, -20f, 34f, 10f, p)
            p.strokeWidth = 2.4f
            p.color = ColorUtils.setAlphaComponent(Color.WHITE, (200 * flash * v).toInt().coerceIn(0, 255))
            c.drawOval(-34f, -20f, 34f, 10f, p)
            p.xfermode = null
            p.style = Paint.Style.FILL
        }
    }

    /** Reference video_6: vibrant open-ended hollow plastic Boomwhacker tube on chrome mounting wire. */
    private fun drawBoomwhacker(c: Canvas, k: Int, sp: Double, flash: Double, v: Float) {
        val base = style.colors[k]
        val dark = ColorUtils.blendARGB(base, Color.BLACK, .34f)
        val light = ColorUtils.blendARGB(base, Color.WHITE, .36f)

        // Diagonal wall shadow
        p.style = Paint.Style.FILL
        p.color = ColorUtils.setAlphaComponent(Color.BLACK, (58 * v).toInt())
        c.drawRoundRect(-48f, 12f, 58f, 36f, 12f, 12f, p)

        // Delicate wire mounting stem & wall stud
        p.style = Paint.Style.STROKE; p.strokeWidth = 2.6f
        p.color = ColorUtils.setAlphaComponent(0xff8e96a3.toInt(), (210 * v).toInt())
        c.drawLine(0f, 8f, 14f, 30f, p)
        p.style = Paint.Style.FILL
        p.color = ColorUtils.setAlphaComponent(0xff3b4048.toInt(), (225 * v).toInt())
        c.drawCircle(14f, 30f, 3.4f, p)

        // Elastic flex on bounce
        c.scale((1 + .09 * sp).toFloat(), (1 - .14 * sp).toFloat())

        // Long hollow tube cylinder body
        val bodyCol = if (flash > .03) ColorUtils.blendARGB(base, Color.WHITE, (flash * .45).toFloat().coerceIn(0f, 1f)) else base
        p.color = ColorUtils.setAlphaComponent(dark, (255 * v).toInt())
        c.drawRoundRect(-48f, -14f, 48f, 18f, 16f, 16f, p)
        p.color = ColorUtils.setAlphaComponent(bodyCol, (255 * v).toInt())
        c.drawRoundRect(-48f, -16f, 46f, 12f, 14f, 14f, p)

        // Specular glossy plastic highlight band along tube length
        p.color = ColorUtils.setAlphaComponent(light, (150 * v).toInt())
        c.drawRoundRect(-42f, -12f, 32f, -4f, 4f, 4f, p)

        // Hollow open tube mouth on the right end (dark interior + bright plastic rim)
        p.color = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(base, Color.BLACK, .72f), (255 * v).toInt())
        c.drawOval(26f, -15f, 47f, 15f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 3.2f
        p.color = ColorUtils.setAlphaComponent(if (flash > .05) Color.WHITE else light, (245 * v).toInt())
        c.drawOval(26f, -15f, 47f, 15f, p)
        p.style = Paint.Style.FILL
    }
}
