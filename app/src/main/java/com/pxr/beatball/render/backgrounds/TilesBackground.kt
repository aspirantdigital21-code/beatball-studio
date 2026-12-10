package com.pxr.beatball.render.backgrounds

import android.graphics.Canvas
import android.graphics.Paint
import com.pxr.beatball.theme.themes.Diwali

class TilesBackground {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    fun draw(c: Canvas, i0: Int, i1: Int, j0: Int, j1: Int) {
        for (i in i0..i1) for (j in j0..j1) {
            val hash = (((i * 73856093) xor (j * 19349663)).toLong() and 0xffffffffL).rem(100).toInt()
            p.color = if ((i + j) and 1 == 0) Diwali.tilesA[hash] else Diwali.tilesB[hash]
            val x = i * 170f; val y = j * 170f
            c.drawRoundRect(x + 5, y + 5, x + 165, y + 165, 14f, 14f, p)
        }
    }
}
