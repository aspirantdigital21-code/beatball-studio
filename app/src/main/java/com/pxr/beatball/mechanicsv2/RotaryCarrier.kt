package com.pxr.beatball.mechanicsv2

import kotlin.math.*

/** Motor-driven rotary gripper. The ball is locked to the moving jaws during carry.
 * Entry and release have matching position and velocity, with no airborne spline.
 * A cam synchronizes the jaw gap; motor work is allowed during constrained motion. */
internal class RotaryCarrier private constructor(
    override val start:Double,override val end:Double,val entry:BallState,
    val armRadius:Double,val pivot:V2,private val direction:Double,
    private val theta0:Double,private val sweep:Double,private val exitSpeed:Double,
    val ballRadius:Double,val fullTurn:Boolean=false,val variant:String="ROTARY"
):Travel {
    companion object {
        const val JAW_RADIUS=.035
        const val OPEN_GAP=.20
        const val APPROACH=.18
        fun create(start:Double,end:Double,entry:BallState,ballRadius:Double,exitSpeed:Double=3.2,fullTurn:Boolean=false,variant:String="ROTARY"):RotaryCarrier? {
            val duration=end-start
            val speed=entry.v.length
            if(duration !in (if(fullTurn) .30..1.65 else .30..1.25) || speed !in 2.5..13.0 ||
                abs(entry.v.x)<.7 || entry.v.y>=-.8 || ballRadius !in .10.. .30) return null
            val dir=if(entry.v.x>0) 1.0 else -1.0
            val theta=atan2(entry.v.y,abs(entry.v.x))
            // Swing past the vertical tangent so that exit points to the other side.
            val target=-2.12
            val basic=theta-target
            if(basic !in .55..1.8) return null
            val turn=basic+if(fullTurn) 2*PI else 0.0
            val radius=duration*(speed+exitSpeed)*.5/turn
            if(radius !in (if(fullTurn) .48..1.10 else .65..2.9)) return null
            val pivot=entry.p+V2(dir*radius*sin(theta),-radius*cos(theta))
            return RotaryCarrier(start,end,entry,radius,pivot,dir,theta,turn,exitSpeed,ballRadius,fullTurn,variant)
        }
    }
    private val duration=end-start
    private val initialSpeed=entry.v.length
    private val acceleration=(exitSpeed-initialSpeed)/duration
    private fun poseAt(u:Double):BallState {
        val s=initialSpeed*u+.5*acceleration*u*u
        val a=theta0-s/armRadius
        val speed=initialSpeed+acceleration*u
        return BallState(pivot+V2(-direction*armRadius*sin(a),armRadius*cos(a)),
            V2(direction*cos(a)*speed,sin(a)*speed))
    }
    override fun at(t:Double)=poseAt((t-start).coerceIn(0.0,duration))
    // Swing the empty carrier smoothly into and out of the active arc. Endpoints
    // have zero empty-arm velocity; the contact endpoints retain exact tangent speed.
    fun head(t:Double):V2 {
        if(t in start..end) return at(t).p
        val before=t<start
        val age=if(before) start-t else t-end
        val u=(age/APPROACH).coerceIn(0.0,1.0)
        val distance=(if(before) initialSpeed else exitSpeed)*APPROACH*(u-u*u*.5)
        val angle=if(before) theta0+distance/armRadius else theta0-sweep-distance/armRadius
        return pivot+V2(-direction*armRadius*sin(angle),armRadius*cos(angle))
    }
    fun gap(t:Double):Double {
        val age=when {t<start->start-t;t>end->t-end;else->0.0}
        // Open rapidly when unlatched; contact is maintained throughout the carry.
        return OPEN_GAP*(age/.075).coerceIn(0.0,1.0)
    }
    data class Bar(val a:V2,val b:V2,val z:Double,val radius:Double,val endZ:Double=z)
    fun geometry(t:Double):List<Bar> {
        val p=head(t)
        val jawZ=ballRadius+JAW_RADIUS+gap(t)
        val out=ArrayList<Bar>(7)
        // The fixed pivot and arm sit behind the ball plane. The two opposing
        // depth jaws grip the marble at its equator rather than intersecting it.
        out.add(Bar(pivot,p,-.42,if(fullTurn) .075 else .065))
        if(variant=="PENDULUM") {
            out.add(Bar(pivot+V2(-.16,.12),pivot+V2(.16,.12),-.42,.09))
            out.add(Bar(pivot,p,-.35,.045))
        }
        if(fullTurn) {
            // Behind-plane wheel rim, visibly rotates with the carrying arm.
            val a=atan2(p.y-pivot.y,p.x-pivot.x)
            for(k in 0..11) {
                fun rim(j:Int):V2 {val theta=a+j*PI/6;return pivot+V2(cos(theta),sin(theta))*(armRadius*.72)}
                out.add(Bar(rim(k),rim(k+1),-.42,if(variant=="DRUM") .075 else .035))
            }
        }
        out.add(Bar(pivot+V2(-.12,0.0),pivot+V2(.12,0.0),-.42,.10))
        val half=ballRadius+.075
        for(z in doubleArrayOf(-jawZ,jawZ)) {
            out.add(Bar(p+V2(-half,0.0),p+V2(half,0.0),z,JAW_RADIUS))
            out.add(Bar(p+V2(-half,-.14),p+V2(-half,.14),z,.028))
            out.add(Bar(p+V2(half,-.14),p+V2(half,.14),z,.028))
        }
        // Back plate and a pair of depth-spanning jaws form a visible connected gripper.
        for(side in doubleArrayOf(-1.0,1.0)) {
            val q=p+V2(side*(ballRadius+.075),0.0)
            out.add(Bar(p+V2(0.0,-.03),q,-.42,.028,-jawZ))
            out.add(Bar(q,q,-jawZ,.025,jawZ))
        }
        return out
    }
    fun clearance(p:V2,t:Double):Double {
        var result=Double.POSITIVE_INFINITY
        for(b in geometry(t)) {
            val d=b.b-b.a;val dz=b.endZ-b.z
            val u=(((p-b.a).dot(d)-b.z*dz)/(d.dot(d)+dz*dz).coerceAtLeast(1e-10)).coerceIn(0.0,1.0)
            val xy=(p-(b.a+d*u)).length
            result=min(result,hypot(xy,b.z+dz*u)-ballRadius-b.radius)
        }
        return min(result,hypot((p-pivot).length,.105)-ballRadius-.024)
    }
}
