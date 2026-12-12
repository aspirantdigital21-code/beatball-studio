package com.pxr.beatball.mechanicsv2

import kotlin.math.*

internal enum class ElementKind { ANGLED_PAD, HINGE_PAD, CURVED_RAIL, SPRING, FLIPPER, SEESAW }
internal data class ContactPad(val time:Double,val anchor:V2,val normal:V2,val radius:Double,
    val kind:ElementKind,val beat:Int,val hingeAmplitude:Double=0.0,val motorSpeed:Double=0.0,val sizeScale:Double=1.0) {
    companion object {const val HALF_WIDTH=.348;const val HALF_HEIGHT=.0902}
    private val tangent get()=V2(normal.y,-normal.x)
    val center get()=anchor-normal*(radius+HALF_HEIGHT*sizeScale)
    val pivot get()=when(kind) {
        ElementKind.FLIPPER -> center-tangent*PoweredContact.ARM
        ElementKind.SEESAW -> center+tangent*PoweredContact.ARM
        ElementKind.SPRING -> center-normal*.40
        else -> center
    }
    private fun flipperAngle(t:Double):Double {
        val age=t-time
        val u=((age-.08)/.30).coerceIn(0.0,1.0)
        val sign=if(kind==ElementKind.SEESAW) -1.0 else 1.0
        return sign*(PoweredContact.stroke(age,motorSpeed)/PoweredContact.ARM+.40*sin(PI*u).pow(2))
    }
    fun centerAt(t:Double):V2=when(kind) {
        ElementKind.SPRING -> center+normal*PoweredContact.stroke(t-time,motorSpeed)
        ElementKind.FLIPPER, ElementKind.SEESAW -> pivot+PoweredContact.rotate(center-pivot,flipperAngle(t))
        else -> center
    }
    val angle get()=atan2(-normal.x,normal.y)
    fun angleAt(t:Double):Double {
        if(kind==ElementKind.FLIPPER || kind==ElementKind.SEESAW) return angle+flipperAngle(t)
        val u=((t-time)/.28).coerceIn(0.0,1.0)
        return angle+hingeAmplitude*sin(PI*u).pow(2)
    }
    fun clearance(p:V2,t:Double):Double {
        val a=angleAt(t);val d=p-centerAt(t)
        val ex=max(0.0,abs(d.dot(V2(cos(a),sin(a))))-HALF_WIDTH*sizeScale)
        val ey=max(0.0,abs(d.dot(V2(-sin(a),cos(a))))-HALF_HEIGHT*sizeScale)
        return hypot(ex,ey)-radius
    }
}
internal interface Travel {
    val start:Double
    val end:Double
    fun at(t:Double):BallState
}
internal data class GravityFlight(override val start:Double,override val end:Double,val launch:BallState):Travel {
    override fun at(t:Double)=PhysicsIntegrator.flight(launch,(t-start).coerceIn(0.0,end-start))
}
