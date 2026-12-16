package com.pxr.beatball.audio

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.RandomAccessFile
import java.io.BufferedOutputStream
import kotlin.math.*

internal object SoundFontNative {
    init { System.loadLibrary("beatball_soundfont") }
    external fun open(path:String):Long
    external fun close(handle:Long)
    external fun count(handle:Long):Int
    external fun name(handle:Long,index:Int):String
    external fun grand(handle:Long):Int
    external fun select(handle:Long,index:Int):Boolean
    external fun on(handle:Long,key:Int,velocity:Float):Boolean
    external fun off(handle:Long,key:Int)
    external fun pedal(handle:Long,down:Boolean)
    external fun render(handle:Long,output:FloatArray,frames:Int):Boolean
}

/** Optional local SF2 bank. Files are copied from SAF and committed only
 * after successful parsing. Saved WAV sessions never depend on this bank. */
internal object SoundFontBank {
    const val MAX_BYTES=192L*1024*1024
    data class Choice(val file:File,val index:Int,val label:String)
    data class Catalog(val file:File,val names:List<String>,val defaultIndex:Int)
    private fun dir(context:Context)=File(context.filesDir,"soundfonts")
    private fun preferences(context:Context)=context.getSharedPreferences("soundfont_bank",Context.MODE_PRIVATE)
    private fun active(context:Context):File?{
        val id=preferences(context).getString("active",null)?:return null
        require(id.matches(Regex("[0-9a-f]{64}")))
        return File(dir(context),"$id.sf2").takeIf{it.isFile}
    }
    fun available(context:Context)=active(context)!=null
    fun validate(file:File){
        require(file.length() in 128..MAX_BYTES){"SF2 must be smaller than 192 MiB"}
        RandomAccessFile(file,"r").use{f->
            fun tag()=ByteArray(4).also{f.readFully(it)}.toString(Charsets.US_ASCII)
            fun u32()=Integer.reverseBytes(f.readInt()).toLong() and 0xffffffffL
            require(tag()=="RIFF"){"Expected a RIFF SoundFont 2 file"}
            val end=u32()+8
            require(end==f.length() && tag()=="sfbk"){"Invalid SF2 container"}
            val lists=HashSet<String>()
            while(f.filePointer+8<=end){
                val type=tag();val size=u32();val a=f.filePointer
                require(size<=end-a)
                if(type=="LIST"){require(size>=4);lists.add(tag())}
                f.seek(a+size+(size and 1))
            }
            require(lists.containsAll(listOf("INFO","sdta","pdta"))){"Missing SoundFont sample or preset data"}
        }
    }
    private fun inspect(file:File):Catalog{
        validate(file)
        val handle=SoundFontNative.open(file.absolutePath)
        require(handle!=0L){"SoundFont could not be loaded"}
        try{
            val count=SoundFontNative.count(handle);require(count in 1..4096)
            val names=List(count){i->SoundFontNative.name(handle,i).ifBlank{"Preset "+i}}
            return Catalog(file,names,SoundFontNative.grand(handle).coerceIn(0,count-1))
        }finally{SoundFontNative.close(handle)}
    }
    fun catalog(context:Context):Catalog=inspect(requireNotNull(active(context)){"Import an SF2 bank first"})
    fun choice(context:Context,catalog:Catalog,index:Int):Choice{
        require(index in catalog.names.indices)
        return Choice(catalog.file,index,catalog.names[index])
    }
    fun install(context:Context,uri:Uri,check:()->Unit={},progress:(Int)->Unit={}):Catalog{
        val root=dir(context);require(root.isDirectory || root.mkdirs())
        require(root.usableSpace>MAX_BYTES+32L*1024*1024){"Need 224 MiB free for bank import"}
        val temp=File.createTempFile("bank-",".part",root)
        try{
            requireNotNull(context.contentResolver.openInputStream(uri)).use{input->
                temp.outputStream().buffered().use{out->
                    val bytes=ByteArray(65536);var total=0L;var last=-1
                    while(true){check();val n=input.read(bytes);if(n<0)break;total+=n;require(total<=MAX_BYTES){"SoundFont exceeds 192 MiB"};out.write(bytes,0,n)
                        val p=(total*100/MAX_BYTES).toInt().coerceAtMost(99);if(p!=last){progress(p);last=p}}
                }
            }
            val info=inspect(temp);check()
            val id=DemucsModelStore.hash(temp,check)
            val destination=File(root,"$id.sf2")
            android.system.Os.rename(temp.absolutePath,destination.absolutePath)
            require(preferences(context).edit().putString("active",id).commit()){"Unable to save bank index"}
            // Retain prior banks so an open editor's selected bank remains valid.
            progress(100)
            return info.copy(file=destination)
        }finally{temp.delete()}
    }
    fun clear(context:Context){
        require(preferences(context).edit().remove("active").commit())
        dir(context).listFiles()?.filter{it.extension=="sf2"}?.forEach{it.delete()}
    }

