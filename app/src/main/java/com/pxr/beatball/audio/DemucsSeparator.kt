package com.pxr.beatball.audio

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.content.Context
import java.io.File
import java.io.BufferedOutputStream
import java.io.OutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.FloatBuffer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Six-stem htdemucs_6s graph exported by MP3toMIDI (MIT).
 * CPU only, bounded overlap-add buffer, no network audio transfer.
 * Source order and tensor shapes match its published v1 graph. */
internal object DemucsSeparator {
    const val RATE=44100
    const val SEGMENT=343980
    const val MAX_SECONDS=AudioDurationPolicy.DEMUCS_CHUNK_SECONDS
    val SOURCES=listOf("drums","bass","other","vocals","guitar","piano")
    data class Session(val folder:File,val frames:Int){
        fun file(stem:String):File{require(stem in SOURCES);return File(folder,"$stem.wav")}
        fun mono(stem:String,check:()->Unit={}):AudioDecoder.Pcm=PocketScoreImporter.readWav(file(stem),check)
    }
    fun stereoAt44100(pcm:AudioDecoder.Pcm):FloatArray{
        require(pcm.sampleRate>0 && pcm.samples.size%2==0)
        val frames=pcm.samples.size/2
        require(frames>0)
        if(pcm.sampleRate==RATE)return pcm.samples
        val ratio=pcm.sampleRate.toDouble()/RATE
        val count=(frames/ratio).roundToInt().coerceAtLeast(1)
        return FloatArray(count*2){i->
            val p=(i/2)*ratio;val a=p.toInt().coerceAtMost(frames-1);val b=min(a+1,frames-1);val c=i%2
            (pcm.samples[2*a+c]+(pcm.samples[2*b+c]-pcm.samples[2*a+c])*(p-a)).toFloat()
        }
    }
    /** Each window emits stride frames; only the overlapping suffix survives.
     * Exposed to unit tests with small synthetic tensors. */
    internal class Overlap(private val sources:Int,private val segment:Int,private val stride:Int){
        private val acc=Array(sources){FloatArray(segment*2)}
        private val weight=FloatArray(segment)
        private val overlap=segment-stride
        init{require(sources>0 && stride in (segment/2+1)..segment)}
        fun writeState(out:DataOutputStream){
            for(i in 0 until overlap)out.writeFloat(weight[i])
            for(s in 0 until sources)for(i in 0 until overlap*2)out.writeFloat(acc[s][i])
        }
        fun readState(input:DataInputStream){
            weight.fill(0f);acc.forEach{it.fill(0f)}
            for(i in 0 until overlap){val w=input.readFloat();require(w.isFinite() && w in 0f..2f);weight[i]=w}
            for(s in 0 until sources)for(i in 0 until overlap*2){val v=input.readFloat();require(v.isFinite());acc[s][i]=v}
        }
        fun push(values:FloatArray,valid:Int,first:Boolean,last:Boolean,emit:(Int,FloatArray,Int)->Unit){
            require(values.size==sources*2*segment && valid in 1..segment)
            for(i in 0 until valid){
                val left=if(first || overlap==0)1f else min(1f,(i+1f)/(overlap+1f))
                val right=if(last || overlap==0)1f else min(1f,(segment-i).toFloat()/(overlap+1f))
                val w=min(left,right)
                weight[i]+=w
                for(s in 0 until sources){
                    val base=s*2*segment
                    val l=values[base+i];val r=values[base+segment+i]
                    require(l.isFinite() && r.isFinite()){"Demucs returned non-finite audio"}
                    acc[s][2*i]+=l*w;acc[s][2*i+1]+=r*w
                }
            }
            val count=if(last)valid else min(stride,valid)
            for(s in 0 until sources){
                val block=FloatArray(count*2){i->acc[s][i]/weight[i/2].coerceAtLeast(1e-8f)}
                emit(s,block,count)
            }
            if(!last){
                for(s in 0 until sources){
                    acc[s].copyInto(acc[s],0,count*2,segment*2)
                    acc[s].fill(0f,(segment-count)*2)
                }
                weight.copyInto(weight,0,count,segment)
                weight.fill(0f,segment-count)
            }
        }
    }
    private fun wavHeader(out:OutputStream,frames:Int){
        fun tag(s:String)=out.write(s.toByteArray(Charsets.US_ASCII))
        fun u16(v:Int){out.write(v and 255);out.write(v ushr 8 and 255)}
        fun u32(v:Int){u16(v);u16(v ushr 16)}
        tag("RIFF");u32(36+frames*4);tag("WAVE");tag("fmt ");u32(16);u16(1);u16(2)
        u32(RATE);u32(RATE*4);u16(4);u16(16);tag("data");u32(frames*4)
    }
    private fun writeBlock(out:OutputStream,block:FloatArray){
        val bytes=ByteBuffer.allocate(block.size*2).order(ByteOrder.LITTLE_ENDIAN)
        for(v in block)bytes.putShort((v.coerceIn(-1f,1f)*32767).roundToInt().toShort())
        out.write(bytes.array())
    }
    private const val MAGIC=0x42424431
    private const val STRIDE=SEGMENT*3/4
    private fun root(context:Context)=File(context.filesDir,"demucs-stems")
    private fun checkpoint(folder:File,frames:Int,offset:Int,adder:Overlap){
        val temp=File(folder,"checkpoint.part")
        FileOutputStream(temp).use{file->
            val out=DataOutputStream(BufferedOutputStream(file))
            out.writeInt(MAGIC);out.writeInt(frames);out.writeInt(offset)
            adder.writeState(out);out.flush();file.fd.sync()
        }
        android.system.Os.rename(temp.absolutePath,File(folder,"checkpoint.bin").absolutePath)
    }
    private fun restore(folder:File,adder:Overlap):Pair<Int,Int>{
        return DataInputStream(File(folder,"checkpoint.bin").inputStream().buffered()).use{input->
            require(input.readInt()==MAGIC){"Unsupported separation checkpoint"}
            val frames=input.readInt();val offset=input.readInt()
            require(frames in 1..RATE*AudioDurationPolicy.MEDIA_SECONDS && offset in 0..frames && (offset==frames || offset%STRIDE==0))
            adder.readState(input);require(input.read()==-1)
            frames to offset
        }
    }
    fun pending(context:Context):List<File> = root(context).listFiles().orEmpty().filter{
        it.isDirectory && it.name.matches(Regex("pending-[a-f0-9-]{36}")) && File(it,"checkpoint.bin").isFile && File(it,"source.f32").isFile
    }.sortedByDescending{it.lastModified()}
    fun separate(context:Context,stereo:AudioDecoder.Pcm,check:()->Unit={},progress:(Int)->Unit={}):Session{
        val model=DemucsModelStore.verified(context,check)
        val audio=stereoAt44100(stereo);val frames=audio.size/2
        require(frames in 1..RATE*AudioDurationPolicy.MEDIA_SECONDS){"Neural mode supports up to 300 seconds per selection"}
        val root=root(context);require(root.isDirectory || root.mkdirs())
        require(root.usableSpace>frames*4L*(SOURCES.size+2)+96L*1024*1024){"Not enough storage for checkpoint and six stems"}
        val folder=File(root,"pending-"+java.util.UUID.randomUUID().toString())
        require(folder.mkdir())
        try{
            FileOutputStream(File(folder,"source.f32")).use{file->
                val out=DataOutputStream(BufferedOutputStream(file))
                for(i in audio.indices){if(i%8192==0)check();require(audio[i].isFinite());out.writeFloat(audio[i])}
                out.flush();file.fd.sync()
            }
            for(stem in SOURCES)FileOutputStream(File(folder,"$stem.wav")).use{out->wavHeader(out,frames);out.fd.sync()}
            checkpoint(folder,frames,0,Overlap(SOURCES.size,SEGMENT,STRIDE))
        }catch(e:Throwable){folder.deleteRecursively();throw e}
        return run(context,folder,model,check,progress)
    }
    /** Absolute selection-frame ranges; model windows remain shorter than 30 s.
     * Stage the source on disk in bounded chunks before creating the neural session. */
    internal fun sourceRanges(frames:Int, chunkFrames:Int=RATE*MAX_SECONDS):List<IntRange>{
        require(frames in 1..RATE*AudioDurationPolicy.MEDIA_SECONDS && chunkFrames>0)
        return (0 until frames step chunkFrames).map{it until min(frames,it+chunkFrames)}
    }
    suspend fun separateRange(context:Context,duration:Double,decode:suspend(Double,Double)->AudioDecoder.Pcm,
        check:()->Unit={},progress:(Int)->Unit={}):Session{
        AudioDurationPolicy.requireMediaDuration(duration)
        val frames=(duration*RATE).roundToInt()
        val model=DemucsModelStore.verified(context,check)
        val root=root(context);require(root.isDirectory || root.mkdirs())
        require(root.usableSpace>frames*4L*(SOURCES.size+2)+96L*1024*1024){"Not enough storage for checkpoint and six stems"}
        val folder=File(root,"pending-"+java.util.UUID.randomUUID().toString())
        require(folder.mkdir())
        try{
            FileOutputStream(File(folder,"source.f32")).use{file->
                val out=DataOutputStream(BufferedOutputStream(file))
                for(range in sourceRanges(frames)){
                    check()
                    val count=range.last-range.first+1
                    val audio=stereoAt44100(decode(range.first.toDouble()/RATE,count.toDouble()/RATE))
                    val actual=audio.size/2
                    require(kotlin.math.abs(actual-count)<=2){"Decoded chunk duration mismatch; select an interval within the source"}
                    for(i in 0 until count*2){
                        if(i%8192==0)check()
                        val v=audio.getOrElse(i){0f};require(v.isFinite());out.writeFloat(v)
                    }
                }
                out.flush();file.fd.sync()
            }
            for(stem in SOURCES)FileOutputStream(File(folder,"$stem.wav")).use{out->wavHeader(out,frames);out.fd.sync()}
            checkpoint(folder,frames,0,Overlap(SOURCES.size,SEGMENT,STRIDE))
        }catch(e:Throwable){folder.deleteRecursively();throw e}
        return run(context,folder,model,check,progress)
    }
    fun resume(context:Context,id:String,check:()->Unit={},progress:(Int)->Unit={}):Session{
        require(id.matches(Regex("pending-[a-f0-9-]{36}")))
        val folder=File(root(context),id)
        val model=DemucsModelStore.verified(context,check)
        val (frames,_)=restore(folder,Overlap(SOURCES.size,SEGMENT,STRIDE))
        val source=File(folder,"source.f32")
        require(source.length()==frames*8L){"Incomplete saved source"}
        return run(context,folder,model,check,progress)
    }
    private fun run(context:Context,folder:File,model:File,check:()->Unit,progress:(Int)->Unit):Session{
        val adder=Overlap(SOURCES.size,SEGMENT,STRIDE)
        val (frames,initial)=restore(folder,adder)
        require(File(folder,"source.f32").length()==frames*8L)
        var offset=initial
        val files=ArrayList<FileOutputStream>()
        val outputs=ArrayList<BufferedOutputStream>()
        val source=RandomAccessFile(File(folder,"source.f32"),"r")
        try{
            for(s in SOURCES){
                val file=File(folder,"$s.wav")
                val length=44L+offset*4L
                require(file.length()>=length){"Incomplete checkpoint stem $s"}
                RandomAccessFile(file,"rw").use{it.setLength(length)}
                val stream=FileOutputStream(file,true);files.add(stream);outputs.add(BufferedOutputStream(stream))
            }
            progress((100L*offset/frames).toInt())
            if(offset<frames){
                val env=OrtEnvironment.getEnvironment()
                OrtSession.SessionOptions().use{options->
                    options.setMemoryPatternOptimization(false);options.setCPUArenaAllocator(false)
                    options.setIntraOpNumThreads(2);options.setInterOpNumThreads(1)
                    env.createSession(model.absolutePath,options).use{session->
                        val inputInfo=session.inputInfo["mixture"]?.info as? TensorInfo
                        val outputInfo=session.outputInfo["stems"]?.info as? TensorInfo
                        val inputShape=longArrayOf(1,2,SEGMENT.toLong())
                        val outputShape=longArrayOf(1,6,2,SEGMENT.toLong())
                        require(inputInfo?.shape?.contentEquals(inputShape)==true && outputInfo?.shape?.contentEquals(outputShape)==true){"Unexpected Demucs graph shape"}
                        while(offset<frames){
                            check()
                            val valid=min(SEGMENT,frames-offset);val last=offset+valid>=frames
                            val input=FloatArray(2*SEGMENT)
                            source.seek(offset*8L)
                            val bytes=ByteArray(valid*8);source.readFully(bytes)
                            val pcm=ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
                            for(i in 0 until valid){input[i]=pcm.float;input[SEGMENT+i]=pcm.float}
                            val values=OnnxTensor.createTensor(env,FloatBuffer.wrap(input),inputShape).use{tensor->
                                session.run(mapOf("mixture" to tensor)).use{result->
                                    val fb=(result[0] as OnnxTensor).floatBuffer
                                    require(fb.remaining()==SOURCES.size*2*SEGMENT)
                                    FloatArray(fb.remaining()).also{fb.get(it)}
                                }
                            }
                            check()
                            adder.push(values,valid,offset==0,last){s,block,_->writeBlock(outputs[s],block)}
                            // Commit PCM before the checkpoint. On recovery, uncommitted bytes are truncated.
                            outputs.forEach{it.flush()};files.forEach{it.fd.sync()}
                            offset=if(last)frames else offset+STRIDE
                            checkpoint(folder,frames,offset,adder)
                            progress((100L*offset/frames).toInt())
                        }
                    }
                }
            }
            outputs.forEach{it.close()};outputs.clear();files.clear()
            for(s in SOURCES)require(File(folder,"$s.wav").length()==44L+frames*4L){"Stem duration mismatch"}
            File(folder,"frames.txt").writeText(frames.toString())
            val finished=File(root(context),folder.name.removePrefix("pending-"))
            require(folder.renameTo(finished)){"Could not commit separated stems"}
            File(finished,"source.f32").delete();File(finished,"checkpoint.bin").delete();File(finished,"checkpoint.part").delete()
            context.getSharedPreferences("demucs_stems",Context.MODE_PRIVATE).edit().putString("last",finished.name).commit()
            return Session(finished,frames)
        }finally{
            runCatching{source.close()}
            outputs.forEach{runCatching{it.close()}};files.forEach{runCatching{it.close()}}
            // Keep the last durable checkpoint on cancellation or crash.
        }
    }
    fun entries(context:Context):List<File> = File(context.filesDir,"demucs-stems").listFiles().orEmpty().filter{it.isDirectory && it.name.matches(Regex("[a-f0-9-]{36}")) && File(it,"frames.txt").isFile}.sortedByDescending{it.lastModified()}
    fun last(context:Context):Session?{
        val id=context.getSharedPreferences("demucs_stems",Context.MODE_PRIVATE).getString("last",null)
        for(name in (listOfNotNull(id)+entries(context).map{it.name}).distinct()){
            val session=runCatching{open(context,name)}.getOrNull();if(session!=null)return session
        }
        return null
    }
    fun open(context:Context,id:String):Session{
        require(id.matches(Regex("[a-f0-9-]{36}")))
        val folder=File(File(context.filesDir,"demucs-stems"),id)
        val frames=File(folder,"frames.txt").readText().toInt()
        require(frames in 1..RATE*AudioDurationPolicy.MEDIA_SECONDS)
        for(s in SOURCES)require(File(folder,"$s.wav").length()==44L+frames*4L){"Saved stem is missing or incomplete"}
        return Session(folder,frames)
    }
}
