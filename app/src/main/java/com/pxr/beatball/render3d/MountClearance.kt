package com.pxr.beatball.render3d

import com.pxr.beatball.engine.Motion
import com.pxr.beatball.theme.styles.PadShape
import kotlin.math.*

/** Wall hardware proxies in world units. Z is relative to the marble/pad plane. */
internal object MountClearance {
    const val FRONT = 0.96f
    const val ROD_RADIUS = 0.048f
    const val SOCKET_RADIUS = 0.145f
    const val SOCKET_LENGTH = 0.07f
    const val PIN_RADIUS = 0.024f
    const val DEFLECTION_MARGIN = 0.018f

    data class Layout(val spread: Float, val yOffset: Float, val length: Float,
                      val twin: Boolean, val rodRadius: Float = ROD_RADIUS,
                      val socketRadius: Float = SOCKET_RADIUS)
    fun layout(shape: PadShape): Layout = when(shape) {
        PadShape.PIANO_BAR -> Layout(0.22f,-0.05f,FRONT,true)
        PadShape.DRUM_DISC,PadShape.PLATE -> Layout(0f,0f,FRONT-0.18f,false)
        PadShape.NEON_CYLINDER -> Layout(0f,0f,FRONT*0.68f,false,0.065f,0.26f)
        PadShape.BOOMWHACKER,PadShape.TUBE -> Layout(0.20f,-0.12f,FRONT,true)
        PadShape.MECHANICAL -> Layout(0.22f,0f,FRONT-0.12f,true)
        // Thin curved PETAL mesh needs a lower rear rod so its rim clears the landing sphere.
        PadShape.PETAL -> Layout(0f,-0.04f,FRONT-0.12f,false)
        else -> Layout(0f,0f,FRONT-0.12f,false)
    }

    data class Cylinder(val x: Float,val y: Float,val length: Float,val radius: Float,
                        val margin: Float = 0f) {
        /** Distance to finite closed cylinder minus the marble radius. */
        fun clearance(p: PadContact.Point, ballRadius: Float): Float {
            val radial=max(0f,hypot(p.x-x,p.y-y)-radius)
            val z=p.z+FRONT
            val axial=max(0f,max(-z,z-length))
            return hypot(radial,axial)-ballRadius-margin
        }
    }

    fun centers(x: Float,y: Float,tilt: Float,l: Layout): List<PadContact.Point> {
        val rad=tilt*PI.toFloat()/180f
        val dx=cos(rad)*l.spread; val dy=sin(rad)*l.spread
        val a=PadContact.Point(x-dx,y+l.yOffset-dy)
        return if(l.twin) listOf(a,PadContact.Point(x+dx,y+l.yOffset+dy)) else listOf(a)
    }

    fun padHardware(pad: PadContact.Pad, shape: PadShape, tilt: Float): List<Cylinder> {
        val l=layout(shape)
        return centers(pad.centerX,pad.centerY,tilt,l).flatMap { p ->
            listOf(Cylinder(p.x,p.y,l.length,l.rodRadius,DEFLECTION_MARGIN),
                Cylinder(p.x,p.y,SOCKET_LENGTH,l.socketRadius,DEFLECTION_MARGIN))
        }
    }

    fun guidePinLength(motion: Motion): Float =
        when(motion) {
            Motion.CHUTE -> (FRONT-WallMechanics.PIPE_RADIUS-0.025f).coerceAtLeast(0.2f)
            // Reach the rear support rail, not the marble's rolling plane.
            Motion.RAIL -> FRONT-WallMechanics.RAIL_OFFSET-0.015f
            Motion.LADDER -> FRONT-WallMechanics.LADDER_OFFSET+0.015f
            else -> FRONT
        }

    fun guideHardware(guide: WallMechanics.Guide, ballRadius: Float): List<Cylinder> =
        (0 until WallMechanics.SEGMENTS).filter { it%2==1 }.map { i ->
            val p=guide.surface(guide.segmentU(i),ballRadius)
            Cylinder(p.x,p.y,guidePinLength(guide.motion),PIN_RADIUS)
        }

    class Nearby(private val hardware: List<Cylinder>,
                 private val otherGuides: List<WallMechanics.Guide>,private val radius: Float) {
        fun clearance(p: PadContact.Point): Float {
            var d=Float.POSITIVE_INFINITY
            for(c in hardware) d=min(d,c.clearance(p,radius))
            for(g in otherGuides) d=min(d,g.clearance(WallMechanics.Point(p.x,p.y),p.z))
            return d
        }
    }
}
