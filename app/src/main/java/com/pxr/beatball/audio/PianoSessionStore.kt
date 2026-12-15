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
    fun save(context:Context,score:PocketScore,mode:PianoArrangement.Mode,voice:PianoArrangement.Voice,pcm:AudioDecoder.Pcm?,check:()->Unit):Session{
        val root=File(context.filesDir,"piano-sessions").apply{mkdirs()}
        val folder=File(root,java.util.UUID.randomUUID().toString()).apply{require(mkdir())}
        try{
            val wav=File(folder,"music.wav")
            val bank=if(voice==PianoArrangement.Voice.ELECTRIC)null else SampledPiano.load(context,check)
            PianoArrangement.render(score,wav,voice,mode,pcm,bank,check)
            File(folder,"music.mid").writeBytes(PianoArrangement.midi(score))
            val verified=score.copy(wavSha256=hash(wav))
            val arr=JSONArray()
            for(n in score.notes)arr.put(JSONObject().put("start_sample",n.startSample).put("end_sample",n.endSample)
                .put("pitch",n.pitch).put("velocity",n.velocity).put("pan",n.pan)
                .put("beat",n.startSample.toDouble()/score.sampleRate*score.bpm/60.0)
                .put("duration",(n.endSample-n.startSample).toDouble()/score.sampleRate*score.bpm/60.0)
                .put("channel",n.channel).put("role",n.role.name).put("instrument","piano"))
            File(folder,"project.json").writeText(JSONObject().put("format","beatball-piano-v1").put("sample_rate",score.sampleRate)
                .put("samples",score.samples).put("wav_sha256",verified.wavSha256).put("mode",mode.name).put("voice",voice.name)
                .put("settings",JSONObject().put("bpm",score.bpm).put("seed",score.seed).put("style",score.style))
                .put("notes",arr).toString(2))
            check()
            require(context.getSharedPreferences("piano_session",Context.MODE_PRIVATE).edit().putString("last",folder.name).commit()){"Unable to save session index"}
            return Session(verified,wav,folder)
        }catch(e:Throwable){folder.deleteRecursively();throw e}
    }
    fun last(context:Context):Session?{
        val name=context.getSharedPreferences("piano_session",Context.MODE_PRIVATE).getString("last",null)?:return null
        require(name.matches(Regex("[a-f0-9-]{36}")))
        val folder=File(context.filesDir,"piano-sessions/$name")
        val wav=File(folder,"music.wav")
        val meta=JSONObject(File(folder,"project.json").readText())
        require(meta.getString("format")=="beatball-piano-v1" && meta.getInt("sample_rate")==44100)
        val digest=hash(wav);require(digest==meta.getString("wav_sha256")){"Saved piano audio checksum mismatch"}
        val count=meta.getLong("samples");require(count in 1..44100L*90)
        val arr=meta.getJSONArray("notes");require(arr.length() in 1..20000)
        val notes=(0 until arr.length()).map{i->
            val n=arr.getJSONObject(i);val a=n.getLong("start_sample");val b=n.getLong("end_sample");val p=n.getInt("pitch");val v=n.getInt("velocity")
            require(a>=0 && b>a && b<=count && p in 21..108 && v in 1..127)
            val ch=n.optInt("channel",0).coerceIn(0,2)
            val role=runCatching{PocketRole.valueOf(n.optString("role",PocketScoreImporter.role(ch).name))}.getOrDefault(PocketRole.MELODY)
            PocketNote(a,b,p,v,"piano",ch,role,n.getDouble("pan").coerceIn(-1.0,1.0),0.0)
        }.sortedBy{it.startSample}
        val cfg=meta.getJSONObject("settings")
        return Session(PocketScore("Song to Piano",cfg.getInt("bpm"),cfg.getLong("seed"),44100,count,notes,emptyList(),false,digest),wav,folder)
    }
    fun export(session:Session,out:java.io.OutputStream){
        ZipOutputStream(out).use{zip->
            for(name in listOf("music.wav","music.mid","project.json")){
                zip.putNextEntry(ZipEntry(name));File(session.folder,name).inputStream().use{it.copyTo(zip)};zip.closeEntry()
            }
        }
    }
}
