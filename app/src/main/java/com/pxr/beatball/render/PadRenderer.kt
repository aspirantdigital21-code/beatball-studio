package com.pxr.beatball.render

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.theme.ThemeRegistry
import com.pxr.beatball.theme.styles.*
import kotlin.math.*

class PadRenderer(private val style:PadStyle=ThemeRegistry.default.pad) {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    private val mechanical=if(style.shape==PadShape.MECHANICAL)MechanicalPad(style) else null
    private val top=Array(style.colors.size){i->gradient(style.colors[i],.45f,.22f)}
    private val side=Array(style.colors.size){i->gradient(style.colors[i],.05f,.62f)}
    private fun gradient(color:Int,light:Float,dark:Float)=LinearGradient(-30f,-24f,38f,32f,
        intArrayOf(ColorUtils.blendARGB(color,Color.WHITE,light),color,ColorUtils.blendARGB(color,Color.BLACK,dark)),null,Shader.TileMode.CLAMP)
    private fun shape(c:Canvas,dy:Float,inset:Float=0f) {
        val w=40f-inset;val h=28f-inset
        when(style.shape) {
            PadShape.PLATE -> c.drawOval(-w,-h+dy,w,h+dy,p)
            PadShape.PILL,PadShape.ROUNDED,PadShape.MECHANICAL -> c.drawRoundRect(-w,-h+dy,w,h+dy,if(style.shape==PadShape.PILL)h else style.corner,if(style.shape==PadShape.PILL)h else style.corner,p)
            PadShape.HEXAGON -> {path.reset();for(i in 0..5){val a=PI*i/3;val x=(cos(a)*w).toFloat();val y=(sin(a)*h).toFloat()+dy;if(i==0)path.moveTo(x,y)else path.lineTo(x,y)};path.close();c.drawPath(path,p)}
            PadShape.PETAL -> {path.reset();path.moveTo(0f,-h+dy);path.cubicTo(w,-h+dy,w,h+dy,0f,h+dy);path.cubicTo(-w,h+dy,-w,-h+dy,0f,-h+dy);path.close();c.drawPath(path,p)}
        }
    }
    fun draw(c:Canvas,pad:Timeline.Pad,age:Double,strength:Double=1.0, visibility:Float=1f) {
        val x=pad.x.toFloat();val y=pad.y.toFloat()
        if(age>=0 && age<.48){
            p.color=style.edge;p.alpha=(90*strength*(1-age/.48)*visibility).toInt();p.style=Paint.Style.STROKE;p.strokeWidth=(1.6*(1-age/.48)+.5).toFloat()
            c.drawCircle(x,y,(24+age*126).toFloat(),p)
        }
        val sp=if(age>=0 && age<.45)exp(-age*9)*cos(age*28)*strength else 0.0
        val flash=if(age>=0)exp(-age*12)*strength else 0.0
        val k=pad.colorIndex%style.colors.size
        c.save();c.translate(x,y);c.rotate((pad.rotation*180/PI).toFloat())
        if(mechanical!=null){mechanical.draw(c,k,sp,flash,visibility);c.restore();return}
        p.style=Paint.Style.FILL;p.color=0x44000000
        c.drawOval(-48f,5f,52f,42f,p)
        c.scale((1+style.squash*sp*.55).toFloat(),(1-style.squash*sp).toFloat())
        p.color=Color.WHITE;p.alpha=(style.alpha*visibility).toInt();p.shader=side[k]
        shape(c,style.thickness);p.shader=null
        p.color=Color.WHITE;p.alpha=(style.alpha*visibility).toInt();p.shader=top[k];shape(c,0f);p.shader=null
        p.style=Paint.Style.STROKE;p.color=style.edge;p.alpha=(style.alpha*.75f*visibility).toInt();p.strokeWidth=2.4f;shape(c,0f,1.5f)
        p.color=0x55ffffff;p.strokeWidth=1f;shape(c,0f,5f)
        if(style.shape==PadShape.PLATE){p.color=0x44ffffff;c.drawArc(-30f,-21f,30f,21f,205f,125f,false,p)}
        if(flash>.02){p.style=Paint.Style.FILL;p.color=Color.WHITE;p.alpha=(flash*90).toInt();shape(c,0f,3f)}
        p.style=Paint.Style.FILL;c.restore()
    }
}
