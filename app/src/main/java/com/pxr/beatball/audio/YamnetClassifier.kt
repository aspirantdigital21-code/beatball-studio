package com.pxr.beatball.audio

import android.content.Context
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Real YAMNet classifier; descriptive evidence only, never changes pitch or score. */
internal object YamnetClassifier {
    const val RATE=16000
    const val WINDOW=15600
    const val CLASSES=521
    data class Label(val name:String,val score:Double)
    fun classify(context:Context,pcm:AudioDecoder.Pcm,check:()->Unit={}):List<Label>{
        require(pcm.sampleRate>0 && pcm.samples.isNotEmpty())
        val labels=context.assets.open("piano/yamnet_labels.txt").bufferedReader().use{it.readLines()}
        require(labels.size==CLASSES)
        val bytes=context.assets.open("piano/yamnet.tflite").use{it.readBytes()}
        val model=ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply{put(bytes);rewind()}
        val audio=FloatArray((pcm.samples.size.toDouble()*RATE/pcm.sampleRate).roundToInt().coerceAtLeast(1)){i->
            val p=i*pcm.sampleRate.toDouble()/RATE;val a=p.toInt().coerceAtMost(pcm.samples.lastIndex)
            val b=min(a+1,pcm.samples.lastIndex)
            (pcm.samples[a]+(pcm.samples[b]-pcm.samples[a])*(p-a)).toFloat().coerceIn(-1f,1f)
        }
        val scores=DoubleArray(CLASSES);var count=0
        Interpreter(model,Interpreter.Options().setNumThreads(2)).use{interpreter->
            require(interpreter.inputTensorCount==1 && interpreter.outputTensorCount==1)
            require(interpreter.getInputTensor(0).numElements()==WINDOW && interpreter.getOutputTensor(0).numElements()==CLASSES)
            require(interpreter.getInputTensor(0).dataType()==org.tensorflow.lite.DataType.FLOAT32 && interpreter.getOutputTensor(0).dataType()==org.tensorflow.lite.DataType.FLOAT32)
            val input=ByteBuffer.allocateDirect(WINDOW*4).order(ByteOrder.nativeOrder())
            val output=ByteBuffer.allocateDirect(CLASSES*4).order(ByteOrder.nativeOrder())
            // At most 12 evenly spaced windows, independent of track length.
            val windows=min(12,ceil(audio.size.toDouble()/WINDOW).toInt()).coerceAtLeast(1)
            for(i in 0 until windows){
                check();val start=if(windows==1)0 else ((audio.size-WINDOW).coerceAtLeast(0).toLong()*i/(windows-1)).toInt()
                var energy=0.0
                input.clear();output.clear()
                for(j in 0 until WINDOW){val x=audio.getOrElse(start+j){0f};input.putFloat(x);energy+=x*x}
                if(energy/WINDOW<1e-8)continue
                input.rewind();interpreter.run(input,output);output.rewind()
                for(k in 0 until CLASSES){val x=output.float;require(x.isFinite());scores[k]+=x.coerceIn(0f,1f).toDouble()}
                count++
            }
        }
        if(count==0)return emptyList()
        return labels.indices.sortedByDescending{scores[it]}.take(5).map{Label(labels[it],scores[it]/count)}
    }
}
