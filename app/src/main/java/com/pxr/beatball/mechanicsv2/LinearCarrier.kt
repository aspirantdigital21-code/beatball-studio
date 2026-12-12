package com.pxr.beatball.mechanicsv2

import kotlin.math.*

internal enum class TransferKind { GATE, ELEVATOR, CONVEYOR }

/** A powered linear carriage with explicit brake, transport/hold, and release phases.
 * The marble is constrained by physical jaws, not a free-flight position spline.
 * Each phase is integrated from a continuous velocity law. */
internal class LinearCarrier private constructor(
    override val start:Double,override val end:Double,val entry:BallState,
    val kind:TransferKind,val ballRadius:Double,private val displacement:V2,
    private val outgoing:V2,private val longHold:Boolean=false,val terminal:Boolean=false
):Travel {
    private val duration=end-start
    val brake=if(terminal) min(.18,duration*.60) else if(longHold) min(.18,duration*.24) else duration*.24
    val launch=if(terminal) duration*.10 else if(longHold) min(.17,duration*.23) else duration*.23
    val hold=duration-brake-launch
    val stopped=entry.p+entry.v*(brake*.5)
    val dock=stopped+displacement
    val pivot get()=stopped+V2(if(entry.v.x>=0) -.52 else .52,.32)
    val release get()=dock+outgoing*(launch*.5)
    override fun at(t:Double):BallState {
        val u=(t-start).coerceIn(0.0,duration)
        if(u<=brake) return BallState(entry.p+entry.v*(u-u*u/(2*brake)),entry.v*(1-u/brake))
        if(u<=brake+hold) {
            val q=(u-brake)/hold
            // Cosine velocity ramp provides zero-speed start/stop at the two docks.
            return BallState(stopped+displacement*(.5-.5*cos(PI*q)),displacement*(PI*.5*sin(PI*q)/hold))
        }
        val age=u-brake-hold
        return BallState(dock+outgoing*(age*age/(2*launch)),outgoing*(age/launch))
    }
    fun head(t:Double):V2 {
        if(t in start..end) return at(t).p
        if(terminal && t>end) return release
        val before=t<start
        val age=if(before) start-t else t-end
        val span=.10
        val q=(age/span).coerceIn(0.0,1.0)
        val d=span*(q-q*q*.5)
        return if(before) entry.p-entry.v*d else release+outgoing*d
    }
    fun gap(t:Double):Double {
        if(terminal && t>=start) return 0.0
        val age=when {t<start->start-t;t>end->t-end;else->0.0}
        return .22*(age/.075).coerceIn(0.0,1.0)
    }
    fun geometry(t:Double):List<RotaryCarrier.Bar> {
        val p=head(t);val half=ballRadius+.075
        val jaw=ballRadius+RotaryCarrier.JAW_RADIUS+gap(t)
        val out=ArrayList<RotaryCarrier.Bar>()
        out.add(RotaryCarrier.Bar(pivot,stopped,-.42,.05))
        // The fixed frame is behind the ball plane. Two guide rods visibly constrain
        // the vertical lift or horizontal shuttle; gate stays at its braking dock.
        val axis=when(kind) {
            TransferKind.ELEVATOR -> V2(0.0,1.0)
            TransferKind.CONVEYOR -> V2(if(displacement.x>=0) 1.0 else -1.0,0.0)
            TransferKind.GATE -> V2(0.0,1.0)
        }
        val across=V2(-axis.y,axis.x)
        for(side in doubleArrayOf(-1.0,1.0)) {
            val offset=across*(side*.27)
            out.add(RotaryCarrier.Bar(stopped-axis*.24+offset,dock+axis*.24+offset,-.42,.038))
            val q=p+V2(side*half,0.0)
            out.add(RotaryCarrier.Bar(p,q,-.42,.030,-jaw))
            out.add(RotaryCarrier.Bar(q,q,-jaw,.025,jaw))
            out.add(RotaryCarrier.Bar(q+V2(0.0,-.12),q+V2(0.0,.12),jaw,.030))
        }
        for(z in doubleArrayOf(-jaw,jaw))
            out.add(RotaryCarrier.Bar(p+V2(-half,0.0),p+V2(half,0.0),z,RotaryCarrier.JAW_RADIUS))
        if(kind==TransferKind.CONVEYOR) {
            for(k in 0..3) {
                val q=stopped+displacement*((k+.5)/4)
                out.add(RotaryCarrier.Bar(q-across*.24,q+across*.24,-.40,.028))
            }
        }
        return out
    }
    fun clearance(p:V2,t:Double):Double {
        var result=Double.POSITIVE_INFINITY
        for(b in geometry(t)) {
            val d=b.b-b.a;val dz=b.endZ-b.z
            val u=(((p-b.a).dot(d)-b.z*dz)/(d.dot(d)+dz*dz).coerceAtLeast(1e-10)).coerceIn(0.0,1.0)
            result=min(result,hypot((p-b.a-d*u).length,b.z+dz*u)-ballRadius-b.radius)
        }
        return min(result,hypot((p-pivot).length,.105)-ballRadius-.024)
    }
    companion object {
        fun ending(start:Double,end:Double,entry:BallState,radius:Double):LinearCarrier? {
            if(end-start<.10 || entry.v.length>14.0 || entry.v.y>-.4 || radius !in .10.. .30) return null
            return LinearCarrier(start,end,entry,TransferKind.GATE,radius,V2(0.0,0.0),V2(0.0,0.0),true,true)
        }
        fun create(start:Double,end:Double,entry:BallState,radius:Double,kind:TransferKind,longHold:Boolean=false):LinearCarrier? {
            val dt=end-start
            if(dt !in (if(longHold && kind==TransferKind.GATE) .48..8.0 else .48..1.40) || entry.v.length !in 2.5..12.0 || entry.v.y>-.8 || radius !in .10.. .30) return null
            val dir=if(entry.v.x>=0) -1.0 else 1.0
            val d=when(kind) {
                TransferKind.GATE -> V2(0.0,0.0)
                TransferKind.ELEVATOR -> V2(0.0,.36)
                TransferKind.CONVEYOR -> V2(dir*.75,0.0)
            }
            return LinearCarrier(start,end,entry,kind,radius,d,V2(dir*1.8,-2.8),longHold)
        }
    }
}
