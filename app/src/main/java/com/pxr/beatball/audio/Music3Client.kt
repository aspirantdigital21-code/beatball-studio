package com.pxr.beatball.audio

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.net.CookieManager
import java.net.CookiePolicy
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/** Published Gradio queue API, never scrape the consumer website.
 * No automatic retry of generation: it could consume additional GPU quota. */
internal object Music3Protocol {
    const val HOST="upsampler-minimax-music3.hf.space"
    const val BASE="https://$HOST"
    const val CALL="$BASE/gradio_api/call/generate_music"
    fun eventId(raw:String):String{
        require(raw.matches(Regex("[A-Za-z0-9_-]{1,128}"))){"Invalid generation event ID"}
        return raw
    }
    fun fileUrl(raw:String):String{
        val uri=URI(BASE).resolve(raw)
        require(uri.scheme=="https" && uri.host==HOST && uri.port in listOf(-1,443) &&
            uri.userInfo==null && uri.fragment==null &&
            (uri.rawPath.startsWith("/gradio_api/file=") || uri.rawPath.startsWith("/file="))){"Unexpected provider download URL"}
        return uri.toASCIIString()
    }
    fun readComplete(reader:BufferedReader,check:()->Unit={},status:(String)->Unit={}):String{
        var event="";val data=StringBuilder()
        fun consume():String?{
            val value=data.toString()
            return when(event){
                "complete"->value.takeIf{it.isNotBlank()}?:throw IOException("Music provider returned no result")
                "error"->throw IOException(if(value.contains("quota",true)||value.contains("429"))"GPU quota exhausted. Try later or use your own Hugging Face token." else "Music provider reported a generation error. Try the browser fallback.")
                else->null
            }
        }
        while(true){
            check()
            val line=boundedLine(reader,256*1024)?:break
            if(line.isEmpty()){
                val result=consume();if(result!=null)return result
                if(event=="generating")status("Generating music on shared GPU…")
                event="";data.setLength(0)
            }else if(line.startsWith("event:"))event=line.substring(6).trim()
            else if(line.startsWith("data:")){
                require(data.length+line.length<=512*1024){"Oversized provider event"}
                if(data.isNotEmpty())data.append('\n')
                data.append(line.substring(5).trimStart())
            }
        }
        return consume()?:throw IOException("Music provider disconnected before completion")
    }
    fun boundedLine(reader:BufferedReader,limit:Int):String?{
        val out=StringBuilder()
        while(true){
            val c=reader.read()
            if(c<0)return if(out.isEmpty())null else out.toString()
            if(c==10)return out.toString().trimEnd('\r')
            require(out.length<limit){"Oversized provider response"}
            out.append(c.toChar())
        }
    }
}
internal class Music3Client(private val token:String=""){
    private val cookies=CookieManager(null,CookiePolicy.ACCEPT_ORIGINAL_SERVER)
    init{require(token.isEmpty() || (token.startsWith("hf_") && token.length<=256 && token.all{it.isLetterOrDigit()||it=='_'})){"Invalid Hugging Face token"}}
    private fun connect(url:String,method:String="GET",accept:String="application/json"):HttpURLConnection{
        val uri=URI(url)
        require(uri.scheme=="https" && uri.host==Music3Protocol.HOST && uri.userInfo==null)
        val c=URL(url).openConnection() as HttpURLConnection
        c.instanceFollowRedirects=false;c.connectTimeout=20000;c.readTimeout=60000
        c.requestMethod=method;c.setRequestProperty("Accept",accept)
        if(token.isNotEmpty())c.setRequestProperty("Authorization","Bearer $token")
        for((key,values) in cookies.get(uri,emptyMap()))if(key.equals("Cookie",true))c.setRequestProperty(key,values.joinToString("; "))
        return c
    }
    private fun validate(c:HttpURLConnection){
        val code=c.responseCode
        cookies.put(c.url.toURI(),c.headerFields.filterKeys{it!=null})
        if(code !in 200..299)throw IOException(when(code){
            401,403->"Hugging Face access denied. Check your token or use the browser fallback."
            429->"Shared GPU quota or rate limit reached. Try later."
            503,502,504->"Music provider is unavailable. Try again later."
            else->"Music provider HTTP $code. Try the browser fallback."
        })
    }
    fun generate(description:String,seconds:Int,seed:Int,target:File,check:()->Unit={},status:(String)->Unit={}){
        require(description.length in 1..2000 && seconds in listOf(15,30) && seed>=0)
        val start=System.nanoTime()
        fun guard(){
            check()
            if(System.nanoTime()-start>480_000_000_000L)throw IOException("Music request timed out")
        }
        guard();status("Submitting Music3 request…")
        val post=connect(Music3Protocol.CALL,"POST")
        val id=try{
            val body=JSONObject().put("data",JSONArray().put(description).put(seconds).put(seed).put(true).put("")).toString().toByteArray(Charsets.UTF_8)
            post.doOutput=true;post.setRequestProperty("Content-Type","application/json");post.setFixedLengthStreamingMode(body.size)
            post.outputStream.use{it.write(body)}
            validate(post)
            val response=post.inputStream.bufferedReader().use{r->Music3Protocol.boundedLine(r,65536)}
                ?:throw IOException("Empty generation response")
            Music3Protocol.eventId(JSONObject(response).getString("event_id"))
        }finally{post.disconnect()}
        guard();status("Waiting for Hugging Face GPU / generation…")
        val event=connect("${Music3Protocol.CALL}/$id",accept="text/event-stream")
        val result=try{
            validate(event)
            event.inputStream.bufferedReader().use{Music3Protocol.readComplete(it,::guard,status)}
        }finally{event.disconnect()}
        guard()
        val file=JSONArray(result).getJSONObject(0)
        val raw=file.optString("url").takeIf{it.isNotBlank() && it!="null"}
            ?:throw IOException("Provider returned no downloadable WAV URL")
        val download=connect(Music3Protocol.fileUrl(raw),accept="audio/wav,application/octet-stream")
        try{
            status("Downloading original WAV…");validate(download)
            require(download.contentLengthLong<=CloudMusicImport.MAX_BYTES){"Generated WAV exceeds size limit"}
            download.inputStream.use{input->target.outputStream().buffered().use{out->
                CloudMusicImport.copy(input,out,check=::guard)
            }}
        }finally{download.disconnect()}
        guard()
    }
}
