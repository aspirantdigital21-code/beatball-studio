package com.pxr.beatball.render3d

import android.graphics.*
import com.pxr.beatball.theme.styles.*
import kotlin.math.*

/** Rasterize only on settings changes. Texture coordinates are anchored in world space. */
internal object WallBranding {
    const val SIZE=1024
    fun bitmap(o:WallOptions):Bitmap {
        val b=Bitmap.createBitmap(SIZE,SIZE,Bitmap.Config.ARGB_8888)
        val c=Canvas(b)
        val font=WallFonts.all[o.font.coerceIn(0,WallFonts.all.lastIndex)]
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface=Typeface.create(font.family,font.style);textAlign=Paint.Align.CENTER
        }
        val lines=o.text.take(120).split('\n').take(3).filter { it.isNotBlank() }
        if(lines.isEmpty()) return b
        val points=when(o.placement) {
            WallPlacement.SINGLE,WallPlacement.CENTER_BAND -> listOf(.5f to .5f)
            WallPlacement.TRIPLE -> listOf(.25f to .24f,.75f to .5f,.25f to .76f)
            WallPlacement.GRID -> listOf(.25f to .25f,.75f to .25f,.25f to .75f,.75f to .75f)
            WallPlacement.STAGGERED -> listOf(.25f to .22f,.75f to .48f,.25f to .76f)
            WallPlacement.DIAGONAL -> listOf(.25f to .25f,.5f to .5f,.75f to .75f)
            WallPlacement.SCATTER -> listOf(.23f to .22f,.73f to .34f,.36f to .72f,.79f to .78f)
            WallPlacement.CORNERS -> listOf(.22f to .18f,.78f to .18f,.22f to .82f,.78f to .82f)
            WallPlacement.SIDES -> listOf(.23f to .5f,.77f to .5f)
            WallPlacement.TOP_BAND -> listOf(.25f to .23f,.75f to .23f)
        }
        val maxWidth=if(points.size==1) 800f else 400f
        p.textSize=86f*o.size.coerceIn(40,160)/100f
        val tracking=o.tracking.coerceIn(0,20)*.65f
        fun width(s:String)=p.measureText(s)+if(s.all { it.code in 32..126 }) max(0,s.length-1)*tracking else 0f
        val widest=lines.maxOf { width(it) }.coerceAtLeast(1f)
        if(widest>maxWidth) p.textSize*=maxWidth/widest
        fun drawLine(s:String,y:Float) {
            if(tracking==0f || !s.all { it.code in 32..126 }) c.drawText(s,0f,y,p)
            else {
                var x=-width(s)/2
                p.textAlign=Paint.Align.LEFT
                for(ch in s) { val q=ch.toString();c.drawText(q,x,y,p);x+=p.measureText(q)+tracking }
                p.textAlign=Paint.Align.CENTER
            }
        }
        val lineHeight=p.textSize*1.15f
        val opacity=(255*o.opacity.coerceIn(0,100)/100)
        val glow=o.glow.coerceIn(0,100)/100f
        for((x,y) in points) {
            c.save();c.translate(x*SIZE,y*SIZE);c.rotate(o.rotation.coerceIn(-45,45).toFloat())
            for((i,s) in lines.withIndex()) {
                val baseline=(i-(lines.size-1)*.5f)*lineHeight-(p.ascent()+p.descent())*.5f
                p.shader=null;p.clearShadowLayer();p.style=Paint.Style.FILL;p.color=o.color;p.alpha=opacity
                when(o.finish) {
                    WallFinish.GOLD,WallFinish.CHROME,WallFinish.GLASS_EFFECT -> {
                        val light=if(o.finish==WallFinish.GOLD) 0xffffefad.toInt() else 0xfff3faff.toInt()
                        val dark=if(o.finish==WallFinish.GOLD) 0xff906022.toInt() else 0xff677b98.toInt()
                        p.shader=LinearGradient(0f,baseline-p.textSize,0f,baseline,
                            intArrayOf(light,o.color,dark,light),floatArrayOf(0f,.4f,.58f,1f),Shader.TileMode.CLAMP)
                        p.setShadowLayer(4f,2f,3f,0x99000000.toInt())
                    }
                    WallFinish.NEON,WallFinish.BACKLIT,WallFinish.LED -> {
                        p.setShadowLayer(3f+glow*18f,0f,0f,o.color)
                        if(o.finish==WallFinish.LED) { p.style=Paint.Style.STROKE;p.strokeWidth=2.5f }
                    }
                    WallFinish.EMBOSSED -> {
                        p.color=0x99000000.toInt();p.alpha=opacity;drawLine(s,baseline+4f)
                        p.color=o.color;p.alpha=opacity;p.setShadowLayer(1.5f,-2f,-2f,0x99ffffff.toInt())
                    }
                    WallFinish.MATTE -> Unit
                }
                drawLine(s,baseline)
                p.shader=null;p.clearShadowLayer();p.style=Paint.Style.FILL
            }
            c.restore()
        }
        return b
    }
}
