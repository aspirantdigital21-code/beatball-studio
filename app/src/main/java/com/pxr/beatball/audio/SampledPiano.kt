package com.pxr.beatball.audio

import android.content.Context
import kotlin.math.*

/** Compact Salamander Yamaha C5 bank, repitched between sampled keys.
 * Samples: Alexander Holm, CC BY 3.0, Tone.js compact distribution.
 * Single recorded velocity layer; dynamics are gain and filter shaped. */
internal class SampledPiano(private val samples:Map<Int,FloatArray>){
    data class Voice(val pcm:FloatArray,val step:Double)
    fun voice(pitch:Int):Voice{
        val root=samples.keys.minByOrNull{abs(it-pitch)} ?: error("No piano sample bank")
        return Voice(requireNotNull(samples[root]),22050.0/44100*2.0.pow((pitch-root)/12.0))
    }
    companion object {
        fun load(context:Context,check:()->Unit={}):SampledPiano{
            val bank=LinkedHashMap<Int,FloatArray>()
            for(p in 21..108 step 3){
                check()
                val raw=context.assets.open("piano/samples/$p.pcm").use{it.readBytes()}
                require(raw.size>=4410 && raw.size%2==0){"Invalid sampled piano key $p"}
                bank[p]=FloatArray(raw.size/2){i->
                    ((raw[2*i].toInt() and 255) or ((raw[2*i+1].toInt() and 255) shl 8)).toShort()/32768f
                }
            }
            return SampledPiano(bank)
        }
    }
}
