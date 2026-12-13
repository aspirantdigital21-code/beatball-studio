package com.pxr.beatball.mechanicsv2

import kotlin.math.*
import com.pxr.beatball.mechanicsv2.PlanarPhysicsCourse.Mode
import com.pxr.beatball.mechanicsv2.PlanarPhysicsCourse.Point
import com.pxr.beatball.mechanicsv2.PlanarPhysicsCourse.Transfer

/** Stable floor-space hardware IDs. Z is relative to the common contact
 * surface; all support heads use the same pose function as the marble. */
internal object PlanarHardware {
    data class Piece(val id:String,val a:Point,val b:Point,val radius:Double,val metal:Boolean=false)
    fun pieces(tr:Transfer,index:Int,t:Double,r:Double,adaptive:Boolean=false):List<Piece> {
        val a=tr.a;val b=tr.b;val d=tr.length
        val ux=(b.x-a.x)/d;val uy=(b.y-a.y)/d
        val vx=-uy;val vy=ux
        val mx=(a.x+b.x)*.5;val my=(a.y+b.y)*.5
        val out=ArrayList<Piece>()
        fun rod(id:String,p:Point,q:Point,width:Double=.035,metal:Boolean=false) {
            out.add(Piece("floor:$index:$id",p,q,width,metal))
        }
        fun point(x:Double,y:Double,z:Double)=Point(x,y,z)
        fun offset(p:Point,x:Double,y:Double,z:Double)=Point(p.x+ux*x+vx*y,p.y+uy*x+vy*y,p.z+z)
        val start=point(a.x,a.y,0.0);val end=point(b.x,b.y,0.0)
        val head=tr.center(t)
        // Smoothly dock/retract below the fixed pad outside the active span.
        val outside=max(0.0,max(tr.launch-t,t-tr.b.time))
        val u=(outside/.14).coerceIn(0.0,1.0)
        val dock=head.copy(z=head.z-.15*u*u*(3-2*u))
        val baseZ=-.24
        if(tr.mode==Mode.CURVED_ROLL){
            val rr=.035;val side=r*.66
            val z=r-sqrt((r+rr)*(r+rr)-side*side)
            fun wire(q:Double,sign:Int):Point {
                val p=tr.curveAt(q)
                val before=tr.curveAt((q-.001).coerceAtLeast(0.0))
                val after=tr.curveAt((q+.001).coerceAtMost(1.0))
                val dx=after.x-before.x;val dy=after.y-before.y
                val len=hypot(dx,dy).coerceAtLeast(1e-9)
                return Point(p.x-dy/len*side*sign,p.y+dx/len*side*sign,z)
            }
            val segments=if(adaptive) ceil(tr.length*10).toInt().coerceIn(10,24) else 24
            for(sign in listOf(-1,1))for(k in 0 until segments){
                val p=wire(k.toDouble()/segments,sign);val q=wire((k+1.0)/segments,sign)
                if(adaptive){
                    val dx=q.x-p.x;val dy=q.y-p.y;val len=hypot(dx,dy).coerceAtLeast(1e-9)
                    val overlap=.008
                    rod("curve:$sign:$k",p.copy(x=p.x-dx/len*overlap,y=p.y-dy/len*overlap),q.copy(x=q.x+dx/len*overlap,y=q.y+dy/len*overlap),rr)
                } else rod("curve:$sign:$k",p,q,rr)
                if(k%8==0)rod("curve:$sign:foot:$k",p.copy(z=baseZ),p,.024,true)
            }
            return out
        }
        if(tr.mode==Mode.ROLL){
            val rr=.035;val side=r*.66
            val z=r-sqrt((r+rr)*(r+rr)-side*side)
            for(s in listOf(-1,1)){
                val pa=offset(start,0.0,side*s,z);val pb=offset(end,0.0,side*s,z)
                rod("rail:$s",pa,pb,rr)
                for(k in 1..2){
                    val p=point(pa.x+(pb.x-pa.x)*k/3,pa.y+(pb.y-pa.y)*k/3,z)
                    rod("rail:$s:foot:$k",p.copy(z=baseZ),p,.024,true)
                }
            }
            return out
        }
        if(tr.mode==Mode.HOLD_HOP){
            // Gate retains the resting sphere, then withdraws before launch.
            val fade=when {
                t<a.time -> ((a.time-t)/.12).coerceIn(0.0,1.0)
                else -> ((t-(tr.launch-.12))/.12).coerceIn(0.0,1.0)
            }
            val gap=r+.045+.24*fade
            for(s in listOf(-1,1)){
                val pivot=offset(start,0.0,s*(r+.30),baseZ)
                val p=offset(start,0.0,s*gap,r*.55)
                rod("gate:$s:post",pivot,pivot.copy(z=r*.55),.035,true)
                rod("gate:$s:jaw",offset(p,-.11,0.0,0.0),offset(p,.11,0.0,0.0),.025)
                rod("gate:$s:link",pivot.copy(z=p.z),p,.025)
            }
            return out
        }
        if(!tr.powered)return out
        // Horizontal circular cup: top of cylinder exactly touches ball's
        // underside. No bar is allowed to pass through the sphere.
        rod("cup",dock.copy(z=dock.z-.10),dock.copy(z=dock.z-.005),r*.92,true)
        val under=dock.copy(z=dock.z-.13)
        for(s in listOf(-1,1)){
            val side=s*(r+.045)
            val p=offset(dock,0.0,side,r*.65)
            rod("cup:$s:post",p.copy(z=dock.z-.08),p,.023)
            rod("cup:$s:rim",offset(p,-.10,0.0,0.0),offset(p,.10,0.0,0.0),.023)
        }
        when(tr.mode){
            Mode.HINGE,Mode.ROTARY,Mode.WHEEL -> {
                val pivot=if(tr.mode==Mode.HINGE)
                    point(mx-vx*d*cos(PI/6),my-vy*d*cos(PI/6),-.13)
                    else point(mx,my,-.13)
                rod("pivot",pivot.copy(z=baseZ),pivot,.105,true)
                rod("arm",pivot,under,.055,true)
                if(tr.mode==Mode.WHEEL){
                    val rad=d*.5
                    for(k in 0 until 20){
                        fun rim(i:Int):Point {val theta=i*2*PI/20;return point(mx+rad*cos(theta),my+rad*sin(theta),-.19)}
                        rod("rim:$k",rim(k),rim(k+1),.026)
                    }
                }
                if(tr.mode==Mode.ROTARY){
                    val rad=d*.5
                    for(k in 0 until 12){
                        fun rim(i:Int):Point {val theta=i*PI/12;return point(mx-ux*rad*cos(theta),my-uy*rad*cos(theta),rad*sin(theta)-.20)}
                        rod("arc:$k",rim(k),rim(k+1),.026)
                    }
                }
            }
            Mode.ELEVATOR -> {
                // Raised linear shuttle with two supporting guide tracks and
                // a telescoping lift column under the platform.
                for(s in listOf(-1,1)){
                    val pa=offset(start,0.0,s*.26,baseZ)
                    val pb=offset(end,0.0,s*.26,baseZ)
                    rod("guide:$s",pa,pb,.045,true)
                }
                rod("lift",under.copy(z=baseZ),under,.065,true)
                rod("lift:foot",offset(under,0.0,-.26,baseZ-under.z),
                    offset(under,0.0,.26,baseZ-under.z),.04,true)
            }
            Mode.CONVEYOR -> {
                for(s in listOf(-1,1)){
                    rod("belt:$s",offset(start,0.0,s*.24,-.15),offset(end,0.0,s*.24,-.15),.045,true)
                }
                val n=ceil(d/.20).toInt().coerceIn(3,12)
                for(k in 0..n){
                    val f=k.toDouble()/n
                    val p=point(a.x+(b.x-a.x)*f,a.y+(b.y-a.y)*f,-.13)
                    rod("roller:$k",offset(p,0.0,-.23,0.0),offset(p,0.0,.23,0.0),.043)
                }
                rod("shuttle",under.copy(z=-.20),under,.055,true)
            }
            else->Unit
        }
        return out
    }
    /** Build static rail meshes once. Moving machines are sampled only
     * while visible, and parked geometry is reused outside active time. */
    class Cache(private val course:PlanarPhysicsCourse) {
        private data class Entry(val index:Int,val tr:Transfer,val parkedBefore:List<Piece>,val parkedAfter:List<Piece>,val static:Boolean)
        private val entries=course.transfers.mapIndexed{i,tr->
            if(Thread.currentThread().isInterrupted)throw java.util.concurrent.CancellationException()
            val fixed=tr.mode==Mode.ROLL || tr.mode==Mode.CURVED_ROLL || tr.mode==Mode.HOP
            val before=pieces(tr,i,tr.a.time-1,course.radius,course.adaptive)
            Entry(i,tr,before,if(fixed)before else pieces(tr,i,tr.b.time+1,course.radius,course.adaptive),fixed)
        }
        fun visible(t:Double,cx:Double,cy:Double,distance:Double):List<Piece> {
            val rx=max(5.5,distance*.65+2);val ry=max(7.0,distance*.75+2)
            val result=ArrayList<Piece>()
            for(e in entries){
                val tr=e.tr
                if(abs((tr.a.x+tr.b.x)*.5-cx)>rx+tr.length ||
                    abs((tr.a.y+tr.b.y)*.5-cy)>ry+tr.length)continue
                result.addAll(when{
                    e.static || t<tr.a.time-.3->e.parkedBefore
                    t>tr.b.time+.3->e.parkedAfter
                    else->pieces(tr,e.index,t,course.radius,course.adaptive)
                })
            }
            return result
        }
    }
    fun visible(course:PlanarPhysicsCourse,t:Double,cx:Double,cy:Double,distance:Double):List<Piece> {
        val rx=max(7.0,distance*.7+3);val ry=max(9.0,distance*.8+3)
        return course.transfers.flatMapIndexed { i,tr ->
            if(abs((tr.a.x+tr.b.x)*.5-cx)>rx+tr.length ||
                abs((tr.a.y+tr.b.y)*.5-cy)>ry+tr.length) emptyList()
            else pieces(tr,i,t,course.radius)
        }
    }
}
