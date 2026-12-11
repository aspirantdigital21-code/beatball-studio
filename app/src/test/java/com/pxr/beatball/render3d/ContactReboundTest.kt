package com.pxr.beatball.render3d

import com.pxr.beatball.theme.styles.PadShape
import org.junit.Assert.*
import org.junit.Test

class ContactReboundTest {
    private val a=PadContact.Point(-1f,1f)
    private val b=PadContact.Point(0f,0f)
    private val c=PadContact.Point(-1f,-1f)
    private val previous=PadContact.Flight(a,b,.4f,checked=true)
    private val current=PadContact.Flight(b,c,.4f,checked=true)
    private val pad=PadContact.Pad(b,PadShape.PIANO_BAR,22f,.16f)
    private val target=PadContact.Pad(c,PadShape.PIANO_BAR,0f,.16f)

    @Test fun actualIncomingVelocityDeterminesNextDeparture() {
        val incoming=ContactRebound.velocity(previous,.3,true)
        assertFalse(ContactRebound.consistent(incoming,ContactRebound.velocity(current,.3,false),pad))
        val f=ContactRebound.correct(previous,current,.3,.3,pad,listOf(pad,target),null)!!
        assertEquals(b,f.at(0f));assertEquals(c,f.at(1f))
        val departure=ContactRebound.velocity(f,.3,false)
        assertTrue(ContactRebound.consistent(incoming,departure,pad))
        assertEquals(incoming.tangent(pad),departure.tangent(pad),.0001f)
        assertTrue(departure.speed<=incoming.speed+.0001f)
        val end=ContactRebound.velocity(current,.3,true)
        val correctedEnd=ContactRebound.velocity(f,.3,true)
        assertEquals(end.x,correctedEnd.x,.0001f)
        assertEquals(end.y,correctedEnd.y,.0001f)
        assertTrue(PadContact.minClearance(f,listOf(pad,target),null)>=-.002f)
    }

    @Test fun unsupportedDepthAndUncheckedFlightsStayUnmodified() {
        assertNull(ContactRebound.correct(previous.copy(depth=.25f),current,.3,.3,pad,listOf(pad),null))
        assertNull(ContactRebound.correct(previous.copy(checked=false),current,.3,.3,pad,listOf(pad),null))
    }
}
