package com.pxr.beatball

import com.pxr.beatball.audio.*
import org.junit.Assert.*
import org.junit.Test

class DemucsFoundationTest {
    @Test fun stereoResamplingKeepsChannelsAndDuration(){
        val pcm=AudioDecoder.Pcm(floatArrayOf(.1f,-.1f,.2f,-.2f,.3f,-.3f),22050)
        val result=DemucsSeparator.stereoAt44100(pcm)
        assertEquals(12,result.size)
        for(i in 0 until result.size/2)assertEquals(result[2*i],-result[2*i+1],1e-6f)
        assertEquals(.15f,result[2],1e-6f)
    }
    @Test fun overlapAddPreservesClockAndStemOrder(){
        val adder=DemucsSeparator.Overlap(6,8,6)
        val result=Array(6){ArrayList<Float>()}
        fun tensor(offset:Int)=FloatArray(6*2*8){i->
            val source=i/16;val channel=(i%16)/8;val frame=i%8
            (source+1)*.1f+(offset+frame)*.01f+channel*.001f
        }
        val emit:(Int,FloatArray,Int)->Unit={s,block,n->
            assertEquals(n*2,block.size);block.forEach{result[s].add(it)}
        }
        adder.push(tensor(0),8,true,false,emit)
        adder.push(tensor(6),5,false,true,emit)
        for(s in 0..5){
            assertEquals(22,result[s].size)
            for(i in 0..10)for(c in 0..1){
                assertEquals((s+1)*.1f+i*.01f+c*.001f,result[s][i*2+c],1e-6f)
            }
        }
    }
    @Test fun pinnedModelHashHasSha256Length(){
        assertTrue(DemucsModelStore.SHA256.matches(Regex("[0-9a-f]{64}")))
        assertEquals(6,DemucsSeparator.SOURCES.size)
        assertEquals(listOf("drums","bass","other","vocals","guitar","piano"),DemucsSeparator.SOURCES)
    }
}
