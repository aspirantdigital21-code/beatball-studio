package com.pxr.beatball.render3d

import com.pxr.beatball.engine.Timeline
import kotlin.math.*

/** A compact wall route sampled against the original audio clock, never a frame timer. */
internal class WallMotion3D(private val timeline:Timeline) {
    companion object {
        const val CRUISE = 2.40
        const val MAX_SPEED = 4.4
    }
    private val beats=timeline.beats
    val xs=DoubleArray(beats.size)
    val ys=DoubleArray(beats.size)
    private val arcs=DoubleArray(beats.size)
    private val bends=DoubleArray(beats.size)
    private val clearance=DoubleArray(beats.size){1.5}
    val radiusLimit:Float
    init {
        for(i in 0 until beats.lastIndex){
            val dt=beats[i+1]-beats[i]
            val a=timeline.pads[i];val b=timeline.pads[i+1]
            val rawX=b.x-a.x;val rawY=b.y-a.y
            val rawLength=hypot(rawX,rawY).coerceAtLeast(1e-9)
            // Keep the original path's left/right intent, but avoid near-vertical
            // leaps through a shelf. A short note never gets a fixed minimum stride.
            val side=if(abs(rawX)<rawLength*.12)if(i%2==0)1.0 else -1.0 else sign(rawX)
            val rail=timeline.hasRailAfter(i)
            val dropRatio=(abs(rawY)/rawLength*.48+.08).coerceIn(.22,.56)
            val distance=min(rawLength*WallTrack3D.SCALE,CRUISE*dt)
            val dy=distance*dropRatio
            xs[i+1]=xs[i]+side*sqrt(max(0.0,distance*distance-dy*dy))
            ys[i+1]=ys[i]-dy
            // The derivative at takeoff is upward even on descending anchors.
            // Height scales with drop and interval, not the old minimum 48 units.
            arcs[i]=if(rail)0.0 else dy*.28+min(.025,dt*.06)
            bends[i]=if(rail)min(distance*.08,.08)*if(i%2==0)1 else -1 else 0.0
        }
        // Find nearest relevant key, including nonconsecutive neighbors. Monotone Y
        // permits an early exit after the vertical gap exceeds the best distance.
        for(i in xs.indices){
            for(j in i+1 until xs.size){
                val dy=ys[i]-ys[j]
                if(dy>1.5)break
                val d=hypot(xs[i]-xs[j],dy)
                clearance[i]=min(clearance[i],d);clearance[j]=min(clearance[j],d)
            }
        }
        radiusLimit=( (clearance.minOrNull()?:1.0)*.38 ).coerceIn(.035,.19).toFloat()
    }
    fun scaleAt(i:Int):Float=(clearance[i]/1.30).coerceIn(.08,1.0).toFloat()
    fun angleAt(i:Int):Float {
        val incoming=xs[i]-xs[max(0,i-1)]
        val outgoing=xs[min(xs.lastIndex,i+1)]-xs[i]
        return WallTrack3D.tilt(incoming.toFloat(),outgoing.toFloat())
    }
    fun at(time:Double,out:Timeline.Position,includeArc:Boolean=true):Timeline.Position {
        if(beats.isEmpty()){out.x=0.0;out.y=0.0;out.z=WallTrack3D.DEPTH.toDouble();return out}
        val i=timeline.beatIndex(time)
        if(i<0){
            val u=((time-beats[0]+.9)/.9).coerceIn(0.0,1.0)
            out.x=xs[0];out.y=ys[0]+if(includeArc).48*(1-u)*(1-u) else 0.0
        }else if(i==beats.lastIndex){
            out.x=xs[i];out.y=ys[i]
        }else{
            val u=((time-beats[i])/(beats[i+1]-beats[i])).coerceIn(0.0,1.0)
            val curve=4*u*(1-u)
            out.x=xs[i]+(xs[i+1]-xs[i])*u+if(includeArc)bends[i]*curve else 0.0
            out.y=ys[i]+(ys[i+1]-ys[i])*u+if(includeArc)arcs[i]*curve else 0.0
        }
        out.z=WallTrack3D.DEPTH.toDouble()
        return out
    }
    /** Smooth spatial framing independent of jumps; fixed window is deterministic on seeks/export. */
    fun cameraAt(time:Double,out:Timeline.Position,scratch:Timeline.Position){
        var x=0.0;var y=0.0;var weight=0.0
        for(k in -4..4){
            val w=(5-abs(k)).toDouble()
            at(time+.10+k*.10,scratch,false)
            x+=scratch.x*w;y+=scratch.y*w;weight+=w
        }
        out.x=x/weight;out.y=y/weight;out.z=WallTrack3D.DEPTH.toDouble()
    }
}
