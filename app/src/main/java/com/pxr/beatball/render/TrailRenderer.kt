package com.pxr.beatball.render

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.theme.ThemeRegistry
import com.pxr.beatball.theme.styles.*
import kotlin.math.*

class TrailRenderer(private val style:TrailStyle=ThemeRegistry.default.trail,private val radius:Float=17f) {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND}
    private val add=PorterDuffXfermode(PorterDuff.Mode.ADD)
    private val sample=Timeline.Position()
    private val colors=IntArray(46){i->
        val u=i/45f*(style.colors.size-1);val a=u.toInt();val b=min(a+1,style.colors.lastIndex)
        ColorUtils.blendARGB(style.colors[a],style.colors[b],u-a)
    }
    private val xs=FloatArray(47);private val ys=FloatArray(47)
    fun draw(c:Canvas,timeline:Timeline,t:Double,ball:Timeline.Position,s:Float,ox:Float,oy:Float,length:Int=46) {
        val n=(length*style.length/46).coerceIn(0,46)
        if(n==0)return
        xs[0]=ox+ball.x.toFloat()*s;ys[0]=oy+(ball.y*.6-ball.z*.9).toFloat()*s-radius*s
        for(k in 1..n){
            timeline.ballAt(t-k*.011,sample)
            xs[k]=ox+sample.x.toFloat()*s;ys[k]=oy+(sample.y*.6-sample.z*.9).toFloat()*s-radius*s
        }
        p.xfermode=if(style.additive)add else null
        for(layer in 0..2) for(k in n downTo 1){
            val f=(1-(k-1)/n.toFloat()).pow(1.25f)
            p.color=if(layer==2)style.colors.first() else colors[((k-1)*45/n).coerceIn(0,45)]
            p.alpha=(f*(if(layer==0)12 else if(layer==1)58 else 100)).toInt()
            p.strokeWidth=max(.65f,f*style.width*s*(if(layer==0)1.9f else if(layer==1).7f else .19f))
            if(style.kind==TrailKind.SPARKLE){if(k%3==0)c.drawCircle(xs[k],ys[k],p.strokeWidth*.45f,p)}
            else c.drawLine(xs[k],ys[k],xs[k-1],ys[k-1],p)
        }
        p.xfermode=null
    }
}
