package com.pxr.beatball.render.backgrounds

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.theme.Theme

/** Matte studio wall mounted with beat-reactive 3D acoustic speakers on floating shelves (reference style). */
class SpeakerWallBackground(theme: Theme) : Background {
    private val wall = StudioWallBackground(theme)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bodyColors = intArrayOf(
        0xff2f5ce0.toInt(),
        0xffdf3b9b.toInt(),
        0xffd9c834.toInt(),
        0xff27b89c.toInt()
    )

    override fun draw(c: Canvas, i0: Int, i1: Int, j0: Int, j1: Int) = drawBeat(c, i0, i1, j0, j1, 0.0)

    override fun drawBeat(c: Canvas, i0: Int, i1: Int, j0: Int, j1: Int, pulse: Double) {
        wall.draw(c, i0, i1, j0, j1)
        val thump = (1.0 + 0.09 * pulse).toFloat()
        val coneThump = (1.0 + 0.16 * pulse).toFloat()

        for (i in i0..i1) for (j in j0..j1) {
            val h = Math.floorMod(i * 73 + j * 41, 7)
            if (h != 0) continue
            val cx = i * 250f + 125f
            val cy = j * 250f + 125f
            val col = bodyColors[Math.floorMod(i * 3 + j * 5, bodyColors.size)]
            val dark = ColorUtils.blendARGB(col, Color.BLACK, .38f)
            val light = ColorUtils.blendARGB(col, Color.WHITE, .28f)

            p.style = Paint.Style.FILL
            p.color = 0x52000000
            c.drawRoundRect(cx - 56f, cy + 44f, cx + 68f, cy + 68f, 6f, 6f, p)
            p.color = 0xff3d424f.toInt()
            c.drawRoundRect(cx - 60f, cy + 36f, cx + 60f, cy + 50f, 5f, 5f, p)
            p.color = 0x44ffffff
            c.drawRect(cx - 56f, cy + 37f, cx + 56f, cy + 40f, p)

            c.save()
            c.translate(cx, cy + 36f)
            c.scale(thump, thump)
            p.color = 0x4a000000
            c.drawRoundRect(-40f, -82f, 52f, 4f, 12f, 12f, p)
            p.color = dark
            c.drawRoundRect(-44f, -88f, 46f, 0f, 14f, 14f, p)
            p.color = col
            c.drawRoundRect(-44f, -92f, 38f, -4f, 14f, 14f, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 2f
            p.color = light
            c.drawRoundRect(-42f, -90f, 36f, -6f, 12f, 12f, p)

            p.style = Paint.Style.FILL
            p.color = 0xff161922.toInt()
            c.drawCircle(-3f, -68f, 10f, p)
            p.color = 0xff3b4252.toInt()
            c.drawCircle(-3f, -68f, 4.5f, p)

            p.color = 0xff11131a.toInt()
            c.drawCircle(-3f, -32f, 22f * coneThump, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 3f
            p.color = ColorUtils.blendARGB(col, Color.WHITE, .45f)
            c.drawCircle(-3f, -32f, 18f * coneThump, p)
            p.style = Paint.Style.FILL
            p.color = 0xff282d3a.toInt()
            c.drawCircle(-3f, -32f, 9f * coneThump, p)
            p.color = 0x55ffffff
            c.drawCircle(-6f, -35f, 3f, p)
            c.restore()
        }
        p.style = Paint.Style.FILL
    }
}
