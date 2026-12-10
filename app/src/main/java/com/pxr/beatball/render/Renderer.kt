package com.pxr.beatball.render

import android.graphics.*
import com.pxr.beatball.engine.*
import com.pxr.beatball.render.backgrounds.*
import com.pxr.beatball.theme.*
import com.pxr.beatball.theme.styles.*
import kotlin.math.*

class Renderer {
    private var theme=ThemeRegistry.default
    private var timeline=Timeline(doubleArrayOf())
    private var camera=CameraController(timeline,theme.camera)
    private val rails = RailRenderer()
    private val builtInBall = BallRenderer(BallStyle(
        BallMaterial.GLOSSY, BallShape.CIRCLE,
        intArrayOf(0xfffcffff.toInt(), 0xff8eb4bd.toInt(), 0xff24383d.toInt()),
        0xffa8e3e8.toInt(), radius = 15f, sizePulse = 0f
    ))
    private val instruments = arrayOf(
        PadRenderer(PadStyle(PadShape.MECHANICAL, intArrayOf(0xffaa6544.toInt(), 0xffd19a63.toInt()), edge = 0xffebbd84.toInt())),
        PadRenderer(PadStyle(PadShape.MECHANICAL, intArrayOf(0xff95a5b5.toInt(), 0xff607286.toInt()), edge = 0xffd0e0ed.toInt())),
        PadRenderer(PadStyle(PadShape.HEXAGON, intArrayOf(0xff6ca998.toInt(), 0xff78bdce.toInt()), thickness = 10f, edge = 0xffc5fcf2.toInt())),
        PadRenderer(PadStyle(PadShape.TUBE, intArrayOf(0xff70558b.toInt(), 0xffa36b55.toInt()), thickness = 18f, edge = 0xffe5a7bd.toInt()))
    )
    private val ball=Timeline.Position();private val center=Timeline.Position()
    private var order=BackgroundSequence.order(theme.background)
    private var backgrounds=Array(order.size){BackgroundRegistry.create(order[it],theme)}
    private var plannedLooks = emptyList<PlannedLook>()
    private var backgroundOverride:BackgroundId?=null
    fun setBackground(id:BackgroundId?){backgroundOverride=id}
    private var pads=PadRenderer(theme.pad);private var trail=TrailRenderer(theme.trail,theme.ball.radius)
    private var particles=ParticleSystem(theme.particle);private var sphere=BallRenderer(theme.ball)
    private var shot = ShotMode.THEME
    private val cameraStyle get() = shot.camera ?: theme.camera
    private val filterPaint = Paint()
    fun setFilter(filter: SceneFilter) { filterPaint.colorFilter = filter.colorFilter() }
    fun setShot(value: ShotMode) {
        shot = value
        camera = CameraController(timeline, cameraStyle)
    }
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val drawOrder=IntArray(30)
    private val opacity=FloatArray(30)
    var zoom=1f
    var trailLength=46
    var smoothPlayback = true
    private val overlay = OverlayRenderer()
    var overlayConfig = OverlayConfig()
    var totalDuration = 0.0
    private var vignette:RadialGradient?=null
    fun resize(w:Int,h:Int){if(h>0&&w>0)vignette=RadialGradient(w/2f,h/2f,h*.78f,intArrayOf(0,0,0xa5000000.toInt()),floatArrayOf(0f,.35f,1f),Shader.TileMode.CLAMP)}
    fun setTheme(value:Theme){
        theme=value;refreshPlannedLooks();camera=CameraController(timeline,cameraStyle)
        order=BackgroundSequence.order(theme.background)
        backgrounds=Array(order.size){BackgroundRegistry.create(order[it],theme)}
        pads=PadRenderer(theme.pad);trail=TrailRenderer(theme.trail,theme.ball.radius)
        particles=ParticleSystem(theme.particle);sphere=BallRenderer(theme.ball)
    }
    fun setTimeline(value:Timeline){
        timeline=value
        refreshPlannedLooks()
        camera=CameraController(value,cameraStyle)
    }
    private fun refreshPlannedLooks() {
        plannedLooks = timeline.score?.plan?.scenes?.map { PlannedLook(it, theme) }.orEmpty()
    }
    fun draw(c:Canvas,w:Int,h:Int,t:Double,started:Boolean){
        val layer = if (filterPaint.colorFilter != null) {
            c.saveLayer(0f, 0f, w.toFloat(), h.toFloat(), filterPaint)
        } else {
            c.save()
        }
        drawScene(c, w, h, t, started)
        c.restoreToCount(layer)
    }

