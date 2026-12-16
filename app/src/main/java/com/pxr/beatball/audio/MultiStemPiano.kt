package com.pxr.beatball.audio

import android.content.Context
import java.io.*
import kotlin.math.*

/** Separate transcription per pitched stem, then merge on the original sample clock.
 * Drums remain available for listening, never interpreted as pitched piano notes. */
internal object MultiStemPiano {
    enum class Mode { SOLO, SELECTIVE, FULL }
    data class Selection(val stem:String,val gain:Int)
    data class Detected(val stem:String,val note:BasicPitchPiano.Note,val velocity:Int)
    private const val CACHE_VERSION="bp04-onsetfirst-grid-v3"
    val PITCHED=DemucsSeparator.SOURCES.filter{it!="drums"}
    private fun cache(session:DemucsSeparator.Session,stem:String,sensitivity:Int,hash:String)=
        File(session.folder,"notes-$CACHE_VERSION-$stem-$sensitivity-$hash.bin")
    private fun read(file:File,stem:String,frames:Int):List<Detected>?=runCatching{
        DataInputStream(file.inputStream().buffered()).use{input->
            val count=input.readInt();require(count in 0..20000)
            List(count){
                val a=input.readDouble();val b=input.readDouble();val p=input.readInt();val c=input.readDouble();val v=input.readInt()
                require(a.isFinite() && b.isFinite() && a>=0 && b>a && b<=frames/44100.0+.001 && p in 21..108 && c in 0.0..1.0 && v in 1..127)
                Detected(stem,BasicPitchPiano.Note(a,b,p,c),v)
            }.also{require(input.read()==-1)}
        }
    }.getOrNull()
    private fun write(file:File,notes:List<Detected>){
        val tmp=File.createTempFile("notes-",".part",file.parentFile)
        try{
            DataOutputStream(tmp.outputStream().buffered()).use{out->
                out.writeInt(notes.size)
                for(d in notes){val n=d.note;out.writeDouble(n.start);out.writeDouble(n.end);out.writeInt(n.pitch);out.writeDouble(n.confidence);out.writeInt(d.velocity)}
            }
            android.system.Os.rename(tmp.absolutePath,file.absolutePath)
        }finally{tmp.delete()}
    }
    fun transcribe(context:Context,session:DemucsSeparator.Session,selection:List<Selection>,sensitivity:Int,check:()->Unit={},progress:(String,Int)->Unit={_,_->}):List<Detected>{
        val active=selection.filter{it.gain>0 && it.stem in PITCHED}.distinctBy{it.stem}
        require(active.isNotEmpty()){"Select at least one pitched stem (drums are preview only)."}
        val all=ArrayList<Detected>()
        for((index,sel) in active.withIndex()){
            check()
            val hash=DemucsModelStore.hash(session.file(sel.stem),check)
            val file=cache(session,sel.stem,sensitivity,hash)
            val cached=if(file.isFile)read(file,sel.stem,session.frames) else null
            val notes=if(cached!=null){
                progress("Reusing ${sel.stem} note cache",((index+1)*100/active.size));cached
            }else{
                val pcm=session.mono(sel.stem,check)
                var peak=0f
                for(v in pcm.samples)peak=max(peak,abs(v))
                val result=if(peak<.002f)emptyList() else{
                    val dynamics=PianoMelodyCleaner.Dynamics(pcm)
                    val raw=BasicPitchPiano.transcribeAdvanced(context,pcm.samples,pcm.sampleRate,sensitivity,check){p->
                        progress("Transcribing ${sel.stem}",(index*100+p)/active.size)
                    }
                    raw.filter{it.start>=0 && it.end>it.start && it.pitch in 21..108}.map{
                        Detected(sel.stem,it,dynamics.velocity(it.start,it.end))
                    }
                }
                check();write(file,result);result
            }
            all.addAll(notes)
        }
        progress("Combining notes",100)
        return all
    }
    private fun priority(d:Detected):Double=d.note.confidence+when(d.stem){"vocals"->.15;"piano"->.07;"bass"->.03;else->0.0}
    /** Same-pitch near-simultaneous duplicates are leakage, not extra piano keys.
     * Preserve the winning observed onset, never average or quantize it. */
    fun deduplicate(input:List<Detected>):List<Detected>{
        val result=ArrayList<Detected>()
        for(group in input.groupBy{it.note.pitch}.values){
            val sorted=group.sortedBy{it.note.start}
            var i=0
            while(i<sorted.size){
                var j=i+1
                val stems=hashSetOf(sorted[i].stem)
                while(j<sorted.size && sorted[j].note.start-sorted[i].note.start<.035 && sorted[j].note.start<sorted[i].note.end && stems.add(sorted[j].stem))j++
                result.add(sorted.subList(i,j).maxByOrNull{priority(it)}!!)
                i=j
            }
        }
        return result.sortedBy{it.note.start}
    }
    fun arrange(input:List<Detected>,selection:List<Selection>,frames:Int,mode:Mode,octave:Int=0):PocketScore{
        require(frames in 22050..44100*AudioDurationPolicy.PIANO_SECONDS)
        val gains=selection.associate{it.stem to it.gain.coerceIn(0,100)}
        val candidates=input.filter{(gains[it.stem]?:0)>0 && it.stem in PITCHED}
        val perStem=candidates.groupBy{it.stem}.flatMap{(stem,group)->
            val cleaned=PianoMelodyCleaner.clean(group.map{it.note},stem=="vocals" || stem=="bass")
            cleaned.mapNotNull{n->group.firstOrNull{it.note.start==n.start && it.note.pitch==n.pitch}?.copy(note=n)}
        }
        val combined=deduplicate(perStem)
        val selected=if(mode==Mode.SOLO){
            val lead=combined.filter{it.stem=="vocals"}.ifEmpty{
                val source=combined.filter{it.stem!="bass"}.groupBy{it.stem}.maxByOrNull{(_,g)->g.sumOf{it.note.confidence}}?.key
                combined.filter{it.stem==source}.ifEmpty{combined}
            }
            PianoMelodyCleaner.clean(lead.map{it.note},true).mapNotNull{n->lead.firstOrNull{it.note.start==n.start && it.note.pitch==n.pitch}?.copy(note=n)}
        }else combined
        val notes=selected.mapNotNull{d->
            val n=d.note
            val start=(n.start*44100).roundToLong().coerceIn(0,frames-1L)
            val end=(n.end*44100).roundToLong().coerceIn(start+1,frames.toLong())
            if(end-start<PianoMelodyCleaner.MIN_NOTE_SAMPLES)return@mapNotNull null
            val pitch=(n.pitch+octave*12).coerceIn(21,108)
            val role=when(d.stem){"bass"->PocketRole.BASS;"vocals"->PocketRole.MELODY;else->if(mode==Mode.SOLO)PocketRole.MELODY else PocketRole.HARMONY}
            val ch=when(role){PocketRole.BASS->2;PocketRole.HARMONY->1;else->0}
            val gain=(gains[d.stem]?:0)/100.0
            val balance=if(mode==Mode.FULL)when(role){PocketRole.BASS->.75;PocketRole.HARMONY->.72;else->1.0}else 1.0
            val v=(d.velocity*gain*balance).roundToInt().coerceIn(1,127)
            PocketNote(start,end,pitch,v,"piano",ch,role,((pitch-64)/70.0).coerceIn(-.6,.6),0.0)
        }
        // Clip repeated strikes of the same piano key to avoid overlapping note-off ambiguity.
        val final=notes.groupBy{it.pitch}.values.flatMap{group->
            val ordered=group.groupBy{it.startSample}.values.map{it.maxByOrNull{n->n.velocity}!!}.sortedBy{it.startSample}
            ordered.mapIndexedNotNull{i,n->
                val end=min(n.endSample,ordered.getOrNull(i+1)?.startSample?:n.endSample)
                if(end-n.startSample<PianoMelodyCleaner.MIN_NOTE_SAMPLES)null else n.copy(endSample=end)
            }
        }.sortedBy{it.startSample}
        require(final.isNotEmpty()){"No usable pitched notes in the selected stems"}
        val times=final.map{it.startSample/44100.0}.distinct().toDoubleArray()
        val bpm=if(times.size>=3)BeatDetector.bpm(times).coerceIn(50,180) else 120
        return PocketScore("Song to Piano",bpm,0L,44100,frames.toLong(),final,emptyList(),false,"")
    }
    fun mix(session:DemucsSeparator.Session,selection:List<Selection>,check:()->Unit={}):FloatArray{
        val out=FloatArray(session.frames)
        for(sel in selection.filter{it.gain>0}.distinctBy{it.stem}){
            check()
            val samples=session.mono(sel.stem,check).samples
            require(samples.size==out.size)
            val g=sel.gain.coerceIn(0,100)/100f
            for(i in out.indices){if(i%8192==0)check();out[i]+=samples[i]*g}
        }
        var peak=1f
        for(v in out)peak=max(peak,abs(v))
        for(i in out.indices)out[i]/=peak
        return out
    }
    fun writePreview(file:File,pcm:FloatArray,check:()->Unit={}){
        BufferedOutputStream(file.outputStream()).use{out->
            fun tag(s:String)=out.write(s.toByteArray(Charsets.US_ASCII))
            fun u16(v:Int){out.write(v and 255);out.write(v ushr 8 and 255)}
            fun u32(v:Int){u16(v);u16(v ushr 16)}
            tag("RIFF");u32(36+pcm.size*2);tag("WAVE");tag("fmt ");u32(16);u16(1);u16(1)
            u32(44100);u32(88200);u16(2);u16(16);tag("data");u32(pcm.size*2)
            for(i in pcm.indices){if(i%8192==0)check();u16((pcm[i].coerceIn(-1f,1f)*32767).roundToInt())}
        }
    }
}
