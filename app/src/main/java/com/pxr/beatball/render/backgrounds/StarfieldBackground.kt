package com.pxr.beatball.render.backgrounds

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.theme.Theme

class StarfieldBackground(theme:Theme):Background {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val sky=ColorUtils.blendARGB(theme.sky,Color.BLACK,.32f)
    private val accent=theme.accent
    private fun rnd(n:Int):Float {val a=(n xor (n ushr 16))*0x45d9f3b;return ((a xor (a ushr 16)) and 65535)/65535f}
    override fun draw(c:Canvas,i0:Int,i1:Int,j0:Int,j1:Int){
        p.color=sky;c.drawRect(i0*250f,j0*250f,(i1+1)*250f,(j1+1)*250f,p)
        for(i in i0..i1)for(j in j0..j1)for(k in 0..6){
            val n=i*73856093 xor j*19349663 xor k*83492791
            val x=i*250+rnd(n+1)*250;val y=j*250+rnd(n+2)*250
            p.color=if(k%3==0)accent else Color.WHITE;p.alpha=(28+rnd(n+3)*100).toInt()
            c.drawCircle(x,y,.65f+rnd(n+4)*1.7f,p)
        }
    }
}
