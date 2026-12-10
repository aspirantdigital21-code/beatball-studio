package com.pxr.beatball.render.backgrounds

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.theme.Theme

/** Architectural matte studio wall with subtle directional light & vertical seams (reference videos). */
class StudioWallBackground(theme: Theme) : Background {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val matrix = Matrix()
    private val base = theme.sky
    private val panel = LinearGradient(
        0f, 0f, 500f, 250f,
        intArrayOf(
            ColorUtils.blendARGB(theme.tileA, Color.WHITE, .10f),
            theme.tileA,
            ColorUtils.blendARGB(theme.tileB, Color.BLACK, .08f)
        ),
        floatArrayOf(0f, .48f, 1f),
        Shader.TileMode.CLAMP
    )
    private val seamDark = ColorUtils.blendARGB(base, Color.BLACK, .38f)
    private val seamLight = ColorUtils.setAlphaComponent(Color.WHITE, 26)

    override fun draw(c: Canvas, i0: Int, i1: Int, j0: Int, j1: Int) {
        val left = i0 * 250f
        val top = j0 * 250f
        val right = (i1 + 1) * 250f
        val bottom = (j1 + 1) * 250f
        p.style = Paint.Style.FILL
        p.color = base
        c.drawRect(left, top, right, bottom, p)

        for (i in i0..i1) {
            val x = i * 250f
            for (j in j0..j1) {
                val y = j * 250f
                matrix.setTranslate(x, y)
                panel.setLocalMatrix(matrix)
                p.color = Color.WHITE
                p.shader = panel
                c.drawRect(x, y, x + 250f, y + 250f, p)
                p.shader = null
            }
            if (Math.floorMod(i, 2) == 0) {
                p.style = Paint.Style.STROKE
                p.strokeWidth = 2.2f
                p.color = seamDark
                c.drawLine(x, top, x, bottom, p)
                p.strokeWidth = 1.2f
                p.color = seamLight
                c.drawLine(x + 2.5f, top, x + 2.5f, bottom, p)
                p.style = Paint.Style.FILL
            }
        }
    }
}
