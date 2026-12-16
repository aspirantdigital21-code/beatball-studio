package com.pxr.beatball.audio

import java.io.File
import java.io.RandomAccessFile
import kotlin.math.min

internal object Mp3Native {
    init{System.loadLibrary("beatball_soundfont")}
    external fun open():Long
    external fun encode(handle:Long,pcm:ShortArray,frames:Int,output:ByteArray):Int
    external fun finish(handle:Long,output:ByteArray):Int
    external fun tag(handle:Long,output:ByteArray):Int
    external fun close(handle:Long)
}

/** Export only. Playback/physics always use the lossless WAV source. */
internal object PianoMp3Export {
    fun frames(wav:File):Long=RandomAccessFile(wav,"r").use{f->
        fun tag()=ByteArray(4).also{f.readFully(it)}.toString(Charsets.US_ASCII)
        fun u16()=f.readUnsignedByte() or (f.readUnsignedByte() shl 8)
        fun u32()=u16().toLong() or (u16().toLong() shl 16)
        require(f.length()>=44 && tag()=="RIFF")
        require(u32()+8==f.length() && tag()=="WAVE" && tag()=="fmt " && u32()==16L)
        require(u16()==1 && u16()==2 && u32()==44100L && u32()==176400L && u16()==4 && u16()==16)
        require(tag()=="data")
        val size=u32()
        require(size%4==0L && size+44==f.length() && size/4 in 1..44100L*AudioDurationPolicy.PIANO_SECONDS)
        size/4
    }
    fun encode(wav:File,destination:File,check:()->Unit={}){
        val frames=frames(wav)
        val handle=Mp3Native.open()
        require(handle!=0L){"MP3 encoder initialization failed"}
        try{
            RandomAccessFile(wav,"r").use{source->
                source.seek(44)
                RandomAccessFile(destination,"rw").use{out->
                    out.setLength(0)
                    val pcm=ShortArray(4096*2);val bytes=ByteArray(4096*4);val encoded=ByteArray(16384)
                    var remaining=frames
                    while(remaining>0){
                        check();val n=min(remaining,4096).toInt()
                        source.readFully(bytes,0,n*4)
                        for(i in 0 until n*2)pcm[i]=((bytes[i*2].toInt() and 255) or ((bytes[i*2+1].toInt() and 255) shl 8)).toShort()
                        val count=Mp3Native.encode(handle,pcm,n,encoded)
                        require(count in 0..encoded.size){"MP3 encoding failed"}
                        out.write(encoded,0,count);remaining-=n
                    }
                    check();val tail=Mp3Native.finish(handle,encoded)
                    require(tail in 0..encoded.size);out.write(encoded,0,tail)
                    val tag=Mp3Native.tag(handle,encoded)
                    require(tag>0 && tag<=out.length()){"MP3 gapless header missing"}
                    out.seek(0);out.write(encoded,0,tag)
                    require(out.length()>tag)
                }
            }
        }catch(e:Throwable){destination.delete();throw e}
        finally{Mp3Native.close(handle)}
    }
}
