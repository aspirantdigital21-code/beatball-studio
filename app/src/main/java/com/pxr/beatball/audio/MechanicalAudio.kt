package com.pxr.beatball.audio

import kotlin.math.*

/** Deterministic, low-level procedural foley. Event times refer to rendered video time. */
internal object MechanicalAudio {
    enum class Kind { WOOD, METAL, GLASS, TUBE, RUNG, ROLL, PIPE }
    data class Event(val time: Double, val kind: Kind, val strength: Float)

    private data class Voice(val duration: Double,val decay: Double,val f1: Double,val f2: Double,val noise: Double,val gain: Double)
    private fun voice(kind: Kind): Voice = when(kind) {
        Kind.WOOD -> Voice(.075,.018,520.0,1240.0,.45,.10)
        Kind.METAL -> Voice(.18,.052,1860.0,2910.0,.20,.085)
        Kind.GLASS -> Voice(.13,.038,2530.0,4110.0,.15,.075)
        Kind.TUBE -> Voice(.11,.028,360.0,970.0,.40,.09)
        Kind.RUNG -> Voice(.055,.014,2150.0,3370.0,.30,.055)
        Kind.ROLL -> Voice(.048,.012,440.0,830.0,.80,.018)
        Kind.PIPE -> Voice(.065,.020,680.0,1370.0,.55,.022)
    }

    /** Mixed mono PCM, using headroom rather than clipping the source music. */
    fun mix(music: FloatArray, sampleRate: Int, duration: Double, events: List<Event>,
            checkCancelled: () -> Unit = {}): FloatArray = mixChannels(music,sampleRate,duration,events,1,checkCancelled)

    fun mixChannels(music:FloatArray,sampleRate:Int,duration:Double,events:List<Event>,channels:Int,checkCancelled:()->Unit={}):FloatArray {
        require(sampleRate in 8000..192000 && duration.isFinite() && duration in 0.0..AudioDurationPolicy.MEDIA_SECONDS.toDouble() && channels in 1..2)
        val size=ceil(duration*sampleRate).toInt()
        val out=FloatArray(if(size==0)0 else AudioDurationPolicy.sampleCapacity(sampleRate,duration,channels))
        if(events.isEmpty()) {
            music.copyInto(out,endIndex=min(out.size,music.size))
            return out
        }
        val kernels=Kind.values().associateWith { kind ->
            val v=voice(kind)
            var rng=0x1234567 xor kind.ordinal
            var low=0.0
            FloatArray(ceil(v.duration*sampleRate).toInt()) { n ->
                rng=rng*1664525+1013904223
                val noise=((rng ushr 8)/16777216.0)*2.0-1.0
                low=low*.65+noise*.35
                val t=n.toDouble()/sampleRate
                val attack=min(1.0,t*3500.0)
                val release=min(1.0,(v.duration-t)*1000.0).coerceAtLeast(0.0)
                val tone=.65*sin(2*PI*v.f1*t)+.35*sin(2*PI*v.f2*t)
                (v.gain*attack*release*exp(-t/v.decay)*(tone*(1-v.noise)+(noise-low)*v.noise)).toFloat()
            }
        }
        for ((index,event) in events.withIndex()) {
            if(index%64==0) checkCancelled()
            if(!event.time.isFinite() || !event.strength.isFinite()) continue
            val start=(event.time*sampleRate).roundToInt()
            val kernel=kernels.getValue(event.kind)
            val gain=event.strength.coerceIn(0f,1f)
            for(k in max(0,-start) until min(kernel.size,size-start)) for(ch in 0 until channels) out[(start+k)*channels+ch]+=kernel[k]*gain
        }
        for(i in out.indices) {
            if(i%8192==0) checkCancelled()
            val original=music.getOrElse(i){0f}.coerceIn(-1f,1f)
            val fx=out[i].coerceIn(-.20f,.20f)
            // Preserve melody and timing; only reserve headroom where an effect overlaps.
            out[i]=original*(1f-abs(fx))+fx
        }
        return out
    }
}
