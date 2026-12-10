package com.pxr.beatball.render.backgrounds

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.theme.Theme

class NeonGridBackground(theme:Theme):Background {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val sky=theme.sky
    private val accent=theme.accent
    override fun draw(c:Canvas,i0:Int,i1:Int,j0:Int,j1:Int){
        p.style=Paint.Style.FILL;p.color=sky;c.drawRect(i0*250f,j0*250f,(i1+1)*250f,(j1+1)*250f,p)
        p.color=ColorUtils.setAlphaComponent(accent,28);p.strokeWidth=.8f
        for(i in i0*5..(i1+1)*5)c.drawLine(i*50f,j0*250f,i*50f,(j1+1)*250f,p)
        for(j in j0*5..(j1+1)*5)c.drawLine(i0*250f,j*50f,(i1+1)*250f,j*50f,p)
        p.color=ColorUtils.setAlphaComponent(accent,65);p.strokeWidth=2f
        for(i in i0..i1+1)c.drawLine(i*250f,j0*250f,i*250f,(j1+1)*250f,p)
        for(j in j0..j1+1)c.drawLine(i0*250f,j*250f,(i1+1)*250f,j*250f,p)
    }
}
