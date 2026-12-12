package com.pxr.beatball.render3d

import kotlin.math.*

/**
 * Timing-first geometric preflight for experimental wall bounces.
 * Preserve the old layout for guides and where no safe spacing solution exists.
 * This is a necessary kinematic condition, not a proof of a collision-free rebound.
 * PadContact and RealisticMotion still validate the actual trajectory afterwards.
 */
internal object TimingWallLayout {
    private const val MIN_DROP=0.66f
    private const val MAX_DROP=2.50f
    private const val MIN_UP_SPEED=0.35f
    private val MAX_UP_SPEED=sqrt(2f*RealisticMotion.GRAVITY*1.10f)
    data class Result(val layout: WallPathLayout.Layout,val candidates:Int,val feasible:Int,val fallback:Int)
    fun canDepart(drop:Float,dt:Double):Boolean {
        if(!dt.isFinite() || dt<.04) return false
        val t=dt.toFloat()
        val vy=RealisticMotion.GRAVITY*t*.5f-drop/t
        return vy>=MIN_UP_SPEED && vy<=MAX_UP_SPEED
    }
    fun fit(beats:DoubleArray,preferred:WallPathLayout.Layout,isBounce:(Int)->Boolean):Result {
        require(beats.size==preferred.x.size && beats.size==preferred.y.size && beats.size==preferred.tilt.size)
        val x=preferred.x.copyOf();val y=preferred.y.copyOf();val tilt=preferred.tilt.copyOf()
        var candidates=0;var feasible=0
        for(i in 0 until beats.lastIndex) {
            val dt=beats[i+1]-beats[i]
            val targetX=preferred.x[i+1]
            val targetDrop=preferred.y[i]-preferred.y[i+1]
            // Nearest legal horizontal step, including after a previous interval was adjusted.
            fun legalX(target:Float):Float {
                if(abs(target-x[i])>=WallPathLayout.MIN_DX-.00001f) return target
                val left=x[i]-WallPathLayout.MIN_DX
                val right=x[i]+WallPathLayout.MIN_DX
                return when {
                    left < -WallPathLayout.LIMIT -> right
                    right > WallPathLayout.LIMIT -> left
                    abs(target-left)<=abs(target-right) -> left
                    else -> right
                }
            }
            fun minDrop(nx:Float):Float {
                val dx=nx-x[i]
                return max(MIN_DROP,sqrt(max(0f,WallPathLayout.MIN_DISTANCE*WallPathLayout.MIN_DISTANCE-dx*dx))+.02f)
            }
            var nx=legalX(targetX)
            var drop=max(targetDrop,minDrop(nx))
            if(isBounce(i)) {
                candidates++
                val t=dt.toFloat()
                val upper=min(MAX_DROP,RealisticMotion.GRAVITY*t*t*.5f-MIN_UP_SPEED*t-.001f)
                val lower=max(MIN_DROP,RealisticMotion.GRAVITY*t*t*.5f-MAX_UP_SPEED*t+.001f)
                var bestCost=Float.POSITIVE_INFINITY
                // Include the preferred location exactly; otherwise search a fixed deterministic grid.
                fun consider(cx:Float) {
                    if(abs(cx-x[i])<WallPathLayout.MIN_DX-.00001f) return
                    val lo=max(lower,minDrop(cx))
                    if(lo>upper) return
                    val cd=targetDrop.coerceIn(lo,upper)
                    if(!canDepart(cd,dt)) return
                    val cost=2f*abs(cx-targetX)+abs(cd-targetDrop)
                    if(cost<bestCost) { bestCost=cost;nx=cx;drop=cd }
                }
                if(dt>=.04 && dt.isFinite() && lower<=upper) {
                    consider(nx)
                    for(k in 0..80) consider(-WallPathLayout.LIMIT+2f*WallPathLayout.LIMIT*k/80f)
                }
                if(bestCost.isFinite()) feasible++
            }
            x[i+1]=nx
            y[i+1]=y[i]-drop
            tilt[i]=(-(nx-x[i])*9.5f).coerceIn(-22f,22f)
        }
        return Result(WallPathLayout.Layout(x,y,tilt),candidates,feasible,candidates-feasible)
    }
}
