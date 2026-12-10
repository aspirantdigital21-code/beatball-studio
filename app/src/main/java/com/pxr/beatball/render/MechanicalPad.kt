package com.pxr.beatball.render

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.theme.styles.PadStyle
import kotlin.math.*

/** Curved ceramic/enamel key on a brushed-metal rocker. All shaders and paths are cached. */
internal class MechanicalPad(private val style:PadStyle) {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val top=Path().apply {
        moveTo(-25f,-30f);quadTo(0f,-38f,25f,-30f);quadTo(30f,-28f,30f,-23f)
        lineTo(30f,25f);quadTo(30f,30f,25f,31f);quadTo(0f,21f,-25f,31f)
        quadTo(-30f,30f,-30f,25f);lineTo(-30f,-23f);quadTo(-30f,-28f,-25f,-30f);close()
    }
    private val front=Path().apply {
        moveTo(-30f,25f);quadTo(-30f,30f,-25f,31f);quadTo(0f,21f,25f,31f)
        quadTo(30f,30f,30f,25f);lineTo(30f,35f);quadTo(28f,40f,25f,40f)
        quadTo(0f,30f,-25f,40f);quadTo(-30f,39f,-30f,35f);close()
    }
    private val highlight=Path().apply{moveTo(-24f,-28f);quadTo(0f,-35f,24f,-28f);quadTo(28f,-26f,28f,-20f)}
    private val shadow=RadialGradient(0f,0f,1f,intArrayOf(0x99000000.toInt(),0x4d000000,0),floatArrayOf(0f,.50f,1f),Shader.TileMode.CLAMP)
    private val matrix=Matrix()
    private val metal=LinearGradient(0f,-8f,0f,8f,intArrayOf(0xff343840.toInt(),0xffedf0ec.toInt(),0xff8b9298.toInt(),0xff292b32.toInt()),floatArrayOf(0f,.30f,.55f,1f),Shader.TileMode.CLAMP)
    private val faces=Array(style.colors.size){i->
        val c=style.colors[i]
        LinearGradient(-20f,-35f,20f,35f,intArrayOf(ColorUtils.blendARGB(c,Color.WHITE,.48f),c,ColorUtils.blendARGB(c,Color.BLACK,.22f),ColorUtils.blendARGB(c,Color.WHITE,.14f)),floatArrayOf(0f,.36f,.83f,1f),Shader.TileMode.CLAMP)
    }
    private val sides=Array(style.colors.size){i->
        val c=style.colors[i]
        LinearGradient(-30f,25f,30f,39f,intArrayOf(ColorUtils.blendARGB(c,Color.BLACK,.63f),ColorUtils.blendARGB(c,Color.WHITE,.09f),ColorUtils.blendARGB(c,Color.BLACK,.48f)),null,Shader.TileMode.CLAMP)
    }
    fun draw(c:Canvas,index:Int,sp:Double,flash:Double,visibility:Float){
        fun alpha(a:Int)=(a*visibility).toInt().coerceIn(0,255)
        // Fixed ground support and soft shadow, then the spring-loaded curved key.
        matrix.setScale(47f,48f);matrix.postTranslate(8f,18f);shadow.setLocalMatrix(matrix)
        p.style=Paint.Style.FILL;p.color=Color.WHITE;p.alpha=alpha(255);p.shader=shadow
        c.drawOval(-40f,-32f,56f,66f,p);p.shader=null
        p.color=0xff252832.toInt();p.alpha=alpha(255);c.drawRoundRect(-23f,-8f,23f,22f,7f,7f,p)
        p.color=Color.WHITE;p.alpha=alpha(255);p.shader=metal
        c.drawRoundRect(-38f,-6f,38f,8f,5f,5f,p);p.shader=null
        p.color=0xffe8eaf1.toInt();p.alpha=alpha(230);c.drawCircle(-36f,0f,3.5f,p);c.drawCircle(36f,0f,3.5f,p)
        c.save();c.scale((1+.10*sp).toFloat(),(1-.20*sp).toFloat())
        p.color=Color.WHITE;p.alpha=alpha(style.alpha);p.shader=sides[index];c.drawPath(front,p);p.shader=null
        p.color=Color.WHITE;p.alpha=alpha(style.alpha);p.shader=faces[index];c.drawPath(top,p);p.shader=null
        p.style=Paint.Style.STROKE;p.strokeWidth=1.15f;p.color=0x55ffffff;p.alpha=alpha(95);c.drawPath(top,p)
        p.strokeWidth=1.5f;p.color=0xfffaf8e9.toInt();p.alpha=alpha(125);c.drawPath(highlight,p)
        p.style=Paint.Style.FILL
        // Two small recessed fasteners instead of decorative coin rings.
        for(x in -1..1 step 2){
            p.color=0xff32323a.toInt();p.alpha=alpha(110);c.drawCircle(x*19f,-18f,2.1f,p)
            p.color=0xfff0ebe2.toInt();p.alpha=alpha(180);c.drawCircle(x*19f-.5f,-18.5f,.8f,p)
        }
        if(flash>.02){p.color=Color.WHITE;p.alpha=alpha((flash*242).toInt().coerceIn(0,255));c.drawPath(top,p)}
        c.restore()
    }
}
