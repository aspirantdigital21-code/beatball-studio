package com.pxr.beatball.mechanicsv2

import kotlin.math.*

/** A motor acts on the ball only at a real contact. The same surface motion drives
 * collision geometry and rendering; all subsequent airborne movement remains ballistic. */
internal object PoweredContact {
    const val WINDOW=.15
    const val ARM=.27
    data class Result(val normal:V2,val restitution:Double,val velocity:V2)
    fun solve(incoming:V2,target:V2,motorSpeed:Double):Result? {
        val n=(target-incoming).unit()
        val speedIn=incoming.dot(n)-motorSpeed
        val speedOut=target.dot(n)-motorSpeed
        if(n.y<.55 || speedIn>=-.15 || speedOut<=.08) return null
        val e=-speedOut/speedIn
        if(e !in .06.. .90 || target.length>incoming.length+2.5) return null
        val surface=n*motorSpeed
        val out=SurfaceContactSolver.reflect(incoming-surface,n,e)+surface
        return Result(n,e,out)
    }
    /** Compact C1 stroke, zero displacement but nonzero velocity at impact. */
    fun stroke(age:Double,speed:Double):Double {
        if(abs(age)>=WINDOW) return 0.0
        val q=age/WINDOW
        return speed*age*(1-q*q).pow(2)
    }
    fun rotate(v:V2,a:Double)=V2(v.x*cos(a)-v.y*sin(a),v.x*sin(a)+v.y*cos(a))
}
