package com.pxr.beatball.render.backgrounds

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.theme.Theme
import com.pxr.beatball.theme.ThemeRegistry

class TilesBackground(theme: Theme = ThemeRegistry.default) : Background {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val matrix = Matrix()
    private val colors = intArrayOf(theme.tileA,theme.tileB)
    private val faces = Array(2) { i ->
        LinearGradient(0f,0f,140f,170f,
            intArrayOf(ColorUtils.blendARGB(colors[i],Color.WHITE,.09f),colors[i],ColorUtils.blendARGB(colors[i],Color.BLACK,.22f)),
            null,Shader.TileMode.CLAMP)
    }
    override fun draw(c: Canvas, i0: Int, i1: Int, j0: Int, j1: Int) {
        for (i in i0..i1) for (j in j0..j1) {
            val k = (i+j) and 1
            val x=i*170f; val y=j*170f
            p.color=0x55000000; c.drawRoundRect(x+3,y+7,x+169,y+171,10f,10f,p)
            p.color=Color.WHITE; matrix.setTranslate(x,y); faces[k].setLocalMatrix(matrix); p.shader=faces[k]
            c.drawRoundRect(x+2,y+2,x+166,y+166,9f,9f,p); p.shader=null
            p.color=0x15ffffff; p.strokeWidth=1.6f
            c.drawLine(x+12,y+4,x+155,y+4,p)
            c.drawLine(x+4,y+12,x+4,y+155,p)
        }
    }
}
