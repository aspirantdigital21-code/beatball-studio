package com.pxr.beatball.render3d
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class VisiblePadSelection130Test {
    @Test fun matchesStableNearestSortAndChronologicalOrder(){
        val scratch=VisiblePadSelection(26)
        val random=Random(135)
        for(n in listOf(0,1,26,27,2000)){
            val values=DoubleArray(n){random.nextInt(100).toDouble()}
            scratch.reset()
            for(i in values.indices)if(i%3!=0)scratch.offer(i,values[i])
            scratch.chronological()
            val expected=values.indices.filter{it%3!=0}.sortedBy{values[it]}.take(26).sorted()
            assertEquals(expected,List(scratch.size){scratch[it]})
        }
    }
    @Test fun ignoresNonfiniteAndResetsAcrossCourses(){
        val scratch=VisiblePadSelection(2)
        scratch.offer(0,Double.NaN);scratch.offer(1,3.0);scratch.offer(2,2.0);scratch.offer(3,1.0)
        scratch.chronological()
        assertEquals(listOf(2,3),List(scratch.size){scratch[it]})
        scratch.reset();assertEquals(0,scratch.size)
    }
}
