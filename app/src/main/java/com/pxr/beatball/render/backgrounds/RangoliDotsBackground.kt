package com.pxr.beatball.render.backgrounds

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.theme.Theme
import kotlin.math.*

class RangoliDotsBackground(theme:Theme):Background {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val sky=theme.sky
    private val accent=theme.accent
    override fun draw(c:Canvas,i0:Int,i1:Int,j0:Int,j1:Int){
        p.color=sky;c.drawRect(i0*250f,j0*250f,(i1+1)*250f,(j1+1)*250f,p)
        for(i in i0..i1)for(j in j0..j1){
            val x=i*250f+125;val y=j*250f+125
            p.style=Paint.Style.STROKE;p.strokeWidth=1.2f;p.color=ColorUtils.setAlphaComponent(accent,42)
            c.drawCircle(x,y,67f,p);c.drawCircle(x,y,91f,p)
            p.style=Paint.Style.FILL;p.color=ColorUtils.setAlphaComponent(accent,75)
            for(k in 0..11){val a=k*PI/6;c.drawCircle(x+80*cos(a).toFloat(),y+80*sin(a).toFloat(),2.4f,p)}
            p.color=0x35ffffff;c.drawCircle(x,y,3f,p)
        }
    }
}
