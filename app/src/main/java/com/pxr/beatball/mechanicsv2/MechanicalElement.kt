package com.pxr.beatball.mechanicsv2

import kotlin.math.*

internal enum class ElementKind { ANGLED_PAD, HINGE_PAD, CURVED_RAIL }
internal data class ContactPad(val time:Double,val anchor:V2,val normal:V2,val radius:Double,
    val kind:ElementKind,val beat:Int,val hingeAmplitude:Double=0.0) {
    companion object {const val HALF_WIDTH=.348;const val HALF_HEIGHT=.0902}
    val center get()=anchor-normal*(radius+HALF_HEIGHT)
    val angle get()=atan2(-normal.x,normal.y)
    fun angleAt(t:Double):Double {
        val u=((t-time)/.28).coerceIn(0.0,1.0)
        return angle+hingeAmplitude*sin(PI*u).pow(2)
    }
    fun clearance(p:V2,t:Double):Double {
        val a=angleAt(t);val d=p-center
        val ex=max(0.0,abs(d.dot(V2(cos(a),sin(a))))-HALF_WIDTH)
        val ey=max(0.0,abs(d.dot(V2(-sin(a),cos(a))))-HALF_HEIGHT)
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
