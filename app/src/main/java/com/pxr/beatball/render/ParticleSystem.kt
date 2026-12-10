package com.pxr.beatball.render

import android.graphics.*
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.theme.themes.Diwali
import kotlin.math.*

class ParticleSystem {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.SERIF; xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
    private fun random(seed: Int): Double {
        var x = seed * 1664525 + 1013904223
        x = x xor (x ushr 16); x *= 0x45d9f3b; x = x xor (x ushr 16)
        return (x.toLong() and 0xffffffffL) / 4294967296.0
    }
    fun draw(c: Canvas, timeline: Timeline, t: Double, bi: Int, s: Float, ox: Float, oy: Float) {
        paint.textSize = 15 * s
        var count = 0
        for (i in bi downTo max(0, bi - 9)) {
            val age = t - timeline.beats[i]
            if (age < 0 || age >= .64) continue
            val pad = timeline.pads[i]
            for (k in 0 until 12) {
                if (count++ >= 120) return
                val seed = 12345 + i * 197 + k * 13
                val angle = random(seed) * 6.28; val speed = 80 + random(seed + 1) * 160
                val vz = 120 + random(seed + 2) * 200
                val x = pad.x + cos(angle) * speed * age; val y = pad.y + sin(angle) * speed * age
                val z = max(0.0, vz * age - 210 * age * age)
                paint.color = Diwali.sparks[(random(seed + 3) * Diwali.sparks.size).toInt()]; paint.alpha = ((1 - age / .64) * 255).toInt()
                c.drawText("✦", ox + x.toFloat() * s, oy + (y * .6 - z * .9).toFloat() * s, paint)
            }
        }
    }
}
