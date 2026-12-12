package com.pxr.beatball.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.util.Base64
import java.io.File

/** Explicit one-shot generation; immutable local asset shared by preview and export. */
internal object GeminiBackground {
    private const val SIZE=1024
    private const val MAX_BYTES=12_000_000
    private const val MAX_CACHE=96L*1024*1024

    @Synchronized fun generate(context: Context,key: String,model: String,brief: String): File {
        require(GeminiSettings.MODEL_PATTERN.matches(model))
        val prompt=BackgroundPrompt.compose(brief)
        val dir=File(context.filesDir,"ai-backgrounds").apply { mkdirs() }
        val file=File(dir,BackgroundPrompt.cacheId(model,prompt)+".jpg")
        if(valid(file)) return file
        require(dir.listFiles().orEmpty().sumOf{it.length()}<MAX_CACHE) { "AI background cache full" }
        val result=GeminiPlanner.requestImage(key,model,prompt)
        val candidates=result.optJSONArray("candidates") ?: throw GeminiPlanner.RequestError(GeminiPlanner.Failure.RESPONSE)
        var bytes: ByteArray?=null
        outer@ for(i in 0 until candidates.length()) {
            val parts=candidates.optJSONObject(i)?.optJSONObject("content")?.optJSONArray("parts") ?: continue
            for(j in 0 until parts.length()) {
                val part=parts.optJSONObject(j) ?: continue
                if(part.optBoolean("thought",false)) continue
                val data=part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data") ?: continue
                if(data.optString("mimeType",data.optString("mime_type")) !in listOf("image/png","image/jpeg","image/webp")) continue
                val raw=data.optString("data")
                if(raw.isBlank() || raw.length>MAX_BYTES) continue
                bytes=Base64.decode(raw,Base64.DEFAULT)
                break@outer
            }
        }
        val encoded=bytes ?: throw GeminiPlanner.RequestError(GeminiPlanner.Failure.RESPONSE)
        val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        BitmapFactory.decodeByteArray(encoded,0,encoded.size,bounds)
        require(bounds.outWidth in 128..4096 && bounds.outHeight in 128..4096)
        val opts=BitmapFactory.Options().apply { inPreferredConfig=Bitmap.Config.ARGB_8888
            inSampleSize=if(maxOf(bounds.outWidth,bounds.outHeight)>2048) 2 else 1 }
        val source=requireNotNull(BitmapFactory.decodeByteArray(encoded,0,encoded.size,opts))
        val normalized=Bitmap.createBitmap(SIZE,SIZE,Bitmap.Config.ARGB_8888)
        val temp=File.createTempFile("wall-", ".tmp",dir)
        try {
            val canvas=Canvas(normalized)
            canvas.drawColor(Color.GRAY)
            val side=minOf(source.width,source.height)
            val left=(source.width-side)/2;val top=(source.height-side)/2
            canvas.drawBitmap(source,Rect(left,top,left+side,top+side),Rect(0,0,SIZE,SIZE),android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
            temp.outputStream().use { check(normalized.compress(Bitmap.CompressFormat.JPEG,94,it)) }
            check(valid(temp))
            check(temp.renameTo(file))
            return file
        } finally { source.recycle(); normalized.recycle();temp.delete() }
    }
    private fun valid(file: File): Boolean {
        if(!file.isFile || file.length() !in 1L..MAX_BYTES.toLong()) return false
        val opts=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        BitmapFactory.decodeFile(file.absolutePath,opts)
        return opts.outWidth==SIZE && opts.outHeight==SIZE
    }
}
