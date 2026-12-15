package com.pxr.beatball.audio

import kotlin.math.*

/** Conservative, deterministic score analysis and arrangement. Not a new neural model.
 * No quantization or forced scale correction of the detected lead. */
internal object PianoIntelligence {
    enum class Preset { FAITHFUL, PURE, FULL, ROMANTIC, CINEMATIC, MINIMAL }
    data class Key(val root:Int,val minor:Boolean,val confidence:Double){
        val label:String get()=NAMES[root]+if(minor)" minor" else " major"
    }
    data class Chord(val start:Long,val end:Long,val root:Int,val minor:Boolean,val confidence:Double){
        val label:String get()=NAMES[root]+if(minor)"m" else ""
        val pcs:Set<Int> get()=setOf(root,(root+if(minor)3 else 4)%12,(root+7)%12)
    }
    data class Analysis(val key:Key?,val chords:List<Chord>,val phrases:List<PocketSection>)
    private val NAMES=listOf("C","C#","D","D#","E","F","F#","G","G#","A","A#","B")
    private val major=doubleArrayOf(6.35,2.23,3.48,2.33,4.38,4.09,2.52,5.19,2.39,3.66,2.29,2.88)
    private val minor=doubleArrayOf(6.33,2.68,3.52,5.38,2.60,3.53,2.54,4.75,3.98,2.69,3.34,3.17)
    private fun histogram(notes:List<PocketNote>,a:Long,b:Long):DoubleArray{
        val h=DoubleArray(12)
        for(n in notes){
            val overlap=min(b,n.endSample)-max(a,n.startSample)
            if(overlap>0 && !n.generated && n.role!=PocketRole.PERCUSSION)
                h[n.pitch%12]+=overlap.toDouble()*n.velocity/127
        }
        return h
    }
    private fun correlation(a:DoubleArray,b:DoubleArray,root:Int):Double{
        val am=a.average();val bm=b.average()
        var xy=0.0;var xx=0.0;var yy=0.0
        for(i in 0..11){val x=a[(i+root)%12]-am;val y=b[i]-bm;xy+=x*y;xx+=x*x;yy+=y*y}
        return if(xx*yy<=1e-12)0.0 else xy/sqrt(xx*yy)
    }
    fun analyze(score:PocketScore):Analysis{
        val notes=score.notes.filter{!it.generated && it.role!=PocketRole.PERCUSSION}.sortedBy{it.startSample}
        val h=histogram(notes,0,score.samples)
        val keys=(0..11).flatMap{r->listOf(Key(r,false,correlation(h,major,r)),Key(r,true,correlation(h,minor,r)))}.sortedByDescending{it.confidence}
        val key=keys.first().takeIf{h.count{it>0}>=4 && it.confidence>.45 && it.confidence-keys[1].confidence>.025}
        val phrases=ArrayList<PocketSection>();var start=-1L;var end=0L
        for(n in notes){
            if(start<0){start=n.startSample;end=n.endSample}
            else if(n.startSample-end>score.sampleRate*.36){
                phrases.add(PocketSection("Phrase "+(phrases.size+1),start,end));start=n.startSample;end=n.endSample
            }else end=max(end,n.endSample)
        }
        if(start>=0)phrases.add(PocketSection("Phrase "+(phrases.size+1),start,end))
        val chords=ArrayList<Chord>()
        val step=(score.sampleRate*60.0/score.bpm.coerceIn(50,180)*2).roundToLong().coerceAtLeast(1)
        for(phrase in phrases){
            var a=phrase.startSample
            while(a<phrase.endSample){
                val b=min(a+step,phrase.endSample);val local=histogram(notes,a,b);val total=local.sum()
                if(total>0 && local.count{it>total*.045}>=3){
                    val ranked=(0..11).flatMap{r->listOf(false,true).map{m->
                        val c=Chord(a,b,r,m,0.0)
                        val coverage=c.pcs.sumOf{local[it]}/total
                        val evidence=c.pcs.minOf{local[it]}/total
                        c.copy(confidence=coverage*.85+evidence*.45)
                    }}.sortedByDescending{it.confidence}
                    val best=ranked.first()
                    if(best.confidence>=.66 && best.confidence-ranked[1].confidence>=.045 && best.pcs.all{local[it]>total*.045})chords.add(best)
                }
                a=b
            }
        }
        return Analysis(key,chords,phrases)
    }
    /** Monophonic lead selection preserves the chosen observed pitch/onset. */
    fun lead(notes:List<PocketNote>):List<PocketNote>{
        val melodic=notes.filter{it.role==PocketRole.MELODY && !it.generated}
        val source=melodic.ifEmpty{notes.filter{it.role!=PocketRole.BASS && !it.generated}}.ifEmpty{notes.filter{!it.generated}}
        val raw=source.map{BasicPitchPiano.Note(it.startSample/44100.0,it.endSample/44100.0,it.pitch,(it.velocity/127.0).coerceAtLeast(.25))}
        return PianoMelodyCleaner.clean(raw,true).mapNotNull{n->
            source.firstOrNull{it.pitch==n.pitch && abs(it.startSample-n.start*44100)<.5}?.let{
                it.copy(endSample=min(it.endSample,(n.end*44100).roundToLong()),role=PocketRole.MELODY,channel=0)
            }
        }.filter{it.endSample>it.startSample}
    }
    fun pedals(score:PocketScore,analysis:Analysis,preset:Preset):List<PianoPedal>{
        if(preset!=Preset.ROMANTIC && preset!=Preset.CINEMATIC)return emptyList()
        val limit=(score.sampleRate*(if(preset==Preset.CINEMATIC)1.7 else 1.1)).roundToLong()
        // Only pedal within observed phrases, releasing at inferred chord boundaries and rests.
        return analysis.phrases.flatMap{phrase->
            val cuts=(listOf(phrase.startSample,phrase.endSample)+analysis.chords.filter{it.start>=phrase.startSample && it.start<phrase.endSample}.map{it.start}).distinct().sorted()
            cuts.zipWithNext().flatMap{(a,b)->
                val spans=ArrayList<PianoPedal>();var pos=a
                while(pos<b){
                    val end=min(b,pos+limit)
                    if(end-pos>score.sampleRate/5)spans.add(PianoPedal(pos,end))
                    pos=end
                }
                spans
            }
        }
    }
    fun arrange(score:PocketScore,preset:Preset):PocketScore{
        require(score.sampleRate==44100)
        val original=score.notes.filter{!it.generated}.sortedBy{it.startSample}
        val base=score.copy(notes=original,pedals=emptyList(),wavSha256="")
        val analysis=analyze(base)
        if(preset==Preset.FAITHFUL)return base.copy(sections=analysis.phrases)
        val lead=lead(original)
        if(lead.isEmpty())return base
        val supporting=original.filter{n->lead.none{it.pitch==n.pitch && it.startSample==n.startSample}}
        val result=ArrayList<PocketNote>()
        result.addAll(lead)
        if(preset!=Preset.PURE && preset!=Preset.MINIMAL){
            // Keep detected bass and strong chord tones; only prune accompaniment.
            val cap=if(preset==Preset.FULL)4 else 2
            for(group in supporting.groupBy{it.startSample/(44100/12)}.values){
                val chord=analysis.chords.firstOrNull{group.first().startSample in it.start until it.end}
                val candidates=group.filter{it.velocity>=28 && (it.role==PocketRole.BASS || chord==null || it.pitch%12 in chord.pcs || it.velocity>=92)}
                for(n in candidates.sortedByDescending{it.velocity}.take(cap)){
                    val bass=n.role==PocketRole.BASS || n.pitch<48
                    val role=if(bass)PocketRole.BASS else PocketRole.HARMONY
                    val scale=if(preset==Preset.FULL).78 else .60
                    result.add(n.copy(role=role,channel=if(bass)2 else 1,velocity=(n.velocity*scale).roundToInt().coerceIn(1,127)))
                }
            }
            // Add left-hand root only for well-supported triads and missing bass.
            // Every generated onset is an existing lead onset, never in a rest.
            for(chord in analysis.chords){
                val anchor=lead.firstOrNull{it.startSample in chord.start until chord.end}?:continue
                if(result.any{it.role==PocketRole.BASS && it.startSample<chord.end && it.endSample>chord.start})continue
                val p=(36..47).first{it%12==chord.root}
                val end=min(chord.end,anchor.endSample)
                if(end-anchor.startSample>=4410 && result.none{it.pitch==p && it.startSample<end && it.endSample>anchor.startSample})
                    result.add(PocketNote(anchor.startSample,end,p,(anchor.velocity*.55).roundToInt().coerceIn(20,70),"piano",2,PocketRole.BASS,-.35,0.0,true))
            }
        }
        val shaped=if(preset==Preset.MINIMAL){
            val kept=ArrayList<PocketNote>()
            for(n in result.sortedBy{it.startSample}){
                val previous=kept.lastOrNull()
                if(previous==null || n.startSample-previous.startSample>=4410 || n.pitch!=previous.pitch)kept.add(n)
            }
            kept
        }else result
        // Do not let accompaniment truncate the lead at the same pitch.
        val merged=shaped.groupBy{it.pitch}.values.flatMap{group->
            val leadKeys=group.filter{it.role==PocketRole.MELODY}
            val safe=group.filter{n->n.role==PocketRole.MELODY || leadKeys.none{it.startSample<n.endSample && it.endSample>n.startSample}}
            val sorted=safe.groupBy{it.startSample}.values.map{g->g.maxByOrNull{if(it.role==PocketRole.MELODY)200+it.velocity else it.velocity}!!}.sortedBy{it.startSample}
            sorted.mapIndexedNotNull{i,n->
                val end=min(n.endSample,sorted.getOrNull(i+1)?.startSample?:n.endSample)
                if(end<=n.startSample)null else n.copy(endSample=end)
            }
        }.sortedBy{it.startSample}
        val updated=base.copy(notes=merged,sections=analysis.phrases)
        return updated.copy(pedals=pedals(updated,analysis,preset))
    }
    fun effectiveEnds(score:PocketScore):Map<PocketNote,Long>{
        val result=HashMap<PocketNote,Long>()
        for(group in score.notes.groupBy{it.pitch}.values){
            val notes=group.sortedBy{it.startSample}
            for((i,n) in notes.withIndex()){
                val held=score.pedals.firstOrNull{n.endSample>=it.startSample && n.endSample<it.endSample}?.endSample?:n.endSample
                result[n]=min(min(held,score.samples),notes.getOrNull(i+1)?.startSample?:score.samples).coerceAtLeast(n.startSample+1)
            }
        }
        return result
    }
}
