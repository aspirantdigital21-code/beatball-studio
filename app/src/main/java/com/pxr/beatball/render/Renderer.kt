package com.pxr.beatball.render

import android.graphics.*
import com.pxr.beatball.engine.*
import com.pxr.beatball.render.backgrounds.TilesBackground
import com.pxr.beatball.theme.themes.Diwali
import kotlin.math.*

class Renderer {
    private var timeline = Timeline(doubleArrayOf())
    private var camera = CameraController(timeline)
    private val ball = Timeline.Position(); private val center = Timeline.Position()
    private val tiles = TilesBackground(); private val pads = PadRenderer(); private val trail = TrailRenderer(); private val particles = ParticleSystem(); private val sphere = BallRenderer()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    var zoom = 1f
    var trailLength = 46
    private var vignette: RadialGradient? = null
    fun resize(w: Int,h: Int) { if(h>0) vignette = RadialGradient(w/2f,h/2f,h*.75f,intArrayOf(0,0,0x8c000000.toInt()),floatArrayOf(0f,1f/3,1f),Shader.TileMode.CLAMP) }
    fun setTimeline(value: Timeline) { timeline=value; camera=CameraController(value) }
    fun draw(c: Canvas,w: Int,h: Int,t: Double,started: Boolean) {
        c.drawColor(Diwali.sky)
        if(timeline.beats.size<2 || w==0 || h==0) return
        val bi=timeline.beatIndex(t); val since=if(bi>=0)t-timeline.beats[bi] else 9.0; val pulse=exp(-since*7)*timeline.impactAt(bi)
        timeline.ballAt(t,ball); camera.at(t,center)
        val s=(w/340.0*zoom*(1+.03*pulse)).toFloat()
        val shake=if(started) sin(t*137.0)*4*pulse else 0.0
        val ox=(w/2-center.x*s+shake).toFloat(); val oy=(h*.55-center.y*s*.6).toFloat()
        val hw=(w/2+h*.08)/s+170; val hh=(h/2+w*.08)/(s*.6)+170
        c.save(); c.rotate(center.z.toFloat(),w/2f,h*.55f)
        c.save(); c.translate(ox,oy); c.scale(s,s*.6f)
        tiles.draw(c,floor((center.x-hw)/170).toInt(),ceil((center.x+hw)/170).toInt(),floor((center.y-hh)/170).toInt(),ceil((center.y+hh)/170).toInt())
        val first=max(0,max(bi,0)-6); val last=min(timeline.beats.lastIndex,first+29)
        for(i in first..last){val pad=timeline.pads[i]; if(abs(pad.x-center.x)>hw+80 || abs(pad.y-center.y)>hh+80) continue; pads.draw(c,pad,t-timeline.beats[i])}
        c.restore()
        if(started && bi>=0) particles.draw(c,timeline,t,bi,s,ox,oy)
        sphere.shadow(c,ball,s,ox,oy); trail.draw(c,timeline,t,ball,s,ox,oy,trailLength); sphere.draw(c,ball,pulse,s,ox,oy)
        c.restore()
        p.shader=vignette; c.drawRect(0f,0f,w.toFloat(),h.toFloat(),p); p.shader=null
    }
}
