package com.pxr.beatball.mechanicsv2

import android.content.Context
import android.widget.*
import androidx.appcompat.app.AlertDialog
import com.pxr.beatball.ui.SettingsStore

/** The independent engine is a separate opt-in course type, not a modifier on path presets. */
object PhysicsPanel {
    fun attach(context:Context,parent:LinearLayout,store:SettingsStore,onChange:()->Unit) {
        val button=Button(context).apply {isAllCaps=false}
        fun refresh(){button.text=if(store.studioOptions.physicsV2.enabled) (if(store.studioOptions.physicsV2.advanced) "Course engine • Advanced mechanics" else "Course engine • Physics V2") else "Course engine • Original"}
        refresh();parent.addView(button,LinearLayout.LayoutParams(-1,-2))
        button.setOnClickListener {
            val o=store.studioOptions.physicsV2
            val root=LinearLayout(context).apply {
                orientation=LinearLayout.VERTICAL
                val p=(16*resources.displayMetrics.density).toInt();setPadding(p,p,p,p)
            }
            val modes=RadioGroup(context)
            val original=RadioButton(context).apply {id=android.view.View.generateViewId();text="Original (Build 89)"}
            val v2=RadioButton(context).apply {id=android.view.View.generateViewId();text="Independent gravity course (V2)"}
            modes.addView(original);modes.addView(v2);modes.check(if(o.enabled) v2.id else original.id)
            root.addView(modes)
            val rails=CheckBox(context).apply {text="Curved rolling rails";isChecked=o.rails}
            val hinges=CheckBox(context).apply {text="Hinged paddles";isChecked=o.hinges}
            root.addView(rails);root.addView(hinges)
            val advanced=CheckBox(context).apply {text="Advanced: variable bounces, spring, flipper, S-bend & scoop";isChecked=o.advanced}
            root.addView(advanced)
            val rotary=CheckBox(context).apply {text="Rotary gripper • catch, carry and release";isChecked=o.rotary}
            root.addView(rotary)
            rotary.isEnabled=advanced.isChecked
            advanced.setOnCheckedChangeListener {_,checked->rotary.isEnabled=checked }
            root.addView(TextView(context).apply {
                text="V2 builds its own descending wall course. Path presets and pad shapes apply to Original mode; V2 retains selected colors/materials. Advanced uses the same gravity solver with additional powered contacts and track shapes. Rotary is optional and may occupy more than one beat interval. Disable Rotary to retain Build 93; disable Advanced for Build 92. Dense notes share a contact cadence; audio is unchanged."
            })
            fun save(value:PhysicsOptions) {
                if(value.enabled && store.planarCourse) {
                    Toast.makeText(context,"Choose Wall course geometry first",Toast.LENGTH_LONG).show()
                    return
                }
                store.studioOptions=store.studioOptions.copy(physicsV2=value)
                onChange();refresh()
            }
            AlertDialog.Builder(context).setTitle("Independent physics engine").setView(root)
                .setNegativeButton("Cancel",null).setPositiveButton("Apply"){_,_->
                    save(PhysicsOptions(modes.checkedRadioButtonId==v2.id,rails.isChecked,hinges.isChecked,advanced.isChecked,advanced.isChecked && rotary.isChecked))
                }.show()
        }
    }
}
