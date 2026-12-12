package com.pxr.beatball.ui

import android.content.Context
import android.widget.Spinner

/** Native adapter contract with premium picker and immediate user selection callback. */
class SelectedSpinner(context:Context):Spinner(context,Spinner.MODE_DROPDOWN) {
    var onUserPick:((Int)->Unit)?=null
    var pickerTitle="Choose option"
    var fontPreview=false
    override fun performClick():Boolean {
        val source=adapter ?: return super.performClick()
        if(source.count==0) return false
        val selected=selectedItemPosition.coerceIn(0,source.count-1)
        val items=List(source.count) { i ->
            PremiumChoices.Item(i.toString(),source.getItem(i)?.toString().orEmpty(),kind=if(fontPreview) "font" else "option",mode=i)
        }
        PremiumChoices.show(context,pickerTitle,items,setOf(selected.toString())) { ids ->
            val index=ids.firstOrNull()?.toIntOrNull() ?: return@show
            if(index in 0 until source.count) {
                setSelection(index,false)
                onUserPick?.invoke(index)
            }
        }
        return true
    }
}
