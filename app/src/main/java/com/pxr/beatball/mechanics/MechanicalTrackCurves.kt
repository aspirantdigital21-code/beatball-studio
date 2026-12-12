package com.pxr.beatball.mechanics

import com.pxr.beatball.render3d.PadContact
import kotlin.math.*

/** True full-turn guide centerline with tangent-matched entry and exit.
 * Depth separates the beginning and end of the turn on the wall.
 */
internal object MechanicalTrackCurves {
    private fun cubic(a:PadContact.Point,b:PadContact.Point,c:PadContact.Point,d:PadContact.Point,u:Float):PadContact.Point {
        val v=1f-u
        return PadContact.Point(v*v*v*a.x+3f*v*v*u*b.x+3f*v*u*u*c.x+u*u*u*d.x,
            v*v*v*a.y+3f*v*v*u*b.y+3f*v*u*u*c.y+u*u*u*d.y,
            v*v*v*a.z+3f*v*v*u*b.z+3f*v*u*u*c.z+u*u*u*d.z)
    }
    fun turn(kind:Mechanism,source:PadContact.Pad,target:PadContact.Pad,amount:Float):(Float)->PadContact.Point {
        val a=source.anchor;val b=target.anchor
        val length=hypot(b.x-a.x,b.y-a.y)
        val direction=if(b.x>=a.x) 1f else -1f
        val r=(length*.30f).coerceIn(.55f,.88f)*(.75f+.25f*amount)
        val rEnd=if(kind==Mechanism.SPIRAL) r*.65f else r
        val cx=(a.x+b.x)*.5f;val cy=(a.y+b.y)*.5f+r
        val entry=.23f;val span=.54f;val finish=entry+span
        fun loop(v:Float):PadContact.Point {
            val q=v.coerceIn(0f,1f)
            val radius=r+(rEnd-r)*q
            val angle=q*2f*PI.toFloat()
            return PadContact.Point(cx+direction*radius*sin(angle),cy-radius*cos(angle),.12f+.68f*q)
        }
        val start=loop(0f);val end=loop(1f)
        val nearStart=loop(.0005f);val nearEnd=loop(.9995f)
        val e=entry/(span*3f*.0005f)
        val x=(1f-finish)/(span*3f*.0005f)
        val c0=PadContact.Point(a.x+source.nx*.48f,a.y+source.ny*.48f,a.z)
        val c1=PadContact.Point(start.x-(nearStart.x-start.x)*e,start.y-(nearStart.y-start.y)*e,start.z-(nearStart.z-start.z)*e)
        val c2=PadContact.Point(end.x+(end.x-nearEnd.x)*x,end.y+(end.y-nearEnd.y)*x,end.z+(end.z-nearEnd.z)*x)
        val c3=PadContact.Point(b.x+target.nx*.48f,b.y+target.ny*.48f,b.z)
        return { u ->
            when {
                u<=entry -> cubic(a,c0,c1,start,(u/entry).coerceIn(0f,1f))
                u<finish -> loop((u-entry)/span)
                else -> cubic(end,c2,c3,b,((u-finish)/(1f-finish)).coerceIn(0f,1f))
            }
        }
    }
}
