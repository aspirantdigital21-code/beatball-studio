package com.pxr.beatball.audio

import android.content.Context
import org.json.JSONObject
import org.json.JSONArray
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry

internal object PianoSessionStore {
    data class Session(val score:PocketScore,val wav:File,val folder:File)
    private fun hash(file:File):String{
        val d=MessageDigest.getInstance("SHA-256")
        file.inputStream().use{input->val b=ByteArray(65536);while(true){val n=input.read(b);if(n<0)break;d.update(b,0,n)}}
        return d.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
    }
    fun save(context:Context,score:PocketScore,mode:PianoArrangement.Mode,voice:PianoArrangement.Voice,pcm:AudioDecoder.Pcm?,soundFont:SoundFontBank.Choice?=null,check:()->Unit):Session{
        val root=File(context.filesDir,"piano-sessions").apply{mkdirs()}
        require(root.usableSpace>score.samples*8+32L*1024*1024){"Not enough free storage for piano project"}
        val id=java.util.UUID.randomUUID().toString()
        val folder=File(root,"pending-$id").apply{require(mkdir())}
        try{
            val wav=File(folder,"music.wav")
            if(soundFont!=null)SoundFontBank.render(score,wav,soundFont,mode,pcm,check)
            else{
                val bank=if(voice==PianoArrangement.Voice.ELECTRIC)null else SampledPiano.load(context,check)
                PianoArrangement.render(score,wav,voice,mode,pcm,bank,check)
            }
            File(folder,"music.mid").writeBytes(PianoArrangement.midi(score))
            val verified=score.copy(wavSha256=hash(wav))
            val arr=JSONArray()
            for(n in score.notes)arr.put(JSONObject().put("start_sample",n.startSample).put("end_sample",n.endSample)
                .put("pitch",n.pitch).put("velocity",n.velocity).put("pan",n.pan)
                .put("beat",n.startSample.toDouble()/score.sampleRate*score.bpm/60.0)
                .put("duration",(n.endSample-n.startSample).toDouble()/score.sampleRate*score.bpm/60.0)
                .put("channel",n.channel).put("role",n.role.name).put("generated",n.generated).put("instrument","piano"))
            val pedals=JSONArray();for(p in score.pedals)pedals.put(JSONObject().put("start_sample",p.startSample).put("end_sample",p.endSample))
            val sections=JSONArray();for(p in score.sections)sections.put(JSONObject().put("name",p.name).put("start_sample",p.startSample).put("end_sample",p.endSample))
            File(folder,"project.json").writeText(JSONObject().put("format","beatball-piano-v1").put("sample_rate",score.sampleRate)
                .put("samples",score.samples).put("wav_sha256",verified.wavSha256).put("mode",mode.name).put("voice",voice.name)
                .put("renderer",if(soundFont==null)"compact" else "TinySoundFont").put("sf2_bank",soundFont?.file?.name?:"").put("sf2_preset",soundFont?.label?:"").put("sf2_preset_index",soundFont?.index?:-1)
                .put("settings",JSONObject().put("bpm",score.bpm).put("seed",score.seed).put("style",score.style))
                .put("notes",arr).put("pedals",pedals).put("phrases",sections).toString(2))
            check()
            val finished=File(root,id)
            require(folder.renameTo(finished)){"Could not commit piano project"}
            // Completed files survive an interrupted preference update; library can discover them.
            context.getSharedPreferences("piano_session",Context.MODE_PRIVATE).edit().putString("last",id).commit()
            return Session(verified,File(finished,"music.wav"),finished)
        }catch(e:Throwable){folder.deleteRecursively();throw e}
    }
    data class Entry(val id:String,val modified:Long,val bytes:Long)
    private fun root(context:Context)=File(context.filesDir,"piano-sessions")
    fun entries(context:Context):List<Entry> = root(context).listFiles().orEmpty().filter{it.isDirectory && it.name.matches(Regex("[a-f0-9-]{36}")) && File(it,"music.wav").isFile && File(it,"project.json").isFile && File(it,"music.mid").isFile}.map{Entry(it.name,it.lastModified(),it.listFiles().orEmpty().sumOf{f->f.length()})}.sortedByDescending{it.modified}
    fun last(context:Context):Session?{
        val name=context.getSharedPreferences("piano_session",Context.MODE_PRIVATE).getString("last",null)
        val candidates=(listOfNotNull(name)+entries(context).map{it.id}).distinct()
        for(id in candidates){val session=runCatching{open(context,id)}.getOrNull();if(session!=null)return session}
        return null
    }
    fun open(context:Context,name:String):Session{
        require(name.matches(Regex("[a-f0-9-]{36}")))
        val folder=File(context.filesDir,"piano-sessions/$name")
        val wav=File(folder,"music.wav")
        val json=File(folder,"project.json");require(json.length() in 1..12L*1024*1024)
        val meta=JSONObject(json.readText())
        require(meta.getString("format")=="beatball-piano-v1" && meta.getInt("sample_rate")==44100)
        val digest=hash(wav);require(digest==meta.getString("wav_sha256")){"Saved piano audio checksum mismatch"}
        val count=meta.getLong("samples");require(count in 1..44100L*AudioDurationPolicy.PIANO_SECONDS && wav.length()==44+count*4)
        val arr=meta.getJSONArray("notes");require(arr.length() in 1..20000)
        val notes=(0 until arr.length()).map{i->
            val n=arr.getJSONObject(i);val a=n.getLong("start_sample");val b=n.getLong("end_sample");val p=n.getInt("pitch");val v=n.getInt("velocity")
            require(a>=0 && b>a && b<=count && p in 21..108 && v in 1..127)
            val ch=n.optInt("channel",0).coerceIn(0,2)
            val role=runCatching{PocketRole.valueOf(n.optString("role",PocketScoreImporter.role(ch).name))}.getOrDefault(PocketRole.MELODY)
            PocketNote(a,b,p,v,"piano",ch,role,n.getDouble("pan").coerceIn(-1.0,1.0),0.0,n.optBoolean("generated",false))
        }.sortedBy{it.startSample}
        val pedalData=meta.optJSONArray("pedals")?:JSONArray()
        val pedals=(0 until pedalData.length()).map{i->val p=pedalData.getJSONObject(i);val a=p.getLong("start_sample");val b=p.getLong("end_sample");require(a>=0 && b>a && b<=count);PianoPedal(a,b)}.sortedBy{it.startSample}
        require(pedals.zipWithNext().all{(a,b)->a.endSample<=b.startSample})
        val phraseData=meta.optJSONArray("phrases")?:JSONArray()
        val phrases=(0 until phraseData.length()).map{i->val p=phraseData.getJSONObject(i);val a=p.getLong("start_sample");val b=p.getLong("end_sample");require(a>=0 && b>a && b<=count);PocketSection(p.getString("name"),a,b)}
        val cfg=meta.getJSONObject("settings")
        require(File(folder,"music.mid").length() in 14..8L*1024*1024)
        return Session(PocketScore("Song to Piano",cfg.getInt("bpm"),cfg.getLong("seed"),44100,count,notes,phrases,false,digest,pedals),wav,folder)
    }
    fun export(session:Session,out:java.io.OutputStream){
        ZipOutputStream(out).use{zip->
            for(name in listOf("music.wav","music.mid","project.json")){
                zip.putNextEntry(ZipEntry(name));File(session.folder,name).inputStream().use{it.copyTo(zip)};zip.closeEntry()
            }
        }
    }
}
