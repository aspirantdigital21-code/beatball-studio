package com.pxr.beatball.audio

import java.io.InputStream
import java.io.OutputStream
import java.io.File
import java.io.RandomAccessFile

/** User-selected local WAV only. No provider API calls, web scraping,
 * credential collection or download URL interception. */
internal object CloudMusicImport {
    const val URL="https://upsampler.com/free-ai-music-generator-no-signup"
    const val MAX_BYTES=128L*1024*1024
    fun copy(source:InputStream,destination:OutputStream,limit:Long=MAX_BYTES,check:()->Unit={}):Long {
        require(limit>0)
        val buffer=ByteArray(64*1024)
        var total=0L
        while(true){
            check()
            val n=source.read(buffer)
            if(n<0)break
            if(n==0)continue
            require(n.toLong()<=limit-total){"WAV exceeds the import size limit"}
            destination.write(buffer,0,n)
            total+=n
        }
        require(total>=44){"WAV is empty or incomplete"}
        return total
    }
    data class Header(val rate:Int,val channels:Int,val frames:Long){
        val duration:Double get()=frames.toDouble()/rate
    }
    /** Check RIFF bounds, complete chunks and duration before platform decode.
     * Accept integer PCM and IEEE float WAV; platform codec support can vary. */
    fun inspect(file:File,check:()->Unit={}):Header=RandomAccessFile(file,"r").use{f->
        fun tag()=ByteArray(4).also{f.readFully(it)}.toString(Charsets.US_ASCII)
        fun u16()=f.readUnsignedByte() or (f.readUnsignedByte() shl 8)
        fun u32()=u16().toLong() or (u16().toLong() shl 16)
        require(f.length() in 44L..MAX_BYTES && tag()=="RIFF"){"Select a downloaded RIFF WAV file"}
        val end=u32()+8
        require(end in 44L..f.length() && tag()=="WAVE"){"Incomplete WAV container"}
        var format=0;var rate=0;var channels=0;var bits=0;var align=0
        var data=-1L;var fmtFound=false
        while(f.filePointer+8<=end){
            check()
            val id=tag();val size=u32();val start=f.filePointer
            val next=start+size+(size and 1L)
            require(next<=end){"Truncated WAV chunk"}
            when(id){
                "fmt "->{
                    require(!fmtFound && size>=16){"Invalid WAV format chunk"}
                    format=u16();channels=u16();val hz=u32()
                    require(hz in 8000L..192000L){"Unsupported WAV sample rate"}
                    rate=hz.toInt()
                    val bytesPerSec=u32();align=u16();bits=u16()
                    require(channels in 1..2 && ((format==1 && bits in listOf(8,16,24,32)) || (format==3 && bits==32)) &&
                        align==channels*(bits/8) && bytesPerSec==rate.toLong()*align){"Unsupported WAV encoding"}
                    fmtFound=true
                }
                "data"->{require(data<0){"Multiple WAV data chunks unsupported"};data=size}
            }
            f.seek(next)
        }
        require(f.filePointer==end && fmtFound && data>0 && data%align==0L){"Missing or incomplete WAV samples"}
        val header=Header(rate,channels,data/align)
        AudioDurationPolicy.requireMediaDuration(header.duration)
        require(header.duration>=.5){"Track is too short for music analysis"}
        header
    }
}
