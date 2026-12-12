package com.pxr.beatball.render3d

import com.pxr.beatball.theme.styles.CameraOptions
import kotlin.math.*

internal object StudioCamera {
    data class V(val x:Double,val y:Double,val z:Double) {
        operator fun plus(b:V)=V(x+b.x,y+b.y,z+b.z)
        operator fun times(s:Double)=V(x*s,y*s,z*s)
        fun dot(b:V)=x*b.x+y*b.y+z*b.z
    }
    data class Pose(val eye:V,val target:V,val up:V,val distance:Double)
    fun pose(options:CameraOptions,x:Double,y:Double,z:Double,distance:Double,aspect:Double,
             extentX:Double,extentY:Double,extentZ:Double):Pose {
        val yaw=options.effectiveYaw*PI/180;val pitch=options.effectivePitch*PI/180
        val roll=options.effectiveRoll*PI/180
        val direction=V(sin(yaw)*cos(pitch),sin(pitch),cos(yaw)*cos(pitch))
        val right=V(cos(yaw),0.0,-sin(yaw))
        val up=V(-sin(yaw)*sin(pitch),cos(pitch),-cos(yaw)*sin(pitch))
        val rolledRight=right*cos(roll)-up*sin(roll)
        val rolledUp=up*cos(roll)+right*sin(roll)
        val tangent=tan(38*PI/360)
        var needed=distance
        if(options.autoFrame) for(dx in doubleArrayOf(-extentX,extentX))
            for(dy in doubleArrayOf(-extentY,extentY)) for(dz in doubleArrayOf(-extentZ,extentZ)) {
                val v=V(dx,dy,dz)
                needed=max(needed,v.dot(direction)+.40+max((abs(v.dot(rolledRight))+.40)/(tangent*aspect.coerceAtLeast(.20)*.86),
                    (abs(v.dot(rolledUp))+.40)/(tangent*.80)))
            }
        val target=V(x,y,z)
        val d=needed.coerceIn(3.0,65.0)
        return Pose(target+direction*d,target,rolledUp,d)
    }
    private operator fun V.minus(b:V)=V(x-b.x,y-b.y,z-b.z)
}
