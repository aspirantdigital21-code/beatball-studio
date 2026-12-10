package com.pxr.beatball.render

import android.graphics.*
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.theme.ThemeRegistry
import com.pxr.beatball.theme.styles.*
import kotlin.math.*

class BallRenderer(private val style: BallStyle = ThemeRegistry.default.ball) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val matrix = Matrix()
    private val path = Path()
    private val arcRect = RectF(-1f, -1f, 1f, 1f)
    private val sphere = RadialGradient(-.35f, -.44f, 1.42f, style.colors, null, Shader.TileMode.CLAMP)
    private val shine = RadialGradient(-.42f, -.53f, .43f, intArrayOf(0xeeffffff.toInt(), 0x00ffffff), null, Shader.TileMode.CLAMP)
    private val rim = LinearGradient(-1f, -1f, 1f, 1f, intArrayOf(0xbbffffff.toInt(), 0x11ffffff, style.glow, 0x66ffffff), null, Shader.TileMode.CLAMP)
    private val halo = RadialGradient(0f, 0f, 1f, intArrayOf(style.glow, style.glow and 0xffffff), null, Shader.TileMode.CLAMP)
    private val shadow = RadialGradient(0f, 0f, 1f, intArrayOf(0xaa000000.toInt(), 0x50000000, 0), floatArrayOf(0f, .42f, 1f), Shader.TileMode.CLAMP)
    private val add = PorterDuffXfermode(PorterDuff.Mode.ADD)

    private fun shape(c: Canvas) {
        when (style.shape) {
            BallShape.CIRCLE -> c.drawCircle(0f, 0f, 1f, p)
            BallShape.DIAMOND -> {
                path.reset(); path.moveTo(0f, -1f); path.lineTo(.9f, -.15f); path.lineTo(0f, 1f); path.lineTo(-.9f, -.15f); path.close(); c.drawPath(path, p)
            }
            BallShape.HEART -> {
                path.reset(); path.moveTo(0f, 1f); path.cubicTo(-1.9f, -.3f, -.8f, -1.5f, 0f, -.55f); path.cubicTo(.8f, -1.5f, 1.9f, -.3f, 0f, 1f); path.close(); c.drawPath(path, p)
            }
            BallShape.STAR -> {
                path.reset()
                for (i in 0..9) {
                    val a = i * PI / 5 - PI / 2
                    val r = if (i % 2 == 0) 1.0 else .45
                    val x = (cos(a) * r).toFloat()
                    val y = (sin(a) * r).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close(); c.drawPath(path, p)
            }
        }
    }

    fun shadow(c: Canvas, ball: Timeline.Position, s: Float, ox: Float, oy: Float) {
        val x = ox + ball.x.toFloat() * s
        val y = oy + ball.y.toFloat() * s * .6f
        val h = (1 - ball.z / 320).coerceIn(.3, 1.0).toFloat()
        matrix.setScale((24 - 7 * h) * s, (12 - 3 * h) * s)
        matrix.postTranslate(x, y)
        shadow.setLocalMatrix(matrix)
        p.color = Color.WHITE; p.alpha = (255 * h).toInt(); p.shader = shadow
        c.drawOval(x - 24 * s, y - 12 * s, x + 24 * s, y + 12 * s, p)
        p.shader = null
    }

    fun draw(c: Canvas, ball: Timeline.Position, pulse: Double, s: Float, ox: Float, oy: Float, t: Double, spin: Double? = null, compression: Double = 0.0) {
        val r = style.radius * s * (1 + style.sizePulse * pulse.toFloat())
        val x = ox + ball.x.toFloat() * s
        val contact = compression.toFloat()
        val height = r * (1 - .22f * contact)
        val y = oy + (ball.y * .6 - ball.z * .9).toFloat() * s - height
        c.save()
        c.translate(x, y)
        c.scale(r * (1 + .10f * contact), height)
        p.style = Paint.Style.FILL; p.color = Color.WHITE

        if (pulse > .02 || style.material in listOf(BallMaterial.FLAME, BallMaterial.NEON, BallMaterial.LAVA, BallMaterial.MOLTEN, BallMaterial.SWIRL, BallMaterial.RUBY, BallMaterial.EMBER_GLASS)) {
            val g = style.glowRadius
            matrix.setScale(g, g); halo.setLocalMatrix(matrix); p.shader = halo; p.xfermode = add
            p.alpha = (18 + 64 * pulse).toInt().coerceIn(0, 255)
            c.drawCircle(0f, 0f, g, p)
            p.xfermode = null; p.shader = null
        }

        when (style.material) {
            BallMaterial.POKE -> {
                c.save()
                val rot = ((spin ?: (t * 3.0)) * 55.0 % 360.0).toFloat()
                c.rotate(rot)
                p.color = 0xfff5f6fa.toInt()
                c.drawCircle(0f, 0f, 1f, p)
                p.color = 0xffe6322c.toInt()
                c.drawArc(arcRect, 180f, 180f, true, p)
                p.shader = sphere; p.alpha = 90; c.drawCircle(0f, 0f, 1f, p); p.shader = null; p.alpha = 255
                p.color = 0xff16181f.toInt()
                c.drawRect(-1f, -.13f, 1f, .13f, p)
                c.drawCircle(0f, 0f, .31f, p)
                p.color = Color.WHITE
                c.drawCircle(0f, 0f, .19f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = .04f; p.color = 0xffcfd5e2.toInt()
                c.drawCircle(0f, 0f, .12f, p)
                p.style = Paint.Style.FILL
                c.restore()
            }
            BallMaterial.SWIRL -> {
                p.shader = sphere; shape(c); p.shader = null
                c.save()
                val rot = ((spin ?: (t * 2.2)) * 45.0 % 360.0).toFloat()
                c.rotate(rot)
                p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
                p.color = style.glow; p.strokeWidth = .22f
                path.reset()
                path.moveTo(-.48f, .38f); path.cubicTo(-.55f, -.35f, .05f, -.52f, 0f, 0f)
                path.cubicTo(-.05f, .52f, .55f, .35f, .48f, -.38f)
                c.drawPath(path, p)
                p.color = Color.WHITE; p.strokeWidth = .09f
                c.drawPath(path, p)
                p.style = Paint.Style.FILL
                c.restore()
            }
            BallMaterial.RUBY -> {
                p.shader = sphere; p.alpha = 225; shape(c); p.shader = null; p.alpha = 255
                c.save()
                c.rotate(((spin ?: (t * 2.8)) * 40.0 % 360.0).toFloat())
                p.color = 0x55ffffff
                path.reset(); path.moveTo(0f, -.85f); path.lineTo(.62f, -.18f); path.lineTo(0f, .12f); path.lineTo(-.62f, -.18f); path.close()
                c.drawPath(path, p)
                p.color = 0x38ff1f6b
                path.reset(); path.moveTo(-.62f, -.18f); path.lineTo(0f, .12f); path.lineTo(0f, .88f); path.lineTo(-.52f, .48f); path.close()
                c.drawPath(path, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = .05f; p.color = 0xccffd6ea.toInt()
                c.drawLine(0f, -.85f, 0f, .88f, p); c.drawLine(-.62f, -.18f, .62f, -.18f, p)
                p.style = Paint.Style.FILL
                c.restore()
            }
            BallMaterial.EMBER_GLASS -> {
                // Reference video_4: translucent glowing red-orange molten glass orb
                p.shader = sphere; p.alpha = 235; shape(c); p.shader = null; p.alpha = 255
                p.color = 0xddff551a.toInt()
                c.drawCircle(-.05f, .05f, .62f, p)
                p.color = 0xeeffbe55.toInt()
                c.drawCircle(-.15f, -.12f, .28f, p)
            }
            BallMaterial.RAINBOW_MARBLE -> {
                // Reference video_6: crystal clear glass marble with vibrant green/blue/yellow/red ribbons inside
                p.color = 0x55ffffff; c.drawCircle(0f, 0f, 1f, p)
                c.save()
                c.rotate(((spin ?: (t * 2.6)) * 52.0 % 360.0).toFloat())
                p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = .24f
                p.color = 0xb828d658.toInt()
                path.reset(); path.moveTo(-.68f, .22f); path.cubicTo(-.2f, -.65f, .25f, .55f, .68f, -.18f); c.drawPath(path, p)
                p.color = 0xb826a4ff.toInt(); p.strokeWidth = .20f
                path.reset(); path.moveTo(-.55f, -.42f); path.cubicTo(.05f, .48f, .35f, -.52f, .58f, .36f); c.drawPath(path, p)
                p.color = 0xb8ff4545.toInt(); p.strokeWidth = .14f
                path.reset(); path.moveTo(-.45f, .50f); path.quadTo(0f, -.25f, .52f, .18f); c.drawPath(path, p)
                p.color = 0xc8ffde38.toInt(); p.strokeWidth = .12f
                path.reset(); path.moveTo(-.38f, -.10f); path.quadTo(.10f, .38f, .44f, -.36f); c.drawPath(path, p)
                p.style = Paint.Style.FILL
                c.restore()
            }
            else -> {
                p.color = Color.WHITE; p.shader = sphere
                if (style.material == BallMaterial.GLASS) p.alpha = 115
                if (style.material == BallMaterial.NEON) { p.style = Paint.Style.STROKE; p.strokeWidth = .16f }
                shape(c); p.shader = null; p.style = Paint.Style.FILL; p.alpha = 255

                if (style.material == BallMaterial.GLASS) {
                    c.save(); c.rotate(((spin ?: (t * 2.5)) * 48.0 % 360.0).toFloat())
                    p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = .18f
                    p.color = 0x6670a6ff
                    path.reset(); path.moveTo(-.55f, .35f); path.quadTo(0f, -.55f, .55f, -.15f)
                    c.drawPath(path, p)
                    p.style = Paint.Style.FILL; c.restore()
                }
                if (style.material == BallMaterial.FLAME && style.shape == BallShape.CIRCLE) {
                    val sway = (sin(t * 9) * .13).toFloat()
                    c.save(); c.rotate((t * 95 % 360).toFloat())
                    p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = .13f; p.color = 0xbaffbf48.toInt()
                    path.reset(); path.moveTo(-.70f, .36f); path.cubicTo(-.25f, .70f, .28f, -.60f, .72f, -.21f + sway)
                    c.drawPath(path, p); p.strokeWidth = .055f; p.color = 0xbafff2b0.toInt(); c.drawPath(path, p)
                    c.restore(); p.style = Paint.Style.FILL
                }
                if (style.material == BallMaterial.LAVA || style.material == BallMaterial.MOLTEN) {
                    c.save(); c.rotate((t * 70 % 360).toFloat())
                    p.style = Paint.Style.STROKE; p.strokeJoin = Paint.Join.ROUND; p.strokeCap = Paint.Cap.ROUND
                    path.reset(); path.moveTo(-.78f, -.30f); path.lineTo(-.35f, -.44f); path.lineTo(-.12f, -.12f); path.lineTo(.35f, -.23f); path.lineTo(.75f, .18f)
                    path.moveTo(-.12f, -.12f); path.lineTo(-.34f, .28f); path.lineTo(.10f, .60f)
                    path.moveTo(.35f, -.23f); path.lineTo(.43f, -.64f)
                    p.color = style.glow; p.strokeWidth = if (style.material == BallMaterial.LAVA) .14f else .20f; c.drawPath(path, p)
                    p.color = 0xffffda86.toInt(); p.strokeWidth = .048f; c.drawPath(path, p)
                    c.restore(); p.style = Paint.Style.FILL
                }
                if (spin != null && style.material == BallMaterial.GLOSSY) {
                    c.save(); c.rotate(Math.toDegrees(spin * .4).toFloat())
                    p.color = 0xb03b7178.toInt()
                    val visible = cos(spin).toFloat()
                    val shift = sin(spin).toFloat() * .63f
                    c.drawOval(shift - .19f * abs(visible), -.67f, shift + .19f * abs(visible), .67f, p)
                    c.restore()
                }
            }
        }

        p.color = Color.WHITE; p.shader = rim; p.style = Paint.Style.STROKE
        p.strokeWidth = if (style.material == BallMaterial.GLASS) .07f else .048f; shape(c)
        p.style = Paint.Style.FILL; p.shader = shine
        p.alpha = if (style.material == BallMaterial.GLASS) 155 else if (style.material == BallMaterial.LAVA) 75 else 190
        if (style.material != BallMaterial.NEON) shape(c)
        p.shader = null; p.color = 0xb5ffffff.toInt()
        if (style.shape == BallShape.CIRCLE) c.drawOval(-.54f, -.68f, -.28f, -.47f, p)
        c.restore()
    }
}
