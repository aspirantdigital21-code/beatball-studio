package com.pxr.beatball.render.backgrounds

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.theme.Theme

/** Architectural light-grey concrete wall panels with recessed shadow/highlight grid lines (video_6 Boomwhackers). */
class ConcreteGridBackground(theme: Theme) : Background {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val m = Matrix()
    private val face = LinearGradient(
        0f, 0f, 250f, 250f,
        intArrayOf(
            ColorUtils.blendARGB(theme.tileA, Color.WHITE, .14f),
            theme.tileA,
            ColorUtils.blendARGB(theme.tileB, Color.BLACK, .07f)
        ),
        floatArrayOf(0f, .52f, 1f),
        Shader.TileMode.CLAMP
    )
    private val seamDark = ColorUtils.blendARGB(theme.tileB, Color.BLACK, .42f)
    private val seamLight = 0x88ffffff.toInt()

    override fun draw(c: Canvas, i0: Int, i1: Int, j0: Int, j1: Int) {
        val size = 250f
        for (i in i0..i1) for (j in j0..j1) {
            val x = i * size
            val y = j * size
            p.style = Paint.Style.FILL
            p.color = Color.WHITE
            m.setTranslate(x, y)
            face.setLocalMatrix(m)
            p.shader = face
            c.drawRect(x, y, x + size, y + size, p)
            p.shader = null

            // Subtle architectural diagonal light stripe
            p.color = 0x0effffff
            c.drawRect(x, y, x + size * 0.45f, y + size, p)

            // Crisp recessed panel grout seams (dark line + bright catch edge)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 2.6f
            p.color = seamDark
            c.drawLine(x, y, x + size, y, p)
            c.drawLine(x, y, x, y + size, p)

            p.strokeWidth = 1.6f
            p.color = seamLight
            c.drawLine(x + 2.5f, y + 2.5f, x + size, y + 2.5f, p)
            c.drawLine(x + 2.5f, y + 2.5f, x + 2.5f, y + size, p)
        }
        p.style = Paint.Style.FILL
    }
}
