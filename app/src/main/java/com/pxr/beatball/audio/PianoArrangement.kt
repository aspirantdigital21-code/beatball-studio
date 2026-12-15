package com.pxr.beatball.audio

import com.pxr.beatball.engine.*
import java.io.File
import java.io.DataOutputStream
import java.io.BufferedOutputStream
import kotlin.math.*

/** The rendered audio, MIDI and physical contact map share one sample clock. */
internal object PianoArrangement {
    enum class Mode { PURE, FULL, CINEMATIC, ORIGINAL_PLUS_PIANO }
    enum class Voice { GRAND, SOFT, FELT, ELECTRIC }
    const val RATE=44100
    fun arrange(raw:List<BasicPitchPiano.Note>,duration:Double,mode:Mode,octave:Int=0,source:AudioDecoder.Pcm?=null):PocketScore{
        require(duration in .5..90.0)
        val samples=(duration*RATE).roundToLong()
        val sorted=raw.filter{it.pitch in 21..108 && it.start>=0 && it.end>it.start && it.start<duration && it.confidence.isFinite()}.sortedBy{it.start}
        val chosen=PianoMelodyCleaner.clean(sorted,mode==Mode.PURE)
        val dynamics=source?.let{PianoMelodyCleaner.Dynamics(it)}
        val notes=chosen.mapNotNull{n->
            val a=(n.start*RATE).roundToLong().coerceIn(0,samples-1)
            val b=(n.end*RATE).roundToLong().coerceIn(a+1,samples)
            if(b-a<RATE/35)return@mapNotNull null
            val p=(n.pitch+octave*12).coerceIn(21,108)
            val v=(dynamics?.velocity(n.start,n.end) ?: (35+82*n.confidence.coerceIn(0.0,1.0)).roundToInt()).coerceIn(28,120)
            PocketNote(a,b,p,v,"piano",0,PocketRole.MELODY,((p-64)/70.0).coerceIn(-.6,.6),0.0)
        }.sortedBy{it.startSample}
        require(notes.isNotEmpty()){"No confident piano notes found. Try a clearer melody or raise sensitivity."}
        val times=notes.map{it.startSample.toDouble()/RATE}.distinct().toDoubleArray()
        val bpm=if(times.size>=3)BeatDetector.bpm(times).coerceIn(50,180) else 120
        return PocketScore("Song to Piano",bpm,0L,RATE,samples,notes,emptyList(),false,"")
    }
    fun map(score:PocketScore):MusicMap{
        val notes=score.notes.groupBy{it.startSample}.toSortedMap().map{(sample,chord)->
            MusicalNote(sample.toDouble()/RATE,chord.maxOf{it.velocity}/127.0,MusicKind.MELODY)
        }
        val quiet=ArrayList<QuietSpan>()
        var end=0L
        val sustained=if(score.pedals.isEmpty())emptyMap() else PianoIntelligence.effectiveEnds(score)
        for(n in score.notes.sortedBy{it.startSample}){
            if(n.startSample-end>=RATE*.16)quiet.add(QuietSpan(end.toDouble()/RATE,n.startSample.toDouble()/RATE))
            end=max(end,sustained[n]?:n.endSample)
        }
        if(score.samples-end>=RATE*.16)quiet.add(QuietSpan(end.toDouble()/RATE,score.samples.toDouble()/RATE))
        return MusicMap(score.samples.toDouble()/RATE,notes,emptyList(),quiet,score.bpm,score)
    }
    fun timeline(map:MusicMap,path:PathStyle,seed:Long,design:PathDesign):Timeline{
        // Simultaneous chord notes share one landing. Dense note clusters
        // retain the strongest cue within a bounded physical contact window.
        val selected=ArrayList<MusicalNote>()
        var i=0
        while(i<map.notes.size){
            val a=map.notes[i]
            var j=i+1
            while(j<map.notes.size && map.notes[j].time-a.time<.26)j++
            val n=map.notes.subList(i,j).maxByOrNull{it.strength}!!
            selected.add(n)
            i=j
            while(i<map.notes.size && map.notes[i].time-n.time<.26)i++
        }
        require(selected.size>=2){"At least two separated notes are needed for a marble course."}
        return Timeline(selected.map{it.time}.toDoubleArray(),path,seed,selected.map{it.strength}.toDoubleArray(),music=map,pathDesign=design)
    }
    fun render(score:PocketScore,file:File,voice:Voice,mode:Mode,original:AudioDecoder.Pcm?=null,bank:SampledPiano?=null,check:()->Unit={}){
        val count=score.samples.toInt()
        val left=FloatArray(count);val right=FloatArray(count)
        val sustained=if(score.pedals.isEmpty())emptyMap() else PianoIntelligence.effectiveEnds(score)
        for(n in score.notes){
            check()
            val len=((sustained[n]?:n.endSample)-n.startSample).toInt()
            val tail=if(mode==Mode.CINEMATIC).45 else .13
            val stop=min(count-n.startSample.toInt(),len+(tail*RATE).toInt())
            val f=440*2.0.pow((n.pitch-69)/12.0)
            val gain=n.velocity/127.0*.26
            val recorded=if(voice!=Voice.ELECTRIC)bank?.voice(n.pitch) else null
            val partials=when(voice){Voice.GRAND->doubleArrayOf(1.0,.40,.20,.10,.06);Voice.SOFT->doubleArrayOf(1.0,.22,.09,.035);Voice.FELT->doubleArrayOf(1.0,.14,.04);Voice.ELECTRIC->doubleArrayOf(1.0,.12,.28,.04)}
            val gl=sqrt((1-n.pan)/2);val gr=sqrt((1+n.pan)/2)
            var filtered=0.0
            for(i in 0 until stop){
                if(i%8192==0)check()
                val t=i.toDouble()/RATE
                val envelope=min(1.0,t/.006)*exp(-t*(if(voice==Voice.FELT)2.4 else 1.5))*if(i<len)1.0 else exp(-(i-len).toDouble()/RATE/(tail/4))
                var y=0.0
                if(recorded!=null){
                    val pos=i*recorded.step
                    val j=pos.toInt()
                    if(j+1>=recorded.pcm.size)break
                    val v=recorded.pcm[j]+(recorded.pcm[j+1]-recorded.pcm[j])*(pos-j)
                    val brightness=when(voice){Voice.GRAND->.32;Voice.SOFT->.19;Voice.FELT->.10;else->.32}*(.5+n.velocity/127.0)
                    filtered+=brightness*(v-filtered)
                    val release=if(i<len)1.0 else exp(-(i-len).toDouble()/RATE/(tail/4))
                    y=(if(voice==Voice.GRAND)v*.70+filtered*.30 else filtered)*release*min(1.0,t/.002)
                    val p=n.startSample.toInt()+i
                    left[p]+=(y*gain*gl*2.2).toFloat();right[p]+=(y*gain*gr*2.2).toFloat()
                    continue
                }
                for(k in partials.indices){
                    val h=k+1.0;val freq=f*h*sqrt(1+.00016*h*h)
                    if(freq<RATE*.46)y+=partials[k]*sin(2*PI*freq*t)*exp(-t*k*.75)
                }
                val p=n.startSample.toInt()+i
                left[p]+=(y*envelope*gain*gl).toFloat();right[p]+=(y*envelope*gain*gr).toFloat()
            }
        }
        if(mode==Mode.CINEMATIC){
            for(i in count-1 downTo RATE/8){
                left[i]+=right[i-RATE/8]*.12f;right[i]+=left[i-RATE/8]*.12f
            }
        }
        if(mode==Mode.ORIGINAL_PLUS_PIANO && original!=null){
            for(i in 0 until count){
                if(i%8192==0)check()
                val x=i.toDouble()*original.sampleRate/RATE
                val j=x.toInt()
                val a=original.samples.getOrElse(j){0f};val b=original.samples.getOrElse(j+1){0f}
                val sample=(a+(b-a)*(x-j)).toFloat()*.48f
                left[i]=left[i]*.72f+sample;right[i]=right[i]*.72f+sample
            }
        }
        var peak=.01f
        for(i in 0 until count)peak=max(peak,max(abs(left[i]),abs(right[i])))
        val scale=.86f/peak
        BufferedOutputStream(file.outputStream()).use{out->
            fun tag(s:String)=out.write(s.toByteArray(Charsets.US_ASCII))
            fun u16(v:Int){out.write(v and 255);out.write(v ushr 8 and 255)}
            fun u32(v:Int){u16(v);u16(v ushr 16)}
            tag("RIFF");u32(36+count*4);tag("WAVE");tag("fmt ");u32(16);u16(1);u16(2)
            u32(RATE);u32(RATE*4);u16(4);u16(16);tag("data");u32(count*4)
            for(i in 0 until count){
                if(i%8192==0)check()
                val fade=min(1f,(count-1-i)/(RATE*.018f))
                u16((left[i]*scale*fade*32767).roundToInt().coerceIn(-32768,32767))
                u16((right[i]*scale*fade*32767).roundToInt().coerceIn(-32768,32767))
            }
        }
    }
    fun midi(score:PocketScore):ByteArray{
        val data=java.io.ByteArrayOutputStream()
        fun vlq(value:Int){var v=value;var b=v and 127;while(v ushr 7!=0){v=v ushr 7;b=(b shl 8) or ((v and 127) or 128)};while(true){data.write(b and 255);if(b and 128==0)break;b=b ushr 8}}
        data.write(byteArrayOf(0,0xff.toByte(),0x51,3,0x07,0xa1.toByte(),0x20,0,0xc0.toByte(),0))
        data class Event(val tick:Int,val status:Int,val key:Int,val value:Int,val order:Int)
        val events=score.notes.groupBy{it.pitch}.values.flatMap{group->
            val sorted=group.sortedBy{it.startSample}
            sorted.flatMapIndexed{i,n->
                val a=(n.startSample*2000.0/RATE).roundToInt()
                val next=sorted.getOrNull(i+1)?.startSample?:Long.MAX_VALUE
                val end=min(n.endSample,next)
                val b=(end*2000.0/RATE).roundToInt().coerceAtLeast(a+1)
                listOf(Event(a,0x90,n.pitch,n.velocity,3),Event(b,0x80,n.pitch,0,2))
            }
        }
        val pedalEvents=score.pedals.flatMap{p->listOf(Event((p.startSample*2000.0/RATE).roundToInt(),0xb0,64,127,1),Event((p.endSample*2000.0/RATE).roundToInt(),0xb0,64,0,0))}
        val ordered=(events+pedalEvents).sortedWith(compareBy<Event>{it.tick}.thenBy{it.order})
        var last=0
        for(e in ordered){vlq(e.tick-last);data.write(e.status);data.write(e.key);data.write(e.value);last=e.tick}
        vlq(((score.samples*2000.0/RATE).roundToInt()-last).coerceAtLeast(0));data.write(byteArrayOf(0xff.toByte(),0x2f,0))
        val out=java.io.ByteArrayOutputStream()
        DataOutputStream(out).use{d->d.writeBytes("MThd");d.writeInt(6);d.writeShort(0);d.writeShort(1);d.writeShort(1000);d.writeBytes("MTrk");d.writeInt(data.size());data.writeTo(d)}
        return out.toByteArray()
    }
}
