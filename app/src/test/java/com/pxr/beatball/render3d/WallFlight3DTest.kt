package com.pxr.beatball.render3d

import com.pxr.beatball.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class WallFlight3DTest {
    @Test fun preservesAllAnchorsAndBeatTimes(){
        for(mode in PathStyle.values()){
            val times=DoubleArray(50)
            for(i in 1 until times.size)times[i]=times[i-1]+doubleArrayOf(.12,.20,.31,.50,.80)[i%5]
            val t=Timeline(times,mode)
            val original=t.pads.copyOf()
            val p=Timeline.Position()
            for(i in times.indices){
                WallFlight3D.at(t,times[i],p)
                assertEquals(original[i].x,p.x,1e-8)
                assertEquals(original[i].y,p.y,1e-8)
                assertEquals(0.0,p.z,1e-8)
            }
            assertArrayEquals(original,t.pads)
            assertArrayEquals(times,t.beats,0.0)
        }
    }
    @Test fun fallingArcReducesArrivalSurge(){
        val t=Timeline(doubleArrayOf(.5,.7,1.2,1.45),PathStyle.FALL_ZIGZAG)
        val direction=WallTrack3D.direction(t.pads.first().y,t.pads.last().y)
        val p=Timeline.Position()
        fun worldY(time:Double,modern:Boolean):Double{
            if(modern)WallFlight3D.at(t,time,p) else t.ballAt(time,p)
            return -p.y*direction+p.z*.72
        }
        for(i in 0 until t.beats.lastIndex){
            val start=t.beats[i];val end=t.beats[i+1];val eps=.00001
            val oldArrival=(worldY(end,false)-worldY(end-eps,false))/eps
            val newArrival=(worldY(end,true)-worldY(end-eps,true))/eps
            val average=-(t.pads[i+1].y-t.pads[i].y)*direction/(end-start)
            assertTrue(worldY(start+eps,true)>worldY(start,true))
            assertTrue(abs(newArrival)<abs(oldArrival))
            assertEquals(average,newArrival,1.0)
        }
    }
    @Test fun preservesRailTrajectoryExactly(){
        val t=Timeline(doubleArrayOf(.5,1.5,2.5),PathStyle.WAVE)
        val a=Timeline.Position();val b=Timeline.Position()
        assertTrue(t.hasRailAfter(0))
        for(i in 0..100){
            val time=.5+i/100.0
            t.ballAt(time,a);WallFlight3D.at(t,time,b)
            assertEquals(a.x,b.x,0.0);assertEquals(a.y,b.y,0.0);assertEquals(a.z,b.z,0.0)
        }
    }
}
