package com.pxr.beatball.render

import android.graphics.*
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.theme.themes.Diwali
import kotlin.math.*

class PadRenderer {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    fun draw(c: Canvas, pad: Timeline.Pad, age: Double) {
        val x = pad.x.toFloat(); val y = pad.y.toFloat()
        if (age > 0 && age < .7) {
            p.color = Diwali.ring; p.alpha = (255 * .7 * (1 - age / .7)).toInt(); p.style = Paint.Style.STROKE; p.strokeWidth = 3f
            c.drawCircle(x, y, (20 + age * 220).toFloat(), p)
        }
        val sp = if (age > 0 && age < .45) exp(-age * 9) * cos(age * 28) else 0.0
        val flash = if (age > 0) exp(-age * 12) else 0.0
        c.save(); c.translate(x, y); c.rotate((pad.rotation * 180 / PI).toFloat()); c.scale((1.4 * (1 + .2 * sp)).toFloat(), (1.4 * (1 - .38 * sp)).toFloat())
        p.style = Paint.Style.FILL; p.color = 0x66000000
        c.drawRoundRect(-27f, -8f, 41f, 28f, 12f, 12f, p)
        p.color = Diwali.pads[pad.colorIndex % Diwali.pads.size]
        c.drawRoundRect(-34f, -18f, 34f, 18f, 12f, 12f, p)
        p.style = Paint.Style.STROKE; p.color = 0x59ffffff; p.strokeWidth = 2.5f
        c.drawRoundRect(-33f, -17f, 33f, 1f, 9f, 9f, p)
        if (flash > .02) { p.style = Paint.Style.FILL; p.color = Color.WHITE; p.alpha = (255 * .7 * flash).toInt(); c.drawRoundRect(-34f, -18f, 34f, 18f, 12f, 12f, p) }
        c.restore()
    }
}
