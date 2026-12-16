package com.pxr.beatball

import com.pxr.beatball.audio.Music3Protocol
import com.pxr.beatball.audio.MusicPromptGenerator
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class Music3Integration137Test {
    @Test fun promptsVaryWithoutRepeatingWithinCycle(){
        for(style in 0..MusicPromptGenerator.styles.size){
            val prompts=(0L until 256).map{MusicPromptGenerator.prompt(style,it)}
            assertEquals(256,prompts.toSet().size)
            assertTrue(prompts.all{it.contains("No vocals") && it.length<=2000})
        }
    }
    @Test fun completeEventOnlyAndHeartbeat(){
        val s=": heartbeat\n\nevent: generating\ndata: [null]\n\nevent: complete\ndata: [1]\n\n"
        assertEquals("[1]",Music3Protocol.readComplete(s.reader().buffered()))
    }
    @Test fun providerErrorAndIncompleteStreamFail(){
        for(s in listOf("event: error\ndata: quota\n\n","event: generating\ndata: [1]\n\n")){
            try{Music3Protocol.readComplete(s.reader().buffered());fail("Missing terminal result accepted")}
            catch(_:IOException){}
        }
    }
    @Test fun validateEventAndDownloadOrigin(){
        assertEquals("abc-123",Music3Protocol.eventId("abc-123"))
        assertEquals(Music3Protocol.BASE+"/gradio_api/file=/tmp/song.wav",Music3Protocol.fileUrl("/gradio_api/file=/tmp/song.wav"))
        for(url in listOf("https://evil.example/file=a","http://"+Music3Protocol.HOST+"/file=a","//evil.example/file=a","/other")){
            try{Music3Protocol.fileUrl(url);fail("Unsafe URL accepted")}catch(_:IllegalArgumentException){}
        }
        try{Music3Protocol.eventId("../secret");fail("Unsafe ID accepted")}catch(_:IllegalArgumentException){}
    }
}
