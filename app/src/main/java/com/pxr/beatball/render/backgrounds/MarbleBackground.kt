package com.pxr.beatball.render.backgrounds

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.theme.Theme

class MarbleBackground(theme:Theme):Background {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val m=Matrix()
    private val vein=Path()
    private val sky=theme.sky
    private val colors=intArrayOf(theme.tileA,theme.tileB)
    private val faces=Array(2){i->LinearGradient(0f,0f,250f,250f,
        intArrayOf(ColorUtils.blendARGB(colors[i],Color.WHITE,.16f),colors[i],ColorUtils.blendARGB(colors[i],Color.BLACK,.18f)),null,Shader.TileMode.CLAMP)}
    private val accent=ColorUtils.setAlphaComponent(theme.accent,45)
    override fun draw(c:Canvas,i0:Int,i1:Int,j0:Int,j1:Int){
        for(i in i0..i1)for(j in j0..j1){
            val x=i*250f;val y=j*250f
            p.style=Paint.Style.FILL;p.color=sky;c.drawRect(x,y,x+250,y+250,p)
            p.color=Color.WHITE;m.setTranslate(x,y);faces[(i+j) and 1].setLocalMatrix(m);p.shader=faces[(i+j) and 1]
            c.drawRoundRect(x+.8f,y+.8f,x+249.2f,y+249.2f,2f,2f,p);p.shader=null
            val offset=(((i*31+j*17) and 7)-3)*9f
            vein.reset();vein.moveTo(x,y+65+offset);vein.cubicTo(x+80,y+12,x+100,y+180,x+250,y+130+offset)
            p.style=Paint.Style.STROKE;p.color=accent;p.strokeWidth=1.2f;c.drawPath(vein,p)
            p.color=0x15ffffff;p.strokeWidth=.7f;c.save();c.translate(0f,7f);c.drawPath(vein,p);c.restore()
        }
        p.style=Paint.Style.FILL
    }
}
