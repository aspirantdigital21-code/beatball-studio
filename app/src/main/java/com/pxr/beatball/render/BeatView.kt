package com.pxr.beatball.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import com.google.android.filament.android.UiHelper
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.render.backgrounds.BackgroundSequence
import com.pxr.beatball.render3d.FilamentStage
import com.pxr.beatball.theme.BackgroundId
import com.pxr.beatball.theme.Theme
import com.pxr.beatball.theme.ThemeRegistry
import kotlin.math.exp
import kotlin.math.max

/**
 * Full-screen 3D BeatBall Viewport powered by Google Filament PBR + crisp 2D Shorts HUD overlay.
 * Automatically falls back to 2D Canvas Renderer only if OpenGL ES 3.0 / Filament fails to init.
 */
class BeatView(
    context: Context,
    private val time: () -> Double,
    private val playing: () -> Boolean,
    private val started: () -> Boolean
) : FrameLayout(context) {

    private var stage: FilamentStage? = null
    private var uiHelper: UiHelper? = null
    private var textureView: TextureView? = null
    private var fallback2d: FallbackCanvasView? = null
    private val hudView: HudOverlayView

    private var currentTheme: Theme = ThemeRegistry.default
    private var currentTimeline: Timeline = Timeline(doubleArrayOf())
    private var intro = 0.0
    private var attached = false

    var offset = 0.0; set(value) { field = value; fallback2d?.invalidate(); requestRender() }
    var zoom = 1f; set(value) { field = value; stage?.zoom = value; fallback2d?.renderer?.zoom = value; requestRender() }
    var trailLength = 46; set(value) { field = value; stage?.trailLength = value; fallback2d?.renderer?.trailLength = value; requestRender() }
    var overlayConfig = OverlayConfig(); set(value) { field = value; fallback2d?.renderer?.overlayConfig = value; hudView.invalidate(); requestRender() }
    var totalDuration = 0.0; set(value) { field = value; stage?.totalDuration = value; fallback2d?.renderer?.totalDuration = value; requestRender() }

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!attached) return
            val s = stage
            val helper = uiHelper
            if (s != null && helper != null && helper.isReadyToRender) {
                val t = if (started()) time() + offset else intro
                s.renderFrame(t, started(), frameTimeNanos)
                hudView.invalidate()
            }
            if (playing()) {
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
    }

    init {
        val createdStage = runCatching { FilamentStage(context) }.getOrNull()
        if (createdStage != null) {
            stage = createdStage
            val tv = TextureView(context).apply { isOpaque = true }
            textureView = tv
            addView(tv, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

            val helper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
            helper.renderCallback = object : UiHelper.RendererCallback {
                override fun onNativeWindowChanged(surface: Surface) {
                    createdStage.attachSurface(surface)
                    if (tv.width > 0 && tv.height > 0) createdStage.resize(tv.width, tv.height)
                    requestRender()
                }
                override fun onDetachedFromSurface() {
                    createdStage.detachSurface()
                }
                override fun onResized(width: Int, height: Int) {
                    createdStage.resize(width, height)
                    requestRender()
                }
            }
            helper.attachTo(tv)
            uiHelper = helper
        } else {
            val fb = FallbackCanvasView(context)
            fallback2d = fb
            addView(fb, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }

        hudView = HudOverlayView(context)
        addView(hudView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun setSmoothPlayback(enabled: Boolean) {
        stage?.smoothPlayback = enabled
        fallback2d?.renderer?.smoothPlayback = enabled
        requestRender()
    }

    fun setFilter(filter: SceneFilter) {
        stage?.setFilter(filter)
        fallback2d?.renderer?.setFilter(filter)
        requestRender()
    }

    fun setShot(shot: ShotMode) {
        stage?.setShot(shot)
        fallback2d?.renderer?.setShot(shot)
        requestRender()
    }

    fun setTransition(transition: TransitionStyle) {
        stage?.setTransition(transition)
        fallback2d?.renderer?.setTransition(transition)
        requestRender()
    }

    fun setBackground(id: BackgroundId?) {
        stage?.setBackground(id)
        fallback2d?.renderer?.setBackground(id)
        requestRender()
    }

    fun setTheme(theme: Theme) {
        currentTheme = theme
        stage?.setTheme(theme)
        fallback2d?.renderer?.setTheme(theme)
        requestRender()
    }

    fun setTimeline(t: Timeline) {
        currentTimeline = t
        intro = (t.beats.firstOrNull() ?: 0.0) - .9
        stage?.setTimeline(t)
        fallback2d?.renderer?.setTimeline(t)
        requestRender()
    }

    override fun invalidate() {
        super.invalidate()
        requestRender()
    }

    private fun requestRender() {
        fallback2d?.invalidate()
        hudView.invalidate()
        if (attached && stage != null) {
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }

    fun captureFrame(): Bitmap? {
        if (width <= 0 || height <= 0) return null
        val tv = textureView
        if (tv != null) {
            val bmp = tv.bitmap ?: return null
            val c = Canvas(bmp)
            hudView.draw(c)
            return bmp
        }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        fallback2d?.renderer?.draw(Canvas(bitmap), width, height, if (started()) time() + offset else intro, started())
        return bitmap
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        attached = true
        requestRender()
    }

    override fun onDetachedFromWindow() {
        attached = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        uiHelper?.detach()
        stage?.destroy()
        stage = null
        super.onDetachedFromWindow()
    }

    private inner class HudOverlayView(context: Context) : View(context) {
        private val overlay = OverlayRenderer()
        override fun onDraw(canvas: Canvas) {
            if (fallback2d != null) return
            val timeline = currentTimeline
            if (timeline.beats.size < 2 || width <= 0 || height <= 0) return
            val t = if (started()) time() + offset else intro
            val score = timeline.score
            val bi = timeline.beatIndex(t)
            val section = if (score != null) score.hits[max(0, bi)].section else BackgroundSequence.section(bi)
            val sectionCount = score?.sections ?: max(1, (timeline.beats.size + 15) / 16)
            val since = if (bi >= 0) t - timeline.beats[bi] else 9.0
            val pulse = exp(-since * 7.0) * timeline.impactAt(bi)
            val activeAccent = score?.plan?.scenes?.getOrNull(section)?.palette?.accent ?: currentTheme.accent
            val effectiveTitle = overlayConfig.title.ifBlank { score?.plan?.title.orEmpty() }
            val dur = if (totalDuration > 0.0) totalDuration else (timeline.beats.lastOrNull() ?: 0.0) + 1.5
            var startBeat = if (score != null) {
                var k = max(0, bi)
                while (k > 0 && score.hits[k - 1].section == section) k--
                k
            } else section * BackgroundSequence.SECTION_BEATS
            val sectionAge = if (bi >= 0 && startBeat in timeline.beats.indices) (t - timeline.beats[startBeat]).coerceAtLeast(0.0) else 9.0
            val inst = score?.hits?.getOrNull(max(0, bi))?.instrument
            overlay.draw(
                canvas, width, height, t, dur, bi, pulse, activeAccent,
                overlayConfig.copy(title = effectiveTitle),
                section = section, sectionCount = sectionCount,
                instrument = inst, sectionAge = sectionAge
            )
        }
    }

    private inner class FallbackCanvasView(context: Context) : View(context) {
        val renderer = Renderer()
        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) { renderer.resize(w, h) }
        override fun onDraw(canvas: Canvas) {
            renderer.draw(canvas, width, height, if (started()) time() + offset else intro, started())
            if (playing()) postInvalidateOnAnimation()
        }
    }
}