    data class Event(val sample:Long,val kind:Int,val pitch:Int=0,val velocity:Int=0)
    /** Same-pitch retriggers are clipped; simultaneous events have deterministic
     * pedal release, note release, pedal press, then note attack ordering. */
    fun events(score:PocketScore):List<Event>{
        require(score.sampleRate==44100 && score.samples in 1..44100L*AudioDurationPolicy.PIANO_SECONDS)
        val events=score.notes.groupBy{it.pitch}.values.flatMap{group->
            val sorted=group.groupBy{it.startSample}.values.map{it.maxByOrNull{n->n.velocity}!!}.sortedBy{it.startSample}
            sorted.flatMapIndexed{i,n->
                require(n.startSample>=0 && n.endSample>n.startSample && n.endSample<=score.samples && n.pitch in 21..108 && n.velocity in 1..127)
                val end=min(n.endSample,sorted.getOrNull(i+1)?.startSample?:n.endSample)
                listOf(Event(n.startSample,3,n.pitch,n.velocity),Event(end,1,n.pitch))
            }
        }
        return (events+score.pedals.flatMap{p->
            require(p.startSample>=0 && p.endSample>p.startSample && p.endSample<=score.samples)
            listOf(Event(p.startSample,2),Event(p.endSample,0))
        }).sortedWith(compareBy<Event>{it.sample}.thenBy{it.kind})
    }
    fun render(score:PocketScore,file:File,choice:Choice,mode:PianoArrangement.Mode,original:AudioDecoder.Pcm?,check:()->Unit={}){
        validate(choice.file)
        val timeline=events(score)
        val handle=SoundFontNative.open(choice.file.absolutePath)
        require(handle!=0L){"Could not open selected SF2"}
        val count=score.samples.toInt()
        val stereo=FloatArray(count*2)
        try{
            require(SoundFontNative.select(handle,choice.index)){"Selected preset is unavailable"}
            val block=FloatArray(2048*2)
            var position=0;var event=0
            while(position<count){
                check()
                while(event<timeline.size && timeline[event].sample<=position){
                    val e=timeline[event++]
                    when(e.kind){
                        0->SoundFontNative.pedal(handle,false)
                        1->SoundFontNative.off(handle,e.pitch)
                        2->SoundFontNative.pedal(handle,true)
                        3->require(SoundFontNative.on(handle,e.pitch,e.velocity/127f)){"SF2 note allocation failed"}
                    }
                }
                val next=timeline.getOrNull(event)?.sample?.toInt()?:count
                val frames=min(2048,min(count-position,next-position))
                require(frames>0)
                require(SoundFontNative.render(handle,block,frames)){"SF2 render failed"}
                block.copyInto(stereo,position*2,0,frames*2)
                position+=frames
            }
        }finally{SoundFontNative.close(handle)}
        if(mode==PianoArrangement.Mode.CINEMATIC){
            val delay=44100/8
            for(i in count-1 downTo delay){stereo[2*i]+=stereo[2*(i-delay)+1]*.12f;stereo[2*i+1]+=stereo[2*(i-delay)]*.12f}
        }
        if(mode==PianoArrangement.Mode.ORIGINAL_PLUS_PIANO && original!=null){
            for(i in 0 until count){
                if(i%8192==0)check()
                val x=i*original.sampleRate.toDouble()/44100
                val j=x.toInt();val a=original.samples.getOrElse(j){0f};val b=original.samples.getOrElse(j+1){0f}
                val v=(a+(b-a)*(x-j)).toFloat()*.48f
                stereo[2*i]=stereo[2*i]*.72f+v;stereo[2*i+1]=stereo[2*i+1]*.72f+v
            }
        }
        var peak=.01f
        for(v in stereo){require(v.isFinite()){"Invalid SoundFont output"};peak=max(peak,abs(v))}
        val scale=.86f/peak
        BufferedOutputStream(file.outputStream()).use{out->
            fun tag(s:String)=out.write(s.toByteArray(Charsets.US_ASCII))
            fun u16(v:Int){out.write(v and 255);out.write(v ushr 8 and 255)}
            fun u32(v:Int){u16(v);u16(v ushr 16)}
            tag("RIFF");u32(36+count*4);tag("WAVE");tag("fmt ");u32(16);u16(1);u16(2)
            u32(44100);u32(176400);u16(4);u16(16);tag("data");u32(count*4)
            for(i in 0 until count){
                if(i%8192==0)check()
                val fade=min(1f,(count-1-i)/793.8f)
                u16((stereo[2*i]*scale*fade*32767).roundToInt().coerceIn(-32768,32767))
                u16((stereo[2*i+1]*scale*fade*32767).roundToInt().coerceIn(-32768,32767))
            }
        }
    }
}
