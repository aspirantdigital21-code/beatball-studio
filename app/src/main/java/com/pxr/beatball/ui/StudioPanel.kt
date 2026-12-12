package com.pxr.beatball.ui

import android.content.Context
import android.graphics.Color
import android.text.InputFilter
import android.widget.*
import androidx.appcompat.app.AlertDialog
import com.pxr.beatball.theme.styles.*

/** Settings dialogs are opt-in. Applying a dialog snapshots all values for preview and export. */
object StudioPanel {
    fun attach(context:Context, cameraPage:LinearLayout, propsPage:LinearLayout, brandingPage:LinearLayout, store:SettingsStore, onChange:(StudioOptions)->Unit) {
        fun button(parent:LinearLayout,title:String,action:()->Unit) {
            parent.addView(Button(context).apply { text=title;setOnClickListener { action() } },LinearLayout.LayoutParams(-1,-2))
        }
        fun save(value:StudioOptions) { store.studioOptions=value;onChange(value) }
        button(cameraPage,"Camera angle, zoom & framing") {
            val current=store.studioOptions
            val old=current.camera;val f=Fields(context)
            val mode=f.choice("Viewing angle",CameraAngle.entries.map { it.name },old.angle.ordinal)
            val yaw=f.slider("Yaw",-60,60,old.yaw)
            val pitch=f.slider("Pitch",-45,65,old.pitch)
            val roll=f.slider("Roll",-35,35,old.roll)
            val frame=f.check("Auto framing",old.autoFrame)
            val zoom=f.slider("Optical/dolly zoom %",75,180,old.zoom)
            val distance=f.slider("Camera distance %",65,160,old.distance)
            val fov=f.slider("Vertical FOV °",24,65,old.fov)
            val follow=f.slider("Follow tightness %",0,100,old.follow)
            val ahead=f.slider("Look ahead %",0,100,old.lookAhead)
            f.note("CUSTOM enables manual angles. Zoom and FOV also work with AUTO angle. Tight zoom can intentionally crop distant pads.")
            val framing=f.choice("Quick framing (optional)",listOf("Use sliders","Close-up","Medium","Wide"),0)
            f.dialog("Camera viewing angle",{save(current.copy(camera=CameraOptions()))}) {
                val quick=framing.selectedItemPosition
                val z=if(quick==0) zoom() else intArrayOf(100,145,100,80)[quick]
                val v=if(quick==0) fov() else intArrayOf(38,34,38,48)[quick]
                save(current.copy(camera=CameraOptions(CameraAngle.entries[mode.selectedItemPosition],yaw(),pitch(),roll(),
                    frame.isChecked,z,if(quick==0) distance() else 100,v,follow(),ahead())))
            }
        }
        button(propsPage,"3D props • 50 variants") {
            val current=store.studioOptions;val old=current.props;val f=Fields(context)
            val mode=f.choice("Mode",PropMode.entries.map { it.name },old.mode.ordinal)
            val picked=old.ids.toMutableSet()
            val select=Button(context).apply { text="Select props (${picked.size})" }
            select.setOnClickListener {
                val items=PropCatalog.all.map { p->PremiumChoices.Item(p.id,p.name,p.category,p.parts.map { it.color }.distinct(),"prop") }
                PremiumChoices.show(context,"Choose props for MANUAL",items,picked.toSet(),true) { ids ->
                    picked.clear();picked.addAll(ids);select.text="Select props (${picked.size})";mode.setSelection(PropMode.MANUAL.ordinal)
                }
            }
            f.root.addView(select)
            val placement=f.choice("Placement",PropPlacement.entries.map { it.name },old.placement.ordinal)
            val size=f.slider("Size %",50,150,old.size)
            val density=f.slider("Density %",0,100,old.density)
            val spacing=f.slider("Spacing %",75,180,old.spacing)
            val glow=f.slider("Glow %",0,100,old.glow)
            val reactive=f.check("Beat reactive",old.reactive)
            f.dialog("3D props",{save(current.copy(props=PropOptions()))}) {
                save(current.copy(props=PropOptions(PropMode.entries[mode.selectedItemPosition],picked.toSet(),
                    PropPlacement.entries[placement.selectedItemPosition],size(),density(),spacing(),glow(),reactive.isChecked)))
            }
        }
        button(brandingPage,"Wall name / branding") {
            val current=store.studioOptions;val old=current.wall;val f=Fields(context)
            val enabled=f.check("Enable wall branding",old.enabled)
            val text=EditText(context).apply { hint="Your name or brand";setText(old.text);maxLines=3;filters=arrayOf(InputFilter.LengthFilter(120)) }
            f.root.addView(text)
            val font=f.choice("Font style",WallFonts.all.map { it.name },old.font)
            val place=f.choice("Placement",WallPlacement.entries.map { it.name },old.placement.ordinal)
            val finish=f.choice("Finish",WallFinish.entries.map { it.name },old.finish.ordinal)
            f.note("Text color (#RRGGBB)")
            val color=EditText(context).apply { setSingleLine();setText(String.format("#%06X",old.color and 0xffffff)) }
            f.root.addView(color)
            val size=f.slider("Size %",40,160,old.size)
            val opacity=f.slider("Opacity %",0,100,old.opacity)
            val rotation=f.slider("Rotation",-45,45,old.rotation)
            val tracking=f.slider("Letter spacing",0,20,old.tracking)
            val spacing=f.slider("Repeat distance %",50,180,old.spacing)
            val glow=f.slider("Glow %",0,100,old.glow)
            val reactive=f.check("Beat reactive glow",old.reactive)
            f.dialog("Wall name / branding",{save(current.copy(wall=WallOptions()))}) {
                val col=runCatching { Color.parseColor(color.text.toString()) }.getOrElse { old.color }
                save(current.copy(wall=WallOptions(enabled.isChecked,text.text.toString(),font.selectedItemPosition,
                    WallPlacement.entries[place.selectedItemPosition],WallFinish.entries[finish.selectedItemPosition],col,
                    size(),opacity(),rotation(),tracking(),spacing(),glow(),reactive.isChecked)))
            }
        }
    }
    fun showBackgroundLook(context:Context,store:SettingsStore,onChange:()->Unit) {
        val old=store.backgroundLook
        val f=Fields(context)
        val quality=f.choice("Preview quality",PreviewQuality.entries.map { it.name },old.quality.ordinal)
        val scale=f.slider("Pattern density %",50,200,old.scale)
        val rotation=f.slider("Pattern rotation °",-180,180,old.rotation)
        val brightness=f.slider("Brightness %",50,150,old.brightness)
        val contrast=f.slider("Contrast %",50,150,old.contrast)
        val sharpness=f.slider("Edge sharpness %",50,150,old.sharpness)
        val glow=f.slider("Glow %",0,200,old.glow)
        val depth=f.slider("Surface depth / gloss %",50,150,old.depth)
        f.note("HD uses full preview resolution. Ultra adds multisampling; Smooth prioritizes playback. MP4 is rendered at its selected resolution. Pattern controls affect procedural backgrounds.")
        f.dialog("Background appearance",{store.backgroundLook=BackgroundLook();onChange()}) {
            store.backgroundLook=BackgroundLook(scale(),rotation(),brightness(),contrast(),sharpness(),glow(),depth(),PreviewQuality.entries[quality.selectedItemPosition])
            onChange()
        }
    }
    private class Fields(val context:Context) {
        val root=LinearLayout(context).apply { orientation=LinearLayout.VERTICAL;val d=(16*resources.displayMetrics.density).toInt();setPadding(d,d,d,d) }
        fun note(s:String)=root.addView(TextView(context).apply { text=s })
        fun check(label:String,checked:Boolean)=CheckBox(context).apply { text=label;isChecked=checked;root.addView(this) }
        fun choice(label:String,labels:List<String>,selected:Int):Spinner {
            note(label)
            return SelectedSpinner(context).apply { pickerTitle=label;fontPreview=label=="Font style";adapter=ArrayAdapter(context,android.R.layout.simple_spinner_dropdown_item,labels);setSelection(selected.coerceIn(0,labels.lastIndex));root.addView(this) }
        }
        fun slider(label:String,min:Int,max:Int,initial:Int):()->Int {
            val title=TextView(context);root.addView(title)
            val seek=SeekBar(context).apply { this.max=max-min;progress=initial.coerceIn(min,max)-min }
            fun refresh(){title.text="$label: ${seek.progress+min}"}
            seek.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s:SeekBar?,p:Int,user:Boolean)=refresh()
                override fun onStartTrackingTouch(s:SeekBar?)=Unit
                override fun onStopTrackingTouch(s:SeekBar?)=Unit
            })
            root.addView(seek);refresh();return {seek.progress+min}
        }
        fun dialog(title:String,reset:()->Unit,apply:()->Unit) {
            val scroll=ScrollView(context).apply { addView(root) }
            AlertDialog.Builder(context).setTitle(title).setView(scroll).setNeutralButton("Reset"){_,_->reset()}
                .setNegativeButton("Cancel",null).setPositiveButton("Apply"){_,_->apply()}.show()
        }
    }
}
