package com.pxr.beatball.render.backgrounds

import android.graphics.*
import com.pxr.beatball.theme.styles.BackgroundPreset
import com.pxr.beatball.theme.styles.BackgroundLook
import kotlin.math.*

/** Lightweight Canvas approximation for devices where Filament cannot initialize. */
internal class CatalogBackground(private val preset: BackgroundPreset,private val look: BackgroundLook=BackgroundLook()): Background {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val tile=TilesBackground.SIZE
    private val bitmap=Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888)
    private val shader: BitmapShader
    init {
        val c=Canvas(bitmap);c.drawColor(preset.a);c.scale(4f,4f)
        val p=Paint(Paint.ANTI_ALIAS_FLAG);val kind=preset.mode.toInt()-30
        val n=3+kind%5;val step=128f/n
        for (i in 0 until n) for(j in 0 until n) {
            val x=i*step;val y=j*step;p.color=if((i+j)%2==0) preset.b else preset.accent
            p.alpha=120+(kind*17+i*9+j*5)%100
            when(kind%10) {
                0 -> c.drawRect(x+2,y+2,x+step-2,y+step-2,p)
                1 -> c.drawOval(x,y,x+step*.75f,y+step*.9f,p)
                2 -> {p.strokeWidth=2f;c.drawLine(x,y,x+step,y+step,p)}
                3 -> {p.style=Paint.Style.STROKE;p.strokeWidth=1.5f;c.drawCircle(x+step*.5f,y+step*.5f,step*.4f,p);p.style=Paint.Style.FILL}
                4 -> c.drawRect(x,y,x+step*.22f,y+step,p)
                5 -> {val path=Path();path.moveTo(x+step/2,y);path.lineTo(x+step,y+step);path.lineTo(x,y+step);path.close();c.drawPath(path,p)}
                6 -> c.drawCircle(x+step*.5f,y+step*.5f,step*(.1f+((i*7+j*3)%4)*.07f),p)
                7 -> {p.strokeWidth=2f;c.drawLine(x,y+step/2,x+step,y+step/2,p);c.drawLine(x+step/2,y,x+step/2,y+step,p)}
                8 -> {p.strokeWidth=3f;c.drawLine(x,y+step/2,x+step/2,y,p);c.drawLine(x+step/2,y,x+step,y+step/2,p)}
                else -> c.drawRoundRect(x+step*.1f,y+step*.25f,x+step*.9f,y+step*.75f,step*.22f,step*.22f,p)
            }
        }
        shader=BitmapShader(bitmap,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT)
        shader.setLocalMatrix(Matrix().apply { val k=tile/512f*100f/look.scale;setScale(k,k);postRotate(look.rotation.toFloat()) })
    }
    init {
        val ct=look.contrast/100f;val br=look.brightness/100f;val m=ct*br;val shift=128f*(1f-ct)*br
        paint.colorFilter=ColorMatrixColorFilter(floatArrayOf(m,0f,0f,0f,shift,0f,m,0f,0f,shift,0f,0f,m,0f,shift,0f,0f,0f,1f,0f))
    }
    override fun draw(c:Canvas,i0:Int,i1:Int,j0:Int,j1:Int) = drawBeat(c,i0,i1,j0,j1,0.0)
    override fun drawBeat(c:Canvas,i0:Int,i1:Int,j0:Int,j1:Int,pulse:Double) {
        val l=i0*tile;val t=j0*tile;val r=(i1+1)*tile;val b=(j1+1)*tile
        paint.shader=shader;paint.alpha=255;c.drawRect(l,t,r,b,paint);paint.shader=null
        paint.color=preset.accent;paint.alpha=(pulse.coerceIn(0.0,1.0)*preset.pulseStrength*90*look.glow/100f).toInt();c.drawRect(l,t,r,b,paint);paint.alpha=255
    }
}
