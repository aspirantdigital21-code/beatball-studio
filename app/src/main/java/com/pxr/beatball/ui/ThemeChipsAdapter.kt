package com.pxr.beatball.ui

import android.content.Context
import android.content.res.ColorStateList
import android.widget.HorizontalScrollView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.pxr.beatball.theme.Theme
import com.pxr.beatball.theme.ThemeRegistry

class ThemeChipsAdapter(context: Context, selected: String, onSelect: (Theme)->Unit) : HorizontalScrollView(context) {
    init {
        isHorizontalScrollBarEnabled=false
        val group=ChipGroup(context).apply{isSingleSelection=true;isSelectionRequired=true;isSingleLine=true}
        addView(group)
        for(theme in ThemeRegistry.all){
            val chip=Chip(context).apply{
                id=android.view.View.generateViewId()
                text=context.getString(theme.nameRes)
                isCheckable=true
                chipStrokeColor=ColorStateList.valueOf(theme.accent)
                chipStrokeWidth=context.resources.displayMetrics.density
                isChecked=theme.id==selected
                setOnClickListener{onSelect(theme)}
            }
            group.addView(chip)
        }
    }
}
