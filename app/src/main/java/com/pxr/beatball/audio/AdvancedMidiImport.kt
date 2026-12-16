package com.pxr.beatball.audio

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import kotlin.math.*

/** Import model-generated SMF 0/1 as a piano score, without legacy intro or
 * attack thinning. Tempo map applies across tracks; channel 10 is percussion.
 * Sustain is global in our piano renderer, so only single-channel sources
 * retain CC64, avoiding false sustain across independent instrument tracks. */
internal object AdvancedMidiImport {
    const val MAX_BYTES=8*1024*1024
    data class Imported(val score:PocketScore,val discarded:Int,val pedalOmitted:Boolean)
    private data class Event(val tick:Long,val track:Int,val order:Int,val status:Int,val a:Int,val b:Int)
    private data class Tempo(val tick:Long,val us:Int)
    private data class Key(val track:Int,val channel:Int,val pitch:Int)
    private data class Start(val tick:Long,val velocity:Int,val program:Int)
    fun load(context:Context,uri:Uri,check:()->Unit={}):Imported{
        val bytes=requireNotNull(context.contentResolver.openInputStream(uri)).use{input->
            val out=ByteArrayOutputStream();val buf=ByteArray(65536)
            while(true){check();val n=input.read(buf);if(n<0)break;require(out.size()+n<=MAX_BYTES){"MIDI exceeds 8 MiB"};out.write(buf,0,n)}
            out.toByteArray()
        }
        return parse(bytes,check)
    }
    fun parse(data:ByteArray,check:()->Unit={}):Imported{
        require(data.size in 14..MAX_BYTES){"Invalid MIDI size"}
        var pos=0;var limit=data.size
        fun u8():Int{require(pos<limit){"Truncated MIDI event"};return data[pos++].toInt() and 255}
        fun u16()=u8()*256+u8()
        fun u32():Long=u16()*65536L+u16()
        fun tag()=String(ByteArray(4){u8().toByte()},Charsets.US_ASCII)
        fun vlq():Int{
            var v=0
            repeat(4){val b=u8();v=(v shl 7) or (b and 127);if(b<128)return v}
            error("Invalid MIDI variable-length integer")
        }
        fun skip(n:Long){require(n>=0 && n<=limit-pos);pos+=n.toInt()}
        require(tag()=="MThd");val header=u32();require(header>=6 && header<=data.size-8)
        val format=u16();val tracks=u16();val division=u16()
        require(format in 0..1 && tracks in 1..256 && (format!=0 || tracks==1) && division in 1..32767){"Use MIDI format 0/1 with PPQ timing"}
        skip(header-6)
        val events=ArrayList<Event>();val tempos=ArrayList<Tempo>();var endTick=0L;var order=0
        repeat(tracks){track->
            check();limit=data.size
            require(tag()=="MTrk");val len=u32();require(len<=data.size-pos)
            limit=pos+len.toInt()
            var tick=0L;var running=0
            while(pos<limit){
                if(order%1024==0)check()
                require(++order<=200000){"Too many MIDI events"}
                tick+=vlq();require(tick<=1_000_000_000)
                endTick=max(endTick,tick)
                val first=u8();val status=if(first>=128)first else{pos--;require(running in 128..239);running}
                if(status in 128..239){
                    running=status
                    val a=u8();val b=if(status and 240 in listOf(192,208))0 else u8()
                    require(a<128 && b<128)
                    if(status and 240 in listOf(128,144,176,192))events.add(Event(tick,track,order,status,a,b))
                }else{
                    running=0
                    when(status){
                        255->{val type=u8();val size=vlq()
                            if(type==81 && size==3){val us=u8()*65536+u16();require(us>0);tempos.add(Tempo(tick,us))}
                            else skip(size.toLong())
                            if(type==47){require(size==0);pos=limit}
                        }
                        240,247->skip(vlq().toLong())
                        else->error("Unsupported MIDI system event")
                    }
                }
            }
            pos=limit
        }
        val tempo=(listOf(Tempo(0,500000))+tempos).sortedBy{it.tick}.groupBy{it.tick}.values.map{it.last()}
        val prefix=DoubleArray(tempo.size)
        for(i in 1 until tempo.size)prefix[i]=prefix[i-1]+(tempo[i].tick-tempo[i-1].tick).toDouble()*tempo[i-1].us/division/1e6
        fun sample(tick:Long):Long{
            val i=tempo.binarySearchBy(tick){it.tick}.let{if(it>=0)it else -it-2}.coerceAtLeast(0)
            return ((prefix[i]+(tick-tempo[i].tick).toDouble()*tempo[i].us/division/1e6)*44100).roundToLong()
        }
        val total=sample(endTick)
        require(total in 1..44100L*AudioDurationPolicy.PIANO_SECONDS){"Import MIDI up to 300 seconds; trim longer tracks externally"}
        val notes=ArrayList<PocketNote>();val active=HashMap<Key,ArrayDeque<Start>>()
        val programs=HashMap<Pair<Int,Int>,Int>();val sources=HashSet<Pair<Int,Int>>()
        val pedalStarts=HashMap<Pair<Int,Int>,Long>();val pedalSpans=ArrayList<Pair<Pair<Int,Int>,PianoPedal>>()
        var discarded=0
        fun close(key:Key,start:Start,tick:Long){
            val a=sample(start.tick);val b=sample(tick)
            if(key.channel==9 || key.pitch !in 21..108 || b<=a){discarded++;return}
            require(notes.size<20000){"Too many pitched notes"}
            val role=if(start.program in 32..39)PocketRole.BASS else PocketRole.MELODY
            notes.add(PocketNote(a,b,key.pitch,start.velocity,"piano",if(role==PocketRole.BASS)2 else 0,role,0.0,0.0))
            sources.add(key.track to key.channel)
        }
        for(e in events.sortedWith(compareBy<Event>{it.tick}.thenBy{it.order})){
            val channel=e.status and 15;val source=e.track to channel;val key=Key(e.track,channel,e.a)
            when(e.status and 240){
                192->programs[source]=e.a
                144->if(e.b>0)active.getOrPut(key){ArrayDeque()}.addLast(Start(e.tick,e.b,programs[source]?:0)) else active[key]?.removeFirstOrNull()?.let{close(key,it,e.tick)}
                128->active[key]?.removeFirstOrNull()?.let{close(key,it,e.tick)}
                176->if(e.a==64 && channel!=9){
                    if(e.b>=64)pedalStarts.putIfAbsent(source,e.tick)
                    else pedalStarts.remove(source)?.let{a->if(sample(e.tick)>sample(a))pedalSpans.add(source to PianoPedal(sample(a),sample(e.tick)))}
                }
            }
        }
        // Do not fabricate missing note-offs. Report dropped malformed notes.
        discarded+=active.values.sumOf{it.size}
        for((source,a) in pedalStarts)if(sample(a)<total)pedalSpans.add(source to PianoPedal(sample(a),total))
        require(notes.isNotEmpty()){"No supported pitched notes"}
        val pedals=if(sources.size==1)pedalSpans.filter{it.first in sources}.map{it.second}.sortedBy{it.startSample} else emptyList()
        val score=PocketScore("Song to Piano",(60_000_000.0/tempo.first().us).roundToInt().coerceIn(50,180),0,44100,total,notes.sortedBy{it.startSample},emptyList(),false,"",pedals)
        return Imported(score,discarded,pedalSpans.size!=pedals.size)
    }
}
