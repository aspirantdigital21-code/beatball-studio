package com.pxr.beatball.ui

import android.content.Context

object PresetPicker {
    data class Entry(val id:String,val name:String,val category:String,val colors:List<Int> = emptyList(),val kind:String="option",val mode:Int=0)
    fun show(context:Context,title:String,entries:List<Entry>,selected:String,onPick:(String)->Unit) {
        val items=listOf(PremiumChoices.Item("AUTO","Theme default (AUTO)",""))+
            entries.map{PremiumChoices.Item(it.id,it.name,it.category,it.colors,it.kind,it.mode)}
        PremiumChoices.show(context,title,items,setOf(selected)) { ids -> ids.firstOrNull()?.let(onPick) }
    }
}
