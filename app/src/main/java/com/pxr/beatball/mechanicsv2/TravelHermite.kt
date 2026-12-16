package com.pxr.beatball.mechanicsv2

/** Interpolate integrated nodes with their actual derivatives. The returned
 * velocity is the derivative of the rendered position, including at joints. */
internal object TravelHermite {
    data class Sample(val position:Double,val velocity:Double)
    fun sample(a:Double,b:Double,va:Double,vb:Double,dt:Double,u:Double):Sample {
        require(dt>0)
        val q=u.coerceIn(0.0,1.0)
        val q2=q*q;val q3=q2*q
        val p=a*(2*q3-3*q2+1)+b*(-2*q3+3*q2)+dt*(va*(q3-2*q2+q)+vb*(q3-q2))
        val v=(a*(6*q2-6*q)+b*(-6*q2+6*q))/dt+va*(3*q2-4*q+1)+vb*(3*q2-2*q)
        return Sample(p,v)
    }
    fun state(a:BallState,b:BallState,dt:Double,u:Double):BallState {
        val x=sample(a.p.x,b.p.x,a.v.x,b.v.x,dt,u)
        val y=sample(a.p.y,b.p.y,a.v.y,b.v.y,dt,u)
        return BallState(V2(x.position,y.position),V2(x.velocity,y.velocity))
    }
}
