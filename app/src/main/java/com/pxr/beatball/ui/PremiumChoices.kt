package com.pxr.beatball.ui

import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.view.Gravity
import android.widget.*
import android.text.TextWatcher
import android.text.Editable
import androidx.appcompat.app.AlertDialog
import kotlin.math.*

/** Reusable compact cards. Thumbnails are lightweight vector illustrations, not GPU screenshots. */
internal object PremiumChoices {
    data class Item(val id:String,val title:String,val category:String="",val colors:List<Int> = emptyList(),val kind:String="option",val mode:Int=0)
    private val selectedColor=0xff493b68.toInt()
    private val normalColor=0xff242837.toInt()
    private fun dp(c:Context,n:Int)=(n*c.resources.displayMetrics.density).roundToInt()
    private fun shape(c:Context,color:Int,stroke:Int):GradientDrawable=GradientDrawable().apply {
        setColor(color);cornerRadius=dp(c,14).toFloat();setStroke(dp(c,1),stroke)
    }
    fun show(context:Context,title:String,items:List<Item>,selected:Set<String>,multiple:Boolean=false,onPick:(Set<String>)->Unit) {
        if(items.isEmpty()) return
        val chosen=selected.toMutableSet()
        val root=LinearLayout(context).apply {
            orientation=LinearLayout.VERTICAL;isFocusableInTouchMode=true
            val p=dp(context,14);setPadding(p,0,p,p)
        }
        val search=EditText(context).apply {hint="Search options";setSingleLine(true);textSize=15f}
        if(items.size>=10) root.addView(search,LinearLayout.LayoutParams(-1,-2))
        val cats=listOf("All")+items.map{it.category}.filter{it.isNotBlank()}.distinct()
        var category="All"
        val chips=LinearLayout(context).apply { orientation=LinearLayout.HORIZONTAL }
        val horizontal=HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled=false;addView(chips) }
        if(cats.size>1) root.addView(horizontal,LinearLayout.LayoutParams(-1,dp(context,48)))
        val summary=TextView(context).apply {textSize=13f;setPadding(0,dp(context,5),0,dp(context,7))}
        root.addView(summary)
        val list=ListView(context).apply {
            divider=null;dividerHeight=0;isVerticalScrollBarEnabled=true
        }
        val maxHeight=(context.resources.displayMetrics.heightPixels*.53f).toInt()
        root.addView(list,LinearLayout.LayoutParams(-1,min(maxHeight,dp(context,72)*items.size)))
        var visible=items
        fun refresh(restore:Boolean=false) {
            val q=search.text.toString().trim()
            visible=items.filter { (category=="All" || it.category==category || it.id=="AUTO") &&
                (q.isEmpty() || it.title.contains(q,true) || it.category.contains(q,true)) }
            summary.text=if(multiple) "${chosen.size} selected • ${visible.size} options" else "${visible.size} options"
            list.adapter=object:BaseAdapter() {
                override fun getCount()=visible.size
                override fun getItem(position:Int)=visible[position]
                override fun getItemId(position:Int)=position.toLong()
                override fun getView(position:Int,convertView:View?,parent:ViewGroup):View {
                    val item=getItem(position);val active=item.id in chosen
                    val row=LinearLayout(context).apply {
                        gravity=Gravity.CENTER_VERTICAL;orientation=LinearLayout.HORIZONTAL
                        val p=dp(context,9);setPadding(p,p,p,p)
                        background=shape(context,if(active) selectedColor else normalColor,if(active) 0xffae98ff.toInt() else 0xff383c4e.toInt())
                        minimumHeight=dp(context,64)
                    }
                    row.addView(Thumb(context,item),LinearLayout.LayoutParams(dp(context,64),dp(context,48)))
                    val labels=LinearLayout(context).apply {orientation=LinearLayout.VERTICAL;setPadding(dp(context,12),0,dp(context,6),0)}
                    labels.addView(TextView(context).apply {text=item.title;setTextColor(Color.WHITE);textSize=15f;typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)})
                    if(item.category.isNotBlank()) labels.addView(TextView(context).apply {text=item.category;setTextColor(0xffc0bed1.toInt());textSize=11f})
                    row.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
                    row.addView(TextView(context).apply {text=if(active) "✓" else if(multiple) "○" else "›";textSize=22f;setTextColor(if(active) 0xffc5b8ff.toInt() else 0xff9399b0.toInt())})
                    return FrameLayoutWrapper(context,row)
                }
            }
            if(restore) {
                val at=visible.indexOfFirst{it.id in chosen}
                if(at>=0) list.post {list.setSelectionFromTop(at,dp(context,72))}
            }
        }
        fun updateChips() {
            chips.removeAllViews()
            for(cat in cats) chips.addView(Button(context).apply {
                text=cat;isAllCaps=false;textSize=12f;minWidth=0;minimumWidth=0
                backgroundTintList=android.content.res.ColorStateList.valueOf(if(cat==category) selectedColor else normalColor)
                setTextColor(Color.WHITE);setOnClickListener {category=cat;updateChips();refresh(true)}
            })
        }
        search.addTextChangedListener(object:TextWatcher {
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int)=Unit
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int)=refresh()
            override fun afterTextChanged(s:Editable?)=Unit
        })
        val builder=AlertDialog.Builder(context).setTitle(title).setView(root).setNegativeButton("Cancel",null)
        if(multiple) builder.setPositiveButton("Apply"){_,_->onPick(chosen.toSet())}
        val dialog=builder.create()
        list.setOnItemClickListener{_,_,position,_->
            val item=visible.getOrNull(position) ?: return@setOnItemClickListener
            if(multiple) {
                if(!chosen.add(item.id)) chosen.remove(item.id)
                summary.text="${chosen.size} selected • ${visible.size} options"
                (list.adapter as BaseAdapter).notifyDataSetChanged()
            } else {dialog.dismiss();onPick(setOf(item.id))}
        }
        updateChips();refresh(true);dialog.show()
        dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        root.requestFocus()
    }
    private class FrameLayoutWrapper(context:Context,row:View):android.widget.FrameLayout(context) {
        init {addView(row,android.widget.FrameLayout.LayoutParams(-1,-2).apply {topMargin=dp(context,3);bottomMargin=dp(context,3)})}
    }
    private class Thumb(context:Context,val item:Item):View(context) {
        private val p=Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c:Canvas) {
            val w=width.toFloat();val h=height.toFloat();if(w<=0||h<=0)return
            val a=item.colors.getOrElse(0){0xff39435d.toInt()}
            val b=item.colors.getOrElse(1){0xff7568ad.toInt()}
            val accent=item.colors.getOrElse(2){0xffddd4ff.toInt()}
            val clip=Path().apply {addRoundRect(RectF(0f,0f,w,h),h*.16f,h*.16f,Path.Direction.CW)}
            c.save();c.clipPath(clip);c.drawColor(a)
            p.style=Paint.Style.FILL;p.shader=null
            when(item.kind) {
                "ball" -> {
                    p.shader=RadialGradient(w*.42f,h*.34f,h*.5f,intArrayOf(accent,b,a),null,Shader.TileMode.CLAMP)
                    c.drawCircle(w*.5f,h*.5f,h*.4f,p);p.shader=null
                }
                "pad" -> {p.color=b;c.drawRoundRect(w*.13f,h*.30f,w*.87f,h*.58f,4f,4f,p);p.color=accent;c.drawRect(w*.43f,h*.58f,w*.56f,h*.87f,p)}
                "prop" -> {
                    val preset=com.pxr.beatball.theme.styles.PropCatalog.find(item.id)
                    if(preset!=null) {
                        val k=min(w,h)*.73f
                        for(part in preset.parts.sortedBy {it.z}) {
                            val x=w*.5f+part.x*k;val y=h*.5f-part.y*k
                            val rx=part.sx*k*.58f;val ry=part.sy*k*.58f
                            c.save();c.rotate(-part.rotation,x,y);p.color=part.color
                            when(part.mesh.name) {
                                "S","C"->c.drawOval(x-rx,y-ry,x+rx,y+ry,p)
                                "R"->{p.style=Paint.Style.STROKE;p.strokeWidth=max(1f,k*.065f);c.drawOval(x-rx,y-ry,x+rx,y+ry,p);p.style=Paint.Style.FILL}
                                "G"->{val q=Path().apply{moveTo(x,y-ry);lineTo(x+rx,y);lineTo(x,y+ry);lineTo(x-rx,y);close()};c.drawPath(q,p)}
                                else->c.drawRoundRect(x-rx,y-ry,x+rx,y+ry,2f,2f,p)
                            }
                            c.restore()
                        }
                    }
                }
                "background" -> {
                    p.strokeWidth=max(1f,h*.035f);p.color=b
                    for(i in -1..3) for(j in -1..3) {
                        val x=i*w/3f;val y=j*h/2f
                        when(if(item.mode==33 || item.mode==89 || item.mode==104) 3 else Math.floorMod(item.mode,6)) {
                            0->{p.style=Paint.Style.STROKE;c.drawRect(x,y,x+w/3f,y+h/2f,p)}
                            1->{p.style=Paint.Style.STROKE;c.drawOval(x,y,x+w/3f,y+h/2f,p)}
                            2->{p.style=Paint.Style.FILL;c.drawRect(x,y,x+w/6f,y+h/2f,p)}
                            3->{p.style=Paint.Style.STROKE;val q=Path().apply {moveTo(x+w/6f,y);lineTo(x+w/3f,y+h/4f);lineTo(x+w/6f,y+h/2f);lineTo(x,y+h/4f);close()};c.drawPath(q,p)}
                            4->{p.style=Paint.Style.STROKE;c.drawLine(x,y,x+w/3f,y+h/2f,p)}
                            else->{p.style=Paint.Style.FILL;c.drawCircle(x+w/6f,y+h/4f,h*.10f,p)}
                        }
                    }
                }
                "font" -> {p.color=accent;p.textSize=h*.55f;val font=com.pxr.beatball.theme.styles.WallFonts.all.getOrNull(item.mode);p.typeface=if(font==null) Typeface.DEFAULT_BOLD else Typeface.create(font.family,font.style);p.textAlign=Paint.Align.CENTER;c.drawText("Aa",w*.5f,h*.69f,p)}
                else -> {p.color=accent;p.textSize=h*.45f;p.textAlign=Paint.Align.CENTER;c.drawText(item.title.take(2).uppercase(),w*.5f,h*.65f,p)}
            }
            p.style=Paint.Style.FILL;p.shader=null;c.restore()
        }
    }
}
