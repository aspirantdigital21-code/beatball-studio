package com.pxr.beatball.render

import android.graphics.*
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.theme.ThemeRegistry
import com.pxr.beatball.theme.styles.*
import kotlin.math.*

class BallRenderer(private val style: BallStyle = ThemeRegistry.default.ball) {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val matrix=Matrix()
    private val path=Path()
    private val sphere=RadialGradient(-.35f,-.44f,1.42f,style.colors,null,Shader.TileMode.CLAMP)
    private val shine=RadialGradient(-.42f,-.53f,.43f,intArrayOf(0xeeffffff.toInt(),0x00ffffff),null,Shader.TileMode.CLAMP)
    private val rim=LinearGradient(-1f,-1f,1f,1f,intArrayOf(0xbbffffff.toInt(),0x11ffffff,style.glow,0x66ffffff),null,Shader.TileMode.CLAMP)
    private val halo=RadialGradient(0f,0f,1f,intArrayOf(style.glow,style.glow and 0xffffff),null,Shader.TileMode.CLAMP)
    private val shadow=RadialGradient(0f,0f,1f,intArrayOf(0xaa000000.toInt(),0x50000000,0),floatArrayOf(0f,.42f,1f),Shader.TileMode.CLAMP)
    private val add=PorterDuffXfermode(PorterDuff.Mode.ADD)
    private fun shape(c: Canvas) {
        when(style.shape) {
            BallShape.CIRCLE -> c.drawCircle(0f,0f,1f,p)
            BallShape.DIAMOND -> { path.reset();path.moveTo(0f,-1f);path.lineTo(.9f,-.15f);path.lineTo(0f,1f);path.lineTo(-.9f,-.15f);path.close();c.drawPath(path,p) }
            BallShape.HEART -> { path.reset();path.moveTo(0f,1f);path.cubicTo(-1.9f,-.3f,-.8f,-1.5f,0f,-.55f);path.cubicTo(.8f,-1.5f,1.9f,-.3f,0f,1f);path.close();c.drawPath(path,p) }
            BallShape.STAR -> { path.reset();for(i in 0..9){val a=i*PI/5-PI/2;val r=if(i%2==0)1.0 else .45;val x=(cos(a)*r).toFloat();val y=(sin(a)*r).toFloat();if(i==0)path.moveTo(x,y)else path.lineTo(x,y)};path.close();c.drawPath(path,p) }
        }
    }
    fun shadow(c:Canvas,ball:Timeline.Position,s:Float,ox:Float,oy:Float) {
        val x=ox+ball.x.toFloat()*s;val y=oy+ball.y.toFloat()*s*.6f
        val h=(1-ball.z/320).coerceIn(.3,1.0).toFloat()
        matrix.setScale((24-7*h)*s,(12-3*h)*s);matrix.postTranslate(x,y)
        shadow.setLocalMatrix(matrix);p.color=Color.WHITE;p.alpha=(255*h).toInt();p.shader=shadow
        c.drawOval(x-24*s,y-12*s,x+24*s,y+12*s,p);p.shader=null
    }
    fun draw(c:Canvas,ball:Timeline.Position,pulse:Double,s:Float,ox:Float,oy:Float,t:Double,spin:Double? = null, compression: Double = 0.0) {
        val r=style.radius*s*(1+style.sizePulse*pulse.toFloat())
        val x=ox+ball.x.toFloat()*s
        // z=0 is contact: the bottom of the sphere meets the pad surface, not its center.
        val contact = compression.toFloat()
        val height = r * (1 - .22f * contact)
        val y=oy+(ball.y*.6-ball.z*.9).toFloat()*s-height
        c.save()
        c.translate(x,y)
        c.scale(r * (1 + .10f * contact),height)
        p.style=Paint.Style.FILL;p.color=Color.WHITE
        if(pulse>.02 || style.material==BallMaterial.FLAME || style.material==BallMaterial.NEON || style.material==BallMaterial.LAVA || style.material==BallMaterial.MOLTEN) {
            val g=style.glowRadius
            matrix.setScale(g,g);halo.setLocalMatrix(matrix);p.shader=halo;p.xfermode=add
            p.alpha=(12+48*pulse).toInt();c.drawCircle(0f,0f,g,p);p.xfermode=null;p.shader=null
        }
        p.color=Color.WHITE;p.shader=sphere
        if(style.material==BallMaterial.GLASS)p.alpha=100
        if(style.material==BallMaterial.NEON){p.style=Paint.Style.STROKE;p.strokeWidth=.16f}
        shape(c);p.shader=null;p.style=Paint.Style.FILL
        if(style.material==BallMaterial.FLAME && style.shape==BallShape.CIRCLE) {
            // A curved translucent ember vein rather than a flat white icon.
            val sway=(sin(t*9)*.13).toFloat()
            c.save();c.rotate((t*95%360).toFloat())
            p.style=Paint.Style.STROKE;p.strokeCap=Paint.Cap.ROUND;p.strokeWidth=.13f;p.color=0xbaffbf48.toInt()
            path.reset();path.moveTo(-.70f,.36f);path.cubicTo(-.25f,.70f,.28f,-.60f,.72f,-.21f+sway)
            c.drawPath(path,p);p.strokeWidth=.055f;p.color=0xbafff2b0.toInt();c.drawPath(path,p)
            c.restore();p.style=Paint.Style.FILL
        }
        if(style.material==BallMaterial.LAVA || style.material==BallMaterial.MOLTEN){
            c.save();c.rotate((t*70%360).toFloat())
            p.style=Paint.Style.STROKE;p.strokeJoin=Paint.Join.ROUND;p.strokeCap=Paint.Cap.ROUND
            path.reset();path.moveTo(-.78f,-.30f);path.lineTo(-.35f,-.44f);path.lineTo(-.12f,-.12f);path.lineTo(.35f,-.23f);path.lineTo(.75f,.18f)
            path.moveTo(-.12f,-.12f);path.lineTo(-.34f,.28f);path.lineTo(.10f,.60f)
            path.moveTo(.35f,-.23f);path.lineTo(.43f,-.64f)
            p.color=style.glow;p.strokeWidth=if(style.material==BallMaterial.LAVA).14f else .20f;c.drawPath(path,p)
            p.color=0xffffda86.toInt();p.strokeWidth=.048f;c.drawPath(path,p)
            c.restore();p.style=Paint.Style.FILL
        }
        if (spin != null) {
            c.save()
            c.rotate(Math.toDegrees(spin * .4).toFloat())
            p.color = 0xb03b7178.toInt()
            val visible = cos(spin).toFloat()
            val shift = sin(spin).toFloat() * .63f
            c.drawOval(shift - .19f * abs(visible), -.67f, shift + .19f * abs(visible), .67f, p)
            c.restore()
        }
        p.color=Color.WHITE;p.shader=rim;p.style=Paint.Style.STROKE;p.strokeWidth=if(style.material==BallMaterial.GLASS).065f else .045f;shape(c)
        p.style=Paint.Style.FILL;p.shader=shine;p.alpha=if(style.material==BallMaterial.GLASS)135 else if(style.material==BallMaterial.LAVA)75 else 180
        if(style.material!=BallMaterial.NEON)shape(c)
        p.shader=null;p.color=0x9affffff.toInt()
        if(style.shape==BallShape.CIRCLE)c.drawOval(-.52f,-.65f,-.32f,-.49f,p)
        c.restore()
    }
}
