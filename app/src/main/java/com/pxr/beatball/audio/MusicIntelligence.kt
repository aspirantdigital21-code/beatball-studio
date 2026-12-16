package com.pxr.beatball.audio

import kotlin.math.*

enum class MusicMode { COMBINED, MELODY, RHYTHM, INSTRUMENTAL }
enum class MusicKind { PHRASE, MELODY, BASS, PERCUSSION, ATTACK, DROP }
data class MusicalNote(val time:Double,val strength:Double,val kind:MusicKind)
data class MusicalFrame(val time:Double,val energy:Double,val pitchHz:Double,val tonal:Double,val rhythm:Double,val quiet:Boolean,val energyTrend:Double=0.0)
data class QuietSpan(val start:Double,val end:Double)
data class MusicMap(val duration:Double,val notes:List<MusicalNote>,val frames:List<MusicalFrame>,val silence:List<QuietSpan>,val tempoBpm:Int=0, val pocketScore:PocketScore?=null) {
    fun frameAt(t:Double):MusicalFrame? {
        if(frames.isEmpty()) return null
        val k=frames.binarySearchBy(t){it.time}
        return frames[(if(k>=0) k else -k-2).coerceIn(0,frames.lastIndex)]
    }
    /** Keep the detected source event clock independent of sensitivity and contact selection. */
    fun visualNotes():List<MusicalNote> = if(pocketScore!=null && PianoContactPlan.isPiano(this))
        PianoContactPlan.visualNotes(pocketScore) else notes

    fun quietAt(t:Double):Boolean= silence.any{t>=it.start && t<it.end} || frameAt(t)?.quiet==true

    data class Energy(val level:Double,val trend:Double,val tonal:Double,val rhythm:Double)
    fun energyAround(a:Double,b:Double):Energy {
        var level=0.0;var trend=0.0;var tonal=0.0;var rhythm=0.0;var total=0.0
        for(i in 1..7){
            val u=i/8.0;val w=.5-.5*cos(2*PI*u)
            val f=frameAt(a+(b-a)*u)?:continue
            level+=f.energy*w;trend+=f.energyTrend*w;tonal+=f.tonal*w;rhythm+=f.rhythm*w;total+=w
        }
        return if(total==0.0) Energy(.45,0.0,0.0,0.0) else Energy(level/total,trend/total,tonal/total,rhythm/total)
    }
    fun quietBetween(a:Double,b:Double):Boolean=silence.any{it.start<b-.07 && it.end>a+.07}
    fun select(mode:MusicMode,sensitivity:Int):List<MusicalNote> {
        if(frames.isEmpty()) return notes
        val threshold=.16+(100-sensitivity.coerceIn(0,100))*.0045
        val result=notes.filter { n ->
            val deepSilence=pocketScore!=null && silence.any { n.time>it.start+.04 && n.time<it.end-.04 }
            !deepSilence && (n.kind==MusicKind.PHRASE || (n.strength>=threshold && when(mode) {
                MusicMode.COMBINED -> true
                MusicMode.MELODY -> n.kind==MusicKind.MELODY
                MusicMode.RHYTHM -> n.kind==MusicKind.BASS || n.kind==MusicKind.PERCUSSION || n.kind==MusicKind.DROP
                MusicMode.INSTRUMENTAL -> pocketScore!=null || n.kind!=MusicKind.MELODY
            }))
        }
        fun priority(n:MusicalNote):Double = n.strength + if(pocketScore==null) 0.0 else when(n.kind) {
            MusicKind.DROP -> .25; MusicKind.BASS,MusicKind.PERCUSSION -> .12; MusicKind.MELODY -> .09; else -> 0.0
        }
        val merged=ArrayList<MusicalNote>()
        for(n in result.sortedBy{it.time}) {
            val p=merged.lastOrNull()
            if(p!=null && n.time-p.time<.045) {
                if(n.kind==MusicKind.PHRASE || (p.kind!=MusicKind.PHRASE && priority(n)>priority(p))) merged[merged.lastIndex]=n
            } else merged.add(n)
        }
        return merged
    }
}

