package com.pxr.beatball.render

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.pxr.beatball.engine.*
import com.pxr.beatball.render.backgrounds.*
import com.pxr.beatball.theme.*
import com.pxr.beatball.theme.styles.*
import com.pxr.beatball.render3d.BackgroundAppearance
import kotlin.math.*

class Renderer {
    private var theme = ThemeRegistry.default
    private var timeline = Timeline(doubleArrayOf())
    private var camera = CameraController(timeline, theme.camera)
    private val rails = RailRenderer()
    private val builtInBall = BallRenderer(BallStyle(
        BallMaterial.GLASS, BallShape.CIRCLE,
        intArrayOf(0xbbffffff.toInt(), 0x44a8d8ff, 0x226890d8, 0x88b4c4e8.toInt()),
        0xff7ce4ff.toInt(), radius = 16.5f, sizePulse = .02f
    ))
    private val instruments = arrayOf(
        PadRenderer(PadStyle(PadShape.PIANO_BAR, intArrayOf(0xffd6a56e.toInt(), 0xffc28755.toInt(), 0xffe8c28c.toInt()), edge = 0xffffd69c.toInt())),
        PadRenderer(PadStyle(PadShape.PIANO_BAR, intArrayOf(0xff67e8ff.toInt(), 0xffffffff.toInt(), 0xff81a8ff.toInt()), edge = 0xff8cf2ff.toInt())),
        PadRenderer(PadStyle(PadShape.DRUM_DISC, intArrayOf(0xff42e8ff.toInt(), 0xffff5ea8.toInt(), 0xff70ff4d.toInt()), thickness = 10f, edge = 0xff72f6ff.toInt())),
        PadRenderer(PadStyle(PadShape.NEON_CYLINDER, intArrayOf(0xff52ff6e.toInt(), 0xffe048ff.toInt(), 0xffff7838.toInt()), thickness = 18f, edge = 0xffffffff.toInt()))
    )
    private val ball = Timeline.Position()
    private val center = Timeline.Position()
    private var order = BackgroundSequence.order(theme.background)
    private var backgrounds = Array(order.size) { BackgroundRegistry.create(order[it], BackgroundAppearance.themed(order[it],theme)) }
    private var plannedLooks = emptyList<PlannedLook>()
    private var backgroundOverride: BackgroundId? = null
    fun setBackground(id: BackgroundId?) { backgroundOverride = id }
    private var presetSelection = PresetSelection()
    private var catalogBackground: CatalogBackground? = null
    fun setPresetSelection(value: PresetSelection) {
        val next=value.normalized()
        if(next==presetSelection) return
        if(next.padPresetId!=presetSelection.padPresetId) pads=PadRenderer(next.pad?.style(theme.pad) ?: theme.pad)
        if(next.ballPresetId!=presetSelection.ballPresetId) sphere=BallRenderer(next.ball?.style(theme.ball) ?: theme.ball)
        if(next.backgroundPresetId!=presetSelection.backgroundPresetId || next.backgroundLook!=presetSelection.backgroundLook) catalogBackground=next.background?.let { CatalogBackground(it,next.backgroundLook) }
        presetSelection=next
    }
    private var pads = PadRenderer(theme.pad)
    private var trail = TrailRenderer(theme.trail, theme.ball.radius)
    private var particles = ParticleSystem(theme.particle)
    private var sphere = BallRenderer(theme.ball)
    private var shot = ShotMode.THEME
    private var transition = TransitionStyle.CROSSFADE
    private val cameraStyle get() = shot.camera ?: theme.camera
    private val filterPaint = Paint()
    fun setFilter(filter: SceneFilter) { filterPaint.colorFilter = filter.colorFilter() }
    fun setTransition(value: TransitionStyle) { transition = value }
    fun setShot(value: ShotMode) {
        shot = value
        camera = CameraController(timeline, cameraStyle)
    }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val drawOrder = IntArray(30)
    private val opacity = FloatArray(30)
    var zoom = 1f
    var trailLength = 46
    var smoothPlayback = true
    private val overlay = OverlayRenderer()
    var overlayConfig = OverlayConfig()
    var totalDuration = 0.0
    private var vignette: RadialGradient? = null

    fun resize(w: Int, h: Int) {
        if (h > 0 && w > 0) {
            vignette = RadialGradient(
                w / 2f, h / 2f, h * .80f,
                intArrayOf(0, 0, 0x82000000.toInt()),
                floatArrayOf(0f, .42f, 1f),
                Shader.TileMode.CLAMP
            )
        }
    }

    fun setTheme(value: Theme) {
        theme = value
        refreshPlannedLooks()
        camera = CameraController(timeline, cameraStyle)
        order = BackgroundSequence.order(theme.background)
        backgrounds = Array(order.size) { BackgroundRegistry.create(order[it], BackgroundAppearance.themed(order[it],theme)) }
        pads = PadRenderer(presetSelection.pad?.style(theme.pad) ?: theme.pad)
        trail = TrailRenderer(theme.trail, theme.ball.radius)
        particles = ParticleSystem(theme.particle)
        sphere = BallRenderer(presetSelection.ball?.style(theme.ball) ?: theme.ball)
    }

