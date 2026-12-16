package com.pxr.beatball.audio

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import kotlin.math.*

enum class PocketRole { MELODY, HARMONY, BASS, PERCUSSION, UNKNOWN }
data class PocketNote(val startSample: Long, val endSample: Long, val pitch: Int, val velocity: Int,
    val instrument: String, val channel: Int, val role: PocketRole, val pan: Double, val bendCents: Double, val generated: Boolean = false)
data class PocketSection(val name: String, val startSample: Long, val endSample: Long)
data class PianoPedal(val startSample: Long, val endSample: Long)
data class PocketScore(val style: String, val bpm: Int, val seed: Long, val sampleRate: Int,
    val samples: Long, val notes: List<PocketNote>, val sections: List<PocketSection>,
    val reconstructedSections: Boolean, val wavSha256: String, val pedals: List<PianoPedal> = emptyList())

/** Reads original Pocket V20 PCM16 WAV and its matching project JSON.
 * No MIDI conversion, time shift or note quantization. */
object PocketScoreImporter {
    data class Imported(val score: PocketScore, val pcm: AudioDecoder.Pcm)
    private const val MAX_WAV = 64L * 1024 * 1024
    private const val MAX_JSON = 4 * 1024 * 1024
    fun role(channel: Int): PocketRole = when(channel) {
        0 -> PocketRole.MELODY; 1 -> PocketRole.HARMONY; 2 -> PocketRole.BASS
        9 -> PocketRole.PERCUSSION; else -> PocketRole.UNKNOWN
    }
    // Python round uses ties-to-even, unlike Kotlin roundToLong.
    fun sample(beat: Double, bpm: Int, rate: Int): Long {
        require(beat.isFinite() && beat >= 0 && bpm in 50..180 && rate > 0)
        val s = beat * (60.0 / bpm) * rate
        require(s.isFinite() && s < Long.MAX_VALUE.toDouble())
        return round(s).toLong()
    }
    fun load(context: Context, wav: Uri, json: Uri, destination: File, check: () -> Unit): Imported {
        val digest = MessageDigest.getInstance("SHA-256")
        requireNotNull(context.contentResolver.openInputStream(wav)).use { input ->
            destination.outputStream().use { output ->
                val buf = ByteArray(65536); var size = 0L
                while(true) {
                    check(); val n = input.read(buf); if(n < 0) break
                    size += n; require(size <= MAX_WAV) { "WAV too large" }
                    digest.update(buf,0,n); output.write(buf,0,n)
                }
            }
        }
        val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
        val meta = requireNotNull(context.contentResolver.openInputStream(json)).use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while(true) {
                check(); val n = input.read(buf); if(n < 0) break
                require(out.size() + n <= MAX_JSON) { "JSON too large" }; out.write(buf,0,n)
            }
            JSONObject(out.toString("UTF-8"))
        }
        require(meta.getString("wav_sha256").equals(hash,true)) { "WAV / JSON checksum mismatch" }
        val pcm = readWav(destination,check)
        return Imported(parse(meta,pcm.sampleRate,pcm.samples.size.toLong(),hash),pcm)
    }
    internal fun readWav(file: File, check: () -> Unit = {}, stereo: Boolean = false): AudioDecoder.Pcm = RandomAccessFile(file,"r").use { f ->
        fun tag() = ByteArray(4).also { f.readFully(it) }.toString(Charsets.US_ASCII)
        fun u16() = f.readUnsignedByte() or (f.readUnsignedByte() shl 8)
        fun u32() = u16().toLong() or (u16().toLong() shl 16)
        require(f.length() >= 44 && tag()=="RIFF"); u32(); require(tag()=="WAVE")
        var rate=0; var channels=0; var format=0; var bits=0; var align=0
        var dataAt=-1L; var dataSize=0L
        while(f.filePointer+8<=f.length()) {
            val id=tag(); val n=u32(); val start=f.filePointer
            require(n<=f.length()-start) { "Truncated WAV" }
            if(id=="fmt ") {
                require(n>=16); format=u16(); channels=u16(); rate=u32().toInt()
                u32(); align=u16(); bits=u16()
            } else if(id=="data" && dataAt<0) { dataAt=start; dataSize=n }
            f.seek((start+n+(n and 1L)).coerceAtMost(f.length()))
        }
        require(format==1 && channels in 1..2 && rate==44100 && bits==16 && align==channels*2) {
            "Pocket import requires 44.1 kHz PCM16 mono/stereo WAV"
        }
        require(dataAt>=0 && dataSize%align==0L)
        val frames=dataSize/align
        require(frames in 1L..(rate*AudioDurationPolicy.MEDIA_SECONDS.toLong()+rate)) { "Unsupported WAV duration" }
        f.seek(dataAt)
        val pcm=FloatArray(frames.toInt()*(if(stereo) 2 else 1))
        val buf=ByteArray(8192*align)
        var base=0
        while(base<frames.toInt()) {
            check()
            val n=min(8192,frames.toInt()-base)
            f.readFully(buf,0,n*align)
            fun signed16(p:Int)=((buf[p].toInt() and 255) or ((buf[p+1].toInt() and 255) shl 8)).toShort().toInt()
            for(j in 0 until n) {
                val i=base+j;val p=j*align
                val l=signed16(p);val r=if(channels==2)signed16(p+2) else l
                if(stereo){pcm[i*2]=l/32768f;pcm[i*2+1]=r/32768f}
                else pcm[i]=(l+r)/65536f
            }
            base+=n
        }
        AudioDecoder.Pcm(pcm,rate)
    }
    fun parse(meta: JSONObject, rate: Int, count: Long, hash: String): PocketScore {
        val cfg=meta.getJSONObject("settings")
        val bpm=cfg.getInt("bpm"); require(bpm in 50..180)
        require(rate==44100 && count in 1L..(rate*(AudioDurationPolicy.MEDIA_SECONDS+1L)))
        val src=meta.getJSONArray("notes"); require(src.length() in 1..20000) { "No usable score notes" }
        val notes=(0 until src.length()).map { i ->
            val o=src.getJSONObject(i); val b=o.getDouble("beat"); val d=o.getDouble("duration")
            val pitch=o.getInt("pitch"); val v=o.getInt("velocity"); val ch=o.getInt("channel")
            require(d.isFinite() && d>0 && d<=300 && pitch in 0..127 && v in 1..127 && ch in 0..15)
            val start=sample(b,bpm,rate); require(start<count) { "Note outside WAV" }
            val end=(start+sample(d,bpm,rate).coerceAtLeast(1)).coerceAtMost(count)
            val pan=o.optDouble("pan",0.0); val bend=o.optDouble("bend_cents",0.0)
            require(pan.isFinite() && pan in -1.0..1.0 && bend.isFinite())
            PocketNote(start,end,pitch,v,o.getString("instrument").take(80),ch,role(ch),pan,bend)
        }.sortedBy { it.startSample }
        val raw=meta.optJSONArray("sections")
        val inferred=(raw==null || raw.length()==0) && meta.optString("composition_mode")=="neural-assisted"
        val sections=if(inferred) reconstruct(cfg.optString("arrangement"),bpm,rate,count)
        else (0 until (raw?.length()?:0)).map { i ->
            val s=requireNotNull(raw).getJSONObject(i)
            val a=sample(s.getDouble("start_beat"),bpm,rate).coerceAtMost(count)
            val b=sample(s.getDouble("end_beat"),bpm,rate).coerceAtMost(count)
            require(b>a); PocketSection(s.getString("name").take(80),a,b)
        }
        require(sections.zipWithNext().all { (a,b) -> a.endSample<=b.startSample })
        return PocketScore(cfg.optString("style","Pocket Music"),bpm,cfg.optLong("seed"),rate,count,notes,sections,inferred,hash)
    }
    private fun reconstruct(arrangement: String,bpm:Int,rate:Int,count:Long):List<PocketSection> {
        if(arrangement=="classic") return listOf(PocketSection("Classic",0,count))
        val total=count.toDouble()/rate*bpm/60
        val bars=ceil(total/4-1e-9).toInt().coerceAtLeast(1)
        val names=when { bars<4 -> listOf("Hook"); bars<7 -> listOf("Intro","Hook","Outro")
            else -> listOf("Intro","Hook","Verse","Build","Drop","Outro") }
        val weights=when { bars<4 -> intArrayOf(bars); bars<7 -> intArrayOf(1,bars-2,1)
            else -> IntArray(6){1}.also { a -> val order=intArrayOf(1,4,2,1,4,3,0,5)
                repeat(bars-6){a[order[it%8]]++} } }
        var pos=0
        return names.mapIndexedNotNull { i,name ->
            val a=sample(pos*4.0,bpm,rate).coerceAtMost(count); pos+=weights[i]
            val b=sample(pos*4.0,bpm,rate).coerceAtMost(count)
            if(b>a) PocketSection(name,a,b) else null
        }
    }
}

object HybridMusicMapBuilder {
    fun build(score: PocketScore, pcmMap: MusicMap): MusicMap {
        val notes=score.notes.map { n ->
            val kind=when(n.role) {
                PocketRole.MELODY -> MusicKind.MELODY
                PocketRole.BASS -> MusicKind.BASS
                PocketRole.PERCUSSION -> MusicKind.PERCUSSION
                else -> MusicKind.ATTACK
            }
            MusicalNote(n.startSample.toDouble()/score.sampleRate,n.velocity/127.0,kind)
        }.toMutableList()
        score.sections.forEach { section ->
            val nearest=score.notes.firstOrNull { it.startSample in section.startSample until section.endSample }
            if(nearest!=null) notes.add(MusicalNote(nearest.startSample.toDouble()/score.sampleRate,1.0,
                if(section.name.equals("Drop",true)) MusicKind.DROP else MusicKind.PHRASE))
        }
        return pcmMap.copy(duration=score.samples.toDouble()/score.sampleRate,notes=notes.sortedBy{it.time},
            tempoBpm=score.bpm,pocketScore=score)
    }
}
