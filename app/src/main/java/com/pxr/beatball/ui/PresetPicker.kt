package com.pxr.beatball.ui

import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.Spinner
import android.view.ViewGroup
import android.widget.AdapterView
import androidx.appcompat.app.AlertDialog

/** One category filter plus text search; AUTO remains available in every category. */
object PresetPicker {
    data class Entry(val id: String, val name: String, val category: String)
    fun show(context: Context, title: String, entries: List<Entry>, selected: String, onPick: (String)->Unit) {
        val auto=Entry("AUTO","Theme default (AUTO)","")
        val categories=listOf("All categories")+entries.map { it.category }.distinct()
        val root=LinearLayout(context).apply { orientation=LinearLayout.VERTICAL; val p=(16*resources.displayMetrics.density).toInt();setPadding(p,p,p,0) }
        val category=SelectedSpinner(context).apply { adapter=ArrayAdapter(context,android.R.layout.simple_spinner_dropdown_item,categories) }
        val query=EditText(context).apply { hint="Search presets";setSingleLine(true) }
        val list=ListView(context).apply { choiceMode=ListView.CHOICE_MODE_SINGLE }
        root.addView(category,LinearLayout.LayoutParams(-1,-2));root.addView(query,LinearLayout.LayoutParams(-1,-2))
        root.addView(list,LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,(340*context.resources.displayMetrics.density).toInt()))
        var visible: List<Entry> = emptyList()
        fun refresh() {
            val text=query.text.toString().trim();val cat=category.selectedItemPosition.coerceAtLeast(0)
            visible=listOf(auto)+entries.filter { (cat==0 || it.category==categories[cat]) && (it.name.contains(text,true)||it.category.contains(text,true)) }
            list.adapter=ArrayAdapter(context,android.R.layout.simple_list_item_single_choice,visible.map { if(it.id=="AUTO") it.name else "${it.name}  •  ${it.category}" })
            list.clearChoices(); val index=visible.indexOfFirst { it.id==selected };if(index>=0) {
                list.setItemChecked(index,true)
                list.post { list.setSelectionFromTop(index,(100*context.resources.displayMetrics.density).toInt()) }
            }
        }
        category.onItemSelectedListener=object:AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent:AdapterView<*>?) = Unit
            override fun onItemSelected(parent:AdapterView<*>?, view:android.view.View?, position:Int,id:Long) = refresh()
        }
        query.addTextChangedListener(object:TextWatcher {
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int)=Unit
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int)=refresh()
            override fun afterTextChanged(s:Editable?)=Unit
        })
        val dialog=AlertDialog.Builder(context).setTitle(title).setView(root).setNegativeButton("Cancel",null).create()
        list.setOnItemClickListener { _,_,position,_ -> visible.getOrNull(position)?.let { onPick(it.id);dialog.dismiss() } }
        root.isFocusableInTouchMode=true
        refresh();dialog.show();root.requestFocus()
        dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
    }
}
