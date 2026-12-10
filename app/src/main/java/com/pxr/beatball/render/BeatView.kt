package com.pxr.beatball.render

import android.content.Context
import android.graphics.Canvas
import android.view.View
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.theme.BackgroundId
import com.pxr.beatball.theme.Theme

class BeatView(
    context: Context,
    private val time: () -> Double,
    private val playing: () -> Boolean,
    private val started: () -> Boolean
) : View(context) {
    private val renderer = Renderer()
    private var intro = 0.0
    var offset = 0.0; set(value) { field = value; invalidate() }
    var zoom = 1f; set(value) { field = value; renderer.zoom = value; invalidate() }
    var trailLength = 46; set(value) { field = value; renderer.trailLength = value; invalidate() }
    var overlayConfig = OverlayConfig(); set(value) { field = value; renderer.overlayConfig = value; invalidate() }
    var totalDuration = 0.0; set(value) { field = value; renderer.totalDuration = value; invalidate() }
    fun setBackground(id: BackgroundId?) { renderer.setBackground(id); invalidate() }
    fun setTheme(theme: Theme) { renderer.setTheme(theme); invalidate() }
    fun setTimeline(t: Timeline) { intro = (t.beats.firstOrNull() ?: 0.0) - .9; renderer.setTimeline(t); invalidate() }
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) { renderer.resize(w, h) }
    override fun onDraw(canvas: Canvas) {
        renderer.draw(canvas, width, height, if (started()) time() + offset else intro, started())
        if (playing()) postInvalidateOnAnimation()
    }
}
