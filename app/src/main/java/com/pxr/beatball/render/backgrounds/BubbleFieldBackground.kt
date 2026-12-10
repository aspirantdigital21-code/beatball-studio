package com.pxr.beatball.render.backgrounds

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.theme.Theme

class BubbleFieldBackground(theme:Theme):Background {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val m=Matrix()
    private val sky=theme.sky
    private val accent=theme.accent
    private val glow=RadialGradient(0f,0f,1f,intArrayOf(ColorUtils.setAlphaComponent(accent,4),ColorUtils.setAlphaComponent(accent,40),0),floatArrayOf(0f,.8f,1f),Shader.TileMode.CLAMP)
    private fun rnd(n:Int):Float{val a=(n xor(n ushr 16))*0x45d9f3b;return ((a xor(a ushr 16)) and 65535)/65535f}
    override fun draw(c:Canvas,i0:Int,i1:Int,j0:Int,j1:Int){
        p.color=sky;c.drawRect(i0*250f,j0*250f,(i1+1)*250f,(j1+1)*250f,p)
        for(i in i0..i1)for(j in j0..j1)for(k in 0..2){
            val n=i*73856093 xor j*19349663 xor k*83492791
            val x=i*250+35+rnd(n+1)*180;val y=j*250+35+rnd(n+2)*180;val r=12+rnd(n+3)*35
            m.setScale(r,r);m.postTranslate(x,y);glow.setLocalMatrix(m);p.color=Color.WHITE;p.shader=glow
            c.drawCircle(x,y,r,p);p.shader=null
            p.style=Paint.Style.STROKE;p.strokeWidth=.9f;p.color=ColorUtils.setAlphaComponent(accent,48);c.drawCircle(x,y,r*.9f,p)
            p.style=Paint.Style.FILL
        }
    }
}
