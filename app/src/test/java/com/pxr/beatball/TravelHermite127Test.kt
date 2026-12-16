package com.pxr.beatball

import com.pxr.beatball.mechanicsv2.*
import org.junit.Assert.*
import org.junit.Test

class TravelHermite127Test {
    @Test fun interpolationVelocityIsActualDerivative(){
        val a=BallState(V2(0.0,0.0),V2(2.0,-3.0))
        val b=BallState(V2(1.0,-1.0),V2(3.0,-1.0))
        val dt=.5;val h=1e-5
        for(u in listOf(.1,.5,.9)){
            val q=TravelHermite.state(a,b,dt,u)
            val before=TravelHermite.state(a,b,dt,u-h).p
            val after=TravelHermite.state(a,b,dt,u+h).p
            assertTrue(((after-before)*(1/(2*h*dt))-q.v).length<1e-6)
        }
        assertEquals(a,TravelHermite.state(a,b,dt,0.0))
        assertEquals(b,TravelHermite.state(a,b,dt,1.0))
    }
}
