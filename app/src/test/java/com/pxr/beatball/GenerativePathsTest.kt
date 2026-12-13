package com.pxr.beatball

import com.pxr.beatball.audio.*
import com.pxr.beatball.engine.*
import com.pxr.beatball.mechanicsv2.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class GenerativePathsTest {
    private val beats=DoubleArray(12){.25+it*.6}
    private val map=MusicMap(8.0,beats.map{MusicalNote(it,.85,MusicKind.MELODY)},emptyList(),emptyList(),100)
    @Test fun allSixtyFamiliesAndFourModesHaveFiniteDeterministicSteering(){
        assertEquals(60,PathStyle.entries.size)
        assertEquals(4,PathMode.entries.size)
        for(style in PathStyle.entries)for(mode in PathMode.entries){
            val design=PathDesign(mode,70,PathStyle.HELIX)
            val a=GenerativePaths.layout(beats,style,37,design,map)
            val b=GenerativePaths.layout(beats,style,37,design,map)
            assertEquals(beats.size,a.size)
            assertArrayEquals(a,b)
            assertTrue("$style $mode",a.all{it.x.isFinite()&&it.y.isFinite()})
            for(i in a.indices)for(j in 0 until i)
                assertTrue("$style $mode pad separation",hypot(a[i].x-a[j].x,a[i].y-a[j].y)>=144.999)
        }
    }
    @Test fun newSeedChangesProceduralAndHybridSteering(){
        for(mode in listOf(PathMode.PROCEDURAL,PathMode.HYBRID,PathMode.MUSIC)){
            val design=PathDesign(mode,85,PathStyle.ROSETTE)
            val a=GenerativePaths.layout(beats,PathStyle.WAVE,37,design,map)
            val b=GenerativePaths.layout(beats,PathStyle.WAVE,890,design,map)
            assertTrue(mode.name,a.indices.any{hypot(a[it].x-b[it].x,a[it].y-b[it].y)>1.0})
        }
    }
    @Test fun floorSolverConsumesEveryFamilyAndMode(){
        val options=PhysicsOptions(enabled=true,musicFirst=true,rails=false)
        for(style in PathStyle.entries)for(mode in PathMode.entries){
            val design=PathDesign(mode,60,PathStyle.WAVE)
            val tl=Timeline(beats,style,37,music=map,pathDesign=design)
            val c=PlanarPhysicsCourse.build(tl,.17,options)
            assertNotNull("$style $mode",c)
            val course=requireNotNull(c)
            for(p in course.pads){
                assertTrue(beats.any{abs(it-p.time)<1e-9})
                val pose=course.at(p.time)
                assertEquals(p.x,pose.x,1e-8)
                assertEquals(p.y,pose.y,1e-8)
            }
        }
    }
}