/** Offline mixed-PCM spectral analysis. Dominant tonal pitch is a melody proxy,
 * not a separated singer stem; percussive/bass bands are likewise estimates.
 * All note and phrase timestamps refer to the unmodified source audio clock. */
object MusicIntelligence {
    private const val N=1024
    fun analyze(pcm:FloatArray,rate:Int,check:()->Unit={}):MusicMap {
        require(rate>0)
        val duration=pcm.size.toDouble()/rate
        if(pcm.isEmpty()) return MusicMap(duration,emptyList(),emptyList(),emptyList())
        val stride=(rate/16000).coerceAtLeast(1)
        val sr=rate.toDouble()/stride
        val samples=FloatArray((pcm.size+stride-1)/stride) { i ->
            var total=0.0;var n=0
            for(j in 0 until stride) if(i*stride+j<pcm.size) {total+=pcm[i*stride+j];n++}
            (total/n.coerceAtLeast(1)).toFloat()
        }
        val hop=(sr*.010).roundToInt().coerceAtLeast(1)
        val count=(samples.size+hop-1)/hop
        val times=DoubleArray(count){min(duration,it*hop/sr)}
        val rms=DoubleArray(count);val bass=DoubleArray(count);val mid=DoubleArray(count);val high=DoubleArray(count)
        val pitch=DoubleArray(count);val tonal=DoubleArray(count)
        val win=FloatArray(N){(.5-.5*cos(2*PI*it/(N-1))).toFloat()}
        val re=FloatArray(N);val im=FloatArray(N);val prev=DoubleArray(N/2);val mag=DoubleArray(N/2)
        for(i in 0 until count) {
            if(i%128==0) check()
            val center=i*hop
            var power=0.0
            for(j in 0 until hop) {val x=samples.getOrElse(center+j-hop/2){0f}.toDouble();power+=x*x}
            rms[i]=sqrt(power/hop)
            for(j in 0 until N) {re[j]=samples.getOrElse(center+j-N/2){0f}*win[j];im[j]=0f}
            Fft.transform(re,im)
            var total=0.0
            for(k in 1 until N/2) {
                val v=hypot(re[k].toDouble(),im[k].toDouble())
                mag[k]=v;total+=v
                val log=ln1p(v)
                val d=max(0.0,log-prev[k]);prev[k]=log
                when {k*sr/N<180 -> bass[i]+=d
                    k*sr/N<2200 -> mid[i]+=d
                    else -> high[i]+=d}
            }
            val lo=ceil(100*N/sr).toInt().coerceAtLeast(2)
            val hi=floor(1000*N/sr).toInt().coerceAtMost(N/2-2)
            var best=0;var score=0.0
            for(k in lo..hi) {
                if(mag[k]<mag[k-1] || mag[k]<mag[k+1]) continue
                var h=mag[k]
                for(m in 2..4) if(k*m<N/2-1) h+=max(mag[k*m],max(mag[k*m-1],mag[k*m+1]))/m
                if(h>score) {score=h;best=k}
            }
            if(best>0 && total>1e-7) {
                val a=mag[best-1];val b=mag[best];val c=mag[best+1]
                val den=a-2*b+c
                val frac=if(abs(den)>1e-8) (.5*(a-c)/den).coerceIn(-.5,.5) else 0.0
                pitch[i]=(best+frac)*sr/N
                tonal[i]=(score/total).coerceIn(0.0,1.0)
            }
        }
        val peak=rms.maxOrNull()?.coerceAtLeast(1e-9) ?: 1.0
        val quiet=BooleanArray(count){rms[it]<max(.00035,peak*.022)}
        val spans=ArrayList<QuietSpan>()
        var q=0
        while(q<count) {
            if(!quiet[q]) {q++;continue}
            val start=q
            while(q<count && quiet[q]) q++
            if((q-start)*hop/sr>=.16) spans.add(QuietSpan(times[start],if(q<count) times[q] else duration))
        }
        fun normal(a:DoubleArray):DoubleArray {
            val sorted=a.sortedArray()
            val scale=sorted[(sorted.size*.94).toInt().coerceIn(0,sorted.lastIndex)].coerceAtLeast(.05)
            return DoubleArray(a.size){(a[it]/scale).coerceIn(0.0,2.0)}
        }
        val low=normal(bass);val middle=normal(mid);val top=normal(high)
        val rhythm=DoubleArray(count){max(low[it],top[it])}
        val prefix=DoubleArray(count+1)
        for(i in rms.indices) prefix[i+1]=prefix[i]+rms[i]/peak
        fun mean(a:Int,b:Int):Double {val l=a.coerceIn(0,count);val r=b.coerceIn(l,count);return (prefix[r]-prefix[l])/(r-l).coerceAtLeast(1)}
        val trend=DoubleArray(count){i->mean(i,i+25)-mean(i-60,i-15)}
        val candidates=ArrayList<MusicalNote>()
        fun add(i:Int,k:MusicKind,s:Double) {
            if(i in times.indices && !quiet[i] && s.isFinite()) candidates.add(MusicalNote(times[i],s.coerceIn(.05,1.0),k))
        }
        for(i in 1 until count-1) {
            if(quiet[i]) continue
            val p=max(low[i],max(middle[i],top[i]))
            val prevPeak=max(low[i-1],max(middle[i-1],top[i-1]))
            val nextPeak=max(low[i+1],max(middle[i+1],top[i+1]))
            if(p>=.48 && p>prevPeak && p>=nextPeak) {
                var avg=0.0;val start=max(0,i-20)
                for(j in start until i) avg+=max(low[j],max(middle[j],top[j]))
                avg/=(i-start).coerceAtLeast(1)
                if(p>avg+.24) {
                    val kind=when {
                        low[i]>=middle[i]*.90 && low[i]>=top[i] -> MusicKind.BASS
                        top[i]>middle[i]*.83 -> MusicKind.PERCUSSION
                        tonal[i]>.27 -> MusicKind.MELODY
                        else -> MusicKind.ATTACK
                    }
                    add(i,kind,.28+.39*p)
                    if(i>30 && p>1.25 && trend[i]>.19 && (kind==MusicKind.BASS || kind==MusicKind.PERCUSSION)) add(i,MusicKind.DROP,1.0)
                }
            }
            if(i>=3 && i+2<count && tonal[i]>.27 && pitch[i]>0 && pitch[i-3]>0 &&
                tonal[i+2]>.27 && abs(12*ln(pitch[i]/pitch[i-3])/ln(2.0))>.70 &&
                abs(12*ln(pitch[i+2]/pitch[i])/ln(2.0))<.50) add(i,MusicKind.MELODY,.35+.60*tonal[i])
        }
        val first=quiet.indexOfFirst{!it}
        if(first>=0) add(first,MusicKind.PHRASE,1.0)
        for(span in spans) {
            val i=(span.end*sr/hop).roundToInt().coerceIn(0,count-1)
            if(!quiet[i]) add(i,MusicKind.PHRASE,1.0)
        }
        // Merge near-coincident candidates without manufacturing periodic beats.
        val notes=ArrayList<MusicalNote>()
        for(n in candidates.sortedBy{it.time}) {
            val j=notes.indexOfLast{it.kind==n.kind}
            val p=notes.getOrNull(j)
            if(p!=null && n.time-p.time<.045) {
                if(n.strength>p.strength) notes[j]=n
            } else notes.add(n)
        }
        val frames=times.indices.map{i->MusicalFrame(times[i],(rms[i]/peak).coerceIn(0.0,1.0),pitch[i],tonal[i],rhythm[i].coerceIn(0.0,1.0),quiet[i],trend[i])}
        val ordered=notes.sortedBy{it.time}
        val rhythmTimes=ordered.filter{it.kind==MusicKind.BASS || it.kind==MusicKind.PERCUSSION}.map{it.time}.distinct().toDoubleArray()
        return MusicMap(duration,ordered,frames,spans,BeatDetector.bpm(rhythmTimes))
    }

    /** Exact score notes are available for generated tracks; not a vocal analysis. */
    fun fromScore(beats:DoubleArray,weights:DoubleArray,duration:Double):MusicMap =
        MusicMap(duration,beats.mapIndexed{i,t->MusicalNote(t,weights.getOrElse(i){1.0},if(i==0) MusicKind.PHRASE else MusicKind.ATTACK)},emptyList(),emptyList())
}
