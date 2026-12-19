package com.pxr.beatball.ui

import android.content.Context
import com.pxr.beatball.theme.styles.LightingCatalog

/** Searchable and grouped swatch previews; selecting a rig updates the real scene. */
internal object LightingPicker {
    fun show(context:Context,selected:String,onPick:(String)->Unit) {
        val auto=PremiumChoices.Item(LightingCatalog.AUTO,"Auto / Original","Original",
            listOf(0xff18202a.toInt(),0xffdce8ff.toInt(),0xfffff3e4.toInt()),"ball")
        val items=listOf(auto)+LightingCatalog.all.map {
            PremiumChoices.Item(it.id,it.name,it.category,it.swatches,"ball")
        }
        PremiumChoices.show(context,"Professional Lighting • 50 presets",items,
            setOf(LightingCatalog.normalize(selected))) { ids ->
            onPick(LightingCatalog.normalize(ids.firstOrNull()))
        }
    }
}
