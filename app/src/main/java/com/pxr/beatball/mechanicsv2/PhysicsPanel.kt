package com.pxr.beatball.mechanicsv2

import android.content.Context
import android.widget.*
import androidx.appcompat.app.AlertDialog
import com.pxr.beatball.ui.SettingsStore

/** The independent engine is a separate opt-in course type, not a modifier on path presets. */
object PhysicsPanel {
    fun attach(context:Context,parent:LinearLayout,store:SettingsStore,onChange:()->Unit) {
        val button=Button(context).apply {isAllCaps=false}
        fun refresh(){button.text=if(store.studioOptions.physicsV2.enabled) (if(store.studioOptions.physicsV2.adaptiveMusic) "Course engine • Music Adaptive" else if(store.studioOptions.physicsV2.advanced) "Course engine • Advanced mechanics" else "Course engine • Physics V2") else "Course engine • Original"}
        refresh();parent.addView(button,LinearLayout.LayoutParams(-1,-2))
        button.setOnClickListener {
            val o=store.studioOptions.physicsV2
            val root=LinearLayout(context).apply {
                orientation=LinearLayout.VERTICAL
                val p=(16*resources.displayMetrics.density).toInt();setPadding(p,p,p,p)
            }
            val modes=RadioGroup(context)
            val original=RadioButton(context).apply {id=android.view.View.generateViewId();text="Original (Build 89)"}
            val v2=RadioButton(context).apply {id=android.view.View.generateViewId();text="Independent gravity course (V2 • Wall / Planar)"}
            modes.addView(original);modes.addView(v2);modes.check(if(o.enabled) v2.id else original.id)
            root.addView(modes)
            val rails=CheckBox(context).apply {text="Curved rolling rails";isChecked=o.rails}
            val hinges=CheckBox(context).apply {text="Hinged paddles";isChecked=o.hinges}
            root.addView(rails);root.addView(hinges)
            val advanced=CheckBox(context).apply {text="Advanced: variable bounces, spring, flipper, S-bend & scoop";isChecked=o.advanced}
            root.addView(advanced)
            val rotary=CheckBox(context).apply {text="Rotary gripper • catch, carry and release";isChecked=o.rotary}
            root.addView(rotary)
            val machines=CheckBox(context).apply {text="New machines: gate, lift, conveyor & full-turn wheel";isChecked=o.machines}
            val steady=CheckBox(context).apply {text="Steady AUTO camera • short trail • fixed theme";isChecked=o.steady}
            root.addView(machines);root.addView(steady)
            val music=CheckBox(context).apply {text="Music sync • beat-aligned contacts and release";isChecked=o.musicSync}
            val compact=CheckBox(context).apply {text="Compact course & close-up AUTO camera";isChecked=o.compact}
            root.addView(music);root.addView(compact)
            val first=CheckBox(context).apply {text="Music First • melody, rhythm, pauses & phrase planning";isChecked=o.musicFirst}
            root.addView(first)
            val adaptive=CheckBox(context).apply {text="Music Adaptive Choreography (experimental)";isChecked=o.adaptiveMusic}
            root.addView(adaptive)
            adaptive.setOnCheckedChangeListener{_,checked->if(checked)modes.check(v2.id)}
            root.addView(TextView(context).apply{text="Optional: Wall uses soft curved guides and beat pads. Adaptive Planar uses pads and quiet holds only, no rails or sliders. Failed Wall adaptation may use the standard Music First course with an explicit status. Turn off to return to previous V2 settings."})
            val manual=CheckBox(context).apply {text="Manual zoom only • no automatic zoom";isChecked=o.manualZoom || o.musicFirst}
            root.addView(manual)
            first.setOnCheckedChangeListener {_,checked->if(checked) { music.isChecked=true;advanced.isChecked=true;machines.isChecked=true;rotary.isChecked=true;steady.isChecked=true;manual.isChecked=true }}
            compact.setOnCheckedChangeListener {_,checked->if(checked) steady.isChecked=true }
            machines.isEnabled=advanced.isChecked
            machines.setOnCheckedChangeListener {_,checked->if(checked) rotary.isChecked=true }
            rotary.isEnabled=advanced.isChecked
            advanced.setOnCheckedChangeListener {_,checked->rotary.isEnabled=checked;machines.isEnabled=checked }
            root.addView(TextView(context).apply {
                text="V2 builds independent courses for Wall and Planar. Planar supports floor-normal hops, rolling rails, gates, hinged swing arms, rotary transfers, raised shuttles, conveyors and full-turn wheels. Powered transfers are selected only when the musical interval permits; no beat timestamps are moved. Enable Advanced, Hinged paddles, Rotary and New machines for the full Planar selection. Original mode supports its original paths and pad shapes. Planar V2 uses directional floor paths and fixed contact discs; V2 retains selected colors/materials. Advanced uses the same gravity solver with additional powered contacts and track shapes. Rotary is optional and may occupy more than one beat interval. Disable New machines and Steady for Build 94 behavior. Disable Rotary for Build 93; disable Advanced for Build 92. Steady fixes the automatic lens distance and holds the initial background; manual angles remain available. Music Sync uses detected note times for machine releases and impact cues. Dense notes still share a feasible contact cadence. Audio is unchanged. Music First analyzes melody proxies, rhythmic attacks, energy transitions and pauses before planning. It tries faster compact contacts, with safe fallback. Music settings are in Sync; manual zoom is in Camera. Vocal separation is not provided."
            })
            fun save(value:PhysicsOptions) {
                store.studioOptions=store.studioOptions.copy(physicsV2=value)
                onChange();refresh()
            }
            AlertDialog.Builder(context).setTitle("Independent physics engine").setView(ScrollView(context).apply {addView(root)})
                .setNegativeButton("Cancel",null).setPositiveButton("Apply"){_,_->
                    save(PhysicsOptions(modes.checkedRadioButtonId==v2.id,rails.isChecked,hinges.isChecked,advanced.isChecked,advanced.isChecked && rotary.isChecked,advanced.isChecked && machines.isChecked,steady.isChecked,music.isChecked || first.isChecked,compact.isChecked,first.isChecked,o.musicMode,o.noteSensitivity,manual.isChecked || first.isChecked,adaptive.isChecked))
                }.show()
        }
    }
}
