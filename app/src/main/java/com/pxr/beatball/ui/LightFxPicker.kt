package com.pxr.beatball.ui

import android.content.Context
import com.pxr.beatball.theme.styles.LightFxCatalog

internal object LightFxPicker {
    fun show(context:Context,selected:String,onPick:(String)->Unit) {
        val off=PremiumChoices.Item(LightFxCatalog.OFF,"Off / Original","Original")
        val items=listOf(off)+LightFxCatalog.all.map {
            PremiumChoices.Item(it.id,it.name,it.category,listOf(0xff111827.toInt(),it.secondary,it.primary),"ball")
        }
        PremiumChoices.show(context,"Animated Light FX • 50 effects",items,setOf(LightFxCatalog.normalize(selected))) {
            onPick(LightFxCatalog.normalize(it.firstOrNull()))
        }
    }
}
