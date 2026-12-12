package com.pxr.beatball.mechanics

import com.pxr.beatball.render3d.PadContact
import com.pxr.beatball.render3d.WallMechanics
import com.pxr.beatball.render3d.MountClearance
import com.pxr.beatball.theme.styles.PadShape
import kotlin.math.*

/**
 * Deterministic experimental choreography, separate from the original wall planner.
 * Beat anchors and timestamps are immutable. Candidate segments and moving pads
 * are admitted only after sampled clearance checks; rejected candidates use legacy motion.
 */
internal class MechanicalCourse private constructor(
    private val beats:DoubleArray,
    private val segments:Array<Segment?>,
    private val pads:Array<MovingPad?>,
    private val spinStarts:FloatArray,
    private val spinDeltas:FloatArray,
    val accepted:Int,
    val attempted:Int
) {
    data class Pose(val x:Float,val y:Float,val angle:Float)
    data class Segment(val kind:Mechanism,val from:PadContact.Point,val to:PadContact.Point,
                       val curve:(Float)->PadContact.Point) {
        fun at(u:Float):PadContact.Point=when {
            u<=0f->from
            u>=1f->to
            else->curve(u)
        }
        val guide get()=kind.guide
        val pipe get()=kind==Mechanism.LOOP || kind==Mechanism.SPIRAL
        val steps get()=if(pipe) 24 else 12
        /** The same centerline used for playback is used to build track geometry. */
        fun trackAt(u:Float,radius:Float):PadContact.Point {
            val p=at(u)
            if(pipe) return p
            val a=at((u-.002f).coerceAtLeast(0f));val b=at((u+.002f).coerceAtMost(1f))
            val dx=b.x-a.x;val dy=b.y-a.y
            val len=hypot(dx,dy).coerceAtLeast(.00001f)
            val side=if(to.x>=from.x) 1f else -1f
            val separation=sqrt(((radius+.020f).pow(2)-WallMechanics.RAIL_OFFSET.pow(2)).coerceAtLeast(.002f))
            return PadContact.Point(p.x+dy/len*side*separation,p.y-dx/len*side*separation,p.z)
        }
    }
    private data class MovingPad(val kind:Mechanism,val base:PadContact.Pad,val tilt:Float,
        val time:Double,val before:Double,val after:Double,val amount:Float,val direction:Float) {
        fun pose(t:Double):Pose {
            val age=t-time
            val span=if(age<0) before else after
            if(span<=0.0) return Pose(base.centerX,base.centerY,tilt)
            val u=(abs(age)/span).coerceIn(0.0,1.0).toFloat()
            // C1 pulse: exactly stationary in contact pose at the beat and at the window edge.
            val e=sin(PI*u).toFloat().pow(2)
            val sign=if(age<0) -1f else 1f
            var a=0f;var x=0f;var y=0f
            when(kind) {
                Mechanism.HINGE -> a=direction*sign*55f*amount*e
                Mechanism.ROTOR -> a=direction*sign*75f*amount*e
                Mechanism.SPRING -> y=-.30f*amount*e
                Mechanism.SHUTTLE -> x=direction*sign*.52f*amount*e
                Mechanism.ELEVATOR -> y=sign*.43f*amount*e
                Mechanism.PENDULUM -> {a=direction*sign*48f*amount*e;x=direction*sign*.18f*amount*e}
                Mechanism.FLIPPER -> a=direction*sign*68f*amount*e
                Mechanism.SEESAW -> a=-direction*sign*40f*amount*e
                Mechanism.GATE -> {a=direction*sign*80f*amount*e;x=direction*sign*.12f*amount*e}
                else -> Unit
            }
            // Pivot stays at the center of the physical wall mounting.
            return Pose(base.centerX+x,base.centerY+y,tilt+a)
        }
    }
    fun segment(index:Int)=segments.getOrNull(index)
    fun pose(index:Int,t:Double)=pads.getOrNull(index)?.pose(t)
    fun spin(index:Int,u:Float):Float {
        if(index<0) return 0f
        if(index>=spinDeltas.size) return spinStarts.lastOrNull() ?: 0f
        return spinStarts[index]+spinDeltas[index]*u.coerceIn(0f,1f)
    }
    companion object {
        private fun blend(a:PadContact.Point,b:PadContact.Point,u:Float)=PadContact.Point(
            a.x+(b.x-a.x)*u,a.y+(b.y-a.y)*u,a.z+(b.z-a.z)*u)
        private fun dist(a:PadContact.Point,b:PadContact.Point)=sqrt((a.x-b.x).pow(2)+(a.y-b.y).pow(2)+(a.z-b.z).pow(2))
        private fun cubic(a:PadContact.Point,b:PadContact.Point,c:PadContact.Point,d:PadContact.Point,u:Float):PadContact.Point {
            val ab=blend(a,b,u);val bc=blend(b,c,u);val cd=blend(c,d,u)
            return blend(blend(ab,bc,u),blend(bc,cd,u),u)
        }
        private fun movingClear(p:PadContact.Point,base:PadContact.Pad,pose:Pose):Float {
            val rad=pose.angle*PI.toFloat()/180f
            val c=cos(rad);val s=sin(rad)
            val dx=p.x-pose.x;val dy=p.y-pose.y
            val ex=max(0f,abs(dx*c+dy*s)-base.bounds.halfX)
            val localY=-dx*s+dy*c
            val ey=max(0f,max(localY-base.bounds.top,-base.bounds.bottom-localY))
            val ez=max(0f,abs(p.z-base.anchor.z)-base.bounds.halfZ)
            return sqrt(ex*ex+ey*ey+ez*ez)-base.radius
        }
        fun build(beats:DoubleArray,anchors:List<PadContact.Point>,basePads:Array<PadContact.Pad?>,
                  tilts:FloatArray,shapes:List<PadShape>,guides:Array<WallMechanics.Guide?>,
                  radius:Float,seed:Long,options:MechanicalOptions,
                  legacy:(Int,Float)->PadContact.Point):MechanicalCourse? {
            val n=beats.size
            if(!options.active || n<2 || anchors.size!=n || basePads.size!=n || shapes.size!=n) return null
            val o=options.normalized()
            val allowed=Mechanism.entries.filter{it in o.mechanisms}
            val segments=arrayOfNulls<Segment>(n-1)
            val moving=arrayOfNulls<MovingPad>(n)
            val hardware=Array(n){i->basePads[i]?.let{MountClearance.padHardware(it,shapes[i],tilts[i])}.orEmpty()}
            val intensity=(.28f+.72f*o.intensity/100f)
            var attempted=0;var accepted=0;var cycle=Math.floorMod(seed,allowed.size.toLong()).toInt()
            fun nearby(i:Int):List<Int> {
                val a=anchors[i];val b=anchors[i+1]
                val minX=min(a.x,b.x)-3.5f;val maxX=max(a.x,b.x)+3.5f
                val minY=min(a.y,b.y)-3.5f;val maxY=max(a.y,b.y)+3.5f
                return anchors.indices.filter{j->anchors[j].x in minX..maxX && anchors[j].y in minY..maxY}
            }
            fun valid(seg:Segment,i:Int,dt:Double,near:List<Int>):Boolean {
                val a=seg.from;val b=seg.to
                var last=seg.at(0f)
                var pathLength=0f
                val speedLimit=max(11f,dist(a,b)/dt.toFloat()*4.2f)
                for(k in 0..128) {
                    val u=k/128f;val p=seg.at(u)
                    if(!p.x.isFinite()||!p.y.isFinite()||!p.z.isFinite()||p.z<-.16f||p.z>1.35f) return false
                    if(k>0) {
                        val d=dist(p,last);pathLength+=d
                        if(d*128f/dt>speedLimit) return false
                        if(seg.guide && k in 2..127 && d<.00025f) return false
                    }
                    last=p
                    for(j in near) {
                        val pad=basePads[j]
                        if(pad!=null && pad.clearance(p)<(if(seg.guide && j!=i && j!=i+1) .12f else -.002f)) return false
                        if(j!=i && j!=i+1 && hardware[j].any{it.clearance(p,radius)<-.003f}) return false
                        val guide=guides.getOrNull(j)
                        if(guide!=null && guide.clearance(WallMechanics.Point(p.x,p.y),p.z)<0f) return false
                        if(seg.guide && j<i && segments.getOrNull(j)?.guide==true) {
                            val other=segments[j] ?: continue
                            for(q in 0..16) if(dist(p,other.at(q/16f))<.60f) return false
                        }
                    }
                }
                return pathLength>=dist(a,b)*.995f
            }
            fun make(i:Int,kind:Mechanism,amp:Float):Segment? {
                val a=anchors[i];val b=anchors[i+1]
                val dx=b.x-a.x;val dy=b.y-a.y;val length=hypot(dx,dy)
                if(length<.2f) return null
                val direction=if(dx>=0) 1f else -1f
                val dt=beats[i+1]-beats[i]
                if(kind.guide) {
                    if(dt<if(kind==Mechanism.LOOP||kind==Mechanism.SPIRAL) .82 else .50) return null
                    if(length<.75f) return null
                    val source=basePads[i] ?: return null
                    val target=basePads[i+1] ?: return null
                    val h=(length*.27f).coerceIn(.28f,.85f)
                    val c1=PadContact.Point(a.x+source.nx*h,a.y+source.ny*h)
                    val c2=PadContact.Point(b.x+target.nx*h,b.y+target.ny*h)
                    return Segment(kind,a,b) { u ->
                        val v=if(kind==Mechanism.CONVEYOR) u+.10f*sin(2f*PI.toFloat()*u)/(2f*PI.toFloat()) else u
                        val q=cubic(a,c1,c2,b,v)
                        val envelope=sin(PI.toFloat()*v).pow(2)
                        when(kind) {
                            Mechanism.CURVED_RAIL -> PadContact.Point(q.x+direction*.24f*amp*envelope,q.y-.10f*amp*envelope)
                            Mechanism.CONVEYOR -> PadContact.Point(q.x,q.y)
                            Mechanism.SPIRAL -> {
                                val angle=2f*PI.toFloat()*v
                                PadContact.Point(q.x+.50f*amp*sin(angle)*envelope,q.y+.40f*amp*cos(angle)*envelope,.60f*envelope)
                            }
                            Mechanism.LOOP -> {
                                val angle=2f*PI.toFloat()*v
                                val r=(length*.26f).coerceIn(.42f,.90f)*amp
                                PadContact.Point(q.x+direction*r*sin(angle)*envelope,q.y+r*(1f-cos(angle)),.80f*envelope)
                            }
                            else -> q
                        }
                    }
                }
                // Powered contacts modify the incoming/outgoing trajectory, not merely the pad animation.
                return Segment(kind,a,b) { u ->
                    val p=legacy(i,u);val e=4f*u*(1f-u)
                    val side=direction*amp
                    when(kind) {
                        Mechanism.SPRING -> PadContact.Point(p.x,p.y+.52f*amp*e,p.z)
                        Mechanism.FLIPPER -> PadContact.Point(p.x+side*.30f*e*(1f-u),p.y+.25f*amp*e,p.z)
                        Mechanism.HINGE -> PadContact.Point(p.x+side*.15f*e,p.y+.12f*amp*e,p.z)
                        Mechanism.ROTOR -> PadContact.Point(p.x+side*.23f*e,p.y+.18f*amp*e,p.z)
                        Mechanism.SHUTTLE -> PadContact.Point(p.x+side*.32f*e,p.y,p.z)
                        Mechanism.ELEVATOR -> PadContact.Point(p.x,p.y+.27f*amp*e,p.z)
                        Mechanism.PENDULUM -> PadContact.Point(p.x+side*.26f*e*(1f-2f*u),p.y+.12f*amp*e,p.z)
                        Mechanism.SEESAW -> PadContact.Point(p.x+side*.14f*e,p.y+.20f*amp*e,p.z)
                        Mechanism.GATE -> PadContact.Point(p.x+side*.16f*e,p.y+.08f*amp*e,p.z)
                        else -> p
                    }
                }
            }
            // Only isolated legacy bounce segments are candidates. Never rewrite an existing pipe/ladder/rail.
            for(i in 0 until n-1) {
                val dt=beats[i+1]-beats[i]
                if(!dt.isFinite() || dt<.16 || basePads[i]==null || basePads[i+1]==null ||
                    guides.getOrNull(i-1)!=null || guides.getOrNull(i)!=null || guides.getOrNull(i+1)!=null) continue
                if(Math.floorMod(i*37+seed.toInt(),100)>=o.density) continue
                val near=nearby(i)
                // Rotate through selected mechanisms; try a reduced amplitude before rejecting.
                val kind=allowed[cycle%allowed.size];cycle++
                attempted++
                for(factor in floatArrayOf(1f,.65f,.38f)) {
                    val seg=make(i,kind,intensity*factor) ?: continue
                    if(!valid(seg,i,dt,near)) continue
                    segments[i]=seg;accepted++;break
                }
            }
            fun sample(i:Int,u:Float)=segments.getOrNull(i)?.at(u) ?: legacy(i,u)
            // Moving pads must clear both actual neighboring trajectories, including the new ones.
            for(i in 0 until n-1) {
                val seg=segments[i] ?: continue
                if(seg.guide) continue
                if(segments.getOrNull(i-1)?.guide==true || moving.getOrNull(i-1)!=null) {segments[i]=null;continue}
                val base=basePads[i] ?: continue
                val before=if(i>0) (beats[i]-beats[i-1]).coerceAtMost(.65) else 0.0
                val after=(beats[i+1]-beats[i]).coerceAtMost(.65)
                if((i>0 && before<.16)||after<.16) {segments[i]=null;continue}
                val direction=if(anchors[i+1].x>=anchors[i].x) 1f else -1f
                for(factor in floatArrayOf(1f,.65f,.35f)) {
                    val pad=MovingPad(seg.kind,base,tilts[i],beats[i],before,after,intensity*factor,direction)
                    var safe=true
                    for(j in max(0,i-1)..i) {
                        val dt=beats[j+1]-beats[j]
                        for(k in 0..96) {
                            val u=k/96f;val time=beats[j]+dt*u
                            if(movingClear(sample(j,u),base,pad.pose(time))<-.002f) {safe=false;break}
                        }
                        if(!safe) break
                    }
                    if(safe) {moving[i]=pad;break}
                }
                if(moving[i]==null) segments[i]=null
            }
            val starts=FloatArray(n);val deltas=FloatArray(n-1)
            for(i in deltas.indices) {
                var previous=sample(i,0f);var length=0f
                for(k in 1..32) {val p=sample(i,k/32f);length+=dist(p,previous);previous=p}
                val sign=if(anchors[i+1].x>=anchors[i].x) -1f else 1f
                deltas[i]=sign*length/radius.coerceAtLeast(.1f)*180f/PI.toFloat()
                starts[i+1]=starts[i]+deltas[i]
            }
            return MechanicalCourse(beats.copyOf(),segments,moving,starts,deltas,segments.count{it!=null},attempted)
        }
    }
}
