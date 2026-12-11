package com.pxr.beatball.render.backgrounds

import android.graphics.*
import com.pxr.beatball.theme.*
import kotlin.math.*

/** Cached repeat tile; the four architectural backgrounds are no longer aliases. */
internal class PatternWallBackground(id:BackgroundId,theme:Theme):Background {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val tile=Bitmap.createBitmap(250,250,Bitmap.Config.ARGB_8888)
    init {
        val c=Canvas(tile)
        val p=Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(theme.tileA)
        when(id) {
            BackgroundId.WOOD_SLATS -> {
                c.drawColor(theme.tileB)
                for(i in 0..9) {
                    val x=i*25f
                    p.color=theme.tileA
                    c.drawRect(x+3,0f,x+22,250f,p)
                    p.color=theme.accent
                    c.drawRect(x+3,0f,x+4,250f,p)
                }
            }
            BackgroundId.HEX_HONEYCOMB -> {
                p.style=Paint.Style.STROKE;p.strokeWidth=3f;p.color=theme.accent
                val radius=25f
                for(row in -1..7) for(col in -1..6) {
                    val x=col*43.30127f+(if(row%2!=0)21.650635f else 0f)
                    val y=row*37.5f
                    val path=Path()
                    for(k in 0..5) {
                        val a=(60*k+30)*PI/180
                        val xx=x+radius*cos(a).toFloat();val yy=y+radius*sin(a).toFloat()
                        if(k==0) path.moveTo(xx,yy) else path.lineTo(xx,yy)
                    }
                    path.close();c.drawPath(path,p)
                }
            }
            BackgroundId.TERRAZZO -> {
                val rng=java.util.Random(42L)
                repeat(160) {
                    val x=rng.nextFloat()*250;val y=rng.nextFloat()*250
                    p.color=if(it%3==0) theme.accent else theme.tileB
                    c.drawCircle(x,y,2+rng.nextFloat()*4,p)
                }
            }
            BackgroundId.CYBER_CHEVRON -> {
                p.strokeWidth=8f;p.style=Paint.Style.STROKE
                for(row in -2..6) {
                    p.color=if(row%2==0) theme.tileB else theme.accent
                    val y=row*50f
                    val path=Path().apply{moveTo(0f,y);lineTo(125f,y+34);lineTo(250f,y)}
                    c.drawPath(path,p)
                }
            }
            else -> error("Unsupported repeat tile")
        }
        paint.shader=BitmapShader(tile,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT)
    }
    override fun draw(c:Canvas,i0:Int,i1:Int,j0:Int,j1:Int) {
        val s=TilesBackground.SIZE
        c.drawRect(i0*s,j0*s,(i1+1)*s,(j1+1)*s,paint)
    }
}
