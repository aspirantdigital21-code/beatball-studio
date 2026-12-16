package com.pxr.beatball.mechanicsv2

import kotlin.math.*

internal data class V2(val x:Double,val y:Double) {
    operator fun plus(b:V2)=V2(x+b.x,y+b.y)
    operator fun minus(b:V2)=V2(x-b.x,y-b.y)
    operator fun times(k:Double)=V2(x*k,y*k)
    fun dot(b:V2)=x*b.x+y*b.y
    val length get()=hypot(x,y)
    fun unit()=this*(1.0/length.coerceAtLeast(1e-9))
}
internal data class BallState(val p:V2,val v:V2)
internal object PhysicsIntegrator {
    const val G=com.pxr.beatball.engine.PhysicsGravity.COURSE
    fun flight(start:BallState,t:Double)=BallState(
        start.p+start.v*t+V2(0.0,-.5*G*t*t),
        start.v+V2(0.0,-G*t))
}
internal object SurfaceContactSolver {
    data class Impact(val normal:V2,val restitution:Double,val out:V2)
    /** Derive a passive surface from the desired impulse; reject energy-increasing bounces. */
    fun solve(incoming:V2,outgoing:V2):Impact? {
        val n=(outgoing-incoming).unit()
        val approach=incoming.dot(n)
        val departure=outgoing.dot(n)
        if(n.y<.48 || approach>=-.05 || departure<=.05) return null
        val e=-departure/approach
        if(e !in .04.. .94 || outgoing.length>incoming.length+.00001) return null
        return Impact(n,e,reflect(incoming,n,e))
    }
    fun reflect(v:V2,n:V2,e:Double)=v-n*((1+e)*v.dot(n))
}
