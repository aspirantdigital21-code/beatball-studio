package com.pxr.beatball.ui

import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.view.WindowManager
import android.widget.*
import androidx.appcompat.app.AlertDialog

/** A Spinner retaining its adapter and listener contract, but opening at the current selection. */
class SelectedSpinner(context:Context):Spinner(context,Spinner.MODE_DROPDOWN) {
    override fun performClick():Boolean {
        val source=adapter ?: return super.performClick()
        if(source.count==0) return false
        val selected=selectedItemPosition.coerceIn(0,source.count-1)
        val labels=List(source.count) { source.getItem(it)?.toString().orEmpty() }
        val root=LinearLayout(context).apply {
            orientation=LinearLayout.VERTICAL
            isFocusableInTouchMode=true
            val p=(16*resources.displayMetrics.density).toInt()
            setPadding(p,p,p,0)
        }
        val search=EditText(context).apply { hint="Search options";setSingleLine(true) }
        if(labels.size>=12) root.addView(search,LinearLayout.LayoutParams(-1,-2))
        val list=ListView(context).apply { choiceMode=ListView.CHOICE_MODE_SINGLE }
        val density=resources.displayMetrics.density
        root.addView(list,LinearLayout.LayoutParams(-1,(minOf(8,labels.size)*50*density).toInt()))
        var visible=labels.indices.toList()
        fun refresh(query:String) {
            visible=labels.indices.filter { labels[it].contains(query.trim(),true) }
            list.adapter=ArrayAdapter(context,android.R.layout.simple_list_item_single_choice,visible.map { labels[it] })
            list.clearChoices()
            val at=visible.indexOf(selected)
            if(at>=0) {
                list.setItemChecked(at,true)
                list.post { list.setSelectionFromTop(at,(100*density).toInt()) }
            }
        }
        search.addTextChangedListener(object:TextWatcher {
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int)=Unit
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int)=refresh(s?.toString().orEmpty())
            override fun afterTextChanged(s:Editable?)=Unit
        })
        val dialog=AlertDialog.Builder(context).setView(root).setNegativeButton("Cancel",null).create()
        list.setOnItemClickListener { _,_,position,_ ->
            visible.getOrNull(position)?.let { setSelection(it);dialog.dismiss() }
        }
        refresh("")
        dialog.show()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        root.requestFocus()
        return true
    }
}
