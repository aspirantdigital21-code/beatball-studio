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
        val magnitudes=Array(count){FloatArray(half)}
        val re=FloatArray(n);val im=FloatArray(n)
        fun spectrum(i:Int){
            val start=i*hop-n/2
            for(k in 0 until n){re[k]=audio.getOrElse(start+k){0f}*win[k];im[k]=0f}
            Fft.transform(re,im)
        }
        for(i in 0 until count){
            if(i%16==0)check()
            spectrum(i)
            for(k in 0 until half)magnitudes[i][k]=hypot(re[k],im[k])
        }
        val out=FloatArray(audio.size);val weight=FloatArray(audio.size)
        val timeValues=FloatArray(9);val freqValues=FloatArray(13)
        for(i in 0 until count){
            if(i%8==0)check()
            spectrum(i)
            for(k in 0 until half){
                for(j in timeValues.indices)timeValues[j]=magnitudes[(i+j-4).coerceIn(0,count-1)][k]
                for(j in freqValues.indices)freqValues[j]=magnitudes[i][(k+j-6).coerceIn(0,half-1)]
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
