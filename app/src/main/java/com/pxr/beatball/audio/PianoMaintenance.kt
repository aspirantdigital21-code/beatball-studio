package com.pxr.beatball.audio

import android.content.Context
import java.io.File

/** Only removes incomplete transactions and reproducible caches, never
 * a completed session, imported model or user-selected SoundFont. */
internal object PianoMaintenance {
    data class Stats(val projects:Int,val stems:Int,val cacheBytes:Long,val temporaryBytes:Long)
    private fun matchingFiles(context:Context):Pair<List<File>,List<File>>{
        val stems=File(context.filesDir,"demucs-stems")
        val noteCaches=stems.listFiles().orEmpty().filter{it.isDirectory && it.name.matches(Regex("[a-f0-9-]{36}"))}.flatMap{folder->
            folder.listFiles().orEmpty().filter{it.isFile && it.name.startsWith("notes-") && it.extension=="bin"}
        }
        val cutoff=System.currentTimeMillis()-24L*60*60*1000
        val pending=listOf("piano-sessions","demucs-stems").flatMap{name->
            File(context.filesDir,name).listFiles().orEmpty().filter{it.isDirectory && it.name.startsWith("pending-") && !File(it,"checkpoint.bin").isFile && it.lastModified()<cutoff}
        }
        val parts=listOf("soundfonts","ai-models").flatMap{name->
            File(context.filesDir,name).listFiles().orEmpty().filter{it.isFile && it.extension=="part" && it.lastModified()<cutoff}
        }
        val auditions=context.cacheDir.listFiles().orEmpty().filter{it.isFile && (it.extension=="wav" && (it.name.startsWith("piano-audition-") || it.name.startsWith("stem-mix-")) || it.extension=="mp3" && it.name.startsWith("piano-mp3-")) && it.lastModified()<cutoff}
        return noteCaches to (pending+parts+auditions)
    }
    private fun size(file:File):Long=if(file.isDirectory)file.walkTopDown().filter{it.isFile}.sumOf{it.length()}else file.length()
    fun stats(context:Context):Stats{
        val (cache,temp)=matchingFiles(context)
        return Stats(PianoSessionStore.entries(context).size,DemucsSeparator.entries(context).size,cache.sumOf{size(it)},temp.sumOf{size(it)})
    }
    fun clean(context:Context,includeNoteCache:Boolean):Long{
        val (cache,temp)=matchingFiles(context);var freed=0L
        for(file in temp+if(includeNoteCache)cache else emptyList()){
            val n=size(file)
            if(file.deleteRecursively())freed+=n
        }
        return freed
    }
}
