package com.pxr.beatball

import com.pxr.beatball.audio.CloudMusicImport
import org.junit.Assert.*
import org.junit.Test
import java.io.*

class CloudMusicImport136Test {
    private fun wav(frames:Int=22050):ByteArray{
        val out=ByteArrayOutputStream()
        fun tag(s:String)=out.write(s.toByteArray(Charsets.US_ASCII))
        fun u16(n:Int){out.write(n and 255);out.write(n ushr 8 and 255)}
        fun u32(n:Int){u16(n);u16(n ushr 16)}
        tag("RIFF");u32(36+frames*4);tag("WAVE");tag("fmt ");u32(16)
        u16(1);u16(2);u32(44100);u32(176400);u16(4);u16(16)
        tag("data");u32(frames*4);out.write(ByteArray(frames*4))
        return out.toByteArray()
    }
    @Test fun originalStereoBytesAndSampleClockPreserved(){
        val bytes=wav()
        val file=File.createTempFile("cloud-test",".wav")
        try{
            val count=file.outputStream().use{CloudMusicImport.copy(bytes.inputStream(),it)}
            assertEquals(bytes.size.toLong(),count)
            assertArrayEquals(bytes,file.readBytes())
            val h=CloudMusicImport.inspect(file)
            assertEquals(2,h.channels);assertEquals(44100,h.rate)
            assertEquals(22050L,h.frames);assertEquals(.5,h.duration,0.0)
        }finally{file.delete()}
    }
    @Test fun truncatedAndNonWavRejected(){
        val file=File.createTempFile("cloud-test",".wav")
        try{
            for(bytes in listOf(wav().copyOf(100),ByteArray(128))){
                file.writeBytes(bytes)
                try{CloudMusicImport.inspect(file);fail("Invalid WAV accepted")}catch(_:IllegalArgumentException){}
            }
        }finally{file.delete()}
    }
    @Test fun importBoundAndCancellation(){
        val out=ByteArrayOutputStream()
        try{CloudMusicImport.copy(wav().inputStream(),out,64);fail("Oversized import accepted")}catch(_:IllegalArgumentException){}
        assertTrue(out.size()<=64)
        try{CloudMusicImport.copy(wav().inputStream(),ByteArrayOutputStream(),check={throw java.util.concurrent.CancellationException()});fail("Cancellation ignored")}
        catch(_:java.util.concurrent.CancellationException){}
    }
}
