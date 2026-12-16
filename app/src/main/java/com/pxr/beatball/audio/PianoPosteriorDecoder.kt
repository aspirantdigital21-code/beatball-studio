package com.pxr.beatball.audio

import kotlin.math.*

/** Onset-first decoder adapted from Spotify Basic Pitch 0.4.0 note_creation.py
 * (Copyright 2022 Spotify AB, Apache-2.0). Absolute frame grid comes from
 * BeatBall's window stitching. Residual region recovery is bounded by a single
 * scan per pitch, rather than repeated whole-matrix argmax. */
internal object PianoPosteriorDecoder {
    fun decode(frames:Array<FloatArray>,onsets:Array<FloatArray>,duration:Double,sensitivity:Int,contour:Array<ByteArray>?=null,check:()->Unit={}):List<BasicPitchPiano.Note>{
        require(frames.size==onsets.size && frames.all{it.size==88} && onsets.all{it.size==88})
        if(frames.isEmpty())return emptyList()
        val threshold=(.30-(sensitivity.coerceIn(0,100)-50)*.002).coerceIn(.20,.40)
        val attackThreshold=(.50-(sensitivity.coerceIn(0,100)-50)*.003).coerceIn(.35,.65)
        require(contour==null || contour.size==frames.size && contour.all{it.size==88})
        val tolerance=8;val minLength=7
        val count=frames.size
        // One bit per suppressed bin, rather than a second full float matrix.
        val suppressed=Array(88){java.util.BitSet(count)}
        fun energy(i:Int,p:Int)=if(suppressed[p][i])0f else frames[i][p]
        val nextAttack=IntArray(88){count}
        val result=ArrayList<BasicPitchPiano.Note>()
        var maxRise=0f;var maxAttack=0f
        fun rise(i:Int,p:Int)=if(i>=2)min(frames[i][p]-frames[i-1][p],frames[i][p]-frames[i-2][p]).coerceAtLeast(0f)else 0f
        for(i in frames.indices){if(i%256==0)check();for(p in 0..87){maxRise=max(maxRise,rise(i,p));maxAttack=max(maxAttack,onsets[i][p])}}
        fun onset(i:Int,p:Int):Float=if(i !in frames.indices)0f else max(onsets[i][p],if(maxRise>1e-6f)rise(i,p)*maxAttack/maxRise else 0f)
        fun emit(a:Int,b:Int,p:Int,explicit:Boolean=false):Boolean {
            val length=b-a
            if(length<(if(explicit)2 else minLength))return false
            val start=a*256/22050.0;val end=min(duration,b*256/22050.0)
            if(end<=start)return false
            var sum=0.0
            for(i in a until b)sum+=frames[i][p]
            val confidence=(sum/length).coerceIn(0.0,1.0)
            if(length<minLength && confidence<.50)return false
            result.add(BasicPitchPiano.Note(start,end,p+21,confidence))
            suppressed[p].set(a,b)
            for(i in a until b){
                // Never erase a neighboring strong independent attack.
                for(q in max(0,p-1)..min(87,p+1))if(q!=p && frames[i][q]<frames[i][p]*.55f && onsets[i][q]<attackThreshold) suppressed[q].set(i)
            }
            return true
        }
        for(a in frames.indices.reversed()){
            if(a%256==0)check()
            for(p in 0..87){
                val attack=onset(a,p)
                if(attack<attackThreshold || attack<=onset(a-1,p) || attack<onset(a+1,p) || energy(a,p)<threshold*.6)continue
                val limit=nextAttack[p]
                if(a>=limit)continue
                val explicit=onsets[a][p]>=max(.65,attackThreshold+.10)
                var end=a+1;var gap=0
                while(end<limit && gap<tolerance){
                    if(energy(end,p)<threshold)gap++ else gap=0
                    end++
                }
                if(emit(a,end-gap,p,explicit))nextAttack[p]=a
            }
        }
        for(p in 0..87){
            check()
            var a=0
            while(a<count){
                if(energy(a,p)<threshold){a++;continue}
                var end=a+1;var gap=0;var peak=energy(a,p)
                while(end<count && gap<tolerance){
                    peak=max(peak,energy(end,p))
                    if(energy(end,p)<threshold)gap++ else gap=0
                    end++
                }
                if(peak>=threshold+.16)emit(a,end-gap,p)
                a=end
            }
        }
        val ordered=result.sortedWith(compareBy<BasicPitchPiano.Note>{it.start}.thenByDescending{it.confidence})
        if(contour==null)return ordered
        // Reject only well-supported octave leakage: overlapping lower note,
        // weaker confidence AND weaker independent attack AND weak contour.
        // Never shift pitches, and keep genuine octave chords.
        val byPitch=ordered.groupBy{it.pitch}
        fun evidence(n:BasicPitchPiano.Note):Pair<Double,Double>{
            val p=n.pitch-21
            val a=(n.start*22050/256).roundToInt().coerceIn(0,count-1)
            val b=(n.end*22050/256).roundToInt().coerceIn(a+1,count)
            var attack=0.0;var strength=0.0
            for(i in max(0,a-1) until min(count,a+3))attack=max(attack,onsets[i][p].toDouble())
            for(i in a until b)strength+=(contour[i][p].toInt() and 255)/255.0
            return attack to strength/(b-a)
        }
        return ordered.filter{n->
            val candidates=byPitch[n.pitch-12].orEmpty()
            val k=candidates.binarySearchBy(n.start-.025){it.start}
            var i=if(k>=0)k else -k-1
            var leakage=false
            val (attack,strength)=evidence(n)
            while(i<candidates.size && candidates[i].start<=n.start+.025){
                val m=candidates[i++]
                if(m.confidence<n.confidence+.12 || abs(m.end-n.end)>.09)continue
                val (lowerAttack,lowerStrength)=evidence(m)
                if(lowerStrength>=.45 && strength<lowerStrength*.48 && attack<.55 && attack<lowerAttack*.70){leakage=true;break}
            }
            !leakage
        }
    }
}
