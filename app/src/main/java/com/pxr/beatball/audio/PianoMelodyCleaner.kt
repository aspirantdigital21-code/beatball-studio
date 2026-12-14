package com.pxr.beatball.audio

import kotlin.math.*

/** Preserve observed pitches and onsets; select a globally coherent lead
 * instead of independently taking the highest-confidence note in each chord. */
internal object PianoMelodyCleaner {
    fun clean(input:List<BasicPitchPiano.Note>,mono:Boolean):List<BasicPitchPiano.Note>{
        val sorted=input.filter{it.end-it.start>=.055 && it.confidence>=.24}.sortedBy{it.start}
        val groups=ArrayList<List<BasicPitchPiano.Note>>()
        var i=0
        while(i<sorted.size){
            var j=i+1
            while(j<sorted.size && sorted[j].start-sorted[i].start<.045)j++
            val cluster=sorted.subList(i,j)
            val filtered=cluster.filter{n->cluster.none{m->m.pitch==n.pitch-12 && m.confidence>n.confidence+.22 && abs(m.end-n.end)<.12}}
            groups.add(filtered.ifEmpty{cluster});i=j
        }
        if(groups.isEmpty())return emptyList()
        if(!mono)return groups.flatMap{g->
            val peak=g.maxOf{it.confidence}
            g.filter{it.confidence>=max(.24,peak*.50)}.sortedByDescending{it.confidence}.take(6)
        }.sortedBy{it.start}
        val costs=ArrayList<DoubleArray>()
        val back=ArrayList<IntArray>()
        for(k in groups.indices){
            val g=groups[k];val c=DoubleArray(g.size);val prev=IntArray(g.size){-1}
            for(j in g.indices){
                val n=g[j]
                val local=1.8*n.confidence+.004*(n.pitch-60)+.10*min(.5,n.end-n.start)
                if(k==0)c[j]=local
                else{
                    val old=groups[k-1]
                    var best=Double.NEGATIVE_INFINITY
                    for(p in old.indices){
                        val m=old[p];val gap=max(0.0,n.start-m.end)
                        val jump=abs(n.pitch-m.pitch)
                        val penalty=(.025*jump+.065*max(0,jump-7))*exp(-gap*2.5)
                        val value=costs[k-1][p]+local-penalty
                        if(value>best){best=value;prev[j]=p}
                    }
                    c[j]=best
                }
            }
            costs.add(c);back.add(prev)
        }
        var j=costs.last().indices.maxByOrNull{costs.last()[it]}!!
        val path=ArrayList<BasicPitchPiano.Note>()
        for(k in groups.indices.reversed()){path.add(groups[k][j]);j=back[k][j]}
        path.reverse()
        return path.mapIndexedNotNull{k,n->
            val end=min(n.end,path.getOrNull(k+1)?.start?:n.end)
            if(end-n.start<.035)null else n.copy(end=end)
        }
    }
    class Dynamics(pcm:AudioDecoder.Pcm){
        private val hop=(pcm.sampleRate/100).coerceAtLeast(1)
        private val energy=DoubleArray((pcm.samples.size+hop-1)/hop){i->
            val a=i*hop;val b=min(a+hop,pcm.samples.size)
            var sum=0.0
            for(k in a until b){val x=pcm.samples[k].toDouble();sum+=x*x}
            sqrt(sum/(b-a).coerceAtLeast(1))
        }
        private val reference=energy.sortedArray().let{if(it.isEmpty())1.0 else it[(it.lastIndex*.90).toInt()].coerceAtLeast(.0001)}
        fun velocity(start:Double,end:Double):Int{
            if(energy.isEmpty())return 75
            val a=(start*100).toInt().coerceIn(0,energy.lastIndex)
            val b=(min(end,start+.10)*100).toInt().coerceIn(a,energy.lastIndex)
            val rms=(a..b).maxOf{energy[it]}/reference
            return (38+73*sqrt(rms.coerceIn(0.0,1.25))).roundToInt().coerceIn(28,120)
        }
    }
}
