package com.pxr.beatball.render3d

import kotlin.math.*

/** World axes: X across the wall, Y up (gravity -Y), Z out of the wall. */
internal object WallTrack3D {
    const val DEPTH = .92f
    const val SCALE = .0125f
    const val WIDTH = 1.32f
    const val SHELF_RX = -90f
    fun x(value:Double)=(value*SCALE*WIDTH).toFloat()
    fun y(value:Double, direction:Float)=(-value*SCALE*direction).toFloat()
    fun direction(firstY:Double,lastY:Double)=if(lastY<firstY)-1f else 1f
    fun lift(value:Double)=(value*SCALE*.72f).toFloat()
    fun tilt(incomingX:Float,outgoingX:Float):Float =
        ((outgoingX-incomingX)*9f).coerceIn(-22f,22f)
    fun nx(angle:Float)=-sin(angle*PI/180).toFloat()
    fun ny(angle:Float)=cos(angle*PI/180).toFloat()
    fun offset(radius:Float, upper:Float, recoil:Float)=radius+upper+recoil
    fun railDrop(radius:Float,offset:Float,tubeRadius:Float)=
        sqrt(max(0f,(radius+tubeRadius)*(radius+tubeRadius)-offset*offset))
    fun railNormalX(dx:Float,dy:Float):Float {
        val length=hypot(dx,dy).coerceAtLeast(.0001f)
        return -dy/length * if(dx<0f)-1f else 1f
    }
    fun railNormalY(dx:Float,dy:Float):Float =
        abs(dx)/hypot(dx,dy).coerceAtLeast(.0001f)
}
