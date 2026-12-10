package com.pxr.beatball.render

import android.graphics.*
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.theme.ThemeRegistry
import com.pxr.beatball.theme.styles.*
import kotlin.math.*

class ParticleSystem(private val style:ParticleStyle=ThemeRegistry.default.particle) {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER;typeface=Typeface.SERIF}
    private val add=PorterDuffXfermode(PorterDuff.Mode.ADD)
    private fun random(seed:Int):Double{
        var x=seed*1664525+1013904223;x=x xor (x ushr 16);x*=0x45d9f3b;x=x xor (x ushr 16)
        return (x.toLong() and 0xffffffffL)/4294967296.0
    }
    fun draw(c:Canvas,timeline:Timeline,t:Double,bi:Int,s:Float,ox:Float,oy:Float,limit:Int = 120){
        if(style.kind==ParticleKind.NONE)return
        var count=0
        p.xfermode=if(style.kind==ParticleKind.SPARKS||style.kind==ParticleKind.STARS)add else null
        for(i in bi downTo max(0,bi-9)){
            val age=t-timeline.beats[i];if(age<0||age>=style.lifetime)continue
            val pad=timeline.pads[i];val strength=timeline.impactAt(i)
            for(k in 0 until (style.count*(.45+.55*strength)).roundToInt().coerceAtMost(120)){
                if(count++>=limit) { p.xfermode=null; return }
                val seed=12345+i*197+k*13
                val angle=random(seed)*2*PI;val speed=(55+random(seed+1)*115)*strength
                val z=max(0.0,(90+random(seed+2)*150)*age-180*age*age)
                val x=ox+(pad.x+cos(angle)*speed*age).toFloat()*s
                val y=oy+((pad.y+sin(angle)*speed*age)*.6-z*.9).toFloat()*s
                val r=(2+random(seed+4)*3).toFloat()*s
                p.color=style.colors[(random(seed+3)*style.colors.size).toInt()]
                p.alpha=((1-age/style.lifetime)*210).toInt();p.style=Paint.Style.FILL
                when(style.kind){
                    ParticleKind.CIRCLES -> c.drawCircle(x,y,r,p)
                    ParticleKind.BUBBLES -> {p.style=Paint.Style.STROKE;p.strokeWidth=s;c.drawCircle(x,y,r*1.7f,p)}
                    ParticleKind.SPARKS -> {p.strokeWidth=max(1f,s);c.drawLine(x,y,x-(cos(angle)*r*3).toFloat(),y-(sin(angle)*r*3).toFloat(),p)}
                    ParticleKind.PETALS -> c.drawOval(x-r,y-r*.5f,x+r,y+r*.5f,p)
                    else -> {p.textSize=r*2.8f;c.drawText(if(style.kind==ParticleKind.HEARTS)"♥" else if(style.kind==ParticleKind.STARS)"✦" else style.glyph,x,y,p)}
                }
            }
        }
    }
}