    private fun drawScene(c: Canvas, w: Int, h: Int, t: Double, started: Boolean) {
        if(timeline.beats.size<2||w==0||h==0) {
            c.drawColor(theme.sky)
            return
        }
        val score = timeline.score
        val bi = timeline.beatIndex(t)
        val section = score?.hits?.get(max(0, bi))?.section ?: 0
        val look = plannedLooks.getOrNull(section)
        c.drawColor(if (backgroundOverride == null) look?.sky ?: theme.sky else theme.sky)
        val since=if(bi>=0)t-timeline.beats[bi] else 9.0
        val pulse=exp(-since*7)*timeline.impactAt(bi)
        val compression = timeline.compressionAt(bi, since)
        timeline.ballAt(t,ball);camera.at(t,center)
        val framing = if (shot == ShotMode.THEME) look?.framing ?: 1f else shot.scale
        val s=(w/340.0*zoom*framing*(1+cameraStyle.zoomPunch*pulse)).toFloat()
        val shake=if(started)sin(t*137)*cameraStyle.shake*pulse else 0.0
        val ox=(w/2-center.x*s+shake).toFloat();val oy=(h*.49-center.y*s*.6).toFloat()
        val tile=TilesBackground.SIZE
        val hw=(w/2+h*.10)/s+tile;val hh=(h/2+w*.10)/(s*.6)+tile
        c.save();c.rotate(center.z.toFloat(),w/2f,h*.49f)
        c.save();c.translate(ox,oy);c.scale(s,s*.6f)
        val i0=floor((center.x-hw)/tile).toInt();val i1=ceil((center.x+hw)/tile).toInt()
        val j0=floor((center.y-hh)/tile).toInt();val j1=ceil((center.y+hh)/tile).toInt()
        val fixed=backgroundOverride
        if(fixed!=null)backgrounds[order.indexOf(fixed)].draw(c,i0,i1,j0,j1)
        else if (look != null) look.background.draw(c,i0,i1,j0,j1)
        else if (score != null) {
            backgrounds[section % backgrounds.size].draw(c,i0,i1,j0,j1)
        } else {
            val section=BackgroundSequence.section(bi)
            val index=BackgroundSequence.index(section,backgrounds.size)
            // Crossfade for 280 ms on a section boundary, based only on audio time.
            val boundary=section*BackgroundSequence.SECTION_BEATS
            val mix=if(section>0) ((t-timeline.beats[boundary])/.28).coerceIn(0.0,1.0).toFloat() else 1f
            if (smoothPlayback) {
                val selected = if (mix < .5f) BackgroundSequence.index(section - 1, backgrounds.size) else index
                backgrounds[selected].draw(c,i0,i1,j0,j1)
            } else if(mix<1f){
                backgrounds[BackgroundSequence.index(section-1,backgrounds.size)].draw(c,i0,i1,j0,j1)
                val layer=c.saveLayerAlpha(i0*tile,j0*tile,(i1+1)*tile,(j1+1)*tile,(255*mix*mix*(3-2*mix)).toInt())
                backgrounds[index].draw(c,i0,i1,j0,j1);c.restoreToCount(layer)
            }else backgrounds[index].draw(c,i0,i1,j0,j1)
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
        for (j in 0 until n) {
            val i = drawOrder[j]
            rails.draw(c, timeline, i, theme.accent, opacity[j], active = (i == bi))
        }
        for (j in 0 until n) {
            val i = drawOrder[j]
            pads.draw(c, timeline.pads[i], t - timeline.beats[i], timeline.impactAt(i), opacity[j])
        }
        for (i in first until last) {
            if (timeline.motionAfter(i) != Motion.BOUNCE) rails.draw(c, timeline, i)
        }
        for (j in 0 until n) {
            val i = drawOrder[j]
            val instrument = score?.hits?.get(i)?.instrument
            val padRenderer = if (instrument == null) pads else instruments[instrument.ordinal]
            val pad = timeline.pads[i]
            padRenderer.draw(c, pad, t - timeline.beats[i], timeline.impactAt(i), opacity[j])
            if (i == bi && compression > 0) {
                p.style = Paint.Style.STROKE
                p.strokeWidth = 1.7f
                p.color = 0xffe0ffff.toInt()
                p.alpha = (155 * compression).toInt()
                c.drawOval(pad.x.toFloat() - 24, pad.y.toFloat() - 13,
                    pad.x.toFloat() + 24, pad.y.toFloat() + 13, p)
                p.style = Paint.Style.FILL
                p.alpha = 255
            }
        }
        c.restore()
        val marble = look?.marble ?: if (score == null) sphere else builtInBall
        marble.shadow(c, ball, s, ox, oy)
        if (started) {
            trail.draw(c,timeline,t,ball,s,ox,oy,if (smoothPlayback) min(trailLength, 24) else trailLength)
            if (bi >= 0) particles.draw(c,timeline,t,bi,s,ox,oy,if (smoothPlayback) 28 else 120)
        }
        val spin = if (score != null) (ball.x + ball.y) / 15 else null
        marble.draw(c, ball, pulse, s, ox, oy, t, spin, compression)
        c.restore()
        p.shader=vignette;c.drawRect(0f,0f,w.toFloat(),h.toFloat(),p);p.shader=null
        val effectiveTitle = overlayConfig.title.ifBlank { score?.plan?.title.orEmpty() }
        val activeAccent = score?.plan?.scenes?.getOrNull(section)?.palette?.accent ?: theme.accent
        val dur = if (totalDuration > 0.0) totalDuration else (timeline.beats.lastOrNull() ?: 0.0) + 1.5
        overlay.draw(c, w, h, t, dur, bi, pulse, activeAccent, overlayConfig.copy(title = effectiveTitle))
    }
}
