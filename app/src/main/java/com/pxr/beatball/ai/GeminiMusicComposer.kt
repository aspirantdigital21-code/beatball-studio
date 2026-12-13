package com.pxr.beatball.ai

import com.pxr.beatball.audio.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.*

/** Gemini supplies the actual notes. The native engine only synthesizes these events.
 * Compact 96-PPQ events keep output size manageable and preserve off-grid phrasing. */
internal object GeminiMusicComposer {
    const val PPQ=96
    const val RATE=44100
    enum class Part { FULL, MELODY, RHYTHM }
    val pitched=setOf("kalimba","glass","santoor","bansuri","sitar","tumbi","algoza","nadaswaram","harmonium","tanpura","tuntune","piano","keys","strings","brass","guitar","oud","reed","marimba","bell","synth","chip","pad","bass","subbass","cowbell")
    val drums=setOf("kick","snare","hat","rim","tabla","dhol_low","dhol","dholak","dholki","chenda","thavil","manjira","chimta","conga","shaker","darbuka","timpani","wood","cowbell")
    val roles=listOf("MELODY","HARMONY","BASS","PERCUSSION")
    data class TickNote(val tick:Int,val duration:Int,val pitch:Int,val velocity:Int,val pan:Int,val bend:Int)
    data class Track(val instrument:String,val role:String,val notes:List<TickNote>)
    fun allowed(part:Part,role:PocketRole):Boolean=when(part){
        Part.FULL->true
        Part.MELODY->role==PocketRole.MELODY || role==PocketRole.HARMONY
        Part.RHYTHM->role==PocketRole.BASS || role==PocketRole.PERCUSSION
    }
    fun sample(tick:Int,bpm:Int):Long=PocketScoreImporter.sample(tick.toDouble()/PPQ,bpm,RATE)
    fun decodeTracks(tracks:List<Track>,offset:Int,ticks:Int,bpm:Int,count:Long,part:Part):List<PocketNote> {
        require(tracks.size in 1..16){"Invalid track count"}
        val result=ArrayList<PocketNote>()
        for(t in tracks){
            require(t.role in roles){"Unsupported role"}
            val role=PocketRole.valueOf(t.role)
            require(allowed(part,role)){"Unexpected layer in regeneration"}
            require(t.instrument in if(role==PocketRole.PERCUSSION) drums else pitched){"Unsupported instrument: "+t.instrument.take(40)}
            val channel=when(role){PocketRole.MELODY->0;PocketRole.HARMONY->1;PocketRole.BASS->2;else->9}
            require(t.notes.size in 1..600){"Invalid notes per track"}
            for(n in t.notes){
                require(n.tick in 0 until ticks && n.duration in 1..(PPQ*16) && n.pitch in 0..127 &&
                    n.velocity in 1..127 && n.pan in -100..100 && n.bend in -200..200){"Invalid note event"}
                val a=sample(offset+n.tick,bpm)
                require(a<count){"Note begins beyond track"}
                val b=sample(offset+n.tick+n.duration,bpm).coerceAtMost(count)
                require(b>a){"Empty note"}
                result.add(PocketNote(a,b,n.pitch,n.velocity,t.instrument,channel,role,n.pan/100.0,n.bend.toDouble()))
            }
        }
        require(result.size in 1..1600){"Invalid section density"}
        return result.sortedBy{it.startSample}
    }
    /** Keep the constrained-decoding grammar small. All bounds and instrument
     * allowlists are enforced by decodeTracks, not the remote grammar. */
    internal fun schema():JSONObject {
        fun type(t:String)=JSONObject().put("type",t)
        fun obj(vararg fields:Pair<String,JSONObject>)=type("OBJECT").put("properties",JSONObject(fields.toMap()))
            .put("required",JSONArray(fields.map{it.first}))
        fun arr(item:JSONObject)=type("ARRAY").put("items",item)
        val event=arr(type("INTEGER"))
        val track=obj("instrument" to type("STRING"),"role" to type("STRING"),"notes" to arr(event))
        return obj("tracks" to arr(track))
    }
    internal fun requestBody(prompt:String,structured:Boolean):JSONObject {
        val cfg=JSONObject().put("responseMimeType","application/json").put("maxOutputTokens",16384)
        if(structured)cfg.put("responseSchema",schema())
        return JSONObject().put("contents",JSONArray().put(JSONObject().put("parts",JSONArray().put(JSONObject().put("text",prompt)))))
            .put("generationConfig",cfg)
    }
    private fun parse(response:JSONObject):List<Track> {
        val candidate=response.getJSONArray("candidates").getJSONObject(0)
        val finish=candidate.optString("finishReason")
        if(finish !in listOf("STOP",""))throw GeminiPlanner.RequestError(GeminiPlanner.Failure.RESPONSE,reason="Finish: "+finish.take(40))
        val parts=candidate.getJSONObject("content").getJSONArray("parts")
        val raw=(0 until parts.length()).map{parts.getJSONObject(it)}.filterNot{it.optBoolean("thought")}
            .joinToString(""){it.optString("text")}.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val tracks=JSONObject(raw).getJSONArray("tracks")
        require(tracks.length() in 1..16)
        return List(tracks.length()){ i ->
            val track=tracks.getJSONObject(i);val notes=track.getJSONArray("notes")
            require(notes.length() in 1..600)
            Track(track.getString("instrument"),track.getString("role"),List(notes.length()){j->
                val a=notes.getJSONArray(j);require(a.length()==6)
                val values=List(6){k->val v=a.get(k);require(v is Number && v.toDouble().isFinite() && v.toDouble()==v.toInt().toDouble());v.toInt()}
                TickNote(values[0],values[1],values[2],values[3],values[4],values[5])
            })
        }
    }
    private fun context(notes:List<PocketNote>,start:Long,end:Long,bpm:Int,limit:Int):String {
        fun tick(sample:Long)=round(sample.toDouble()/RATE*bpm/60*PPQ).toInt()
        return notes.asSequence().filter{it.startSample in start until end}.take(limit).joinToString(";"){
            "${it.role}/${it.instrument}:${tick(it.startSample-start)},${it.pitch},${tick(it.endSample-it.startSample)},${it.velocity}"
        }
    }
    fun compose(key:String,model:String,style:String,bpm:Int,seconds:Int,seed:Long,brief:String,complexity:String,
        part:Part=Part.FULL,previous:PocketScore?=null,check:()->Unit={},progress:(Int,Int)->Unit={_,_->}):PocketScore {
        require(bpm in 50..180 && seconds in 8..90 && brief.length in 1..4000)
        require(complexity in GenreMusicBriefs.complexities)
        val count=seconds*RATE.toLong()
        val total=ceil(seconds*bpm/60.0*PPQ).toInt()
        val chunk=PPQ*24 // six bars per request; avoid long, truncated JSON
        val sections=ArrayList<PocketSection>()
        val generated=ArrayList<PocketNote>()
        val fixed=if(part==Part.FULL)emptyList() else {
            require(previous!=null && previous.style==style && previous.bpm==bpm && previous.samples==count){"Regeneration needs the same genre, tempo and duration"}
            previous.notes.filterNot{allowed(part,it.role)}
        }
        val chunks=(total+chunk-1)/chunk
        for(index in 0 until chunks){
            check();progress(index+1,chunks)
            val offset=index*chunk;val end=min(total,offset+chunk);val ticks=end-offset
            val from=sample(offset,bpm);val to=sample(end,bpm).coerceAtMost(count)
            val name=when{chunks==1->"Hook"; index==0->"Intro";index==chunks-1->"Outro";index==chunks-2->"Drop";index%3==0->"Build";else->"Hook"}
            sections.add(PocketSection(name,from,to))
            val prompt=buildString {
                appendLine("Compose original INSTRUMENTAL ONLY music as a professional multi-instrument composer. No lyrics, vocals, speech, audio output, or visual planning.")
                appendLine("Genre: $style. BPM is fixed at $bpm. Duration: $seconds seconds. Variation seed: $seed. Complexity: $complexity.")
                appendLine("Section ${index+1}/$chunks ($name), starts at absolute tick $offset. Return only this section, with local ticks 0 through ${ticks-1}. 96 ticks per beat, 384 per 4/4 bar. Do not quantize to eighth notes: use musical subdivisions and deliberate microtiming.")
                appendLine("Each track has instrument, role and notes. Every note is [localStartTick,durationTicks,MIDIpitch,velocity,panPercent,bendCents]. Duration 1..1536, pitch 0..127, velocity 1..127, pan -100..100, bend -200..200. Rests are gaps, not notes. Use supported instrument IDs exactly. Pitched instruments: ${pitched.sorted().joinToString()}. Percussion: ${drums.sorted().joinToString()}.")
                appendLine("""Return exactly one JSON object in this format: {"tracks":[{"instrument":"kalimba","role":"MELODY","notes":[[0,48,67,90,0,0]]}]}. This is a format example, not a melody to copy. Every event must have exactly six integer values. No Markdown or commentary.""")
                appendLine("Write varied exact note events for all requested layers, not pattern names. Build recognizable hooks, contrast, deliberate silences and natural dynamics. Do not fill every instant. Keep total section below 450 events and each track below 200 events. End phrases naturally. Maintain coherence across sections.")
                appendLine("Requested layers: "+when(part){Part.FULL->"MELODY, HARMONY, BASS, PERCUSSION as musically appropriate";Part.MELODY->"MELODY and HARMONY only";Part.RHYTHM->"BASS and PERCUSSION only"})
                appendLine("User brief: $brief")
                if(generated.isNotEmpty()) appendLine("Prior section tail (role/instrument: relativeTick,pitch,duration,velocity): "+context(generated,max(0L,from-RATE*4L),from,bpm,65))
                if(fixed.isNotEmpty())appendLine("Unchanged accompaniment in this section (relative ticks): "+context(fixed,from,to,bpm,150))
            }
            var chosen=model
            var structured=true
            val response=run {
                var result:JSONObject?=null
                var last:GeminiPlanner.RequestError?=null
                repeat(3){
                    if(result==null){
                        check()
                        try{
                            result=GeminiPlanner.request(key,chosen,"POST",requestBody(prompt,structured),
                                maxChars=700000,readTimeoutMs=120000)
                        }catch(e:GeminiPlanner.RequestError){
                            last=e
                            when {
                                e.httpStatus==400 && structured -> structured=false
                                e.failure==GeminiPlanner.Failure.MODEL && chosen!=GeminiSettings.DEFAULT_MODEL -> chosen=GeminiSettings.DEFAULT_MODEL
                                else -> throw e
                            }
                        }
                    }
                }
                result ?: throw requireNotNull(last)
            }
            check()
            val parsed=try {decodeTracks(parse(response),offset,ticks,bpm,count,part)}
                catch(e:GeminiPlanner.RequestError){throw e}
                catch(e:Exception){throw GeminiPlanner.RequestError(GeminiPlanner.Failure.RESPONSE,reason="Invalid score in section ${index+1}: "+(e.message?: "JSON format").take(100))}
            generated.addAll(parsed)
        }
        val notes=(fixed+generated).sortedBy{it.startSample}
        require(notes.size in 2..20000){"Invalid complete score density"}
        require(notes.map{it.startSample}.distinct().size>=2){"Track needs at least two musical events"}
        return PocketScore(style,bpm,seed,RATE,count,notes,if(part==Part.FULL)sections else requireNotNull(previous).sections,false,"")
    }
}