    fun setTimeline(value: Timeline) {
        timeline = value
        refreshPlannedLooks()
        camera = CameraController(value, cameraStyle)
    }

    private fun refreshPlannedLooks() {
        plannedLooks = timeline.score?.plan?.scenes?.map { PlannedLook(it, theme) }.orEmpty()
    }

    fun draw(c: Canvas, w: Int, h: Int, t: Double, started: Boolean, presentationTime: Double = t) {
        val layer = if (filterPaint.colorFilter != null) {
            c.saveLayer(0f, 0f, w.toFloat(), h.toFloat(), filterPaint)
        } else {
            c.save()
        }
        drawScene(c, w, h, t, started, presentationTime)
        c.restoreToCount(layer)
    }

    private fun drawScene(c: Canvas, w: Int, h: Int, t: Double, started: Boolean, presentationTime: Double) {
        if(w<=0 || h<=0) return
        if(timeline.beats.size<2) {
            val id=backgroundOverride ?: theme.background
            c.drawColor(presetSelection.background?.a ?: BackgroundAppearance.of(id).a)
            val scale=w/340f*zoom
            c.save()
            c.scale(scale,scale*.6f)
            val tile=TilesBackground.SIZE
            (catalogBackground ?: backgrounds[order.indexOf(id).coerceAtLeast(0)]).draw(c,0,ceil(w/scale/tile).toInt(),0,ceil(h/(scale*.6f)/tile).toInt())
            c.restore()
            return
        }
        val score = timeline.score
        val bi = timeline.beatIndex(t)
        val section = if (score != null) score.hits[max(0, bi)].section else BackgroundSequence.section(bi)
        val sectionCount = score?.sections ?: max(1, (timeline.beats.size + 15) / 16)
        val look = plannedLooks.getOrNull(section)
        val activeAccent = score?.plan?.scenes?.getOrNull(section)?.palette?.accent ?: theme.accent

        var sectionStartBeat = 0
        if (score != null) {
            var k = max(0, bi)
            while (k > 0 && score.hits[k - 1].section == section) k--
            sectionStartBeat = k
        } else {
            sectionStartBeat = section * BackgroundSequence.SECTION_BEATS
        }
        val sectionAge = if (bi >= 0 && sectionStartBeat in timeline.beats.indices) (t - timeline.beats[sectionStartBeat]).coerceAtLeast(0.0) else 9.0
        val transMix = if (section > 0) (sectionAge / 0.34).coerceIn(0.0, 1.0).toFloat() else 1f
        val smoothMix = transMix * transMix * (3f - 2f * transMix)

        val activeId=BackgroundAppearance.resolve(backgroundOverride,null,theme.background,section)
        c.drawColor(presetSelection.background?.a ?: if(backgroundOverride==null && look!=null) look.sky else BackgroundAppearance.of(activeId).a)
        val since = if (bi >= 0) t - timeline.beats[bi] else 9.0
        val pulse = exp(-since * 7) * timeline.impactAt(bi)
        val compression = timeline.compressionAt(bi, since)
        timeline.ballAt(t, ball)
        camera.at(t, center)

        val zoomSwoop = if (transition == TransitionStyle.ZOOM_SWOOP && transMix < 1f) {
            1f + 0.14f * sin(smoothMix * PI).toFloat()
        } else 1f
        val framing = if (shot == ShotMode.THEME) look?.framing ?: 1f else shot.scale
        val s = (w / 340.0 * zoom * framing * zoomSwoop * (1 + cameraStyle.zoomPunch * pulse)).toFloat()
        val shake = if (started) sin(t * 137) * cameraStyle.shake * pulse else 0.0
        val ox = (w / 2 - center.x * s + shake).toFloat()
        val oy = (h * .49 - center.y * s * .6).toFloat()
        val tile = TilesBackground.SIZE
        val hw = (w / 2 + h * .10) / s + tile
        val hh = (h / 2 + w * .10) / (s * .6) + tile

        c.save()
        c.rotate(center.z.toFloat(), w / 2f, h * .49f)
        c.save()
        c.translate(ox, oy)
        c.scale(s, s * .6f)

        val i0 = floor((center.x - hw) / tile).toInt()
        val i1 = ceil((center.x + hw) / tile).toInt()
        val j0 = floor((center.y - hh) / tile).toInt()
        val j1 = ceil((center.y + hh) / tile).toInt()

        val fixed = backgroundOverride
        val prevBg: Background? = when {
            catalogBackground != null -> null
            fixed != null -> null
            section <= 0 -> null
            look != null -> plannedLooks.getOrNull(section - 1)?.background
            score != null -> backgrounds[Math.floorMod(section - 1, backgrounds.size)]
            else -> backgrounds[BackgroundSequence.index(section - 1, backgrounds.size)]
        }
        val currBg: Background = when {
            catalogBackground != null -> checkNotNull(catalogBackground)
            fixed != null -> backgrounds[order.indexOf(fixed)]
            look != null -> look.background
            score != null -> backgrounds[Math.floorMod(section, backgrounds.size)]
            else -> backgrounds[BackgroundSequence.index(section, backgrounds.size)]
        }

        if (prevBg != null && transMix < 1f && !smoothPlayback) {
            when (transition) {
                TransitionStyle.SLIDE_WIPE -> {
                    prevBg.drawBeat(c, i0, i1, j0, j1, pulse)
                    c.save()
                    val splitX = (center.x - hw) + (2 * hw) * smoothMix
                    c.clipRect((center.x - hw).toFloat(), (center.y - hh).toFloat(), splitX.toFloat(), (center.y + hh).toFloat())
                    currBg.drawBeat(c, i0, i1, j0, j1, pulse)
                    c.restore()
                }
                else -> {
                    prevBg.drawBeat(c, i0, i1, j0, j1, pulse)
                    val layer = c.saveLayerAlpha(i0 * tile, j0 * tile, (i1 + 1) * tile, (j1 + 1) * tile, (255 * smoothMix).toInt())
                    currBg.drawBeat(c, i0, i1, j0, j1, pulse)
                    c.restoreToCount(layer)
                }
            }
        } else {
            currBg.drawBeat(c, i0, i1, j0, j1, pulse)
        }

        val phase = if (bi >= 0 && bi < timeline.beats.lastIndex) {
            ((t - timeline.beats[bi]) / (timeline.beats[bi + 1] - timeline.beats[bi])).coerceIn(0.0, 1.0)
        } else 0.0
        val cursor = max(0, bi) + phase
        val first = max(0, max(bi, 0) - 3)
        val last = min(timeline.beats.lastIndex, max(bi, 0) + 8)
        var n = 0
        for (i in first..last) {
            val pad = timeline.pads[i]
            if (abs(pad.x - center.x) > hw + 80 || abs(pad.y - center.y) > hh + 80) continue
            val rel = i - cursor
            val fade = min(((rel + 3) / 1.6).coerceIn(0.0, 1.0), ((8 - rel) / 2.4).coerceIn(0.0, 1.0)).toFloat()
            if (fade <= .01f) continue
            var j = n
            while (j > 0 && timeline.pads[drawOrder[j - 1]].y > pad.y) {
                drawOrder[j] = drawOrder[j - 1]
                opacity[j] = opacity[j - 1]
                j--
            }
            drawOrder[j] = i
            opacity[j] = fade
            n++
        }
        for (i in first until last) {
            if (timeline.motionAfter(i) != Motion.BOUNCE) {
                rails.draw(c, timeline, i, activeAccent, active = (i == bi))
            }
        }
        for (j in 0 until n) {
            val i = drawOrder[j]
            val instrument = score?.hits?.get(i)?.instrument
            val padRenderer = if (presetSelection.pad != null || instrument == null) pads else instruments[instrument.ordinal]
            val pad = timeline.pads[i]
            padRenderer.draw(c, pad, t - timeline.beats[i], timeline.impactAt(i), opacity[j])
            if (i == bi && compression > 0) {
                p.style = Paint.Style.STROKE
                p.strokeWidth = 1.8f
                p.color = activeAccent
                p.alpha = (165 * compression).toInt()
                c.drawOval(pad.x.toFloat() - 25, pad.y.toFloat() - 14, pad.x.toFloat() + 25, pad.y.toFloat() + 14, p)
                p.style = Paint.Style.FILL
                p.alpha = 255
            }
        }
        c.restore()

        val marble = if(presetSelection.ball != null) sphere else look?.marble ?: if (score == null) sphere else builtInBall
        marble.shadow(c, ball, s, ox, oy)
        if (started) {
            trail.draw(c, timeline, t, ball, s, ox, oy, if (smoothPlayback) min(trailLength, 24) else trailLength)
            if (bi >= 0) particles.draw(c, timeline, t, bi, s, ox, oy, if (smoothPlayback) 28 else 120)
        }
        val spin = (ball.x + ball.y) / 15.0
        marble.draw(c, ball, pulse, s, ox, oy, t, spin, compression)

        c.save()
        c.translate(ox, oy)
        c.scale(s, s * .6f)
        for (i in first until last) {
            if (timeline.motionAfter(i) == Motion.CHUTE) rails.drawPipeOverlay(c, timeline, i)
        }
        c.restore()
        c.restore()

        if (transition == TransitionStyle.FLASH_PULSE && transMix < 1f) {
            val flashAlpha = (sin(smoothMix * PI) * 105).toInt().coerceIn(0, 120)
            p.style = Paint.Style.FILL
            p.color = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(activeAccent, Color.WHITE, .6f), flashAlpha)
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        }

        p.shader = vignette
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        val effectiveTitle = overlayConfig.title
        val dur = if (totalDuration > 0.0) totalDuration else (timeline.beats.lastOrNull() ?: 0.0) + 1.5
        val inst = score?.hits?.getOrNull(max(0, bi))?.instrument
        overlay.draw(
            c, w, h, t, dur, bi, pulse, activeAccent,
            overlayConfig.copy(title = effectiveTitle),
            section = section, sectionCount = sectionCount,
            instrument = inst, sectionAge = sectionAge, presentationTime = presentationTime
        )
    }
}
