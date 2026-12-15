package com.pxr.beatball

import com.pxr.beatball.audio.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream

class AdvancedMidiImportTest {
    private fun smf(vararg tracks:IntArray):ByteArray{
        val bytes=ByteArrayOutputStream()
        DataOutputStream(bytes).use{out->
            out.writeBytes("MThd");out.writeInt(6);out.writeShort(if(tracks.size==1)0 else 1)
            out.writeShort(tracks.size);out.writeShort(480)
            for(t in tracks){out.writeBytes("MTrk");out.writeInt(t.size);t.forEach{out.writeByte(it)}}
        }
        return bytes.toByteArray()
    }
    @Test fun tempoChangesAndRunningStatusKeepExactChordClock(){
        val tempo=intArrayOf(0,255,81,3,7,161,32, 0x83,0x60,255,81,3,15,66,64, 0x83,0x60,255,47,0)
        val notes=intArrayOf(0,0x90,60,100, 0,64,80, 0x83,0x60,60,0, 0,64,0,
            0,67,90, 0x83,0x60,67,0, 0,255,47,0)
        val score=AdvancedMidiImport.parse(smf(tempo,notes)).score
        assertEquals(66150L,score.samples)
        assertEquals(3,score.notes.size)
        assertEquals(listOf(0L,0L,22050L),score.notes.map{it.startSample})
        assertEquals(listOf(22050L,22050L,66150L),score.notes.map{it.endSample})
        assertEquals(listOf(100,80,90),score.notes.map{it.velocity})
    }
    @Test fun sustainAndUnsupportedDrumsAreHandled(){
        val t=intArrayOf(0,0xb0,64,127,0,0x90,60,100,0,0x99,36,90,
            0x81,0x70,0x80,60,0,0,0x89,36,0,0x81,0x70,0xb0,64,0,0,255,47,0)
        val r=AdvancedMidiImport.parse(smf(t))
        assertEquals(1,r.discarded);assertFalse(r.pedalOmitted)
        assertEquals(listOf(PianoPedal(0,22050)),r.score.pedals)
        assertEquals(11025L,r.score.notes.single().endSample)
    }
    @Test fun malformedInputRejected(){
        val valid=smf(intArrayOf(0,0x90,60,100,0x83,0x60,0x80,60,0,0,255,47,0))
        try{AdvancedMidiImport.parse(valid.copyOf(valid.size-1));fail("Accepted truncated track")}
        catch(_:IllegalArgumentException){}
    }
    @Test fun multiChannelPedalsNotAppliedGlobally(){
        val track=intArrayOf(0,0xb0,64,127,0,0x90,60,100,0,0x91,64,80,
            0x83,0x60,0x80,60,0,0,0x81,64,0,0,0xb0,64,0,0,255,47,0)
        val r=AdvancedMidiImport.parse(smf(track))
        assertEquals(2,r.score.notes.size);assertTrue(r.pedalOmitted);assertTrue(r.score.pedals.isEmpty())
    }
}
