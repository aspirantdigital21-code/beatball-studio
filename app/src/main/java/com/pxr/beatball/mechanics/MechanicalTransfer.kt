package com.pxr.beatball.mechanics

import com.pxr.beatball.render3d.PadContact
import kotlin.math.*

/** Moving support and marble contact share one transform during the powered transfer.
 * The note marks arrival; release is a continuous position/tangent join to the flight.
 */
internal class MechanicalTransfer(
    val kind:Mechanism,
    private val base:PadContact.Pad,
    private val tilt:Float,
    private val direction:Float,
    private val amount:Float,
    duration:Double
) {
    val fraction=(when(kind) {
        Mechanism.FLIPPER,Mechanism.HINGE,Mechanism.SPRING -> .13
        Mechanism.GATE -> .23
        else -> .20
    }.coerceAtMost(.17/duration)).coerceIn(.08,.24).toFloat()

    private fun carry(v:Float):MechanicalCourse.Pose {
        val q=v.coerceIn(0f,1f)
        var dx=0f;var dy=0f;var angle=0f
        when(kind) {
            Mechanism.HINGE -> angle=-direction*34f*amount*q
            Mechanism.ROTOR -> angle=-direction*58f*amount*q
            // Accelerating spring stroke supplies enough upward release velocity to clear the moving pad.
            Mechanism.SPRING -> dy=.26f*amount*q*q*q
            Mechanism.SHUTTLE -> {dx=direction*.32f*amount*q;dy=.07f*amount*q}
            Mechanism.ELEVATOR -> dy=.40f*amount*q
            Mechanism.PENDULUM -> {angle=-direction*43f*amount*q;dx=direction*.10f*amount*q;dy=.06f*amount*q}
            Mechanism.FLIPPER -> {angle=-direction*48f*amount*q;dy=.13f*amount*q}
            Mechanism.SEESAW -> {angle=-direction*28f*amount*q;dy=.07f*amount*q}
            Mechanism.GATE -> {angle=-direction*55f*amount*q;dx=direction*.12f*amount*q;dy=.08f*amount*q}
            else -> Unit
        }
        // A modest motor lift compensates the vertical drop from rotating about the hinge.
        if(abs(angle)>.001f) {
            val t=tilt*PI.toFloat()/180f
            val a=(tilt+angle)*PI.toFloat()/180f
            dy+=max(0f,(cos(t)-cos(a))*(base.radius+base.bounds.top))+.04f*amount*q
        }
        return MechanicalCourse.Pose(base.centerX+dx,base.centerY+dy,tilt+angle)
    }

    fun support(u:Float):MechanicalCourse.Pose {
        if(u<=fraction) return carry(u/fraction)
        val released=carry(1f)
        val v=((u-fraction)/(1f-fraction)).coerceIn(0f,1f)
        val reset=v*v*(3f-2f*v)
        return MechanicalCourse.Pose(released.x+(base.centerX-released.x)*reset,
            released.y+(base.centerY-released.y)*reset,released.angle+(tilt-released.angle)*reset)
    }
    fun marble(u:Float):PadContact.Point {
        val p=carry(u.coerceIn(0f,fraction)/fraction)
        val a=p.angle*PI.toFloat()/180f
        val r=base.radius+base.bounds.top
        return PadContact.Point(p.x-sin(a)*r,p.y+cos(a)*r,base.anchor.z)
    }
    fun flight(target:PadContact.Pad,u:Float):PadContact.Point {
        if(u<=fraction) return marble(u)
        val a=marble(fraction)
        val prev=marble(fraction-.0005f)
        val remaining=1f-fraction
        // Convert carry derivative to a cubic handle, preserving release tangent.
        val b=PadContact.Point(a.x+(a.x-prev.x)/.0005f*remaining/3f,
            a.y+(a.y-prev.y)/.0005f*remaining/3f,a.z)
        val d=target.anchor
        val handle=(hypot(d.x-a.x,d.y-a.y)*.35f).coerceIn(.25f,1.05f)
        val c=PadContact.Point(d.x+target.nx*handle,d.y+target.ny*handle,d.z)
        val v=((u-fraction)/remaining).coerceIn(0f,1f)
        val w=1f-v
        return PadContact.Point(w*w*w*a.x+3f*w*w*v*b.x+3f*w*v*v*c.x+v*v*v*d.x,
            w*w*w*a.y+3f*w*w*v*b.y+3f*w*v*v*c.y+v*v*v*d.y,
            w*w*w*a.z+3f*w*w*v*b.z+3f*w*v*v*c.z+v*v*v*d.z)
    }
}
