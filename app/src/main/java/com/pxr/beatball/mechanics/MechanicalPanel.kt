package com.pxr.beatball.mechanics

import android.content.Context
import android.widget.*
import androidx.appcompat.app.AlertDialog
import com.pxr.beatball.ui.PremiumChoices
import com.pxr.beatball.ui.SettingsStore

/** Experimental UI lives alongside, not inside, the existing camera/prop/branding panels. */
object MechanicalPanel {
    fun attach(context:Context,parent:LinearLayout,store:SettingsStore,onChanged:()->Unit) {
        val button=Button(context).apply {isAllCaps=false}
        fun refresh() {
            val o=store.studioOptions.mechanical
            button.text=if(o.active) "Motion lab • ON (${o.mechanisms.size} types)" else "Motion lab • Original mode"
        }
        refresh();parent.addView(button,LinearLayout.LayoutParams(-1,-2))
        button.setOnClickListener {
            val current=store.studioOptions.mechanical
            val picked=current.mechanisms.toMutableSet()
            val root=LinearLayout(context).apply {
                orientation=LinearLayout.VERTICAL
                val p=(16*resources.displayMetrics.density).toInt();setPadding(p,p,p,p)
            }
            val enabled=Switch(context).apply {text="Enable experimental mechanical mode";isChecked=current.enabled}
            root.addView(enabled)
            val choose=Button(context).apply {isAllCaps=false;text="Mechanisms • ${picked.size} selected"}
            root.addView(choose)
            choose.setOnClickListener {
                PremiumChoices.show(context,"Choose functional mechanisms",
                    Mechanism.entries.map{PremiumChoices.Item(it.name,it.label,if(it.guide) "Travel tracks" else "Moving contacts")},
                    picked.map{it.name}.toSet(),true) { ids ->
                    picked.clear();picked.addAll(Mechanism.entries.filter{it.name in ids})
                    choose.text="Mechanisms • ${picked.size} selected"
                }
            }
            fun slider(label:String,initial:Int):SeekBar {
                val title=TextView(context);root.addView(title)
                val bar=SeekBar(context).apply {max=100;progress=initial.coerceIn(0,100)}
                title.text="$label: ${bar.progress}%"
                bar.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(b:SeekBar?,p:Int,user:Boolean){title.text="$label: $p%"}
                    override fun onStartTrackingTouch(b:SeekBar?)=Unit
                    override fun onStopTrackingTouch(b:SeekBar?)=Unit
                })
                root.addView(bar);return bar
            }
            val intensity=slider("Motion intensity",current.intensity)
            val density=slider("Mechanism frequency",current.density)
            root.addView(TextView(context).apply {
                text="3D wall courses only. Original mode, beat times, selected path and existing rails remain available. Short or crowded intervals may use original bounce motion."
            })
            val scroll=ScrollView(context).apply {addView(root)}
            fun save(o:MechanicalOptions) {
                store.studioOptions=store.studioOptions.copy(mechanical=o)
                onChanged();refresh()
            }
            AlertDialog.Builder(context).setTitle("Experimental motion lab").setView(scroll)
                .setNeutralButton("Original"){_,_->save(MechanicalOptions())}
                .setNegativeButton("Cancel",null)
                .setPositiveButton("Apply"){_,_->
                    save(MechanicalOptions(enabled.isChecked,picked.toSet(),intensity.progress,density.progress).normalized())
                }.show()
        }
    }
}
