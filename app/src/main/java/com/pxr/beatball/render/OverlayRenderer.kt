package com.pxr.beatball.render

import android.graphics.*
import androidx.core.graphics.ColorUtils

data class OverlayConfig(
    val enabled: Boolean = true,
    val title: String = "",
    val subtitle: String = "",
    val showProgress: Boolean = true,
    val showCounter: Boolean = false
)

class OverlayRenderer {
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xd0e8ecf5.toInt()
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    private val rect = RectF()

    fun draw(
        c: Canvas, w: Int, h: Int, t: Double, duration: Double,
        beatIndex: Int, pulse: Double, accent: Int, config: OverlayConfig
    ) {
        if (!config.enabled || w <= 0 || h <= 0) return
        val unit = w / 1080f

        val label = buildString {
            if (config.showCounter && beatIndex >= 0) {
                val section = (beatIndex / 16) + 1
                append(String.format("%02d  ", section))
            }
            append(config.title.trim())
        }.trim()

        if (label.isNotEmpty()) {
            titlePaint.textSize = 46f * unit
            subPaint.textSize = 28f * unit
            val textW = titlePaint.measureText(label)
            val subW = if (config.subtitle.isNotBlank()) subPaint.measureText(config.subtitle) else 0f
            val pillW = (maxOf(textW, subW) + 96f * unit).coerceAtMost(w * 0.86f)
            val pillH = if (config.subtitle.isNotBlank()) 128f * unit else 86f * unit
            val top = h * 0.075f
            val cx = w * 0.5f
            rect.set(cx - pillW * 0.5f, top, cx + pillW * 0.5f, top + pillH)

            bgPaint.color = 0xb810131d.toInt()
            c.drawRoundRect(rect, 44f * unit, 44f * unit, bgPaint)

            strokePaint.strokeWidth = (2.5f + 1.5f * pulse.toFloat()) * unit
            strokePaint.color = ColorUtils.setAlphaComponent(accent, (150 + 90 * pulse).toInt().coerceIn(0, 255))
            c.drawRoundRect(rect, 44f * unit, 44f * unit, strokePaint)

            val titleY = if (config.subtitle.isNotBlank()) top + 56f * unit else top + pillH * 0.5f + 16f * unit
            c.drawText(label, cx, titleY, titlePaint)
            if (config.subtitle.isNotBlank()) {
                c.drawText(config.subtitle, cx, top + 100f * unit, subPaint)
            }
        }

        if (config.showProgress && duration > 0.1) {
            val frac = (t / duration).coerceIn(0.0, 1.0).toFloat()
            val barW = w * 0.72f
            val barH = 8f * unit
            val left = (w - barW) * 0.5f
            val top = h * 0.042f
            bgPaint.color = 0x44ffffff
            rect.set(left, top, left + barW, top + barH)
            c.drawRoundRect(rect, barH, barH, bgPaint)

            bgPaint.color = accent
            rect.set(left, top, left + barW * frac, top + barH)
            c.drawRoundRect(rect, barH, barH, bgPaint)
        }
    }
}
