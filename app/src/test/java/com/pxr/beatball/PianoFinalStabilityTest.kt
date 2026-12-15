package com.pxr.beatball

import com.pxr.beatball.audio.*
import org.junit.Assert.*
import org.junit.Test
import java.io.*

class PianoFinalStabilityTest {
    @Test fun restoredOverlapMatchesContinuousSeparation(){
        val a=DemucsSeparator.Overlap(2,8,6)
        val b=DemucsSeparator.Overlap(2,8,6)
        fun tensor(offset:Int)=FloatArray(32){i->(i/16+1)*.1f+(offset+i%8)*.01f+(i%16/8)*.001f}
        a.push(tensor(0),8,true,false){_,_,_->}
        val bytes=ByteArrayOutputStream()
        DataOutputStream(bytes).use{a.writeState(it)}
        DataInputStream(ByteArrayInputStream(bytes.toByteArray())).use{b.readState(it)}
        val continuous=ArrayList<FloatArray>()
        val recovered=ArrayList<FloatArray>()
        a.push(tensor(6),5,false,true){_,block,_->continuous.add(block)}
        b.push(tensor(6),5,false,true){_,block,_->recovered.add(block)}
        assertEquals(2,recovered.size)
        for(i in recovered.indices)assertArrayEquals(continuous[i],recovered[i],0f)
    }
    @Test fun basicPitchStitchCoversEveryFrame(){
        val hop=BasicPitchPiano.HOP
        val stride=(BasicPitchPiano.FRAMES-30)*hop
        for(samples in listOf(1,22050,43844,22050*30,22050*90)){
            val count=(samples+hop-1)/hop
            val coverage=IntArray(count)
            var origin=-15*hop
            while(origin<samples){
                for(f in 15 until BasicPitchPiano.FRAMES-15){
                    val i=(origin+f*hop)/hop
                    if(i in coverage.indices)coverage[i]++
                }
                origin+=stride
            }
            assertTrue(coverage.all{it==1})
        }
    }
    @Test fun validatedExportReadsExactStereoWavFrames(){
        val s=PocketScore("Song to Piano",120,0,44100,44100,listOf(PocketNote(4410,22050,60,80,"piano",0,PocketRole.MELODY,0.0,0.0)),emptyList(),false,"")
        val f=File.createTempFile("piano-export",".wav")
        try{
            PianoArrangement.render(s,f,PianoArrangement.Voice.GRAND,PianoArrangement.Mode.PURE)
            assertEquals(44100L,PianoMp3Export.frames(f))
            RandomAccessFile(f,"rw").use{it.setLength(it.length()-1)}
            try{PianoMp3Export.frames(f);fail("Truncated WAV accepted")}catch(_:IllegalArgumentException){}
        }finally{f.delete()}
    }
}
