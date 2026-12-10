package com.pxr.beatball.render.backgrounds

import com.pxr.beatball.theme.BackgroundId
import org.junit.Assert.*
import org.junit.Test

class BackgroundSequenceTest {
    @Test fun sectionSelectionIsDeterministic(){
        assertEquals(0,BackgroundSequence.section(-1))
        assertEquals(0,BackgroundSequence.section(15))
        assertEquals(1,BackgroundSequence.section(16))
        assertEquals(2,BackgroundSequence.section(32))
        val order=BackgroundSequence.order(BackgroundId.BUBBLES)
        assertEquals(BackgroundId.BUBBLES,order.first())
        assertEquals(BackgroundId.values().size,order.distinct().size)
        assertEquals(0,BackgroundSequence.index(order.size,order.size))
        assertEquals(1,BackgroundSequence.section(31))
    }
}
