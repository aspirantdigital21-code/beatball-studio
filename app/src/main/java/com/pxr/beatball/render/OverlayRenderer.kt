package com.pxr.beatball.render

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.engine.Instrument
import kotlin.math.min

data class OverlayConfig(
    val enabled: Boolean = true,
    val title: String = "",
    val subtitle: String = "",
    val showProgress: Boolean = false,
    val showCounter: Boolean = false,
    val guessSong: Boolean = false,
    val creator: String = ""
)

class OverlayRenderer {
    private val challenge = GuessSongOverlay()
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xd8eef4ff.toInt()
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    private val rect = RectF()

    fun draw(
        c: Canvas, w: Int, h: Int, t: Double, duration: Double,
        beatIndex: Int, pulse: Double, accent: Int, config: OverlayConfig,
        section: Int = 0, sectionCount: Int = 1,
        instrument: Instrument? = null, sectionAge: Double = 9.0,
        presentationTime: Double = t
    ) {
        if (!config.enabled || w <= 0 || h <= 0) return
        if (config.guessSong) {
            challenge.draw(c, w, h, presentationTime, duration, pulse, config.title, config.creator)
            return
        }
        val unit = w / 1080f

        val cleanTitle=config.title.trim()
        if(cleanTitle.isNotEmpty()) {
            titlePaint.textSize=44f*unit
            val maxText=w*.88f-72f*unit
            val width=titlePaint.measureText(cleanTitle)
            if(width>maxText && width>0f) titlePaint.textSize*=maxText/width
            val pillW=(titlePaint.measureText(cleanTitle)+72f*unit).coerceAtMost(w*.88f)
            val pillH=86f*unit
            val top=h*.055f
            val cx=w*.5f
            rect.set(cx-pillW*.5f,top,cx+pillW*.5f,top+pillH)
            bgPaint.color=0xb8101420.toInt()
            c.drawRoundRect(rect,44f*unit,44f*unit,bgPaint)
            strokePaint.strokeWidth=2.4f*unit
            strokePaint.color=ColorUtils.setAlphaComponent(accent,190)
            c.drawRoundRect(rect,44f*unit,44f*unit,strokePaint)
            c.drawText(cleanTitle,cx,top+pillH*.5f-(titlePaint.ascent()+titlePaint.descent())*.5f,titlePaint)
        }

        if (instrument != null && sectionAge in 0.0..2.2) {
            val fadeIn = min(1.0, sectionAge / 0.25)
            val fadeOut = min(1.0, (2.2 - sectionAge) / 0.35)
            val alpha = (fadeIn * fadeOut).coerceIn(0.0, 1.0).toFloat()
            if (alpha > 0.02f) {
                val label = when (instrument) {
                    Instrument.WOOD -> "MARIMBA"
                    Instrument.STEEL -> "PIANO"
                    Instrument.GLASS -> "CRYSTAL"
                    Instrument.TUBE -> "BASS TUBE"
                }
                badgePaint.textSize = 30f * unit
                val tw = badgePaint.measureText(label)
                val pw = tw + 68f * unit
                val ph = 56f * unit
                val slide = (1f - fadeIn.toFloat()) * 26f * unit
                val cx = w * 0.5f
                val top = h * 0.145f + slide
                rect.set(cx - pw * 0.5f, top, cx + pw * 0.5f, top + ph)

                bgPaint.color = ColorUtils.setAlphaComponent(0xff141824.toInt(), (210 * alpha).toInt())
                c.drawRoundRect(rect, 28f * unit, 28f * unit, bgPaint)
                strokePaint.strokeWidth = 2.2f * unit
                strokePaint.color = ColorUtils.setAlphaComponent(accent, (220 * alpha).toInt())
                c.drawRoundRect(rect, 28f * unit, 28f * unit, strokePaint)
                badgePaint.color = ColorUtils.setAlphaComponent(Color.WHITE, (255 * alpha).toInt())
                c.drawText(label, cx, top + ph * 0.5f + 11f * unit, badgePaint)
            }
        }
    }
}
