package com.pxr.beatball.audio

import kotlin.math.*

/** Onset-first decoder adapted from Spotify Basic Pitch 0.4.0 note_creation.py
 * (Copyright 2022 Spotify AB, Apache-2.0). Absolute frame grid comes from
 * BeatBall's window stitching. Residual region recovery is bounded by a single
 * scan per pitch, rather than repeated whole-matrix argmax. */
internal object PianoPosteriorDecoder {
    fun decode(frames:Array<FloatArray>,onsets:Array<FloatArray>,duration:Double,sensitivity:Int):List<BasicPitchPiano.Note>{
        require(frames.size==onsets.size && frames.all{it.size==88} && onsets.all{it.size==88})
        if(frames.isEmpty())return emptyList()
        val threshold=(.30-(sensitivity.coerceIn(0,100)-50)*.002).coerceIn(.20,.40)
        val attackThreshold=(.50-(sensitivity.coerceIn(0,100)-50)*.003).coerceIn(.35,.65)
        val tolerance=8;val minLength=7
        val count=frames.size
        val energy=Array(count){frames[it].copyOf()}
        val result=ArrayList<BasicPitchPiano.Note>()
        var maxRise=0f;var maxAttack=0f
        fun rise(i:Int,p:Int)=if(i>=2)min(frames[i][p]-frames[i-1][p],frames[i][p]-frames[i-2][p]).coerceAtLeast(0f)else 0f
        for(i in frames.indices)for(p in 0..87){maxRise=max(maxRise,rise(i,p));maxAttack=max(maxAttack,onsets[i][p])}
        fun onset(i:Int,p:Int):Float=if(i !in frames.indices)0f else max(onsets[i][p],if(maxRise>1e-6f)rise(i,p)*maxAttack/maxRise else 0f)
        fun emit(a:Int,b:Int,p:Int){
            if(b-a<minLength)return
            val start=a*256/22050.0;val end=min(duration,b*256/22050.0)
            if(end<=start)return
            val confidence=(a until b).map{frames[it][p].toDouble()}.average().coerceIn(0.0,1.0)
            result.add(BasicPitchPiano.Note(start,end,p+21,confidence))
            for(i in a until b){
                energy[i][p]=0f
                // Suppress weak neighboring-bin leakage, not independent strong chord notes.
                for(q in max(0,p-1)..min(87,p+1))if(q!=p && frames[i][q]<frames[i][p]*.55f)energy[i][q]=0f
            }
        }
        for(a in frames.indices.reversed())for(p in 0..87){
            val attack=onset(a,p)
            if(attack<attackThreshold || attack<=onset(a-1,p) || attack<onset(a+1,p) || energy[a][p]<threshold*.6)continue
            var end=a+1;var gap=0
            while(end<count && gap<tolerance){
                if(energy[end][p]<threshold)gap++ else gap=0
                end++
            }
            emit(a,end-gap,p)
        }
        for(p in 0..87){
            var a=0
            while(a<count){
                if(energy[a][p]<threshold){a++;continue}
                var end=a+1;var gap=0;var peak=energy[a][p]
                while(end<count && gap<tolerance){
                    peak=max(peak,energy[end][p])
                    if(energy[end][p]<threshold)gap++ else gap=0
                    end++
                }
                if(peak>=threshold+.16)emit(a,end-gap,p)
                a=end
            }
        }
        return result.sortedWith(compareBy<BasicPitchPiano.Note>{it.start}.thenByDescending{it.confidence})
    }
}
