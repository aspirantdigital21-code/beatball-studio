package com.pxr.beatball.audio

import kotlin.math.*

/** Offline harmonic/percussive soft mask. This is DSP, not vocal stem
 * separation. The original sample clock and duration remain unchanged. */
internal object PianoHarmonicFocus {
    enum class Mode { FULL_MIX, HARMONIC, LEAD_RANGE, BASS_RANGE }
    fun filter(pcm:AudioDecoder.Pcm,mode:Mode,check:()->Unit={}):AudioDecoder.Pcm{
        if(mode==Mode.FULL_MIX)return pcm
        val audio=BasicPitchPiano.resample(pcm.samples,pcm.sampleRate)
        val n=2048;val hop=512
        val count=(audio.size+hop-1)/hop+1
        val half=n/2+1
        val win=FloatArray(n){(.5-.5*cos(2*PI*it/n)).toFloat()}
        // Nine-frame rolling complex spectrum cache: exactly one forward
        // FFT per frame, bounded scratch regardless of track duration.
        val slots=9
        val cacheRe=Array(slots){FloatArray(n)}
        val cacheIm=Array(slots){FloatArray(n)}
        val magnitudes=Array(slots){FloatArray(half)}
        val tags=IntArray(slots){-1}
        val re=FloatArray(n);val im=FloatArray(n)
        fun spectrum(i:Int){
            val slot=i%slots
            if(tags[slot]==i)return
            val r=cacheRe[slot];val m=cacheIm[slot]
            val start=i*hop-n/2
            for(k in 0 until n){r[k]=audio.getOrElse(start+k){0f}*win[k];m[k]=0f}
            Fft.transform(r,m)
            for(k in 0 until half)magnitudes[slot][k]=hypot(r[k],m[k])
            tags[slot]=i
        }
        val out=FloatArray(audio.size);val weight=FloatArray(audio.size)
        val timeValues=FloatArray(9);val freqValues=FloatArray(13)
        for(i in 0 until count){
            if(i%8==0)check()
            for(j in max(0,i-4)..min(count-1,i+4))spectrum(j)
            cacheRe[i%slots].copyInto(re);cacheIm[i%slots].copyInto(im)
            for(k in 0 until half){
                for(j in timeValues.indices)timeValues[j]=magnitudes[(i+j-4).coerceIn(0,count-1)%slots][k]
                for(j in freqValues.indices)freqValues[j]=magnitudes[i%slots][(k+j-6).coerceIn(0,half-1)]
                timeValues.sort();freqValues.sort()
                val harmonic=timeValues[4].toDouble()
                val percussion=freqValues[6].toDouble()
                val mask=harmonic*harmonic/(harmonic*harmonic+percussion*percussion+1e-12)
                val hz=k*BasicPitchPiano.RATE.toDouble()/n
                val band=when(mode){
                    Mode.LEAD_RANGE->(hz/150).coerceIn(0.0,1.0)*(2400/hz.coerceAtLeast(1.0)).coerceIn(0.0,1.0)
                    Mode.BASS_RANGE->(hz/40).coerceIn(0.0,1.0)*(190/hz.coerceAtLeast(1.0)).pow(2).coerceIn(0.0,1.0)
                    else->1.0
                }
                val gain=(.08+.92*mask)*band
                re[k]=(re[k]*gain).toFloat();im[k]=(im[k]*gain).toFloat()
                if(k>0 && k<n/2){re[n-k]=re[k];im[n-k]=-im[k]}
            }
            for(k in im.indices)im[k]=-im[k]
            Fft.transform(re,im)
            val start=i*hop-n/2
            for(k in 0 until n){
                val j=start+k
                if(j in out.indices){out[j]+=re[k]/n*win[k];weight[j]+=win[k]*win[k]}
            }
        }
        for(i in out.indices)out[i]/=weight[i].coerceAtLeast(1e-5f)
        return AudioDecoder.Pcm(out,BasicPitchPiano.RATE)
    }
}
