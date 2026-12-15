package com.pxr.beatball.audio

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Pinned public htdemucs_6s export from MP3toMIDI. No audio is uploaded. */
internal object DemucsModelStore {
    const val URL_STRING="https://github.com/roge-rm/MP3toMIDI/releases/download/htdemucs-6s-v1/htdemucs_6s.onnx"
    const val SHA256="5e96a660f3b12bdcde51505736fb3e958c7e12d764c0fb84e0f5a2e526560464"
    const val MAX_BYTES=320L*1024*1024
    fun model(context:Context)=File(File(context.filesDir,"ai-models"),"htdemucs_6s-v1.onnx")
    fun hash(file:File,check:()->Unit={}):String{
        val d=MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use{input->
            val buf=ByteArray(65536)
            while(true){check();val n=input.read(buf);if(n<0)break;d.update(buf,0,n)}
        }
        return d.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
    }
    fun verified(context:Context,check:()->Unit={}):File{
        val f=model(context)
        require(f.isFile && f.length() in 100_000_000L..MAX_BYTES){"Install the Demucs 6-stem model in AI Model Manager first."}
        require(hash(f,check)==SHA256){"Demucs model checksum mismatch. Delete and reinstall it."}
        return f
    }
    private fun copy(input:InputStream,temp:File,total:Long,check:()->Unit,progress:(Int)->Unit){
        var read=0L;var last=-1
        temp.outputStream().buffered().use{out->
            val buf=ByteArray(65536)
            while(true){
                check()
                val n=input.read(buf);if(n<0)break
                read+=n
                require(read<=MAX_BYTES){"Model exceeds allowed size"}
                out.write(buf,0,n)
                val p=if(total>0)(read*100/total).toInt().coerceIn(0,99) else (read*100/MAX_BYTES).toInt()
                if(p!=last){progress(p);last=p}
            }
        }
        if(total>0)require(read==total){"Incomplete model transfer"}
    }
    private fun install(context:Context,check:()->Unit,progress:(Int)->Unit,transfer:(File)->Unit):File{
        val f=model(context);val parent=requireNotNull(f.parentFile)
        require(parent.isDirectory || parent.mkdirs())
        require(parent.usableSpace>MAX_BYTES+64L*1024*1024){"Need at least 384 MiB free for model installation"}
        val temp=File.createTempFile("demucs-", ".part",parent)
        try{
            transfer(temp);check()
            require(hash(temp,check)==SHA256){"Model SHA-256 mismatch; file rejected"}
            // Atomic replacement on the same filesystem; old valid model remains on transfer failure.
            android.system.Os.rename(temp.absolutePath,f.absolutePath)
            progress(100)
            return f
        }finally{temp.delete()}
    }
    fun importModel(context:Context,uri:Uri,check:()->Unit,progress:(Int)->Unit):File=install(context,check,progress){temp->
        requireNotNull(context.contentResolver.openInputStream(uri)).use{copy(it,temp,-1,check,progress)}
    }
    fun download(context:Context,check:()->Unit,progress:(Int)->Unit):File=install(context,check,progress){temp->
        var url=URL(URL_STRING)
        var complete=false
        repeat(8){
            if(complete)return@repeat
            check();require(url.protocol=="https"){"Insecure model URL"}
            val c=url.openConnection() as HttpURLConnection
            try{
                c.instanceFollowRedirects=false;c.connectTimeout=15000;c.readTimeout=30000
                c.setRequestProperty("Accept-Encoding","identity")
                val code=c.responseCode
                if(code in 300..399){
                    url=URL(url,requireNotNull(c.getHeaderField("Location")))
                }else{
                    require(code==200){"Model download HTTP $code"}
                    val total=c.contentLengthLong
                    require(total<=MAX_BYTES){"Model exceeds allowed size"}
                    c.inputStream.use{copy(it,temp,total,check,progress)}
                    complete=true
                }
            }finally{c.disconnect()}
        }
        require(complete){"Too many model redirects"}
    }
}
