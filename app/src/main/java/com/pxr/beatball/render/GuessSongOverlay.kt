package com.pxr.beatball.render

import android.graphics.*
import androidx.core.graphics.ColorUtils
import kotlin.math.min

/** Lightweight Canvas-only overlay: no scene mutations, wall clock, or random state. */
internal class GuessSongOverlay {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
    private val display = Typeface.create("sans-serif-black", Typeface.NORMAL)
    private val serif = Typeface.create("serif", Typeface.BOLD)
    private val rect = RectF()
    private val arc = RectF()
    private val gold = 0xffffce78.toInt()
    private val cream = 0xfffff4dd.toInt()
    private val muted = 0xffc3cbd8.toInt()

    private fun box(c:Canvas, l:Float,t:Float,r:Float,b:Float,radius:Float,color:Int) {
        rect.set(l,t,r,b); fill.color=color; c.drawRoundRect(rect,radius,radius,fill)
    }
    private fun label(c:Canvas,value:String,x:Float,y:Float,size:Float,maxWidth:Float,color:Int,
                      face:Typeface, align:Paint.Align = Paint.Align.LEFT) {
        text.typeface=face; text.textAlign=align; text.color=color; text.textSize=size
        // Keep long names inside the card; truncate only exceptionally long inputs.
        val clean=value.trim().replace('\n',' ').replace('\r',' ')
        val measured=text.measureText(clean)
        if(measured>maxWidth && measured>0f) text.textSize=(size*maxWidth/measured).coerceAtLeast(size*.62f)
        val fitted=if(text.measureText(clean)>maxWidth) android.text.TextUtils.ellipsize(clean,android.text.TextPaint(text),maxWidth,android.text.TextUtils.TruncateAt.END).toString() else clean
        c.drawText(fitted,x,y,text)
    }
    fun draw(c:Canvas,w:Int,h:Int,time:Double,duration:Double,pulse:Double,answer:String,creator:String) {
        if(w<=0 || h<=0)return
        val state=GuessSongTiming.at(time,duration)
        val u=min(w/1080f,h/1920f)
        val cardW=790f*u
        val left=(w-cardW)/2f-24f*u
        val top=h*.105f
        val right=left+cardW
        val pad=30f*u
        val creatorText=creator.trim()
        val cardH=(if(creatorText.isBlank()) 176f else 206f)*u
        val bottom=top+cardH
        val save=c.save()
        try {
            // Frosted dark backing for contrast over any existing background.
            box(c,left,top,right,bottom,28f*u,0xe8121824.toInt())
            rect.set(left,top,right,bottom)
            line.strokeWidth=1.8f*u
            line.color=ColorUtils.setAlphaComponent(gold,if(state.revealed) 210 else 120)
            c.drawRoundRect(rect,28f*u,28f*u,line)
            val x=left+pad
            val circleX=right-74f*u
            val cy=top+87f*u
            val ringR=39f*u
            arc.set(circleX-ringR,cy-ringR,circleX+ringR,cy+ringR)
            val beat=if(pulse.isFinite()) pulse.coerceIn(0.0,1.0).toFloat() else 0f
            fill.color=ColorUtils.setAlphaComponent(gold,(20+beat*35).toInt())
            c.drawCircle(circleX,cy,45f*u,fill)
            line.strokeWidth=5f*u
            line.color=0xff3c414b.toInt()
            c.drawArc(arc,-90f,360f,false,line)
            line.color=gold
            c.drawArc(arc,-90f,if(state.revealed) 360f else 360f*(1f-state.progress),false,line)
            val textW=(circleX-ringR-x-20f*u).coerceAtLeast(1f)
            if(!state.revealed) {
                label(c,"BEATBALL  /  MUSIC QUIZ",x,top+35f*u,22f*u,textW,gold,display)
                label(c,"GUESS THE SONG",x,top+83f*u,48f*u,textW,cream,display)
                label(c,"Know it? Drop your guess.",x,top+116f*u,24f*u,textW,muted,Typeface.DEFAULT)
                label(c,state.secondsLeft.toString(),circleX,cy+13f*u,37f*u,70f*u,cream,display,Paint.Align.CENTER)
            } else {
                val revealMix=(state.revealAge/.32).coerceIn(0.0,1.0).toFloat()
                label(c,"BEATBALL  /  THE REVEAL",x,top+35f*u,22f*u,textW,gold,display)
                label(c,answer.ifBlank { "Song title not set" },x,top+87f*u,50f*u,textW,
                    ColorUtils.setAlphaComponent(cream,(160+95*revealMix).toInt()),serif)
                label(c,"Did you get it right?",x,top+119f*u,24f*u,textW,muted,Typeface.DEFAULT)
                // Draw check as geometry, not a font-dependent emoji.
                line.strokeWidth=5f*u; line.color=gold
                c.drawLine(circleX-15f*u,cy,circleX-4f*u,cy+11f*u,line)
                c.drawLine(circleX-4f*u,cy+11f*u,circleX+17f*u,cy-13f*u,line)
            }
            val barY=top+143f*u
            val barW=cardW-2*pad
            val gap=6f*u
            val segment=(barW-11*gap)/12f
            for(i in 0 until 12){
                val sx=x+i*(segment+gap)
                box(c,sx,barY,sx+segment,barY+5f*u,2.5f*u,0xff414754.toInt())
                val f=(state.progress*12-i).coerceIn(0f,1f)
                if(f>0f)box(c,sx,barY,sx+segment*f,barY+5f*u,2.5f*u,gold)
            }
            if(creatorText.isNotBlank()) label(c,creatorText,x,top+181f*u,23f*u,barW,muted,Typeface.DEFAULT)
        } finally { c.restoreToCount(save) }
    }
}
