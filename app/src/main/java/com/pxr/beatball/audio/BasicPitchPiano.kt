package com.pxr.beatball.audio

import android.content.Context
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Spotify Basic Pitch ICASSP 2022 inference, with local note decoding.
 * Model distributed under Apache-2.0; see bundled upstream license.
 * Windows are aligned by source sample position, not concatenated frame count. */
internal object BasicPitchPiano {
    const val RATE=22050
    const val WINDOW=43844
    const val HOP=256
    const val FRAMES=172
    const val PITCHES=88
    data class Note(val start:Double,val end:Double,val pitch:Int,val confidence:Double)
    fun resample(pcm:FloatArray,rate:Int):FloatArray {
        require(rate>0)
        if(rate==RATE)return pcm
        val ratio=rate.toDouble()/RATE
        return FloatArray((pcm.size/ratio).toInt()){i->
            val p=i*ratio
            if(ratio>=1.0){
                val a=p.toInt();val b=ceil(p+ratio).toInt().coerceAtMost(pcm.size)
                var sum=0.0;var weight=0.0
                for(j in a until b){val w=(min(p+ratio,j+1.0)-max(p,j.toDouble())).coerceAtLeast(0.0);sum+=pcm[j]*w;weight+=w}
                (sum/weight.coerceAtLeast(1e-9)).toFloat()
            }else{
                val a=p.toInt().coerceAtMost(pcm.lastIndex);val b=min(a+1,pcm.lastIndex)
                (pcm[a]+(pcm[b]-pcm[a])*(p-a)).toFloat()
            }
        }
    }
    fun transcribe(context:Context,pcm:FloatArray,rate:Int,sensitivity:Int,check:()->Unit={},progress:(Int)->Unit={}):List<Note> = infer(context,pcm,rate,sensitivity,false,check,progress)
    fun transcribeAdvanced(context:Context,pcm:FloatArray,rate:Int,sensitivity:Int,check:()->Unit={},progress:(Int)->Unit={}):List<Note> = infer(context,pcm,rate,sensitivity,true,check,progress)
    private fun infer(context:Context,pcm:FloatArray,rate:Int,sensitivity:Int,advanced:Boolean,check:()->Unit,progress:(Int)->Unit):List<Note>{
        val audio=resample(pcm,rate)
        require(audio.isNotEmpty())
        val bytes=context.assets.open("piano/nmp.tflite").use{it.readBytes()}
        val buffer=ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply{put(bytes);rewind()}
        val count=ceil(audio.size.toDouble()/HOP).toInt()
        val activation=Array(count){FloatArray(PITCHES)}
        val onsets=Array(count){FloatArray(PITCHES)}
        val used=FloatArray(count)
        // 30-frame overlap; use central frames and an absolute sample clock.
        val stride=(FRAMES-30)*HOP
        Interpreter(buffer,Interpreter.Options().setNumThreads(2)).use{model->
            val key=model.signatureKeys.single()
            val inputName=model.getSignatureInputs(key).single()
            val outputs=model.getSignatureOutputs(key).toSet()
            require(outputs.containsAll(listOf("note","onset","contour"))){"Basic Pitch signature mismatch"}
            val input=Array(1){Array(WINDOW){FloatArray(1)}}
            val note=Array(1){Array(FRAMES){FloatArray(PITCHES)}}
            val onset=Array(1){Array(FRAMES){FloatArray(PITCHES)}}
            val contour=Array(1){Array(FRAMES){FloatArray(264)}}
            var origin=-15*HOP
            while(origin<audio.size){
                check()
                for(i in 0 until WINDOW)input[0][i][0]=audio.getOrElse(origin+i){0f}
                model.runSignature(mapOf<String,Any>(inputName to input), mutableMapOf<String,Any>("note" to note,"onset" to onset,"contour" to contour),key)
                for(f in 15 until FRAMES-15){
                    val index=((origin+f*HOP).toDouble()/HOP).roundToInt()
                    if(index !in 0 until count)continue
                    val weight=1f
                    for(p in 0 until PITCHES){activation[index][p]+=note[0][f][p]*weight;onsets[index][p]+=onset[0][f][p]*weight}
                    used[index]+=weight
                }
                origin+=stride
                progress((100L*origin.coerceAtLeast(0)/audio.size).toInt().coerceIn(0,100))
            }
        }
        require(used.all{it>0f}){"Basic Pitch frame coverage gap"}
        for(i in 0 until count)if(used[i]>1f)for(p in 0 until PITCHES){activation[i][p]/=used[i];onsets[i][p]/=used[i]}
        return if(advanced)PianoPosteriorDecoder.decode(activation,onsets,audio.size.toDouble()/RATE,sensitivity) else decode(activation,onsets,audio.size.toDouble()/RATE,sensitivity)
    }
    fun decode(note:Array<FloatArray>,onset:Array<FloatArray>,duration:Double,sensitivity:Int):List<Note>{
        require(note.size==onset.size)
        val result=ArrayList<Note>()
        val threshold=(.48-(sensitivity.coerceIn(0,100)-50)*.003).coerceIn(.30,.63)
        val onsetThreshold=(threshold+.07).coerceAtMost(.72)
        // Combine neural attacks with positive frame differences and use local peaks.
        var maxRise=0f;var maxAttack=0f
        for(i in note.indices)for(p in 0 until PITCHES){
            maxAttack=max(maxAttack,onset[i][p])
            if(i>=2)maxRise=max(maxRise,min(note[i][p]-note[i-1][p],note[i][p]-note[i-2][p]))
        }
        val inferred=Array(note.size){i->FloatArray(PITCHES){p->
            val rise=if(i>=2 && maxRise>1e-6f)min(note[i][p]-note[i-1][p],note[i][p]-note[i-2][p]).coerceAtLeast(0f)*maxAttack/maxRise else 0f
            max(onset[i][p],rise)
        }}
        val dt=HOP.toDouble()/RATE
        for(p in 0 until PITCHES){
            var start=-1;var last=-1;var total=0.0;var frames=0
            fun close(){
                if(start>=0 && last-start>=7){
                    val a=start*dt;val b=min(duration,(last+1)*dt)
                    if(b>a)result.add(Note(a,b,p+21,(total/frames.coerceAtLeast(1)).coerceIn(0.0,1.0)))
                }
                start=-1;last=-1;total=0.0;frames=0
            }
            for(i in note.indices){
                val value=note[i][p].toDouble()
                val attack=inferred[i][p]>=onsetThreshold && (i==0 || inferred[i][p]>inferred[i-1][p]) && (i==note.lastIndex || inferred[i][p]>=inferred[i+1][p])
                if(start>=0 && attack && i-start>=9)close()
                if(start<0 && (attack || value>=threshold+.16))start=i
                if(start>=0){
                    if(value>=threshold || attack){last=i;total+=value;frames++}
                    else if(i-last>5)close()
                }
            }
            close()
        }
        return result.sortedWith(compareBy<Note>{it.start}.thenByDescending{it.confidence})
    }
}
