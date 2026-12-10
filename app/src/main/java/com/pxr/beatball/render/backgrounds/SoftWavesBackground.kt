package com.pxr.beatball.render.backgrounds

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.theme.Theme
import kotlin.math.sin

class SoftWavesBackground(theme:Theme):Background {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    private val sky=theme.sky
    private val colors=intArrayOf(ColorUtils.blendARGB(theme.tileA,sky,.48f),ColorUtils.blendARGB(theme.tileB,sky,.60f))
    override fun draw(c:Canvas,i0:Int,i1:Int,j0:Int,j1:Int){
        val left=i0*250f;val right=(i1+1)*250f
        p.style=Paint.Style.FILL;p.color=sky;c.drawRect(left,j0*250f,right,(j1+1)*250f,p)
        for(j in j0-1..j1+1){
            val base=j*250f
            path.reset();path.moveTo(left,base+70*sin(left/210))
            for(i in i0*10+1..(i1+1)*10){val x=i*25f;path.lineTo(x,base+70*sin(x/210))}
            p.style=Paint.Style.STROKE;p.strokeWidth=95f;p.color=colors[j and 1];c.drawPath(path,p)
            p.strokeWidth=1.5f;p.color=0x16ffffff;c.drawPath(path,p)
        }
        p.style=Paint.Style.FILL
    }
}
