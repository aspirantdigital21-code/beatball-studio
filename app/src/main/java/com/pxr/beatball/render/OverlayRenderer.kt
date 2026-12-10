package com.pxr.beatball.render

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.engine.Instrument
import kotlin.math.min

data class OverlayConfig(
    val enabled: Boolean = true,
    val title: String = "",
    val subtitle: String = "",
    val showProgress: Boolean = true,
    val showCounter: Boolean = true
)

class OverlayRenderer {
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
        instrument: Instrument? = null, sectionAge: Double = 9.0
    ) {
        if (!config.enabled || w <= 0 || h <= 0) return
        val unit = w / 1080f

        if (config.showProgress && duration > 0.1) {
            val segs = sectionCount.coerceIn(1, 8)
            val totalW = w * 0.74f
            val gap = 10f * unit
            val segW = (totalW - gap * (segs - 1)) / segs
            val barH = 8f * unit
            val startX = (w - totalW) * 0.5f
            val top = h * 0.045f
            val frac = (t / duration).coerceIn(0.0, 1.0).toFloat()
            val progressTotal = frac * segs

            for (s in 0 until segs) {
                val left = startX + s * (segW + gap)
                bgPaint.color = 0x42ffffff
                rect.set(left, top, left + segW, top + barH)
                c.drawRoundRect(rect, barH, barH, bgPaint)

                val fill = (progressTotal - s).coerceIn(0f, 1f)
                if (fill > 0f) {
                    bgPaint.color = if (s == section.coerceIn(0, segs - 1)) ColorUtils.blendARGB(accent, Color.WHITE, .22f) else accent
                    rect.set(left, top, left + segW * fill, top + barH)
                    c.drawRoundRect(rect, barH, barH, bgPaint)
                }
            }
        }

        val cleanTitle = config.title.trim()
        val displaySection = (if (sectionCount > 1) section else if (beatIndex >= 0) beatIndex / 16 else 0) + 1
        val counterText = String.format("%02d", displaySection)

        if (cleanTitle.isNotEmpty()) {
            titlePaint.textSize = 44f * unit
            badgePaint.textSize = 32f * unit
            subPaint.textSize = 26f * unit
            val textW = titlePaint.measureText(cleanTitle)
            val badgeW = if (config.showCounter) 68f * unit else 0f
            val pillW = (textW + badgeW + 96f * unit).coerceAtMost(w * 0.88f)
            val pillH = if (config.subtitle.isNotBlank()) 126f * unit else 86f * unit
            val top = h * 0.072f
            val cx = w * 0.5f
            rect.set(cx - pillW * 0.5f, top, cx + pillW * 0.5f, top + pillH)

            bgPaint.color = 0xb8101420.toInt()
            c.drawRoundRect(rect, 44f * unit, 44f * unit, bgPaint)

            strokePaint.strokeWidth = (2.4f + 1.6f * pulse.toFloat()) * unit
            strokePaint.color = ColorUtils.setAlphaComponent(accent, (150 + 95 * pulse).toInt().coerceIn(0, 255))
            c.drawRoundRect(rect, 44f * unit, 44f * unit, strokePaint)

            val titleY = if (config.subtitle.isNotBlank()) top + 56f * unit else top + pillH * 0.5f + 15f * unit
            if (config.showCounter) {
                val bx = rect.left + 22f * unit
                val by = top + (pillH - 48f * unit) * 0.5f
                bgPaint.color = accent
                c.drawRoundRect(bx, by, bx + 62f * unit, by + 48f * unit, 16f * unit, 16f * unit, bgPaint)
                badgePaint.color = 0xff11141e.toInt()
                c.drawText(counterText, bx + 31f * unit, by + 35f * unit, badgePaint)
                c.drawText(cleanTitle, cx + 34f * unit, titleY, titlePaint)
            } else {
                c.drawText(cleanTitle, cx, titleY, titlePaint)
            }
            if (config.subtitle.isNotBlank()) {
                c.drawText(config.subtitle, cx, top + 100f * unit, subPaint)
            }
        } else if (config.showCounter && sectionCount > 1) {
            val bx = w * 0.07f
            val by = h * 0.072f
            val bw = 88f * unit
            val bh = 74f * unit
            bgPaint.color = 0xc8161a26.toInt()
            rect.set(bx, by, bx + bw, by + bh)
            c.drawRoundRect(rect, 18f * unit, 18f * unit, bgPaint)
            strokePaint.strokeWidth = 3f * unit
            strokePaint.color = accent
            c.drawRoundRect(rect, 18f * unit, 18f * unit, strokePaint)
            badgePaint.textSize = 40f * unit
            badgePaint.color = Color.WHITE
            c.drawText(counterText, bx + bw * 0.5f, by + bh * 0.5f + 14f * unit, badgePaint)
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
