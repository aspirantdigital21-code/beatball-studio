package com.pxr.beatball.render.backgrounds

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.theme.Theme

/** Large beveled matte ceramic floor tiles with glowing silver-white grout lines (reference ceramic style). */
class PurpleTilesBackground(theme: Theme) : Background {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val m = Matrix()
    private val faces = Array(2) { idx ->
        val c = if (idx == 0) theme.tileA else theme.tileB
        LinearGradient(
            0f, 0f, 250f, 250f,
            intArrayOf(
                ColorUtils.blendARGB(c, Color.WHITE, .24f),
                c,
                ColorUtils.blendARGB(c, Color.BLACK, .24f)
            ),
            floatArrayOf(0f, .45f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    private val grout = ColorUtils.blendARGB(theme.accent, Color.WHITE, .68f)

    override fun draw(c: Canvas, i0: Int, i1: Int, j0: Int, j1: Int) {
        val size = 250f
        p.style = Paint.Style.FILL
        p.color = grout
        c.drawRect(i0 * size, j0 * size, (i1 + 1) * size, (j1 + 1) * size, p)

        for (i in i0..i1) for (j in j0..j1) {
            val x = i * size
            val y = j * size
            val k = (i + j) and 1
            p.style = Paint.Style.FILL
            p.color = 0x55000000
            c.drawRoundRect(x + 4f, y + 4f, x + size - 4f, y + size - 4f, 14f, 14f, p)

            p.color = Color.WHITE
            m.setTranslate(x, y)
            faces[k].setLocalMatrix(m)
            p.shader = faces[k]
            c.drawRoundRect(x + 6f, y + 6f, x + size - 6f, y + size - 6f, 12f, 12f, p)
            p.shader = null

            p.style = Paint.Style.STROKE
            p.strokeWidth = 2.2f
            p.color = 0x48ffffff
            c.drawRoundRect(x + 7f, y + 7f, x + size - 7f, y + size - 7f, 11f, 11f, p)
        }
        p.style = Paint.Style.FILL
    }
}
