package com.pxr.beatball.render3d

import com.pxr.beatball.engine.PropDirection
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class DirectedPropsTest {
    private val base=PropDirection(PropDirection.Kind.MIXED,PropDirection.Density.BALANCED,
        PropDirection.Arrangement.ALTERNATING,PropDirection.Finish.BRASS)
    @Test fun stableWorldAnchorsAndBoundedDensity() {
        for(y in -300..0) {
            val a=DirectedProps.visible(base,y.toFloat())
            assertTrue(a.size<=5)
            for(p in a) assertTrue(abs(p.x)-DirectedProps.HALF_EXTENT>WallPathLayout.LIMIT+0.7f)
            val b=DirectedProps.visible(base,y+.25f).associateBy{it.row}
            for(p in a) if(b.containsKey(p.row)) assertEquals(p,b[p.row])
        }
    }
    @Test fun directionChoicesAndResetToNone() {
        assertTrue(DirectedProps.visible(base.copy(kind=PropDirection.Kind.NONE),0f).isEmpty())
        val left=DirectedProps.visible(base.copy(arrangement=PropDirection.Arrangement.LEFT,
            kind=PropDirection.Kind.SPEAKERS),0f)
        assertTrue(left.all{it.x<0f && !it.toy})
        val mixed=DirectedProps.visible(base,0f)
        assertTrue(mixed.any{it.toy} && mixed.any{!it.toy})
        assertTrue(mixed.any{it.x<0f} && mixed.any{it.x>0f})
    }
}
