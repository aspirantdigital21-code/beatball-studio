package com.pxr.beatball.audio

import com.pxr.beatball.engine.RunPlan
import java.io.File
import java.io.BufferedOutputStream
import kotlin.math.*
import kotlin.random.Random

/** Native lightweight instrumental composer. Uses original synthesized voices,
 * not external recordings or Pocket's Python/NN implementation. */
object NativeMusicComposer {
    data class Profile(val name:String,val bpm:Int,val lead:String,val groove:String,val minor:Boolean=false)
    val profiles=listOf(
        Profile("ASMR / Marble",120,"kalimba","ambient"),
        Profile("Bollywood Romantic",94,"santoor","gentle",true),
        Profile("South Mass",142,"brass","mass",true),
        Profile("Bhojpuri Dance",132,"reed","folk"),
        Profile("Punjabi Bhangra",110,"tumbi","folk"),
        Profile("Indian Classical Inspired",86,"sitar","tabla"),
        Profile("Indian Fusion",118,"santoor","tabla",true),
        Profile("Western Pop",110,"piano","pop"),
        Profile("EDM / House",126,"synth","dance",true),
        Profile("Lo-fi / Chill",78,"keys","gentle",true),
        Profile("Hip-hop / Trap",92,"bell","trap",true),
        Profile("Cinematic",84,"strings","gentle",true),
        Profile("Jazz Inspired",105,"keys","gentle",true),
        Profile("Latin / Tropical",104,"marimba","folk"),
        Profile("Ambient / Meditation",66,"bell","ambient"),
        Profile("Garba / Dandiya",138,"reed","folk"),
        Profile("Sufi Inspired",98,"oud","tabla",true),
        Profile("Rock / Indie",124,"guitar","pop",true),
        Profile("Orchestral Adventure",112,"strings","mass",true),
        Profile("Afrobeat Inspired",112,"marimba","folk"),
        Profile("8-bit / Gaming",150,"chip","dance"),
        Profile("Arabic / Middle Eastern",108,"oud","folk",true),
        Profile("Reggae Inspired",84,"guitar","reggae"),
        Profile("K-pop Inspired",124,"synth","dance"),
        Profile("Phonk Inspired",135,"cowbell","trap",true),
        Profile("Marathi Folk / Lavani",132,"harmonium","folk",true),
        Profile("Devotional Inspired",96,"bansuri","tabla"))
    private const val RATE=44100
    fun compose(profile:Profile,bpm:Int,seconds:Int,seed:Long,plan:RunPlan?=null):PocketScore {
        require(bpm in 50..180 && seconds in 8..90)
        val rng=Random(seed)
        val count=seconds*RATE.toLong()
        val total=seconds*bpm/60.0
        val bars=ceil(total/4).toInt()
        val root=plan?.rootMidi ?: (60+rng.nextInt(0,5))
        val scale=when {
            profile.groove=="ambient" -> intArrayOf(0,2,4,7,9)
            plan?.scale?.name=="SUSPENDED" -> intArrayOf(0,2,5,7,9,10,12)
            plan?.scale?.name=="MINOR" || (plan==null && profile.minor) -> intArrayOf(0,2,3,5,7,8,10)
            else -> intArrayOf(0,2,4,5,7,9,11)
        }
        fun degree(i:Int)=scale[Math.floorMod(i,scale.size)]+12*Math.floorDiv(i,scale.size)
        val notes=ArrayList<PocketNote>()
        fun add(b:Double,d:Double,p:Int,v:Int,ins:String,ch:Int,pan:Double=0.0) {
            if(b>=total || b<0 || d<=0) return
            val a=PocketScoreImporter.sample(b,bpm,RATE)
            if(a>=count)return
            val end=(a+PocketScoreImporter.sample(d,bpm,RATE).coerceAtLeast(1)).coerceAtMost(count)
            notes.add(PocketNote(a,end,p.coerceIn(0,127),v.coerceIn(1,127),ins,ch,
                PocketScoreImporter.role(ch),pan,0.0))
        }
        val names=if(bars<4) listOf("Hook") else if(bars<7) listOf("Intro","Hook","Outro")
            else listOf("Intro","Hook","Verse","Build","Drop","Outro")
        val sections=names.mapIndexed { i,n ->
            PocketSection(n,PocketScoreImporter.sample((bars*i/names.size)*4.0,bpm,RATE),
                PocketScoreImporter.sample((bars*(i+1)/names.size)*4.0,bpm,RATE).coerceAtMost(count))
        }
        val motif=IntArray(16){i->if(i%8==7 || (i%4==3 && rng.nextBoolean())) -1 else
            (intArrayOf(0,2,4,2,5,4,2,0)[i%8]+if(i in 8..13) rng.nextInt(-1,2) else 0).coerceAtLeast(0)}
        for(bar in 0 until bars) {
            val b=bar*4.0
            val sec=sections.firstOrNull { PocketScoreImporter.sample(b,bpm,RATE)<it.endSample }?.name
            val power=when(sec){"Intro","Outro"->.65;"Verse"->.82;"Drop"->1.0;else->.92}
            val scene=plan?.let { p -> p.scenes.getOrNull((bar*p.scenes.size/bars).coerceAtMost(p.scenes.lastIndex)) }
            val progression=intArrayOf(0,3,4,0)
            val chord=scene?.chords?.takeIf{it.isNotEmpty()}?.let{it[bar%it.size]} ?: degree(progression[bar%4])
            val lead=profile.lead
            val pattern=scene?.notes?.takeIf{it.size==16}
            for(i in 0..7) {
                val idx=(bar%2)*8+i
                val n=pattern?.get(idx)?:motif[idx]
                if(n<0 || (profile.groove=="ambient" && i%2==1))continue
                if(sec=="Outro" && i>=4)continue
                val p=root+degree(n)+(scene?.transpose?:0)
                add(b+i*.5,if(profile.groove=="ambient") .78 else .40,p,(90*power).toInt(),lead,0,-.10)
            }
            for(i in 0..2) add(b,3.5,root-12+chord+intArrayOf(0,if(profile.minor)3 else 4,7)[i],
                (29*power).toInt(),"pad",1,(i-1)*.35)
            for(t in if(profile.groove=="dance"||profile.groove=="mass") listOf(0.0,1.0,2.0,3.0) else listOf(0.0,2.0))
                add(b+t,if(profile.groove=="ambient")1.5 else .65,root-24+chord,(55*power).toInt(),"bass",2)
            if(profile.groove!="ambient" && sec!="Outro") {
                val drums=when(profile.groove){
                    "tabla","folk"->listOf(0.0 to "dhol_low",.75 to "tabla",1.5 to "tabla",2.0 to "dhol_low",2.5 to "tabla",3.5 to "tabla")
                    "dance","mass"->listOf(0.0 to "kick",1.0 to "kick",2.0 to "kick",3.0 to "kick",1.5 to "snare",3.5 to "snare")
                    "trap"->listOf(0.0 to "kick",1.5 to "kick",2.0 to "snare",3.25 to "kick")
                    "reggae"->listOf(0.0 to "kick",1.0 to "rim",2.0 to "kick",3.0 to "rim")
                    else->listOf(0.0 to "kick",1.0 to "snare",2.0 to "kick",3.0 to "snare")
                }
                for((t,ins) in drums) add(b+t,.22,when(ins){"kick"->36;"dhol_low"->41;"tabla"->60;else->38},(72*power).toInt(),ins,9)
                if(profile.groove !in listOf("gentle","tabla"))for(i in 0..7) add(b+i*.5,.10,42,(28*power).toInt(),"hat",9,.25)
            }
        }
        return PocketScore(profile.name,bpm,seed,RATE,count,notes.sortedBy{it.startSample},sections,false,"")
    }
    fun render(score:PocketScore,file:File,check:()->Unit={}):AudioDecoder.Pcm {
        val count=score.samples.toInt(); val left=FloatArray(count);val right=FloatArray(count)
        val rng=Random(score.seed xor 789L)
        for(n in score.notes) {
            check()
            val duration=(n.endSample-n.startSample).toInt()
            val len=min(count-n.startSample.toInt(),duration+if(n.role==PocketRole.PERCUSSION)0 else RATE/15)
            val freq=440.0*2.0.pow((n.pitch-69)/12.0)
            val gain=n.velocity/127.0*when(n.role){PocketRole.MELODY->.35;PocketRole.BASS->.22;PocketRole.PERCUSSION->.24;else->.12}
            val gl=gain*sqrt((1-n.pan)/2); val gr=gain*sqrt((1+n.pan)/2)
            for(i in 0 until len){
                val t=i.toDouble()/RATE;val phase=2*PI*freq*t
                val attack=min(1.0,t/(if(n.role==PocketRole.HARMONY).04 else .004))
                val release=if(i<duration)1.0 else max(0.0,1.0-(i-duration)/(RATE/15.0))
                val y=when(n.instrument){
                    "kick","dhol_low" -> sin(2*PI*(52*t+2.5*(1-exp(-35*t))))*exp(-18*t)
                    "hat","snare","rim","tabla" -> ((rng.nextDouble()*2-1)*.56+sin(2*PI*180*t)*.44)*exp(-(if(n.instrument=="hat")55*t else 20*t))
                    "pad","strings","bansuri" -> (sin(phase)+.22*sin(2*phase)+.06*sin(3*phase))*.75
                    "bass" -> (sin(phase)+.25*sin(2*phase))*.8
                    "synth","chip","reed","brass","harmonium" -> (sin(phase)+.32*sin(3*phase)+.15*sin(5*phase))*.68
                    else -> (sin(phase)+.24*sin(2.01*phase)*exp(-9*t)+.10*sin(3.7*phase)*exp(-18*t))*exp(-3.8*t)
                }*attack*release
                val k=n.startSample.toInt()+i
                left[k]+=(y*gl).toFloat();right[k]+=(y*gr).toFloat()
            }
        }
        var peak=.01f
        for(i in 0 until count)peak=max(peak,max(abs(left[i]),abs(right[i])))
        val scale=.86f/peak
        val mono=FloatArray(count)
        BufferedOutputStream(file.outputStream()).use { out ->
            fun tag(s:String)=out.write(s.toByteArray(Charsets.US_ASCII))
            fun u16(v:Int){out.write(v and 255);out.write(v ushr 8 and 255)}
            fun u32(v:Int){u16(v);u16(v ushr 16)}
            tag("RIFF");u32(36+count*4);tag("WAVE");tag("fmt ");u32(16);u16(1);u16(2)
            u32(RATE);u32(RATE*4);u16(4);u16(16);tag("data");u32(count*4)
            for(i in 0 until count){
                if(i%8192==0)check()
                val fade=min(1f,min(i/(RATE*.02f),(count-1-i)/(RATE*.035f)))
                val l=(left[i]*scale*fade*32767).roundToInt().coerceIn(-32768,32767)
                val r=(right[i]*scale*fade*32767).roundToInt().coerceIn(-32768,32767)
                u16(l);u16(r);mono[i]=(l+r)/65536f
            }
        }
        return AudioDecoder.Pcm(mono,RATE)
    }
}
