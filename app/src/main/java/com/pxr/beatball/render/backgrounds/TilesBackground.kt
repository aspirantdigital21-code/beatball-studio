package com.pxr.beatball.render.backgrounds

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.theme.Theme
import com.pxr.beatball.theme.ThemeRegistry

class TilesBackground(theme:Theme=ThemeRegistry.default):Background {
    companion object {const val SIZE=250f}
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val matrix=Matrix()
    private val colors=intArrayOf(theme.tileA,theme.tileB)
    private val faces=Array(2){i->
        val c=colors[i]
        LinearGradient(0f,0f,SIZE,SIZE,intArrayOf(ColorUtils.blendARGB(c,Color.WHITE,.18f),c,ColorUtils.blendARGB(c,Color.BLACK,.15f)),floatArrayOf(0f,.43f,1f),Shader.TileMode.CLAMP)
    }
    private val light=RadialGradient(0f,0f,1f,intArrayOf(0x20ffffff,0),null,Shader.TileMode.CLAMP)
    override fun draw(c:Canvas,i0:Int,i1:Int,j0:Int,j1:Int){
        for(i in i0..i1)for(j in j0..j1){
            val k=(i+j) and 1;val x=i*SIZE;val y=j*SIZE
            p.style=Paint.Style.FILL;p.color=0xff13151c.toInt();c.drawRect(x,y,x+SIZE,y+SIZE,p)
            p.color=Color.WHITE;matrix.setTranslate(x,y);faces[k].setLocalMatrix(matrix);p.shader=faces[k]
            c.drawRoundRect(x+1.5f,y+1.5f,x+SIZE-1.5f,y+SIZE-1.5f,5f,5f,p);p.shader=null
            matrix.setScale(SIZE*.70f,SIZE*.82f);matrix.postTranslate(x+SIZE*.3f,y+SIZE*.25f);light.setLocalMatrix(matrix)
            p.shader=light;c.drawRoundRect(x+2,y+2,x+SIZE-2,y+SIZE-2,4f,4f,p);p.shader=null
            p.style=Paint.Style.STROKE;p.strokeWidth=1.4f;p.color=0x25ffffff
            c.drawRoundRect(x+2,y+2,x+SIZE-2,y+SIZE-2,4f,4f,p)
            if(((i*31+j*17) and 3)==0){p.color=0x28ffffff;c.drawLine(x+3,y+SIZE*.5f,x+SIZE-3,y+SIZE*.5f,p)}
        }
        p.style=Paint.Style.FILL
    }
}
