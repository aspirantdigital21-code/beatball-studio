package com.pxr.beatball.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.Choreographer
import android.view.Surface
import android.view.SurfaceView
import android.view.View
import android.widget.FrameLayout
import com.google.android.filament.android.UiHelper
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.render.backgrounds.BackgroundSequence
import com.pxr.beatball.render3d.FilamentStage
import com.pxr.beatball.theme.BackgroundId
import com.pxr.beatball.theme.Theme
import com.pxr.beatball.theme.ThemeRegistry
import com.pxr.beatball.theme.styles.PresetSelection
import com.pxr.beatball.theme.styles.StudioOptions
import kotlin.math.exp
import kotlin.math.max

/**
 * Full-screen 3D BeatBall Viewport powered by Google Filament PBR on a zero-latency SurfaceView.
 * Predicts 1 VSync (~16ms) ahead during live playback so visual impacts land dead-on with audio beats.
 */
class BeatView(
    context: Context,
    private val time: () -> Double,
    private val playing: () -> Boolean,
    private val started: () -> Boolean
) : FrameLayout(context) {

    private var stage: FilamentStage? = null
    var onCourseStateChanged:(()->Unit)?=null
    private var uiHelper: UiHelper? = null
    private var surfaceView: SurfaceView? = null
    private var fallback2d: FallbackCanvasView? = null
    private val hudView = HudOverlayView(context)

    private var currentTheme: Theme = ThemeRegistry.default
    private var currentStudio = StudioOptions()
    fun physicsV2Status():String=stage?.physicsV2Status() ?: "Physics V2 requires the 3D renderer"
    fun physicsV2Ready():Boolean=!currentStudio.physicsV2.enabled || stage?.physicsV2Ready()==true
    fun setStudioOptions(value:StudioOptions) {
        currentStudio=value
        stage?.setStudioOptions(value)
        requestRender()
    }
    private var currentPresets = PresetSelection()
    fun setPresetSelection(value: PresetSelection) {
        val next=value.normalized()
        if(next==currentPresets) { requestRender();return }
        currentPresets=next
        stage?.setPresetSelection(next)
        fallback2d?.renderer?.setPresetSelection(next)
        requestRender()
    }
    private var currentBackground: BackgroundId? = null
    var propDirection: com.pxr.beatball.engine.PropDirection?=null
        private set
    fun applyPropDirection(direction: com.pxr.beatball.engine.PropDirection?): Boolean {
        val active=stage ?: return false
        active.propDirection=direction
        propDirection=direction
        requestRender()
        return true
    }
    var aiBackgroundPath: String? = null
        private set
    fun applyAiBackground(path: String?): Boolean {
        val active=stage ?: return false
        if(!active.setAiBackground(path)) return false
        aiBackgroundPath=path
        requestRender()
        return true
    }
    private var currentShot = ShotMode.THEME
    private var currentFilter = SceneFilter.ORIGINAL
    private var currentTransition = TransitionStyle.CROSSFADE
    private var currentSmooth = false
    private var currentTimeline: Timeline = Timeline(doubleArrayOf())
    private var intro = 0.0
    private var attached = false
    private var lastHudNs = 0L
    private val previewStats=com.pxr.beatball.render3d.PreviewStats()
    private var framePending=false
    private var requestedRevision=1L
    private var presentedRevision=0L
    private var pausedSettleFrames=0
    private var surfaceReady=false
    private var lastSceneTime: Double?=null
    private fun scheduleFrame() {
        if(attached && stage!=null && !framePending) {
            framePending=true
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }

    var planarCourse: Boolean = false
        set(value) { field = value; if(value && realisticMode) realisticMode=false; stage?.setPlanarCourse(value); requestRender() }
    var realisticMode: Boolean = false
        set(value) { field = value; if(value && planarCourse) planarCourse=false; stage?.setRealisticMode(value); requestRender() }
    val supportsRealisticMode: Boolean get() = stage != null

    var offset = 0.0; set(value) { field = value; fallback2d?.invalidate(); requestRender() }
    var onZoomGesture:((Float)->Unit)?=null
    private val zoomDetector=android.view.ScaleGestureDetector(context,object:android.view.ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(detector:android.view.ScaleGestureDetector):Boolean {
            if(!currentStudio.physicsV2.enabled) return false
            onZoomGesture?.invoke((zoom*detector.scaleFactor).coerceIn(.5f,3f))
            return true
        }
    })
    override fun dispatchTouchEvent(event:android.view.MotionEvent):Boolean {
        if(currentStudio.physicsV2.enabled) {
            zoomDetector.onTouchEvent(event)
            if(event.pointerCount>1 || zoomDetector.isInProgress) return true
        }
        return super.dispatchTouchEvent(event)
    }
    var zoom = 1f; set(value) { field = value; stage?.zoom = value; fallback2d?.renderer?.zoom = value; requestRender() }
    var trailLength = 46; set(value) { field = value; stage?.trailLength = value; fallback2d?.renderer?.trailLength = value; requestRender() }
    var overlayConfig = OverlayConfig(); set(value) { field = value; fallback2d?.renderer?.overlayConfig = value; hudView.invalidate(); requestRender() }
    var totalDuration = 0.0; set(value) { field = value; stage?.totalDuration = value; fallback2d?.renderer?.totalDuration = value; requestRender() }

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            framePending=false
            if (!attached) return
            val s=stage
            val helper=uiHelper
            val isPlaying=playing()
            if(s!=null && helper!=null && helper.isReadyToRender && surfaceReady) {
                val revision=requestedRevision
                val began=System.nanoTime()
                val hasStarted=started()
                // The audio clock is the master. HUD and 3D use the same submitted timestamp.
                // One display interval is a presentation estimate, separate from the user's sync offset.
                val refresh=display?.refreshRate?.takeIf{it.isFinite() && it>=30f} ?: 60f
                val lead=if(isPlaying) (1.0/refresh).coerceIn(.008,.025) else 0.0
                val t=if(hasStarted) com.pxr.beatball.audio.AudioTiming.sceneTime(time()+offset+lead,totalDuration) else intro
                val accepted=s.renderFrame(t,hasStarted,frameTimeNanos,isPlaying)
                if(isPlaying) previewStats.record(frameTimeNanos,System.nanoTime()-began,accepted)?.let {
                    android.util.Log.i("BeatBallPerf",it)
                } else previewStats.reset()
                if(accepted) {
                    lastSceneTime=t
                    presentedRevision=revision
                    if(!isPlaying && pausedSettleFrames>0) pausedSettleFrames--
                    if(!isPlaying || frameTimeNanos-lastHudNs>=50_000_000L) {
                        lastHudNs=frameTimeNanos;hudView.invalidate()
                    }
                }
            }
            if(surfaceReady && helper?.isReadyToRender==true && (isPlaying || presentedRevision!=requestedRevision || pausedSettleFrames>0)) scheduleFrame()
        }
    }

    init {
        val createdStage = runCatching { FilamentStage(context,asyncPlanning=true) }
            .onFailure { android.util.Log.e("BeatBallRender","3D initialization failed; using 2D fallback",it) }
            .getOrNull()
        if (createdStage != null) {
            stage = createdStage
            createdStage.onCourseStateChanged={requestRender();onCourseStateChanged?.invoke()}
            val sv = SurfaceView(context)
            surfaceView = sv
            addView(sv, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

            val helper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
            helper.renderCallback = object : UiHelper.RendererCallback {
                override fun onNativeWindowChanged(surface: Surface) {
                    createdStage.attachSurface(surface)
                    surfaceReady=true
                    if (sv.width > 0 && sv.height > 0) createdStage.resize(sv.width, sv.height)
                    requestRender()
                }
                override fun onDetachedFromSurface() {
                    surfaceReady=false
                    createdStage.detachSurface()
                }
                override fun onResized(width: Int, height: Int) {
                    createdStage.resize(width, height)
                    requestRender()
                }
            }
            uiHelper = helper
            helper.attachTo(sv)
        } else {
            android.widget.Toast.makeText(context,"3D renderer unavailable; using 2D preview",android.widget.Toast.LENGTH_LONG).show()
            val fb = FallbackCanvasView(context)
            fallback2d = fb
            addView(fb, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }

        addView(hudView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun setSmoothPlayback(enabled: Boolean) {
        currentSmooth = enabled
        stage?.smoothPlayback = enabled
        fallback2d?.renderer?.smoothPlayback = enabled
        requestRender()
    }

    fun setFilter(filter: SceneFilter) {
        currentFilter = filter
        stage?.setFilter(filter)
        fallback2d?.renderer?.setFilter(filter)
        requestRender()
    }

    fun setShot(shot: ShotMode) {
        currentShot = shot
        stage?.setShot(shot)
        fallback2d?.renderer?.setShot(shot)
        requestRender()
    }

    fun setTransition(transition: TransitionStyle) {
        currentTransition = transition
        stage?.setTransition(transition)
        fallback2d?.renderer?.setTransition(transition)
        requestRender()
    }

    fun applyBackgroundSelection(id:BackgroundId?,value:PresetSelection) {
        currentBackground=id
        aiBackgroundPath=null
        currentPresets=value.normalized()
        stage?.setBackground(id)
        stage?.setPresetSelection(currentPresets)
        fallback2d?.renderer?.setBackground(id)
        fallback2d?.renderer?.setPresetSelection(currentPresets)
        requestRender()
    }

    fun setBackground(id: BackgroundId?) {
        currentBackground = id
        aiBackgroundPath = null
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
        lastSceneTime=null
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
        requestedRevision++
        pausedSettleFrames=2
        scheduleFrame()
    }

    fun captureFrame(): Bitmap? {
        if (width <= 0 || height <= 0 || !physicsV2Ready()) return null
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val active=started()
        val captureTime=lastSceneTime ?: if(active)com.pxr.beatball.audio.AudioTiming.sceneTime(time()+offset,totalDuration) else intro
        val fb = fallback2d
        if (fb != null) {
            fb.renderer.draw(Canvas(bitmap),width,height,captureTime,active, if(active) time() else 0.0)
            return bitmap
        }
        var owned:FilamentStage?=null
        val headless = runCatching {
            FilamentStage(context,width,height).also{owned=it}.apply {
                setTheme(currentTheme)
                setPresetSelection(currentPresets)
                setStudioOptions(currentStudio)
                setPlanarCourse(this@BeatView.planarCourse)
                setRealisticMode(this@BeatView.realisticMode)
                setBackground(currentBackground)
                propDirection=this@BeatView.propDirection
                if(!setAiBackground(this@BeatView.aiBackgroundPath)) error("AI background unavailable")
                setShot(currentShot)
                setFilter(currentFilter)
                setTransition(currentTransition)
                smoothPlayback = currentSmooth
                setTimeline(currentTimeline)
                zoom = this@BeatView.zoom
                trailLength = this@BeatView.trailLength
                totalDuration = this@BeatView.totalDuration
                check(physicsV2Ready()){physicsV2Status()}
            }
        }.onFailure{owned?.let{runCatching{it.destroy()}}}.getOrNull()
        if (headless != null) {
            try {
                headless.renderToBitmap(captureTime,active,bitmap,System.nanoTime())
                hudView.drawAt(Canvas(bitmap),captureTime, if(active) time() else 0.0)
                return bitmap
            } catch(e:Exception){bitmap.recycle();android.util.Log.e("BeatBallCapture","Capture failed",e);return null}
            finally {headless.destroy()}
        }
        bitmap.recycle()
        return null
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        attached = true
        requestRender()
    }

    override fun onDetachedFromWindow() {
        attached = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        framePending=false
        previewStats.reset()
        uiHelper?.detach()
        stage?.destroy()
        stage = null
        super.onDetachedFromWindow()
    }

    private inner class HudOverlayView(context: Context) : View(context) {
        private val overlay = OverlayRenderer()
        override fun onDraw(canvas: Canvas) {
            if(fallback2d!=null)return
            val t=lastSceneTime ?: if(started())com.pxr.beatball.audio.AudioTiming.sceneTime(time()+offset,totalDuration) else intro
            drawAt(canvas,t, if(started()) time() else 0.0)
        }
        fun drawAt(canvas:Canvas,t:Double,presentationTime:Double){
            val timeline=currentTimeline
            if(timeline.beats.size<2 || width<=0 || height<=0)return
            val score = timeline.score
            val bi = timeline.beatIndex(t)
            val section = if (score != null) score.hits[max(0, bi)].section else BackgroundSequence.section(bi)
            val sectionCount = score?.sections ?: max(1, (timeline.beats.size + 15) / 16)
            val since = if (bi >= 0) t - timeline.beats[bi] else 9.0
            val pulse = exp(-since * 7.0) * timeline.impactAt(bi)
            val activeAccent = score?.plan?.scenes?.getOrNull(section)?.palette?.accent ?: currentTheme.accent
            val effectiveTitle = overlayConfig.title
            val dur = if (totalDuration > 0.0) totalDuration else (timeline.beats.lastOrNull() ?: 0.0) + 1.5
            val startBeat = if (score != null) {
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
                instrument = inst, sectionAge = sectionAge, presentationTime = presentationTime
            )
        }
    }

    private inner class FallbackCanvasView(context: Context) : View(context) {
        val renderer = Renderer()
        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) { renderer.resize(w, h) }
        override fun onDraw(canvas: Canvas) {
            val active = started()
            val mediaTime = if (active) time() else 0.0
            renderer.draw(canvas, width, height, if (active) mediaTime + offset else intro, active, mediaTime)
            if (playing()) postInvalidateOnAnimation()
        }
    }
}
