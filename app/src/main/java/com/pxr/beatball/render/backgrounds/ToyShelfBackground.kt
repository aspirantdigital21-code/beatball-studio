package com.pxr.beatball.render.backgrounds

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.theme.Theme

/** Warm matte studio wall with beat-bouncing minimalist colorful toy characters on wooden shelves (video_1 Pop Studio). */
class ToyShelfBackground(theme: Theme) : Background {
    private val wall = StudioWallBackground(theme)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val toyColors = intArrayOf(
        0xff27b842.toInt(), // Lime Green
        0xff39b8eb.toInt(), // Sky Blue
        0xffe456c4.toInt(), // Bubblegum Pink
        0xffe88524.toInt(), // Warm Orange
        0xff7b4628.toInt()  // Cocoa Brown
    )

    override fun draw(c: Canvas, i0: Int, i1: Int, j0: Int, j1: Int) = drawBeat(c, i0, i1, j0, j1, 0.0)

    override fun drawBeat(c: Canvas, i0: Int, i1: Int, j0: Int, j1: Int, pulse: Double) {
        wall.draw(c, i0, i1, j0, j1)
        val bob = (1.0 + 0.08 * pulse).toFloat()

        for (i in i0..i1) for (j in j0..j1) {
            val h = Math.floorMod(i * 61 + j * 37, 8)
            if (h != 0) continue
            val cx = i * 250f + 125f
            val cy = j * 250f + 135f
            val col = toyColors[Math.floorMod(i * 5 + j * 3, toyColors.size)]
            val dark = ColorUtils.blendARGB(col, Color.BLACK, .28f)

            // Oak wooden wall shelf + cast shadow
            p.style = Paint.Style.FILL
            p.color = 0x3a000000
            c.drawRoundRect(cx - 38f, cy + 12f, cx + 52f, cy + 32f, 5f, 5f, p)
            p.color = 0xffa6794c.toInt()
            c.drawRoundRect(cx - 42f, cy + 4f, cx + 42f, cy + 18f, 4f, 4f, p)
            p.color = 0xffcfa372.toInt()
            c.drawRoundRect(cx - 42f, cy, cx + 42f, cy + 10f, 4f, 4f, p)

            // Cute bobbing figurine body + head
            c.save()
            c.translate(cx, cy + 2f)
            c.scale(1f / bob, bob)
            // Soft cast shadow behind figure
            p.color = 0x30000000
            c.drawOval(-18f, -72f, 32f, 2f, p)
            // Tapered cone torso
            p.color = dark
            c.drawRoundRect(-17f, -46f, 17f, 0f, 12f, 12f, p)
            p.color = col
            c.drawRoundRect(-15f, -48f, 15f, -2f, 11f, 11f, p)
            // Cute ears / horns
            c.drawOval(-20f, -92f, -6f, -68f, p)
            c.drawOval(6f, -92f, 20f, -68f, p)
            // Round head
            c.drawCircle(0f, -62f, 22f, p)
            // Glossy cartoon eyes
            p.color = Color.WHITE
            c.drawCircle(-8f, -64f, 6.2f, p)
            c.drawCircle(8f, -64f, 6.2f, p)
            p.color = 0xff161820.toInt()
            c.drawCircle(-7.5f, -64f, 3.6f, p)
            c.drawCircle(8.5f, -64f, 3.6f, p)
            p.color = Color.WHITE
            c.drawCircle(-9f, -66f, 1.4f, p)
            c.drawCircle(7f, -66f, 1.4f, p)
            // Chill eyelids + smile
            p.color = dark
            c.drawRect(-14f, -71f, -2f, -66.5f, p)
            c.drawRect(2f, -71f, 14f, -66.5f, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.8f; p.color = 0xff1a1d24.toInt()
            c.drawArc(-7f, -58f, 7f, -50f, 15f, 150f, false, p)
            p.style = Paint.Style.FILL
            c.restore()
        }
    }
}
