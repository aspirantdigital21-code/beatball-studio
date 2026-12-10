package com.pxr.beatball.render

import android.graphics.*
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.theme.themes.Diwali
import kotlin.math.max

class BallRenderer {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val matrix = Matrix()
    private val sphere = RadialGradient(-.3f, -.35f, 1.35f, Diwali.ball, floatArrayOf(.074f,.35f,.8f,1f), Shader.TileMode.CLAMP)
    private val glow = RadialGradient(0f,0f,1f, intArrayOf(Diwali.glow, Diwali.glow and 0x00ffffff), null, Shader.TileMode.CLAMP)
    private val add = PorterDuffXfermode(PorterDuff.Mode.ADD)
    fun shadow(c: Canvas, ball: Timeline.Position, s: Float, ox: Float, oy: Float) {
        val x = ox + ball.x.toFloat() * s; val y = oy + ball.y.toFloat() * s * .6f
        val sh = max(.35, 1 - ball.z / 320).toFloat(); val rx = 19*s*sh+4; val ry = 9*s*sh+2
        p.color = Color.BLACK; p.alpha = ((.22+.25*sh)*255).toInt()
        c.drawOval(x-rx,y-ry,x+rx,y+ry,p)
    }
    fun draw(c: Canvas, ball: Timeline.Position, pulse: Double, s: Float, ox: Float, oy: Float) {
        val x = ox + ball.x.toFloat() * s; val y = oy + (ball.y*.6-ball.z*.9).toFloat() * s; val r = 17*s
        p.color = Color.WHITE; matrix.setScale(r,r); matrix.postTranslate(x,y); sphere.setLocalMatrix(matrix); p.shader = sphere
        c.drawCircle(x,y,r,p); p.shader=null; p.color=0xbfffffff.toInt(); c.drawCircle(x-r*.35f,y-r*.4f,r*.2f,p)
        if(pulse>.05){ p.color=Color.WHITE; p.alpha=(.3*pulse*255).toInt(); matrix.setScale(r*5,r*5); matrix.postTranslate(x,y); glow.setLocalMatrix(matrix); p.shader=glow; p.xfermode=add; c.drawCircle(x,y,r*5,p); p.shader=null; p.xfermode=null }
    }
}
