package com.pxr.beatball

import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.pxr.beatball.audio.*
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.engine.PathStyle
import com.pxr.beatball.engine.DirectionalPaths
import com.pxr.beatball.engine.GenerativePaths
import com.pxr.beatball.engine.PathMode
import com.pxr.beatball.theme.styles.PadCatalog
import com.pxr.beatball.theme.styles.BallCatalog
import com.pxr.beatball.theme.styles.BackgroundCatalog
import com.pxr.beatball.ui.PresetPicker
import com.pxr.beatball.engine.GeneratedScore
import com.pxr.beatball.engine.RunPlan
import com.pxr.beatball.ai.GeminiPlanner
import com.pxr.beatball.ai.GeminiSettings
import com.pxr.beatball.ai.RunPart
import com.pxr.beatball.ai.RunFile
import com.pxr.beatball.ai.SavedRun
import android.graphics.Bitmap
import androidx.appcompat.app.AlertDialog
import android.text.InputType
import android.net.Uri
import java.io.File
import kotlin.random.Random
import com.pxr.beatball.ui.SettingsStore
import com.pxr.beatball.ui.ThemeChipsAdapter
import com.pxr.beatball.theme.ThemeRegistry
import com.pxr.beatball.theme.BackgroundId
import android.content.res.ColorStateList
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayout
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlin.math.roundToInt
import android.text.Editable
import android.text.TextWatcher
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.pxr.beatball.export.ExportController
import com.pxr.beatball.export.VideoExporter
import com.pxr.beatball.render.BeatView
import com.pxr.beatball.render.OverlayConfig
import com.pxr.beatball.render.SceneFilter
import com.pxr.beatball.render.ShotMode
import com.pxr.beatball.render.TransitionStyle
import kotlinx.coroutines.*

class MainActivity : AppCompatActivity() {
    private lateinit var player: PlayerController
    private lateinit var beatView: BeatView
    private lateinit var play: Button
    private lateinit var restart: Button
    private lateinit var info: TextView
    private var analysis: BeatDetector.Analysis? = null
    private var musicMap: MusicMap? = null
    private var job: Job? = null
    private var layoutJob: Job? = null
    private var score: GeneratedScore? = null
    private var generatedAudio: File? = null
    private var duration = 30
    private var sceneLength = 8
    private lateinit var gemini: GeminiSettings
    private var aiJob: Job? = null
    private var aiBackgroundJob: Job? = null
    private var activePlan: RunPlan? = null
    private var planDuration = 30
    private var planInterval = 8
    private var planSeed = 0L
    private var savedRun: SavedRun? = null
    private lateinit var exportButton: Button
    private lateinit var exportMp4Button: Button
    private var currentAudioUri: Uri? = null
    private var currentTimeline: Timeline = Timeline(doubleArrayOf())
    private var currentDurationSec = 0.0
    private var sessionPhysics=false
    private var sessionAdaptive=false
    private var sessionMusicMode:MusicMode?=null
    private fun activeStudioOptions()=com.pxr.beatball.theme.styles.SessionStudioOptions.effective(settings.studioOptions,sessionPhysics,sessionMusicMode,sessionAdaptive)
    private fun applySessionOptions(){beatView.setStudioOptions(activeStudioOptions())}
    // Retain the audio and already decoded analysis across Android activity
    // recreation (e.g. configuration changes), not across process death.
    private data class MusicSession(
        val uri:Uri,val file:File?,val duration:Double,val timeline:Timeline,
        val analysis:BeatDetector.Analysis?,val map:MusicMap?,val result:BeatDetector.Result?,
        val score:GeneratedScore?,val run:SavedRun?,val sessionPhysics:Boolean,val sessionMusicMode:MusicMode?,val sessionAdaptive:Boolean
    )
    override fun onRetainCustomNonConfigurationInstance():Any? {
        val uri=currentAudioUri?:return null
        if(currentTimeline.beats.size<2 && (currentTimeline.music?.notes?.size?:0)<2)return null
        return MusicSession(uri,generatedAudio,currentDurationSec,currentTimeline,analysis,musicMap,result,score,savedRun,sessionPhysics,sessionMusicMode,sessionAdaptive)
    }
    private fun restoreMusicSession(){
        val session=lastCustomNonConfigurationInstance as? MusicSession ?: return
        if(session.file!=null && !session.file.isFile){info.text="Previous audio file is unavailable; import music again";return}
        try{
            player.load(session.uri)
            generatedAudio=session.file;currentAudioUri=session.uri;currentDurationSec=session.duration
            currentTimeline=session.timeline;analysis=session.analysis;musicMap=session.map
            result=session.result;score=session.score;savedRun=session.run
            sessionPhysics=session.sessionPhysics;sessionMusicMode=session.sessionMusicMode;sessionAdaptive=session.sessionAdaptive;applySessionOptions()
            ready=true
            beatView.totalDuration=session.duration;beatView.setTimeline(currentTimeline)
            info.text="Music retained • "+beatView.physicsV2Status()
        }catch(e:Exception){
            ready=false
            info.text="Could not reopen retained music: "+(e.message?:e.javaClass.simpleName)
        }
    }
    private var exportJob: Job? = null
    private var exporting = false
    private var mechanicalAudioExport = false
    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    private val exportListener: (ExportController.State) -> Unit = { st ->
        when (st) {
            is ExportController.State.Idle -> {
                exporting = false
                sync()
            }
            is ExportController.State.Running -> {
                exporting = true
                info.text = getString(R.string.exporting, (st.progress * 100f).roundToInt())
                sync()
            }
            is ExportController.State.Done -> {
                exporting = false
                val res = if (st.customTarget) R.string.asset_saved else R.string.exported
                info.setText(res)
                Toast.makeText(this, res, Toast.LENGTH_LONG).show()
                sync()
            }
            is ExportController.State.Failed -> {
                exporting = false
                info.text = getString(R.string.export_error, st.message)
                sync()
            }
            is ExportController.State.Cancelled -> {
                exporting = false
                info.setText(R.string.export_cancelled)
                sync()
            }
        }
    }
    private lateinit var cameraChoice: Spinner
    private lateinit var backgroundChoice: Spinner
    private lateinit var pathChoice: Spinner

    private enum class Export(
        val title: Int,
        val part: RunPart? = null,
        val extension: String = "json",
        val mime: String = "application/json"
    ) {
        VIDEO(R.string.save_video_mp4, extension = "mp4", mime = "video/mp4"),
        AUDIO(R.string.save_audio, extension = "wav", mime = "audio/wav"),
        STILL(R.string.save_frame, extension = "png", mime = "image/png"),
        RUN(R.string.save_full_run, RunPart.FULL),
        MUSIC(R.string.save_music_plan, RunPart.MUSIC),
        DESIGN(R.string.save_scene_design, RunPart.DESIGN),
        BACKGROUND(R.string.save_background, RunPart.BACKGROUND),
        TILES(R.string.save_tiles, RunPart.TILES),
        MARBLE(R.string.save_marble, RunPart.MARBLE),
        TRACK(R.string.save_track, RunPart.TRACK),
        CAMERA(R.string.save_camera, RunPart.CAMERA)
    }

    private var pendingExport: Export? = null
    private val exportPicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val mode = pendingExport
        pendingExport = null
        val uri = result.data?.data
        if (result.resultCode == RESULT_OK && uri != null && mode != null) writeExport(uri, mode)
    }
    private val runPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) openRun(uri)
    }
    private lateinit var settings: SettingsStore
    private var sensitivity = 1.1
    private var result: BeatDetector.Result? = null
    private var ready = false
    private var pocketWavUri: Uri? = null
    private val pocketWavPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pocketWavUri = uri
        if(uri != null) pocketJsonPicker.launch(arrayOf("application/json","text/plain","application/octet-stream"))
    }
    private val pocketJsonPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val wav = pocketWavUri
        pocketWavUri = null
        if(wav != null && uri != null) importPocket(wav,uri)
    }
    private fun importPocket(wav: Uri,json: Uri) {
        if(ExportController.isRunning) return
        clearSource()
        info.text = "Verifying Pocket WAV and score…"
        job = lifecycleScope.launch {
            var file: File? = null
            try {
                val target = File.createTempFile("beatball-pocket-",".wav",cacheDir)
                file = target
                val (imported,detected,hybrid) = withContext(Dispatchers.IO) {
                    val ctx=currentCoroutineContext()
                    val source=PocketScoreImporter.load(this@MainActivity,wav,json,target){ctx.ensureActive()}
                    val pcm=source.pcm
                    val map=MusicIntelligence.analyze(pcm.samples,pcm.sampleRate){ctx.ensureActive()}
                    Triple(source,BeatDetector.analyze(pcm.samples,pcm.sampleRate),HybridMusicMapBuilder.build(source.score,map))
                }
                val uri=Uri.fromFile(target)
                player.load(uri)
                generatedAudio=target
                currentAudioUri=uri
                currentDurationSec=hybrid.duration
                beatView.totalDuration=currentDurationSec
                analysis=detected; musicMap=hybrid
                sessionPhysics=true;sessionMusicMode=null;sessionAdaptive=false;applySessionOptions()
                if(!settings.pathSeedLocked && settings.pathMode!=PathMode.PRESET)settings.seed=Random.nextLong()
                repick()
                Toast.makeText(this@MainActivity,"Verified ${imported.score.style}: ${imported.score.notes.size} notes, ${imported.score.bpm} BPM",Toast.LENGTH_LONG).show()
            } catch(e: CancellationException) { throw e }
            catch(e: Exception) {
                ready=false;player.release()
                info.text="Pocket import failed: "+(e.message ?: "Invalid music package")
                sync()
            } finally { if(file != generatedAudio) file?.delete() }
        }
    }
    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            clearSource()
            info.setText(R.string.decoding)
            job = lifecycleScope.launch {
                var audio: File? = null
                try {
                    if (MidiParser.isMidi(this@MainActivity, uri)) {
                        if(!settings.pathSeedLocked && settings.pathMode!=PathMode.PRESET)settings.seed=Random.nextLong()
                        val file = File.createTempFile("beatball-midi-", ".wav", cacheDir)
                        audio = file
                        val (generated, timeline) = withContext(Dispatchers.Default) {
                            val ctx = currentCoroutineContext()
                            val parsed = MidiParser.parse(this@MainActivity, uri)
                            val gen = GeneratedScore.fromMidi(parsed, settings.seed)
                            ScoreAudio.write(gen, file) { ctx.ensureActive() }
                            gen to gen.timeline(settings.path,settings.seed,settings.pathDesign)
                        }
                        val fileUri = Uri.fromFile(file)
                        player.load(fileUri)
                        generatedAudio = file
                        currentAudioUri = fileUri
                        currentDurationSec = generated.seconds.toDouble()
                        score = generated
                        currentTimeline = timeline
                        beatView.totalDuration = currentDurationSec
                        beatView.setTimeline(timeline)
                        ready = true
                        info.text = getString(R.string.generated_stats, generated.seconds, generated.sections, generated.bpm)
                        sync()
                    } else {
                        val (pcm, a, musical) = withContext(Dispatchers.Default) {
                            val decoded = AudioDecoder.decode(this@MainActivity, uri,com.pxr.beatball.audio.AudioDurationPolicy.MEDIA_SECONDS,requireComplete=true)
                            val ctx=currentCoroutineContext()
                            Triple(decoded,BeatDetector.analyze(decoded.samples, decoded.sampleRate),
                                MusicIntelligence.analyze(decoded.samples,decoded.sampleRate){ctx.ensureActive()})
                        }
                        currentAudioUri = uri
                        currentDurationSec = pcm.samples.size.toDouble() / pcm.sampleRate
                        beatView.totalDuration = currentDurationSec
                        analysis = a
                        musicMap = musical
                        if(!settings.pathSeedLocked && settings.pathMode!=PathMode.PRESET)settings.seed=Random.nextLong()
                        repick()
                        player.load(uri)
                    }
                } catch(e: CancellationException){throw e} catch(e: Exception){ready=false; player.release(); sync(); info.setText(R.string.decode_error)}
            }
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window,false)
        WindowInsetsControllerCompat(window,window.decorView).apply { hide(WindowInsetsCompat.Type.systemBars()); systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE }
        gemini = GeminiSettings(this)
        settings=SettingsStore(this); sensitivity=settings.sensitivity*.05
        player=PlayerController(this){sync()}
        val root=FrameLayout(this); beatView=BeatView(this,{player.time},{player.playing},{player.started}); root.addView(beatView,FrameLayout.LayoutParams(-1,-1))
        beatView.onCourseStateChanged={
            if(!beatView.physicsV2Ready())player.pause()
            if(::info.isInitialized && activeStudioOptions().physicsV2.enabled)info.text=beatView.physicsV2Status()
            sync()
        }
        beatView.offset=settings.syncOffsetMs/1000.0; beatView.zoom=if(settings.studioOptions.physicsV2.manualZoom) settings.manualZoomPercent/100f else .75f+settings.zoom*.01f; beatView.trailLength=settings.trail
        beatView.overlayConfig = OverlayConfig(title = settings.overlayTitle, showProgress=false, showCounter=false)
        beatView.setTheme(ThemeRegistry.find(settings.themeId))
        beatView.setPresetSelection(settings.presetSelection())
        applySessionOptions()
        val controls=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(16),dp(12),dp(16),dp(14)); background=GradientDrawable().apply { setColor(0xf7191b25.toInt()); cornerRadius=dp(28).toFloat(); setStroke(dp(1),0xff383b4d.toInt()) } }
        val params=FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM).apply { setMargins(dp(6),0,dp(6),dp(10)) }
        root.addView(controls,params)
        val header=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL }
        controls.addView(header,LinearLayout.LayoutParams(-1,dp(42)))
        val handle=TextView(this).apply {
            text="↕  Studio settings"
            setTextColor(Color.WHITE);textSize=19f
            gravity=Gravity.CENTER_VERTICAL
            typeface=android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL)
            contentDescription="Drag to resize settings panel, or tap to change height"
        }
        header.addView(handle,LinearLayout.LayoutParams(0,-1,1f))
        val collapse=Button(this).apply { text="Preview";isAllCaps=false;setOnClickListener { controls.visibility=View.GONE } }
        header.addView(collapse,LinearLayout.LayoutParams(-2,-1))
        val pageContainer=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL}
        val scroll=ScrollView(this).apply {
            isFillViewport=false;isVerticalScrollBarEnabled=true
            descendantFocusability=android.view.ViewGroup.FOCUS_BEFORE_DESCENDANTS
            addView(pageContainer)
        }
        val row = LinearLayout(this)
        controls.addView(row)
        val tinted=mutableListOf<Button>()
        val sliders=mutableListOf<SeekBar>()
        fun accent(color:Int){
            val disabled=0xff48454e.toInt()
            for(b in tinted){b.backgroundTintList=ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled),intArrayOf()),intArrayOf(disabled,color));b.setTextColor(0xff16151b.toInt())}
            for(s in sliders){s.thumbTintList=ColorStateList.valueOf(color);s.progressTintList=ColorStateList.valueOf(color)}
        }
        fun button(label: Int,action: ()->Unit): Button = MaterialButton(this).apply { cornerRadius=dp(14);tinted.add(this);setText(label); setOnClickListener{action()}; row.addView(this,LinearLayout.LayoutParams(0,-2,1f).apply { if (row.childCount > 0) marginStart=dp(6) }) }
        button(R.string.pick_song){picker.launch(arrayOf("audio/*", "audio/midi", "audio/x-midi", "application/octet-stream"))}; play=button(R.string.play){if(ready && beatView.physicsV2Ready())player.toggle()}; restart=button(R.string.restart){if(ready && beatView.physicsV2Ready())player.restart()}
        val tabs=TabLayout(this).apply {
            tabMode=TabLayout.MODE_SCROLLABLE
            tabGravity=TabLayout.GRAVITY_START
            isInlineLabel=true
        }
        controls.addView(tabs,LinearLayout.LayoutParams(-1,dp(46)))
        controls.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val pages=Array(8) {
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(8), 0, 0)
                visibility = if (it == 0) View.VISIBLE else View.GONE
                pageContainer.addView(this, LinearLayout.LayoutParams(-1, -2))
            }
        }
        val createPage=pages[0];val lookPage=pages[1];val pathPage=pages[2];val cameraPage=pages[3]
        val propsPage=pages[4];val brandingPage=pages[5];val effectsPage=pages[6];val syncPage=pages[7]
        for(label in listOf("Create","Look","Path","Camera","Props","Branding","Effects","Audio")) {
            tabs.addTab(tabs.newTab().setText(label))
        }
        var pageIndex=0
        var restoringScroll=false
        var scrollSave:Runnable?=null
        fun restorePage(index:Int) {
            restoringScroll=true
            pages.forEachIndexed { i,page->page.visibility=if(i==index) View.VISIBLE else View.GONE }
            pageIndex=index
            scroll.post {
                scroll.scrollTo(0,settings.studioScroll(index))
                scroll.post { restoringScroll=false }
            }
        }
        scroll.setOnScrollChangeListener { _,_,y,_,_ ->
            if(!restoringScroll) {
                scrollSave?.let { scroll.removeCallbacks(it) }
                val index=pageIndex
                val save=Runnable { settings.saveStudioScroll(index,y) }
                scrollSave=save;scroll.postDelayed(save,180)
            }
        }
        tabs.addOnTabSelectedListener(object:TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab:TabLayout.Tab) {
                scrollSave?.let { scroll.removeCallbacks(it) };scrollSave=null
                if(!restoringScroll) settings.saveStudioScroll(pageIndex,scroll.scrollY)
                settings.studioTab=tab.position
                restorePage(tab.position)
            }
            override fun onTabUnselected(tab:TabLayout.Tab)=Unit
            override fun onTabReselected(tab:TabLayout.Tab)=Unit
        })
        val generate = MaterialButton(this).apply {
            setText(R.string.generate_run)
            cornerRadius = dp(12)
            tinted.add(this)
            setOnClickListener { generateRun() }
        }
        createPage.addView(generate, LinearLayout.LayoutParams(-1, -2))
        createPage.addView(MaterialButton(this).apply {
            text="Music Studio • Offline / Gemini / AI Music"
            cornerRadius=dp(12);tinted.add(this)
            setOnClickListener { showMusicStudioChooser() }
        }, LinearLayout.LayoutParams(-1,-2))
        createPage.addView(MaterialButton(this).apply {
            text="AI Song to Piano Studio"
            cornerRadius=dp(12);tinted.add(this)
            setOnClickListener { showPianoStudio() }
        }, LinearLayout.LayoutParams(-1,-2))
        createPage.addView(MaterialButton(this).apply {
            text="Import Pocket Music (WAV + JSON)"
            cornerRadius=dp(12);tinted.add(this)
            setOnClickListener {
                if(!ExportController.isRunning) pocketWavPicker.launch(arrayOf("audio/wav","audio/x-wav","audio/*","application/octet-stream"))
            }
        }, LinearLayout.LayoutParams(-1,-2))
        val files = LinearLayout(this)
        exportMp4Button = MaterialButton(this).apply {
            setText(R.string.export_mp4)
            cornerRadius = dp(12)
            tinted.add(this)
            setOnClickListener { startMp4Export() }
        }
        createPage.addView(exportMp4Button, LinearLayout.LayoutParams(-1, -2))
        createPage.addView(files)
        exportButton = MaterialButton(this).apply {
            setText(R.string.save_assets)
            cornerRadius = dp(12)
            tinted.add(this)
            setOnClickListener { chooseExport() }
        }
        files.addView(exportButton, LinearLayout.LayoutParams(0, -2, 1f))
        files.addView(MaterialButton(this).apply {
            setText(R.string.open_run_file)
            cornerRadius = dp(12)
            tinted.add(this)
            setOnClickListener { runPicker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(6) })
        val aiRow = LinearLayout(this)
        createPage.addView(aiRow)
        for ((label, action) in listOf(
            R.string.ai_describe to { showPrompt() },
            R.string.ai_settings to { showAiSettings() }
        )) {
            aiRow.addView(MaterialButton(this).apply {
                setText(label)
                cornerRadius = dp(12)
                tinted.add(this)
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { if (aiRow.childCount > 0) marginStart=dp(6) })
        }
        info = TextView(this).apply {
            setText(R.string.empty)
            setTextColor(0xffd1d5e7.toInt())
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(0xff272a38.toInt())
                cornerRadius = dp(12).toFloat()
            }
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        controls.addView(info, 2)
        info.maxLines=3
        info.ellipsize=android.text.TextUtils.TruncateAt.END
        lookPage.addView(ThemeChipsAdapter(this,settings.themeId){theme -> settings.themeId=theme.id;beatView.setTheme(theme);accent(theme.accent)})
        val lightingButton=Button(this).apply { isAllCaps=false }
        fun refreshLightingLabel() {
            val preset=com.pxr.beatball.theme.styles.LightingCatalog.find(settings.studioOptions.lightingPreset)
            lightingButton.text="Lighting Studio • "+(preset?.name ?: "Auto / Original")+" • 50 presets"
        }
        refreshLightingLabel()
        lightingButton.setOnClickListener {
            if(!beatView.supportsRealisticMode) {
                Toast.makeText(this,"Lighting presets require the Filament 3D renderer",Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if(ExportController.isRunning) return@setOnClickListener
            com.pxr.beatball.ui.LightingPicker.show(this,settings.studioOptions.lightingPreset) { id ->
                settings.studioOptions=settings.studioOptions.copy(lightingPreset=id)
                applySessionOptions()
                refreshLightingLabel()
            }
        }
        lookPage.addView(lightingButton,LinearLayout.LayoutParams(-1,-2))
        val lightFxButton=Button(this).apply{isAllCaps=false}
        fun refreshLightFx() {
            val o=settings.studioOptions
            val fx=com.pxr.beatball.theme.styles.LightFxCatalog.find(o.lightFx)
            lightFxButton.text="Animated Light FX • "+(fx?.name ?: "Off")
        }
        refreshLightFx()
        lightFxButton.setOnClickListener {
            if(!beatView.supportsRealisticMode) {
                Toast.makeText(this,"Animated effects require the 3D renderer",Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if(ExportController.isRunning) return@setOnClickListener
            com.pxr.beatball.ui.LightFxPicker.show(this,settings.studioOptions.lightFx){id->
                settings.studioOptions=settings.studioOptions.copy(lightFx=id)
                applySessionOptions();refreshLightFx()
            }
        }
        lookPage.addView(lightFxButton,LinearLayout.LayoutParams(-1,-2))
        val lightFxLabel=TextView(this).apply{text="Light FX intensity: ${settings.studioOptions.lightFxStrength}%"}
        lookPage.addView(lightFxLabel)
        lookPage.addView(SeekBar(this).apply {
            max=100;progress=settings.studioOptions.lightFxStrength
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar:SeekBar?,value:Int,user:Boolean) {
                    lightFxLabel.text="Light FX intensity: $value%"
                    if(user && !ExportController.isRunning) {
                        settings.studioOptions=settings.studioOptions.copy(lightFxStrength=value)
                        applySessionOptions()
                    }
                }
                override fun onStartTrackingTouch(bar:SeekBar?)=Unit
                override fun onStopTrackingTouch(bar:SeekBar?)=Unit
            })
        },LinearLayout.LayoutParams(-1,-2))
        lookPage.addView(TextView(this).apply {
            text="50 animated spatial patterns. Effects use scene time and existing music/collision pulses. Off restores the original scene."
            textSize=12f
        })
        lookPage.addView(TextView(this).apply {
            text="Lighting affects real 3D materials. Pause for a full look; Smooth playback may reduce bloom and shadows. Export uses full selected lighting."
            textSize=12f
        })
        fun <T> option(page: LinearLayout, label: Int, values: List<T>, labels: List<Int>, selected: T, change: (T) -> Unit): Spinner {
            val optionRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            page.addView(optionRow)
            optionRow.addView(TextView(this).apply { setText(label); setTextColor(0xffd1d5e7.toInt()) }, LinearLayout.LayoutParams(dp(116), -2))
            val spin = com.pxr.beatball.ui.SelectedSpinner(this).apply {
                adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                    labels.map { getString(it) })
                setSelection(values.indexOf(selected))
                var lastApplied=-1
                fun applySelection(position:Int) {
                    if(position in values.indices && lastApplied!=position) {
                        lastApplied=position;change(values[position])
                    }
                }
                onUserPick={applySelection(it)}
                onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                    override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                    override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                        applySelection(position)
                    }
                }
            }
            optionRow.addView(spin, LinearLayout.LayoutParams(0, dp(44), 1f))
            return spin
        }
        option(createPage, R.string.run_length, listOf(15, 30, 60, 120, 180),
            listOf(R.string.seconds_15, R.string.seconds_30, R.string.seconds_60, R.string.seconds_120, R.string.seconds_180), duration) {
            duration = it
        }
        option(createPage, R.string.scene_length, listOf(4, 8, 16, 30, 60, 120),
            listOf(R.string.seconds_4, R.string.seconds_8, R.string.seconds_16, R.string.seconds_30, R.string.seconds_60, R.string.seconds_120), sceneLength) {
            sceneLength = it
        }
        beatView.setShot(settings.shot)
        beatView.setFilter(settings.filter)
        beatView.setTransition(settings.transition)
        beatView.setSmoothPlayback(settings.smoothPlayback)
        beatView.planarCourse = settings.planarCourse
        val physicsCheck = CheckBox(this).apply {
            setText(R.string.realistic_motion_experimental)
            setTextColor(0xffd1d5e7.toInt())
            isChecked = false
            isEnabled = beatView.supportsRealisticMode && !settings.planarCourse
            setOnCheckedChangeListener { _, enabled ->
                player.pause()
                beatView.realisticMode = enabled
            }
        }
        option(pathPage,R.string.course_geometry,listOf(false,true),
            listOf(R.string.course_wall,R.string.course_planar),settings.planarCourse) { planar ->
            if (settings.planarCourse != planar) {
                player.pause()
                if (planar) physicsCheck.isChecked=false
                settings.planarCourse=planar
                beatView.planarCourse=planar
                physicsCheck.isEnabled=beatView.supportsRealisticMode && !planar
            }
        }
        pathPage.addView(physicsCheck, LinearLayout.LayoutParams(-1, -2))
        syncPage.addView(CheckBox(this).apply {
            setText(R.string.mechanical_audio_export)
            setTextColor(0xffd1d5e7.toInt())
            isChecked = false
            isEnabled = beatView.supportsRealisticMode
            setOnCheckedChangeListener { _, enabled -> mechanicalAudioExport = enabled }
        }, LinearLayout.LayoutParams(-1, -2))
        option(effectsPage, R.string.render_quality, listOf(true, false),
            listOf(R.string.quality_smooth, R.string.quality_full), settings.smoothPlayback) {
            if (settings.smoothPlayback != it) {
                settings.smoothPlayback = it
                beatView.setSmoothPlayback(it)
            }
        }
        cameraChoice = option(cameraPage, R.string.shot, ShotMode.entries, ShotMode.entries.map { it.label }, settings.shot) {
            if (settings.shot != it) { settings.shot = it; beatView.setShot(it) }
        }
        option(effectsPage, R.string.filter, SceneFilter.entries, SceneFilter.entries.map { it.label }, settings.filter) {
            if (settings.filter != it) { settings.filter = it; beatView.setFilter(it) }
        }
        option(effectsPage, R.string.transition, TransitionStyle.entries, TransitionStyle.entries.map { it.label }, settings.transition) {
            if (settings.transition != it) { settings.transition = it; beatView.setTransition(it) }
        }
        option(syncPage, R.string.hits, BeatDetector.HitMode.entries,
            listOf(R.string.hits_balanced, R.string.hits_melody, R.string.hits_accents), settings.hitMode) {
            if (settings.hitMode != it) { settings.hitMode = it; repick() }
        }
        val bgAudioCheck = CheckBox(this).apply {
            setText(R.string.bg_playback)
            setTextColor(0xffd1d5e7.toInt())
            isChecked = settings.backgroundAudio
            setOnCheckedChangeListener { _, checked -> settings.backgroundAudio = checked }
        }
        syncPage.addView(bgAudioCheck, LinearLayout.LayoutParams(-1, -2))
        fun catalogButton(title: String, entries: List<PresetPicker.Entry>, selected: ()->String,
                          save: (String)->Unit): Button {
            val button=Button(this)
            fun refresh() { button.text="$title: ${entries.firstOrNull { it.id==selected() }?.name ?: "Theme default (AUTO)"}" }
            refresh()
            button.setOnClickListener {
                PresetPicker.show(this,title,entries,selected()) { id ->
                    save(id);beatView.setPresetSelection(settings.presetSelection());refresh()
                }
            }
            lookPage.addView(button,LinearLayout.LayoutParams(-1,-2))
            return button
        }
        catalogButton("Pad Selector",PadCatalog.all.map { PresetPicker.Entry(it.id,it.name,it.category,it.colors.toList()+it.edgeColor,"pad",it.patternMode.toInt()) },
            { settings.padPresetId }) { settings.padPresetId=it }
        catalogButton("Ball Selector",BallCatalog.all.map { PresetPicker.Entry(it.id,it.name,it.category,it.colors.toList()+it.glowColor,"ball",it.patternMode.toInt()) },
            { settings.ballPresetId }) { settings.ballPresetId=it }
        val customBackgroundButton=catalogButton("Background Selector",BackgroundCatalog.all.map { PresetPicker.Entry(it.id,it.name,it.category,listOf(it.a,it.b,it.accent),"background",it.mode.toInt()) },
            { settings.backgroundPresetId }) { id ->
                aiBackgroundJob?.cancel()
                settings.backgroundPresetId=id
                beatView.applyBackgroundSelection(BackgroundId.entries.firstOrNull { it.name==settings.backgroundId },settings.presetSelection())
            }
        if(beatView.supportsRealisticMode) com.pxr.beatball.ui.StudioPanel.attach(this,cameraPage,propsPage,brandingPage,settings) { applySessionOptions() }
        if(beatView.supportsRealisticMode) com.pxr.beatball.mechanicsv2.PhysicsPanel.attach(this,pathPage,settings) {
            player.pause()
            applySessionOptions()
            if(settings.studioOptions.physicsV2.manualZoom) beatView.zoom=settings.manualZoomPercent/100f
            Toast.makeText(this,beatView.physicsV2Status(),Toast.LENGTH_LONG).show()
        }
        val backgroundIds=BackgroundId.values()
        val backgroundNames=intArrayOf(R.string.bg_auto,R.string.bg_tiles,R.string.bg_marble,R.string.bg_grid,R.string.bg_stars,R.string.bg_waves,R.string.bg_rangoli,R.string.bg_bubbles,R.string.bg_studio_wall,R.string.bg_purple_tiles,R.string.bg_speaker_wall,R.string.bg_concrete_grid,R.string.bg_toy_wall,R.string.bg_wood_slats,R.string.bg_hex_honeycomb,R.string.bg_terrazzo,R.string.bg_cyber_chevron)
        val backgroundRow=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
        lookPage.addView(backgroundRow)
        backgroundRow.addView(TextView(this).apply{setText(R.string.background)},LinearLayout.LayoutParams(dp(105),-2))
        val backgroundSpinner=com.pxr.beatball.ui.SelectedSpinner(this).apply{
            pickerTitle="Built-in background"
            adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,backgroundNames.map{getString(it)})
            setSelection(backgroundIds.indexOfFirst{it.name==settings.backgroundId}+1)
        }
        backgroundChoice = backgroundSpinner
        backgroundRow.addView(backgroundSpinner,LinearLayout.LayoutParams(0,-2,1f))
        beatView.setBackground(backgroundIds.firstOrNull{it.name==settings.backgroundId})
        fun applyBuiltInBackground(position:Int,force:Boolean) {
            val selected=backgroundIds.getOrNull(position-1)
            val selectedName=selected?.name?:"AUTO"
            if(force || settings.backgroundId!=selectedName) {
                aiBackgroundJob?.cancel()
                settings.backgroundId=selectedName
                settings.backgroundPresetId="AUTO"
                customBackgroundButton.text="Background Selector: Theme default (AUTO)"
                beatView.applyBackgroundSelection(selected,settings.presetSelection())
            }
        }
        backgroundSpinner.onUserPick={applyBuiltInBackground(it,true)}
        backgroundSpinner.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
            override fun onNothingSelected(parent:AdapterView<*>?)=Unit
            override fun onItemSelected(parent:AdapterView<*>?,v:View?,position:Int,id:Long) {
                applyBuiltInBackground(position,false)
            }
        }
        lookPage.addView(Button(this).apply {
            text="Background appearance • HD / Ultra"
            setOnClickListener {
                com.pxr.beatball.ui.StudioPanel.showBackgroundLook(this@MainActivity,settings) {
                    beatView.setPresetSelection(settings.presetSelection())
                }
            }
        })
        lookPage.addView(Button(this).apply {
            text="Generate AI background"
            isEnabled=beatView.supportsRealisticMode
            setOnClickListener { showAiBackgroundDialog() }
        })
        lookPage.addView(Button(this).apply {
            text="Use selected built-in background"
            setOnClickListener { applyBuiltInBackground(backgroundSpinner.selectedItemPosition,true) }
        })
        propsPage.addView(Button(this).apply {
            text="AI prop director (wall)"
            isEnabled=beatView.supportsRealisticMode
            setOnClickListener { showPropDirectionDialog() }
        })
        propsPage.addView(Button(this).apply {
            text="Reset prop direction"
            setOnClickListener { aiBackgroundJob?.cancel();beatView.applyPropDirection(null) }
        })
        val paths=PathStyle.values()
        val pathLabels=intArrayOf(R.string.path_classic,R.string.path_auto,R.string.path_zigzag,R.string.path_circle,R.string.path_spiral,R.string.path_wave,R.string.path_free,R.string.path_switchback,R.string.path_braid,R.string.path_fall,R.string.path_cascade,R.string.path_orbit_drop,R.string.path_pendulum,R.string.path_double_step,R.string.path_pinball_bounce,R.string.path_square)
        val pathRow=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL }
        pathPage.addView(pathRow)
        val titleInput = EditText(this).apply {
            setHint(R.string.overlay_hint)
            setText(settings.overlayTitle)
            setTextColor(Color.WHITE)
            setHintTextColor(0x88cccccc.toInt())
            isSingleLine = true
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val txt = s?.toString().orEmpty()
                    settings.overlayTitle = txt
                    beatView.overlayConfig = OverlayConfig(title = txt, showProgress=false, showCounter=false)
                }
            })
        }
        brandingPage.addView(TextView(this).apply { text="Video header name (blank hides header)" })
        brandingPage.addView(titleInput, LinearLayout.LayoutParams(-1, -2))
        pathRow.addView(TextView(this).apply { setText(R.string.path_style) },LinearLayout.LayoutParams(dp(105),-2))
        val spinner=com.pxr.beatball.ui.SelectedSpinner(this).apply {
            pickerTitle="Path style"
            adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,pathLabels.map { getString(it) } + DirectionalPaths.styles.map { DirectionalPaths.label(it) } + paths.drop(30).map{GenerativePaths.label(it)})
            setSelection(paths.indexOf(settings.path))
        }
        pathChoice = spinner
        pathRow.addView(spinner,LinearLayout.LayoutParams(0,-2,1f))
        fun applyPathSelection(position:Int) {
            val selected=paths.getOrNull(position) ?: return
            if(settings.path != selected) {
                settings.path=selected
                rebuildTimeline()
            }
        }
        spinner.onUserPick={applyPathSelection(it)}
        spinner.onItemSelectedListener=object:AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent:AdapterView<*>?)=Unit
            override fun onItemSelected(parent:AdapterView<*>?,v:View?,position:Int,id:Long) {
                applyPathSelection(position)
            }
        }
        val modeSpinner=Spinner(this).apply {
            adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,
                listOf("Preset","Procedural","Hybrid","Music Generated"))
            setSelection(settings.pathMode.ordinal)
        }
        val secondarySpinner=Spinner(this).apply {
            adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,paths.map{GenerativePaths.label(it)})
            setSelection(settings.secondaryPath.ordinal)
            visibility=if(settings.pathMode==PathMode.HYBRID)View.VISIBLE else View.GONE
        }
        pathPage.addView(TextView(this).apply{text="Path generation mode"})
        pathPage.addView(modeSpinner);pathPage.addView(secondarySpinner)
        modeSpinner.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
            override fun onNothingSelected(parent:AdapterView<*>?)=Unit
            override fun onItemSelected(parent:AdapterView<*>?,v:View?,position:Int,id:Long){
                val mode=PathMode.entries[position]
                secondarySpinner.visibility=if(mode==PathMode.HYBRID)View.VISIBLE else View.GONE
                if(settings.pathMode!=mode){settings.pathMode=mode;rebuildTimeline()}
            }
        }
        secondarySpinner.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
            override fun onNothingSelected(parent:AdapterView<*>?)=Unit
            override fun onItemSelected(parent:AdapterView<*>?,v:View?,position:Int,id:Long){
                val p=paths[position];if(settings.secondaryPath!=p){settings.secondaryPath=p;rebuildTimeline()}
            }
        }
        val variationLabel=TextView(this).apply{text="Variation: "+settings.pathVariation+"%"}
        pathPage.addView(variationLabel)
        pathPage.addView(SeekBar(this).apply{
            max=100;progress=settings.pathVariation
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(bar:SeekBar?,value:Int,user:Boolean){variationLabel.text="Variation: "+value+"%";if(user)settings.pathVariation=value}
                override fun onStartTrackingTouch(bar:SeekBar?)=Unit
                override fun onStopTrackingTouch(bar:SeekBar?){rebuildTimeline()}
            })
        })
        val seedInput=EditText(this).apply{
            inputType=InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
            setText(settings.seed.toString());setSingleLine(true)
            hint="Layout seed"
        }
        pathPage.addView(seedInput)
        pathPage.addView(CheckBox(this).apply{
            text="Lock layout seed for future generations";isChecked=settings.pathSeedLocked
            setOnCheckedChangeListener{_,checked->settings.pathSeedLocked=checked}
        })
        pathPage.addView(Button(this).apply{
            text="Apply layout seed"
            setOnClickListener{
                val value=seedInput.text.toString().toLongOrNull()
                if(value==null)seedInput.error="Enter a valid integer" else {settings.seed=value;rebuildTimeline()}
            }
        })
        pathPage.addView(Button(this).apply {
            setText(R.string.new_path)
            setOnClickListener {
                settings.seed=Random.nextLong()
                seedInput.setText(settings.seed.toString())
                rebuildTimeline()
            }
        })
        fun slider(page: LinearLayout,label: Int,max: Int,initial: Int,changed:(Int)->Unit) { val r=LinearLayout(this); page.addView(r); r.gravity=Gravity.CENTER_VERTICAL; r.addView(TextView(this).apply { setText(label) },LinearLayout.LayoutParams(dp(105),-2)); r.addView(SeekBar(this).apply { sliders.add(this);this.max=max; progress=initial; setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(bar:SeekBar?,value:Int,fromUser:Boolean){if(fromUser)changed(value)}; override fun onStartTrackingTouch(bar:SeekBar?){}; override fun onStopTrackingTouch(bar:SeekBar?){} }) },LinearLayout.LayoutParams(0,-2,1f)) }
        slider(syncPage, R.string.sensitivity,60,settings.sensitivity){settings.sensitivity=it; sensitivity=it*.05; repick()}
        val offsetLabel=TextView(this).apply {text="Sync offset: ${settings.syncOffsetMs} ms"}
        syncPage.addView(offsetLabel)
        syncPage.addView(TextView(this).apply {text="Positive offset: action earlier • negative: action later";textSize=12f})
        val offsetBar=SeekBar(this).apply {max=200;progress=(settings.syncOffsetMs+500)/5}
        syncPage.addView(offsetBar)
        offsetBar.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar:SeekBar?,value:Int,user:Boolean) {
                val ms=value*5-500;offsetLabel.text="Sync offset: $ms ms"
                if(user) {settings.syncOffsetMs=ms;beatView.offset=ms/1000.0}
            }
            override fun onStartTrackingTouch(bar:SeekBar?)=Unit
            override fun onStopTrackingTouch(bar:SeekBar?)=Unit
        })
        syncPage.addView(Button(this).apply {text="Reset sync offset (shared audio clock)";setOnClickListener {
            settings.syncOffsetMs=0;beatView.offset=0.0;offsetBar.progress=100
        }})
        val musicModes=MusicMode.entries
        val musicModeButton=Button(this)
        fun refreshMusicMode(){musicModeButton.text="Music First mode: ${activeStudioOptions().physicsV2.musicMode.name}"}
        refreshMusicMode();syncPage.addView(musicModeButton)
        musicModeButton.setOnClickListener {
            val labels=arrayOf("Combined","Dominant melody (vocal/instrument proxy)","Rhythm / bass / percussion","Instrumental emphasis (estimated)")
            androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Music emphasis")
                .setSingleChoiceItems(labels,activeStudioOptions().physicsV2.musicMode.ordinal){dialog,index->
                    val o=settings.studioOptions
                    if(sessionPhysics)sessionMusicMode=musicModes[index] else settings.studioOptions=o.copy(physicsV2=o.physicsV2.copy(musicMode=musicModes[index]))
                    player.pause();applySessionOptions()
                    refreshMusicMode();dialog.dismiss()
                    Toast.makeText(this,beatView.physicsV2Status(),Toast.LENGTH_LONG).show()
                }.setNegativeButton("Cancel",null).show()
        }
        val noteLabel=TextView(this).apply {text="Music note sensitivity: ${settings.studioOptions.physicsV2.noteSensitivity}%"}
        syncPage.addView(noteLabel)
        val noteBar=SeekBar(this).apply {max=100;progress=settings.studioOptions.physicsV2.noteSensitivity}
        syncPage.addView(noteBar)
        noteBar.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar:SeekBar?,value:Int,user:Boolean){noteLabel.text="Music note sensitivity: $value%"}
            override fun onStartTrackingTouch(bar:SeekBar?)=Unit
            override fun onStopTrackingTouch(bar:SeekBar?) {
                val o=settings.studioOptions
                settings.studioOptions=o.copy(physicsV2=o.physicsV2.copy(noteSensitivity=noteBar.progress))
                player.pause();applySessionOptions()
                Toast.makeText(this@MainActivity,beatView.physicsV2Status(),Toast.LENGTH_LONG).show()
            }
        })
        val zoomLabel=TextView(this).apply {text="Camera zoom: %.2fx".format(settings.manualZoomPercent/100f)}
        cameraPage.addView(zoomLabel)
        val zoomBar=SeekBar(this).apply {max=250;progress=settings.manualZoomPercent-50}
        cameraPage.addView(zoomBar)
        fun applyManualZoom(factor:Float) {
            val pct=(factor*100).roundToInt().coerceIn(50,300)
            settings.manualZoomPercent=pct
            val o=settings.studioOptions
            if(o.physicsV2.enabled && !o.physicsV2.manualZoom) {
                settings.studioOptions=o.copy(physicsV2=o.physicsV2.copy(manualZoom=true))
                applySessionOptions()
            }
            settings.zoom=(pct-75).coerceIn(0,50)
            beatView.zoom=if(o.physicsV2.enabled) pct/100f else .75f+settings.zoom*.01f
            zoomBar.progress=pct-50
            zoomLabel.text="Camera zoom: %.2fx".format(beatView.zoom)
        }
        zoomBar.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar:SeekBar?,value:Int,user:Boolean){if(user) applyManualZoom((value+50)/100f)}
            override fun onStartTrackingTouch(bar:SeekBar?)=Unit
            override fun onStopTrackingTouch(bar:SeekBar?)=Unit
        })
        beatView.onZoomGesture={applyManualZoom(it)}
        cameraPage.addView(Button(this).apply {text="Reset zoom • 1x";setOnClickListener{applyManualZoom(1f)}})
        slider(effectsPage, R.string.trail_length,46,settings.trail){settings.trail=it; beatView.trailLength=it}
        accent(ThemeRegistry.find(settings.themeId).accent)
        var fraction=settings.studioPanelHeight/100f
        fun resizePanel() {
            if(root.height<=0) return
            val collapsed=fraction<.28f
            row.visibility=if(collapsed) View.GONE else View.VISIBLE
            info.visibility=if(collapsed) View.GONE else View.VISIBLE
            tabs.visibility=if(collapsed) View.GONE else View.VISIBLE
            scroll.visibility=if(collapsed) View.GONE else View.VISIBLE
            val h=(root.height*fraction).toInt().coerceAtLeast(dp(62))
            if(controls.layoutParams.height!=h) controls.layoutParams=controls.layoutParams.apply { height=h }
        }
        root.addOnLayoutChangeListener { _,_,_,_,_,_,_,_,_->resizePanel() }
        var downY=0f;var downFraction=fraction;var moved=false
        handle.setOnTouchListener { v,event->
            when(event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    downY=event.rawY;downFraction=fraction;moved=false;v.parent.requestDisallowInterceptTouchEvent(true);true
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    val dy=downY-event.rawY
                    if(kotlin.math.abs(dy)>dp(8)) moved=true
                    if(moved && root.height>0) {fraction=(downFraction+dy/root.height).coerceIn(.15f,.90f);resizePanel()}
                    true
                }
                android.view.MotionEvent.ACTION_UP,android.view.MotionEvent.ACTION_CANCEL -> {
                    if(!moved && event.actionMasked==android.view.MotionEvent.ACTION_UP) {
                        fraction=when {fraction<.28f->.50f;fraction<.75f->.88f;else->.15f}
                        v.performClick()
                    }
                    settings.studioPanelHeight=(fraction*100).toInt();resizePanel()
                    v.parent.requestDisallowInterceptTouchEvent(false);true
                }
                else->false
            }
        }
        beatView.setOnClickListener {
            controls.visibility=if(controls.visibility==View.VISIBLE) View.GONE else View.VISIBLE
            if(controls.visibility==View.VISIBLE) resizePanel()
        }
        ExportController.addListener(exportListener)
        setContentView(root)
        val restore=settings.studioTab.coerceIn(0,pages.lastIndex)
        if(restore!=0) tabs.selectTab(tabs.getTabAt(restore)) else restorePage(0)
        root.post { resizePanel() }
        restoreMusicSession()
        sync()
    }
    private fun clearSource() {
        aiJob?.cancel()
        job?.cancel()
        layoutJob?.cancel()
        player.release()
        ExportController.releaseGeneratedAudio(generatedAudio)
        generatedAudio = null
        sessionPhysics=false;sessionMusicMode=null;sessionAdaptive=false
        score = null
        savedRun = null
        analysis = null
        musicMap = null
        result = null
        ready = false
        currentAudioUri = null
        currentDurationSec = 0.0
        currentTimeline = Timeline(doubleArrayOf())
        beatView.totalDuration = currentDurationSec
        beatView.setTimeline(currentTimeline)
        applySessionOptions()
        sync()
    }



    private val demucsModelPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)installDemucs(uri)
    }
    private val demucsSongPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)showDemucsRange(uri)
    }
    private fun pianoBusy()=exporting || ExportController.isRunning || job?.isActive==true
    private fun showAiModelManager(){
        if(pianoBusy())return
        val file=DemucsModelStore.model(this)
        val status=if(file.isFile)"Model file present • checksum verified before each use" else "Not installed • approx. 235 MB"
        AlertDialog.Builder(this).setTitle("AI Model Manager")
            .setMessage("Basic Pitch: built in\nDemucs htdemucs_6s v1: "+status+"\n\nDownload once, or import the exact ONNX model. Audio processing stays on-device. No paid API.")
            .setPositiveButton("Download"){_,_->installDemucs(null)}
            .setNeutralButton("Import ONNX"){_,_->demucsModelPicker.launch(arrayOf("application/octet-stream","*/*"))}
            .setNegativeButton("Manage / close"){_,_->
                if(file.isFile)AlertDialog.Builder(this).setTitle("Demucs model")
                    .setMessage("Delete the downloaded model? Saved stems and piano sessions are kept.")
                    .setPositiveButton("Delete"){_,_->if(!pianoBusy()){file.delete();showAiModelManager()}}
                    .setNegativeButton("Close",null).show()
            }.show()
    }
    private fun installDemucs(uri:Uri?){
        if(pianoBusy())return
        val dialog=AlertDialog.Builder(this).setTitle("Install Demucs")
            .setMessage("Preparing model transfer…").setCancelable(false)
            .setNegativeButton("Cancel"){_,_->job?.cancel()}.show()
        job=lifecycleScope.launch{
            try{
                withContext(Dispatchers.IO){
                    val ctx=currentCoroutineContext()
                    val update:(Int)->Unit={p->runOnUiThread{if(dialog.isShowing)dialog.setMessage("Model transfer / verification: "+p+"%")}}
                    if(uri==null)DemucsModelStore.download(this@MainActivity,{ctx.ensureActive()},update)
                    else DemucsModelStore.importModel(this@MainActivity,uri,{ctx.ensureActive()},update)
                }
                Toast.makeText(this@MainActivity,"Demucs model verified and installed",Toast.LENGTH_LONG).show()
            }catch(e:CancellationException){throw e}
            catch(e:Exception){AlertDialog.Builder(this@MainActivity).setTitle("Model installation failed").setMessage(e.message?:e.javaClass.simpleName).setPositiveButton("OK",null).show()}
            finally{dialog.dismiss();sync()}
        }
    }
    private fun showDemucsRange(uri:Uri){
        if(pianoBusy())return
        if(!DemucsModelStore.model(this).isFile){showAiModelManager();return}
        val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(18),dp(8),dp(18),dp(8))}
        fun field(label:String,value:String):EditText{
            panel.addView(TextView(this).apply{text=label})
            return EditText(this).apply{setText(value);inputType=InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL;setSingleLine(true);panel.addView(this)}
        }
        val start=field("Start time in seconds","0")
        val end=field("End time in seconds (max 300-second selection)","15")
        panel.addView(TextView(this).apply{text="Experimental CPU neural separation. Six stereo WAV stems will be saved. Requires substantial free RAM; use a short selection first. Keep the app open during separation."})
        val dialog=AlertDialog.Builder(this).setTitle("Demucs • six-stem separation").setView(panel)
            .setNegativeButton("Cancel",null).setPositiveButton("Separate",null).create()
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
            val a=start.text.toString().toDoubleOrNull();val b=end.text.toString().toDoubleOrNull()
            if(a==null || b==null || !a.isFinite() || !b.isFinite() || a<0 || a>86400 || b-a !in .5..com.pxr.beatball.audio.AudioDurationPolicy.MEDIA_SECONDS.toDouble()){
                end.error="Choose a valid 0.5–300 second interval";return@setOnClickListener
            }
            dialog.dismiss();separateDemucs(uri,a,b)
        }
    }
    private fun separateDemucs(uri:Uri,a:Double,b:Double)=runDemucs(uri,a,b,null)
    private fun resumeDemucs(){
        if(pianoBusy())return
        job=lifecycleScope.launch{
            val pending=withContext(Dispatchers.IO){DemucsSeparator.pending(this@MainActivity)}
            if(pending.isEmpty()){Toast.makeText(this@MainActivity,"No resumable separations",Toast.LENGTH_SHORT).show();return@launch}
            AlertDialog.Builder(this@MainActivity).setTitle("Resume separation")
                .setItems(pending.map{java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it.lastModified()))}.toTypedArray()){_,i->
                    val file=pending[i]
                    AlertDialog.Builder(this@MainActivity).setTitle("Incomplete separation")
                        .setItems(arrayOf("Resume from last saved chunk","Discard checkpoint")){_,action->
                            if(action==0)runDemucs(null,0.0,0.0,file.name)
                            else AlertDialog.Builder(this@MainActivity).setTitle("Discard saved incomplete separation?")
                                .setMessage("Only this incomplete job will be removed.")
                                .setNegativeButton("Cancel",null).setPositiveButton("Discard"){_,_->if(!pianoBusy())job=lifecycleScope.launch{withContext(Dispatchers.IO){file.deleteRecursively()}}}.show()
                        }.setNegativeButton("Close",null).show()
                }.setNegativeButton("Close",null).show()
        }
    }
    private fun runDemucs(uri:Uri?,a:Double,b:Double,resumeId:String?){
        if(pianoBusy())return
        val am=getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val memory=android.app.ActivityManager.MemoryInfo();am.getMemoryInfo(memory)
        if(memory.lowMemory || memory.availMem<1200L*1024*1024){
            AlertDialog.Builder(this).setTitle("Insufficient available RAM")
                .setMessage("Demucs needs substantial native memory. Close other apps or use Basic Pitch instead.")
                .setPositiveButton("OK",null).show();return
        }
        player.pause();sync()
        val dialog=AlertDialog.Builder(this).setTitle("Demucs neural separation")
            .setMessage(if(resumeId==null)"Decoding stereo audio and loading model…" else "Restoring completed chunks…")
            .setCancelable(false).setNegativeButton("Cancel after current chunk"){_,_->job?.cancel()}.show()
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        job=lifecycleScope.launch{
            try{
                val session=withContext(Dispatchers.IO){
                    val ctx=currentCoroutineContext()
                    val pm=getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
                    var lastCheck=0L
                    val guard:()->Unit={
                        ctx.ensureActive()
                        val now=android.os.SystemClock.elapsedRealtime()
                        if(now-lastCheck>=2000){
                            lastCheck=now;am.getMemoryInfo(memory)
                            require(!memory.lowMemory && memory.availMem>=256L*1024*1024){"Low available RAM. Resume later from the saved checkpoint."}
                            if(Build.VERSION.SDK_INT>=29)require(pm.currentThermalStatus<android.os.PowerManager.THERMAL_STATUS_SEVERE){"Device is too hot. Resume after cooling."}
                        }
                    }
                    val progress:(Int)->Unit={p->runOnUiThread{if(dialog.isShowing)dialog.setMessage("Separating six sources: "+p+"%")}}
                    if(resumeId!=null)DemucsSeparator.resume(this@MainActivity,resumeId,guard,progress)
                    else{
                        DemucsSeparator.separateRange(this@MainActivity,b-a,{offset,length->
                            AudioDecoder.decode(this@MainActivity,requireNotNull(uri),startSeconds=a+offset,portionSeconds=length,stereo=true)
                        },guard,progress)
                    }
                }
                dialog.dismiss();showDemucsStems(session)
            }catch(e:CancellationException){throw e}
            catch(e:OutOfMemoryError){Toast.makeText(this@MainActivity,"Not enough memory. Resume after freeing RAM, or use Basic Pitch.",Toast.LENGTH_LONG).show()}
            catch(e:Exception){AlertDialog.Builder(this@MainActivity).setTitle("Separation paused or failed").setMessage((e.message?:e.javaClass.simpleName)+"\nCheck Resume separation for a saved checkpoint.").setPositiveButton("OK",null).show()}
            finally{dialog.dismiss();sync()}
        }
    }
    private fun openLastDemucs(){
        if(pianoBusy())return
        job=lifecycleScope.launch{
            try{
                val session=withContext(Dispatchers.IO){DemucsSeparator.last(this@MainActivity)}?:error("No separated stem session")
                showDemucsStems(session)
            }catch(e:CancellationException){throw e}
            catch(e:Exception){Toast.makeText(this@MainActivity,e.message?:"Could not reopen stems",Toast.LENGTH_LONG).show()}
        }
    }
    private fun showDemucsStems(session:DemucsSeparator.Session){
        val labels=DemucsSeparator.SOURCES.map{it.replaceFirstChar{c->c.uppercaseChar()}}+listOf("Multi-stem piano mixer","YAMNet • classify audio stem")
        AlertDialog.Builder(this).setTitle("Six stems • select source for piano")
            .setItems(labels.toTypedArray()){_,index->
                if(index==DemucsSeparator.SOURCES.size)showMultiStemMixer(session)
                else if(index==DemucsSeparator.SOURCES.size+1)classifyStem(session)
                else{
                    val stem=DemucsSeparator.SOURCES[index]
                    showPianoRange(Uri.fromFile(session.file(stem)),session.frames.toDouble()/DemucsSeparator.RATE)
                }
            }.setNegativeButton("Close",null).show()
    }
    private fun showMultiStemMixer(session:DemucsSeparator.Session){
        val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(14),dp(8),dp(14),dp(8))}
        val defaults=mapOf("vocals" to 100,"piano" to 85,"guitar" to 65,"bass" to 55,"other" to 35,"drums" to 70)
        val checks=ArrayList<CheckBox>();val gains=ArrayList<SeekBar>()
        val previewButtons=ArrayList<Button>()
        var previewPlayer:android.media.MediaPlayer?=null
        var previewJob:Job?=null
        var previewFile:File?=null
        var previewButton:Button?=null
        var previewLabel=""
        fun stopPreview(){
            previewJob?.cancel();previewJob=null
            previewPlayer?.release();previewPlayer=null
            previewFile?.delete();previewFile=null
            previewButton?.text=previewLabel;previewButton=null
        }
        fun playFile(file:File,button:Button){
            val p=android.media.MediaPlayer();previewPlayer=p
            p.setDataSource(file.absolutePath)
            p.setOnPreparedListener{if(previewPlayer===it)it.start()}
            p.setOnCompletionListener{stopPreview()}
            p.setOnErrorListener{_,_,_->stopPreview();true}
            p.prepareAsync()
        }
        fun selected()=DemucsSeparator.SOURCES.mapIndexed{i,stem->MultiStemPiano.Selection(stem,if(checks[i].isChecked)gains[i].progress else 0)}
        player.pause();sync()
        for(stem in DemucsSeparator.SOURCES){
            val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
            val check=CheckBox(this).apply{text=stem.replaceFirstChar{it.uppercaseChar()}+if(stem=="drums")" (listen only)" else "";isChecked=stem!="drums"}
            val playStem=Button(this).apply{text="Solo"}
            row.addView(check,LinearLayout.LayoutParams(0,-2,1f));row.addView(playStem)
            panel.addView(row);checks.add(check);previewButtons.add(playStem)
            val gain=SeekBar(this).apply{max=100;progress=defaults[stem]?:60;isEnabled=check.isChecked}
            val level=TextView(this).apply{text="${gain.progress}%"}
            panel.addView(level);panel.addView(gain);gains.add(gain)
            check.setOnCheckedChangeListener{_,v->gain.isEnabled=v}
            gain.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(bar:SeekBar?,value:Int,user:Boolean){level.text="$value%"}
                override fun onStartTrackingTouch(bar:SeekBar?){}
                override fun onStopTrackingTouch(bar:SeekBar?){}
            })
            playStem.setOnClickListener{
                if(previewButton===playStem){stopPreview();return@setOnClickListener}
                stopPreview();previewButton=playStem;previewLabel="Solo";playStem.text="Stop"
                try{playFile(session.file(stem),playStem)}catch(e:Exception){stopPreview();Toast.makeText(this,e.message?:"Preview failed",Toast.LENGTH_SHORT).show()}
            }
        }
        fun previewMix(button:Button,all:Boolean){
            if(previewButton===button){stopPreview();return}
            stopPreview();previewButton=button;previewLabel=button.text.toString();button.text="Stop"
            val selection=if(all)DemucsSeparator.SOURCES.map{MultiStemPiano.Selection(it,100)} else selected()
            previewJob=lifecycleScope.launch{
                var file:File?=null
                try{
                    val target=File.createTempFile("stem-mix-",".wav",cacheDir);file=target
                    withContext(Dispatchers.IO){
                        val ctx=currentCoroutineContext()
                        val pcm=MultiStemPiano.mix(session,selection){ctx.ensureActive()}
                        MultiStemPiano.writePreview(target,pcm){ctx.ensureActive()}
                    }
                    previewFile=target;playFile(target,button)
                }catch(e:CancellationException){throw e}
                catch(e:Exception){stopPreview();Toast.makeText(this@MainActivity,e.message?:"Mix preview failed",Toast.LENGTH_SHORT).show()}
                finally{if(file!=previewFile)file?.delete()}
            }
        }
        panel.addView(Button(this).apply{text="Preview selected mix";setOnClickListener{previewMix(this,false)}})
        panel.addView(Button(this).apply{text="Preview all stems (reconstructed)";setOnClickListener{previewMix(this,true)}})
        fun spinner(label:String,items:List<String>):Spinner{
            panel.addView(TextView(this).apply{text=label})
            return Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,items);panel.addView(this)}
        }
        val mode=spinner("Piano conversion",listOf("Solo Melody","Selective Piano","Full Piano Cover")).apply{setSelection(2)}
        val voice=spinner("Piano voice",listOf("Sampled Yamaha C5 Grand","Soft sampled piano","Felt-style filtered piano","Electric (synthesized)"))
        val sensitivity=SeekBar(this).apply{max=100;progress=60}
        panel.addView(TextView(this).apply{text="Note sensitivity"});panel.addView(sensitivity)
        panel.addView(TextView(this).apply{text="Each pitched stem is transcribed separately. Cached notes are reused when gains, selected stems or arrangement change. Drums are audio-preview only; no artificial piano pitches are assigned."})
        val dialog=AlertDialog.Builder(this).setTitle("Multi-stem piano mixer").setView(ScrollView(this).apply{addView(panel)})
            .setNegativeButton("Cancel",null).setPositiveButton("Extract & combine",null).create()
        dialog.setOnDismissListener{stopPreview()}
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
            val selection=selected()
            if(selection.none{it.gain>0 && it.stem in MultiStemPiano.PITCHED}){
                Toast.makeText(this,"Select a pitched stem first",Toast.LENGTH_LONG).show();return@setOnClickListener
            }
            dialog.dismiss()
            convertMultiStem(session,selection,MultiStemPiano.Mode.entries[mode.selectedItemPosition],PianoArrangement.Voice.entries[voice.selectedItemPosition],sensitivity.progress)
        }
    }
    private fun convertMultiStem(session:DemucsSeparator.Session,selection:List<MultiStemPiano.Selection>,mode:MultiStemPiano.Mode,voice:PianoArrangement.Voice,sensitivity:Int){
        if(pianoBusy())return
        player.pause();sync()
        val dialog=AlertDialog.Builder(this).setTitle("Multi-stem piano").setMessage("Checking saved note cache…")
            .setCancelable(false).setNegativeButton("Cancel"){_,_->job?.cancel()}.show()
        job=lifecycleScope.launch{
            try{
                val score=withContext(Dispatchers.IO){
                    val ctx=currentCoroutineContext()
                    val raw=MultiStemPiano.transcribe(this@MainActivity,session,selection,sensitivity,{ctx.ensureActive()}){stage,p->
                        runOnUiThread{if(dialog.isShowing)dialog.setMessage("$stage • $p%")}
                    }
                    MultiStemPiano.arrange(raw,selection,session.frames,mode)
                }
                dialog.dismiss()
                reviewPiano(score,if(mode==MultiStemPiano.Mode.SOLO)PianoArrangement.Mode.PURE else PianoArrangement.Mode.FULL,voice,null)
            }catch(e:CancellationException){throw e}
            catch(e:Exception){AlertDialog.Builder(this@MainActivity).setTitle("Multi-stem conversion failed").setMessage(e.message?:e.javaClass.simpleName).setPositiveButton("OK",null).show()}
            finally{dialog.dismiss();sync()}
        }
    }


    private val sf2Picker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)installSoundFont(uri)
    }
    private fun soundFontMemoryOk():Boolean{
        val am=getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val mem=android.app.ActivityManager.MemoryInfo();am.getMemoryInfo(mem)
        if(mem.lowMemory || mem.availMem<768L*1024*1024){
            Toast.makeText(this,"Free more RAM or use compact piano",Toast.LENGTH_LONG).show();return false
        }
        return true
    }
    private fun showSoundFontManager(){
        if(pianoBusy())return
        val installed=SoundFontBank.available(this)
        AlertDialog.Builder(this).setTitle("SoundFont Manager")
            .setMessage((if(installed)"Custom bank installed." else "No custom bank installed.")+"\nImport a licensed SF2 file (up to 192 MiB). Compact piano is always available. Choose a preset in Review Piano Roll before rendering.")
            .setPositiveButton("Import SF2"){_,_->sf2Picker.launch(arrayOf("*/*"))}
            .setNeutralButton("Remove banks"){_,_->
                AlertDialog.Builder(this).setTitle("Remove imported SF2 banks?")
                    .setMessage("Saved WAV, MIDI and projects will remain.")
                    .setPositiveButton("Remove"){_,_->if(!pianoBusy())runCatching{SoundFontBank.clear(this)}.onFailure{Toast.makeText(this,it.message?:"Remove failed",Toast.LENGTH_SHORT).show()}}
                    .setNegativeButton("Cancel",null).show()
            }.setNegativeButton("Close",null).show()
    }
    private fun installSoundFont(uri:Uri){
        if(pianoBusy() || !soundFontMemoryOk())return
        val progress=AlertDialog.Builder(this).setTitle("Import SoundFont").setMessage("Copying and validating SF2…")
            .setCancelable(false).setNegativeButton("Cancel"){_,_->job?.cancel()}.show()
        job=lifecycleScope.launch{
            try{
                val catalog=withContext(Dispatchers.IO){
                    val ctx=currentCoroutineContext()
                    SoundFontBank.install(this@MainActivity,uri,{ctx.ensureActive()}){p->runOnUiThread{if(progress.isShowing)progress.setMessage("Import and verification: $p%")}}
                }
                Toast.makeText(this@MainActivity,"Installed ${catalog.names.size} presets",Toast.LENGTH_LONG).show()
            }catch(e:CancellationException){throw e}
            catch(e:Exception){AlertDialog.Builder(this@MainActivity).setTitle("SF2 import failed").setMessage(e.message?:e.javaClass.simpleName).setPositiveButton("OK",null).show()}
            catch(e:LinkageError){Toast.makeText(this@MainActivity,"Native SoundFont renderer unavailable on this device",Toast.LENGTH_LONG).show()}
            finally{progress.dismiss();sync()}
        }
    }


    private val advancedMidiPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)importAdvancedMidi(uri)
    }
    private fun showAdvancedModels(){
        if(pianoBusy())return
        AlertDialog.Builder(this).setTitle("Advanced transcription")
            .setMessage("On-device: Demucs + Basic Pitch.\n\nExternal local models: YourMT3+ for mixed instruments; Aria-AMT and ByteDance for solo/isolated piano. Run these on a compatible computer using their own runtimes, then import the resulting MIDI. They are NOT running in this APK. No audio is uploaded by BeatBall.\n\nMIDI import preserves note starts, lengths, velocity, tempo changes and supported sustain. Percussion and pitches outside the piano range are excluded.")
            .setPositiveButton("Import model MIDI"){_,_->advancedMidiPicker.launch(arrayOf("audio/midi","audio/x-midi","application/octet-stream","*/*"))}
            .setNegativeButton("Close",null).show()
    }
    private fun importAdvancedMidi(uri:Uri){
        if(pianoBusy())return
        player.pause();sync()
        val progress=AlertDialog.Builder(this).setTitle("Import transcription MIDI").setMessage("Reading original note and tempo timeline…")
            .setCancelable(false).setNegativeButton("Cancel"){_,_->job?.cancel()}.show()
        job=lifecycleScope.launch{
            try{
                val imported=withContext(Dispatchers.IO){
                    val ctx=currentCoroutineContext()
                    AdvancedMidiImport.load(this@MainActivity,uri){ctx.ensureActive()}
                }
                progress.dismiss()
                val score=imported.score
                AlertDialog.Builder(this@MainActivity).setTitle("Imported transcription")
                    .setMessage("${score.notes.size} pitched notes • ${String.format(java.util.Locale.US,"%.3f",score.samples/44100.0)} seconds\nDiscarded unsupported or incomplete notes: ${imported.discarded}\n"+(if(imported.pedalOmitted)"Independent channel pedal events omitted. " else "")+"No added intro or quantization. All pitched tracks will render as piano.")
                    .setPositiveButton("Review piano roll"){_,_->reviewPiano(score,PianoArrangement.Mode.FULL,PianoArrangement.Voice.GRAND,null)}
                    .setNegativeButton("Cancel",null).show()
            }catch(e:CancellationException){throw e}
            catch(e:Exception){AlertDialog.Builder(this@MainActivity).setTitle("MIDI import failed").setMessage(e.message?:e.javaClass.simpleName).setPositiveButton("OK",null).show()}
            finally{progress.dismiss();sync()}
        }
    }


    private var pendingMp3Id:String?=null
    private val pianoMp3Picker=registerForActivityResult(ActivityResultContracts.CreateDocument("audio/mpeg")){uri->
        val id=pendingMp3Id;pendingMp3Id=null
        if(uri!=null && id!=null && !pianoBusy()){
            val dialog=AlertDialog.Builder(this).setTitle("MP3 export").setMessage("Encoding 192 kbps stereo MP3…").setCancelable(false)
                .setNegativeButton("Cancel"){_,_->job?.cancel()}.show()
            dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            job=lifecycleScope.launch{
                var temp:File?=null
                try{
                    withContext(Dispatchers.IO){
                        val ctx=currentCoroutineContext()
                        val session=PianoSessionStore.open(this@MainActivity,id)
                        val target=File.createTempFile("piano-mp3-",".mp3",cacheDir);temp=target
                        PianoMp3Export.encode(session.wav,target){ctx.ensureActive()}
                        requireNotNull(contentResolver.openOutputStream(uri,"wt")).use{out->
                            target.inputStream().use{input->val buf=ByteArray(65536);while(true){ctx.ensureActive();val n=input.read(buf);if(n<0)break;out.write(buf,0,n)}}
                        }
                    }
                    Toast.makeText(this@MainActivity,"MP3 exported",Toast.LENGTH_LONG).show()
                }catch(e:CancellationException){throw e}
                catch(e:Exception){Toast.makeText(this@MainActivity,e.message?:"MP3 export failed",Toast.LENGTH_LONG).show()}
                catch(e:LinkageError){Toast.makeText(this@MainActivity,"Native MP3 encoder unavailable",Toast.LENGTH_LONG).show()}
                finally{temp?.delete();dialog.dismiss();sync()}
            }
        }
    }
    private fun showPianoLibrary(){
        if(pianoBusy())return
        job=lifecycleScope.launch{
            val entries=withContext(Dispatchers.IO){PianoSessionStore.entries(this@MainActivity)}
            if(entries.isEmpty()){Toast.makeText(this@MainActivity,"No saved piano projects",Toast.LENGTH_SHORT).show();return@launch}
            val labels=entries.map{java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it.modified))+" • "+String.format(java.util.Locale.US,"%.1f MiB",it.bytes/1048576.0)}.toTypedArray()
            AlertDialog.Builder(this@MainActivity).setTitle("Saved piano projects").setItems(labels){_,i->
                val id=entries[i].id
                AlertDialog.Builder(this@MainActivity).setTitle(labels[i]).setItems(arrayOf("Open project","Export MP3")){_,action->
                    if(action==1){pendingMp3Id=id;pianoMp3Picker.launch("BeatBall-Piano.mp3")}
                    else if(!pianoBusy())job=lifecycleScope.launch{
                        try{val session=withContext(Dispatchers.IO){PianoSessionStore.open(this@MainActivity,id)}
                            usePianoSession(session)
                            getSharedPreferences("piano_session",MODE_PRIVATE).edit().putString("last",id).apply()
                        }catch(e:CancellationException){throw e}
                        catch(e:Exception){Toast.makeText(this@MainActivity,e.message?:"Project cannot be opened",Toast.LENGTH_LONG).show()}
                    }
                }.setNegativeButton("Close",null).show()
            }.setNegativeButton("Close",null).show()
        }
    }
    private fun showStemLibrary(){
        if(pianoBusy())return
        job=lifecycleScope.launch{
            val entries=withContext(Dispatchers.IO){DemucsSeparator.entries(this@MainActivity)}
            if(entries.isEmpty()){Toast.makeText(this@MainActivity,"No saved stem sessions",Toast.LENGTH_SHORT).show();return@launch}
            AlertDialog.Builder(this@MainActivity).setTitle("Saved stem sessions")
                .setItems(entries.map{java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it.lastModified()))}.toTypedArray()){_,i->
                    if(!pianoBusy())job=lifecycleScope.launch{
                        try{val session=withContext(Dispatchers.IO){DemucsSeparator.open(this@MainActivity,entries[i].name)};showDemucsStems(session)}
                        catch(e:CancellationException){throw e}
                        catch(e:Exception){Toast.makeText(this@MainActivity,e.message?:"Stem session incomplete",Toast.LENGTH_LONG).show()}
                    }
                }.setNegativeButton("Close",null).show()
        }
    }
    private fun showPianoMaintenance(){
        if(pianoBusy())return
        job=lifecycleScope.launch{
            val stats=withContext(Dispatchers.IO){PianoMaintenance.stats(this@MainActivity)}
            val mb={n:Long->String.format(java.util.Locale.US,"%.1f MiB",n/1048576.0)}
            AlertDialog.Builder(this@MainActivity).setTitle("Storage & recovery")
                .setMessage("Saved projects: ${stats.projects}\nSaved stem sessions: ${stats.stems}\nRebuildable note caches: ${mb(stats.cacheBytes)}\nStale temporary files: ${mb(stats.temporaryBytes)}\n\nCleanup keeps completed projects, models and SoundFonts.")
                .setPositiveButton("Clean caches"){_,_->if(!pianoBusy())job=lifecycleScope.launch{
                    val freed=withContext(Dispatchers.IO){PianoMaintenance.clean(this@MainActivity,true)}
                    Toast.makeText(this@MainActivity,"Freed "+mb(freed),Toast.LENGTH_LONG).show()
                }}
                .setNegativeButton("Close",null).show()
        }
    }
    private fun classifyStem(session:DemucsSeparator.Session){
        if(pianoBusy())return
        AlertDialog.Builder(this).setTitle("YAMNet • choose stem").setItems(DemucsSeparator.SOURCES.toTypedArray()){_,i->
            val stem=DemucsSeparator.SOURCES[i]
            val dialog=AlertDialog.Builder(this).setTitle("YAMNet classification").setMessage("Analyzing "+stem+"…").setCancelable(false).setNegativeButton("Cancel"){_,_->job?.cancel()}.show()
            job=lifecycleScope.launch{
                try{
                    val labels=withContext(Dispatchers.IO){
                        val ctx=currentCoroutineContext()
                        val pcm=session.mono(stem){ctx.ensureActive()}
                        YamnetClassifier.classify(this@MainActivity,pcm){ctx.ensureActive()}
                    }
                    dialog.dismiss()
                    val result=labels.joinToString("\n"){it.name+" • "+String.format(java.util.Locale.US,"%.1f%%",it.score*100)}.ifBlank{"No non-silent analysis windows"}
                    AlertDialog.Builder(this@MainActivity).setTitle("Estimated audio events").setMessage(result+"\n\nScores are independent classifier estimates, not proof of instrument identity. Notes are unchanged.").setPositiveButton("OK",null).show()
                }catch(e:CancellationException){throw e}
                catch(e:Exception){Toast.makeText(this@MainActivity,e.message?:"Classification failed",Toast.LENGTH_LONG).show()}
                finally{dialog.dismiss();sync()}
            }
        }.setNegativeButton("Cancel",null).show()
    }

    private val pianoSongPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)showPianoRange(uri)
    }
    private val pianoZipPicker=registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->
        if(uri!=null)lifecycleScope.launch{
            try{
                withContext(Dispatchers.IO){
                    val session=PianoSessionStore.last(this@MainActivity)?:error("No saved piano session")
                    requireNotNull(contentResolver.openOutputStream(uri)).use{PianoSessionStore.export(session,it)}
                }
                Toast.makeText(this@MainActivity,"Piano WAV + MIDI + JSON exported",Toast.LENGTH_LONG).show()
            }catch(e:Exception){Toast.makeText(this@MainActivity,e.message?:"Piano export failed",Toast.LENGTH_LONG).show()}
        }
    }
    private fun showPianoStudio(){
        if(exporting || ExportController.isRunning || job?.isActive==true)return
        AlertDialog.Builder(this).setTitle("AI Song to Piano Studio")
            .setItems(arrayOf("Convert song portion (offline Basic Pitch)","Open last converted piano session","Export last piano WAV + MIDI + JSON","AI Model Manager • Demucs","Separate song • six neural stems","Open last separated stems","SoundFont Manager • Import SF2","Advanced Models • Import transcription MIDI","Saved piano projects • MP3 export","Saved stem library","Storage & recovery","Resume incomplete separation")){
                _,which->when(which){
                    0->pianoSongPicker.launch(arrayOf("audio/*"))
                    1->lifecycleScope.launch{
                        try{
                            val session=withContext(Dispatchers.IO){PianoSessionStore.last(this@MainActivity)}?:error("No saved piano session")
                            usePianoSession(session)
                        }catch(e:Exception){Toast.makeText(this@MainActivity,e.message?:"Could not open piano",Toast.LENGTH_LONG).show()}
                    }
                    2->pianoZipPicker.launch("BeatBall-Piano.zip")
                    3->showAiModelManager()
                    4->if(DemucsModelStore.model(this).isFile)demucsSongPicker.launch(arrayOf("audio/*")) else showAiModelManager()
                    5->openLastDemucs()
                    6->showSoundFontManager()
                    7->showAdvancedModels()
                    8->showPianoLibrary()
                    9->showStemLibrary()
                    10->showPianoMaintenance()
                    11->resumeDemucs()
                }
            }.setNegativeButton("Close",null).show()
    }
    private fun showPianoRange(uri:Uri,defaultEnd:Double=20.0){
        val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(18),dp(8),dp(18),dp(8))}
        fun field(label:String,value:String):EditText{
            panel.addView(TextView(this).apply{text=label})
            return EditText(this).apply{setText(value);inputType=InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL;setSingleLine(true);panel.addView(this)}
        }
        val start=field("Start time (seconds)","0")
        val end=field("End time (seconds; maximum 300-second selection)",defaultEnd.toString())
        fun spinner(label:String,items:List<String>):Spinner{
            panel.addView(TextView(this).apply{text=label})
            return Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,items);panel.addView(this)}
        }
        val mode=spinner("Arrangement",listOf("Pure Piano — main melody","Full Piano — detected polyphony","Cinematic Piano — sustain & ambience","Original + Piano — mono source mix"))
        val voice=spinner("Piano voice",listOf("Sampled Yamaha C5 Grand","Soft sampled piano","Felt-style filtered piano","Electric (synthesized)"))
        val focus=spinner("Source focus (offline)",listOf("Full mix / isolated stem","Harmonic • reduce percussion","Lead frequency focus (not vocal isolation)","Bass frequency focus"))
        val octave=spinner("Transpose octave",listOf("-1","0","+1")).apply{setSelection(1)}
        val sensitivity=SeekBar(this).apply{max=100;progress=60}
        panel.addView(TextView(this).apply{text="Note sensitivity"})
        panel.addView(sensitivity)
        panel.addView(TextView(this).apply{text="For vocal-only or instrument-only piano, choose a previously separated stem. Harmonic focus can reduce drums but cannot isolate vocals. No API key required."})
        val dialog=AlertDialog.Builder(this).setTitle("Select song portion").setView(ScrollView(this).apply{addView(panel)})
            .setNegativeButton("Cancel",null).setPositiveButton("Extract notes",null).create()
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
            val a=start.text.toString().toDoubleOrNull();val b=end.text.toString().toDoubleOrNull()
            if(a==null || b==null || !a.isFinite() || !b.isFinite() || a<0 || b-a !in .5..com.pxr.beatball.audio.AudioDurationPolicy.PIANO_SECONDS.toDouble() || a>86400){
                end.error="Choose a valid 0.5–300 second interval";return@setOnClickListener
            }
            dialog.dismiss()
            convertPiano(uri,a,b,PianoArrangement.Mode.entries[mode.selectedItemPosition],PianoArrangement.Voice.entries[voice.selectedItemPosition],octave.selectedItemPosition-1,sensitivity.progress,PianoHarmonicFocus.Mode.entries[focus.selectedItemPosition])
        }
    }
    private fun convertPiano(uri:Uri,a:Double,b:Double,mode:PianoArrangement.Mode,voice:PianoArrangement.Voice,octave:Int,sensitivity:Int,focus:PianoHarmonicFocus.Mode){
        if(exporting || ExportController.isRunning || job?.isActive==true)return
        player.pause();sync()
        val progress=AlertDialog.Builder(this).setTitle("Offline piano transcription").setMessage("Decoding selected audio…")
            .setNegativeButton("Cancel"){_,_->job?.cancel()}.setCancelable(false).show()
        job=lifecycleScope.launch{
            try{
                val (pcm,arranged)=withContext(Dispatchers.IO){
                    val ctx=currentCoroutineContext()
                    val pcm=AudioDecoder.decode(this@MainActivity,uri,startSeconds=a,portionSeconds=b-a)
                    val focused=PianoHarmonicFocus.filter(pcm,focus){ctx.ensureActive()}
                    val raw=BasicPitchPiano.transcribeAdvanced(this@MainActivity,focused.samples,focused.sampleRate,sensitivity,{ctx.ensureActive()}){percent->
                        runOnUiThread{if(progress.isShowing)progress.setMessage("Extracting musical notes: "+percent+"%")}
                    }
                    pcm to PianoArrangement.arrange(raw,pcm.samples.size.toDouble()/pcm.sampleRate,mode,octave,focused)
                }
                progress.dismiss()
                reviewPiano(arranged,mode,voice,if(mode==PianoArrangement.Mode.ORIGINAL_PLUS_PIANO)pcm else null)
            }catch(e:CancellationException){throw e}
            catch(e:Exception){AlertDialog.Builder(this@MainActivity).setTitle("Piano conversion failed").setMessage(e.message?:e.javaClass.simpleName).setPositiveButton("OK",null).show()}
            finally{progress.dismiss();sync()}
        }
    }
    private fun reviewPiano(initial:PocketScore,mode:PianoArrangement.Mode,voice:PianoArrangement.Voice,pcm:AudioDecoder.Pcm?){
        val notes=initial.notes.toMutableList()
        var preset=PianoIntelligence.Preset.FAITHFUL
        var arranged=false
        data class EditState(val notes:List<PocketNote>,val preset:PianoIntelligence.Preset,val arranged:Boolean)
        val history=ArrayDeque<EditState>()
        fun remember(){if(history.size>=20)history.removeFirst();history.addLast(EditState(notes.toList(),preset,arranged))}
        fun snapshot():PocketScore{
            val base=initial.copy(notes=notes.toList(),pedals=emptyList(),wavSha256="")
            if(!arranged)return base.copy(pedals=initial.pedals.filter{span->notes.any{it.startSample<span.endSample && it.endSample>span.startSample}})
            val analysis=PianoIntelligence.analyze(base)
            return base.copy(sections=analysis.phrases,pedals=PianoIntelligence.pedals(base,analysis,preset))
        }
        val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(10),dp(5),dp(10),dp(5))}
        val caption=TextView(this)
        val harmonicInfo=TextView(this)
        val sourceAnalysis=PianoIntelligence.analyze(initial)
        harmonicInfo.text="Source key estimate: "+(sourceAnalysis.key?.label?:"uncertain")+" • Chords: "+sourceAnalysis.chords.take(12).joinToString(" · "){it.label}.ifEmpty{"uncertain"}+" • "+sourceAnalysis.phrases.size+" phrases"
        val roll=object:View(this){
            val paint=android.graphics.Paint(3)
            override fun onDraw(canvas:android.graphics.Canvas){
                super.onDraw(canvas)
                canvas.drawColor(Color.rgb(25,29,39))
                val minPitch=(notes.minOfOrNull{it.pitch}?:48)-1
                val maxPitch=(notes.maxOfOrNull{it.pitch}?:72)+1
                val h=height.toFloat()/(maxPitch-minPitch+1)
                paint.color=Color.rgb(65,70,82);paint.strokeWidth=1f
                for(k in minPitch..maxPitch)canvas.drawLine(0f,(maxPitch-k)*h,width.toFloat(),(maxPitch-k)*h,paint)
                for(n in notes){
                    paint.color=when(n.role){PocketRole.BASS->Color.rgb(230,164,94);PocketRole.HARMONY->Color.rgb(153,133,219);else->Color.rgb(68,211,199)}
                    val x=(n.startSample.toDouble()/initial.samples*width).toFloat()
                    val end=(n.endSample.toDouble()/initial.samples*width).toFloat()
                    val y=(maxPitch-n.pitch)*h
                    canvas.drawRect(x,y,kotlin.math.max(x+1,end),y+h*.85f,paint)
                }
            }
        }
        panel.addView(caption)
        panel.addView(harmonicInfo)
        panel.addView(roll,LinearLayout.LayoutParams(-1,dp(145)))
        val list=ListView(this)
        val labels=ArrayList<String>()
        val adapter=ArrayAdapter(this,android.R.layout.simple_list_item_1,labels);list.adapter=adapter
        panel.addView(list,LinearLayout.LayoutParams(-1,dp(180)))
        fun refresh(){
            notes.sortBy{it.startSample};labels.clear()
            notes.forEachIndexed{i,n->labels.add(String.format(java.util.Locale.US,"%d. %s  %.3fs  MIDI %d  %.3fs  v%d",i+1,n.role.name+(if(n.generated)" +" else ""),n.startSample/44100.0,n.pitch,(n.endSample-n.startSample)/44100.0,n.velocity))}
            caption.text="${notes.size} notes • Tap a note to edit or remove";adapter.notifyDataSetChanged();roll.invalidate()
        }
        fun editNote(index:Int?){
            val n=if(index!=null)notes[index] else PocketNote(0,minOf(11025L,initial.samples),60,75,"piano",0,PocketRole.MELODY,0.0,0.0,true)
            val edit=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),0,dp(16),0)}
            fun field(label:String,value:String):EditText{
                edit.addView(TextView(this).apply{text=label})
                return EditText(this).apply{setText(value);inputType=InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL;edit.addView(this)}
            }
            val pitch=field("MIDI pitch (21–108)",n.pitch.toString())
            val time=field("Start seconds",(n.startSample/44100.0).toString())
            val dur=field("Duration seconds",((n.endSample-n.startSample)/44100.0).toString())
            val velocity=field("Velocity (1–127)",n.velocity.toString())
            val builder=AlertDialog.Builder(this).setTitle(if(index==null)"Add note" else "Edit note").setView(edit)
                .setNegativeButton("Cancel",null).setPositiveButton("Save",null)
            if(index!=null)builder.setNeutralButton("Remove"){_,_->remember();notes.removeAt(index);refresh()}
            val dialog=builder.create()
            dialog.show()
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
                val p=pitch.text.toString().toIntOrNull();val t=time.text.toString().toDoubleOrNull()
                val d=dur.text.toString().toDoubleOrNull();val v=velocity.text.toString().toIntOrNull()
                if(p==null || p !in 21..108 || t==null || !t.isFinite() || t<0 || d==null || !d.isFinite() || d<=0 || t+d>initial.samples/44100.0 || v==null || v !in 1..127){
                    velocity.error="Check pitch, duration, time and velocity";return@setOnClickListener
                }
                val start=(t*44100).roundToInt().toLong()
                val end=((t+d)*44100).roundToInt().toLong()
                if(end<=start){dur.error="Note is too short";return@setOnClickListener}
                remember()
                val edited=n.copy(startSample=start,endSample=end,pitch=p,velocity=v)
                if(index==null)notes.add(edited) else notes[index]=edited
                refresh();dialog.dismiss()
            }
        }
        list.setOnItemClickListener{_,_,index,_->editNote(index)}
        val toolsRow=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        fun tool(label:String,action:()->Unit){toolsRow.addView(Button(this).apply{text=label;setOnClickListener{action()}},LinearLayout.LayoutParams(0,-2,1f))}
        tool("Add"){editNote(null)}
        tool("Undo"){if(history.isNotEmpty()){val old=history.removeLast();notes.clear();notes.addAll(old.notes);preset=old.preset;arranged=old.arranged;refresh()}}
        tool("Pitch"){
            AlertDialog.Builder(this).setTitle("Transpose all notes").setItems(arrayOf("-12 semitones","-1 semitone","+1 semitone","+12 semitones")){_,i->
                val delta=intArrayOf(-12,-1,1,12)[i]
                if(notes.any{it.pitch+delta !in 21..108})Toast.makeText(this,"Transpose exceeds piano range",Toast.LENGTH_SHORT).show()
                else{remember();for(j in notes.indices)notes[j]=notes[j].copy(pitch=notes[j].pitch+delta);refresh()}
            }.show()
        }
        panel.addView(toolsRow)
        val arrangeButton=Button(this).apply{text="Arrangement presets"}
        panel.addView(arrangeButton)
        refresh()
        var sfChoice:SoundFontBank.Choice?=null
        val sfButton=Button(this).apply{text="Sound: compact piano"}
        panel.addView(sfButton)
        var sfJob:Job?=null
        var arrangementJob:Job?=null
        var auditionJob:Job?=null
        var auditionPlayer:android.media.MediaPlayer?=null
        var auditionFile:File?=null
        fun stopAudition(){
            auditionJob?.cancel();auditionJob=null
            auditionPlayer?.release();auditionPlayer=null
            auditionFile?.delete();auditionFile=null
        }
        val dialog=AlertDialog.Builder(this).setTitle("Review piano roll").setView(ScrollView(this).apply{addView(panel)})
            .setNegativeButton("Cancel",null).setNeutralButton("Preview audio",null).setPositiveButton("Render & use",null).create()
        dialog.setOnDismissListener{stopAudition();arrangementJob?.cancel();sfJob?.cancel()}
        dialog.show()
        sfButton.setOnClickListener{
            if(sfJob?.isActive==true || arrangementJob?.isActive==true)return@setOnClickListener
            if(!SoundFontBank.available(this)){
                Toast.makeText(this,"Import an SF2 in SoundFont Manager first",Toast.LENGTH_LONG).show();return@setOnClickListener
            }
            if(!soundFontMemoryOk())return@setOnClickListener
            stopAudition();dialog.getButton(AlertDialog.BUTTON_NEUTRAL).text="Preview audio"
            sfButton.isEnabled=false
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled=false
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).isEnabled=false
            arrangeButton.isEnabled=false
            sfJob=lifecycleScope.launch{
                try{
                    val catalog=withContext(Dispatchers.IO){SoundFontBank.catalog(this@MainActivity)}
                    if(dialog.isShowing){
                        val labels=(listOf("Compact piano (existing voice)") + catalog.names.mapIndexed{i,name->"$i • $name"}).toTypedArray()
                        val default=sfChoice?.takeIf{it.file==catalog.file}?.index?.plus(1)?:catalog.defaultIndex+1
                        var choice=default
                        AlertDialog.Builder(this@MainActivity).setTitle("Piano sound preset")
                            .setSingleChoiceItems(labels,default){_,i->choice=i}
                            .setNegativeButton("Cancel",null)
                            .setPositiveButton("Apply"){_,_->
                                sfChoice=if(choice==0)null else SoundFontBank.Choice(catalog.file,choice-1,catalog.names[choice-1])
                                sfButton.text="Sound: "+(sfChoice?.label?:"compact piano")
                            }.show()
                    }
                }catch(e:CancellationException){throw e}
                catch(e:Exception){caption.text=e.message?:"SoundFont loading failed"}
                catch(e:LinkageError){caption.text="Native SoundFont renderer unavailable"}
                finally{if(dialog.isShowing){sfButton.isEnabled=true;arrangeButton.isEnabled=true;dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled=true;dialog.getButton(AlertDialog.BUTTON_NEUTRAL).isEnabled=true}}
            }
        }
        arrangeButton.setOnClickListener{
            if(arrangementJob?.isActive==true)return@setOnClickListener
            AlertDialog.Builder(this).setTitle("Arrange extracted score • Undo restores edits")
                .setItems(arrayOf("Original Faithful","Pure Melody","Full Piano","Romantic","Cinematic","Minimal ASMR")){_,i->
                    val chosen=PianoIntelligence.Preset.entries[i]
                    stopAudition();dialog.getButton(AlertDialog.BUTTON_NEUTRAL).text="Preview audio"
                    arrangeButton.isEnabled=false;list.isEnabled=false
                    for(k in 0 until toolsRow.childCount)toolsRow.getChildAt(k).isEnabled=false
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled=false
                    dialog.getButton(AlertDialog.BUTTON_NEUTRAL).isEnabled=false
                    arrangementJob=lifecycleScope.launch{
                        try{
                            val score=withContext(Dispatchers.Default){PianoIntelligence.arrange(initial,chosen)}
                            if(dialog.isShowing){remember();notes.clear();notes.addAll(score.notes);preset=chosen;arranged=true;refresh()}
                        }catch(e:CancellationException){throw e}
                        catch(e:Exception){caption.text=e.message?:"Arrangement failed"}
                        finally{if(dialog.isShowing){arrangeButton.isEnabled=true;list.isEnabled=true;for(k in 0 until toolsRow.childCount)toolsRow.getChildAt(k).isEnabled=true;dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled=true;dialog.getButton(AlertDialog.BUTTON_NEUTRAL).isEnabled=true}}
                    }
                }.show()
        }
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener{
            if(auditionJob?.isActive==true || auditionPlayer!=null){
                stopAudition();dialog.getButton(AlertDialog.BUTTON_NEUTRAL).text="Preview audio";return@setOnClickListener
            }
            if(notes.isEmpty())return@setOnClickListener
            val snapshot=snapshot()
            val selectedFont=sfChoice
            if(selectedFont!=null && !soundFontMemoryOk())return@setOnClickListener
            val renderMode=if(arranged && preset==PianoIntelligence.Preset.CINEMATIC)PianoArrangement.Mode.CINEMATIC else mode
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).text="Stop"
            auditionJob=lifecycleScope.launch{
                var file:File?=null
                try{
                    val target=File.createTempFile("piano-audition-",".wav",cacheDir);file=target
                    withContext(Dispatchers.IO){
                        val ctx=currentCoroutineContext()
                        if(selectedFont!=null)SoundFontBank.render(snapshot,target,selectedFont,renderMode,pcm){ctx.ensureActive()}
                        else{
                            val bank=if(voice==PianoArrangement.Voice.ELECTRIC)null else SampledPiano.load(this@MainActivity){ctx.ensureActive()}
                            PianoArrangement.render(snapshot,target,voice,renderMode,pcm,bank){ctx.ensureActive()}
                        }
                    }
                    if(!dialog.isShowing)return@launch
                    val p=android.media.MediaPlayer();auditionPlayer=p;auditionFile=target
                    p.setDataSource(target.absolutePath)
                    p.setOnPreparedListener{if(dialog.isShowing && auditionPlayer===it)it.start()}
                    p.setOnCompletionListener{stopAudition();if(dialog.isShowing)dialog.getButton(AlertDialog.BUTTON_NEUTRAL).text="Preview audio"}
                    p.setOnErrorListener{_,_,_->stopAudition();if(dialog.isShowing)dialog.getButton(AlertDialog.BUTTON_NEUTRAL).text="Preview audio";true}
                    p.prepareAsync()
                }catch(e:CancellationException){throw e}
                catch(e:Exception){stopAudition();if(dialog.isShowing){caption.text=e.message?:"Preview failed";dialog.getButton(AlertDialog.BUTTON_NEUTRAL).text="Preview audio"}}
                finally{if(file!=auditionFile)file?.delete()}
            }
        }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
            val edited=snapshot()
            val selectedFont=sfChoice
            if(selectedFont!=null && !soundFontMemoryOk())return@setOnClickListener
            val renderMode=if(arranged && preset==PianoIntelligence.Preset.CINEMATIC)PianoArrangement.Mode.CINEMATIC else mode
            if(notes.size<2 || notes.last().startSample-notes.first().startSample<.26*44100){
                caption.text="Need at least two separated notes";return@setOnClickListener
            }
            dialog.dismiss()
            val loading=AlertDialog.Builder(this).setTitle("Rendering piano").setMessage("Creating synchronized WAV, MIDI and score…")
                .setCancelable(false).setNegativeButton("Cancel"){_,_->job?.cancel()}.show()
            job=lifecycleScope.launch{
                try{
                    val session=withContext(Dispatchers.IO){
                        val ctx=currentCoroutineContext()
                        PianoArrangement.timeline(PianoArrangement.map(edited),settings.path,settings.seed,settings.pathDesign)
                        PianoSessionStore.save(this@MainActivity,edited,renderMode,voice,pcm,selectedFont){ctx.ensureActive()}
                    }
                    usePianoSession(session)
                }catch(e:CancellationException){throw e}
                catch(e:Exception){Toast.makeText(this@MainActivity,e.message?:"Piano render failed",Toast.LENGTH_LONG).show()}
                finally{loading.dismiss();sync()}
            }
        }
    }
    private suspend fun usePianoSession(session:PianoSessionStore.Session){
        val map=PianoArrangement.map(session.score)
        val path=settings.path;val seed=settings.seed;val design=settings.pathDesign
        val timeline=withContext(Dispatchers.Default){PianoArrangement.timeline(map,path,seed,design)}
        layoutJob?.cancel();player.pause()
        val previous=generatedAudio
        val uri=Uri.fromFile(session.wav)
        player.load(uri)
        // Permanent piano files belong to PianoSessionStore, not temporary generatedAudio.
        generatedAudio=null;ExportController.releaseGeneratedAudio(previous)
        sessionPhysics=false;sessionMusicMode=null;sessionAdaptive=false;applySessionOptions()
        score=null;savedRun=null;analysis=null;result=null
        musicMap=map;currentAudioUri=uri;currentDurationSec=map.duration;currentTimeline=timeline
        beatView.totalDuration=map.duration
        // Piano sources use score-aware physics automatically when V2 is enabled.
        // Do not mutate the user’s persistent engine settings.
        ready=true;beatView.setTimeline(timeline)
        sync()
        info.text=if(activeStudioOptions().physicsV2.enabled)beatView.physicsV2Status() else "Piano • ${session.score.notes.size} notes • ${timeline.beats.size} planned anchors (Original engine)"
    }

    private fun showMusicStudioChooser(){
        if(ExportController.isRunning)return
        AlertDialog.Builder(this).setTitle("Music Studio")
            .setItems(arrayOf("Offline / Gemini Full Score","AI Music Generator • Music3","Import generated WAV")){
                _,which->when(which){
                    0->showNativeMusicStudio()
                    1->showCloudMusicStudio()
                    2->pickCloudMusic()
                }
            }.setNegativeButton("Close",null).show()
    }

    private fun cloudMusicBusy():Boolean {
        if(exporting || ExportController.isRunning || job?.isActive==true || aiJob?.isActive==true){
            Toast.makeText(this,"Finish or cancel the current operation first.",Toast.LENGTH_LONG).show()
            return true
        }
        return false
    }
    private val cloudWavPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null && !cloudMusicBusy())importCloudMusic(uri)
    }
    private fun pickCloudMusic(){
        if(!cloudMusicBusy())cloudWavPicker.launch(arrayOf("audio/wav","audio/x-wav","audio/wave","audio/*","application/octet-stream"))
    }
    private fun showCloudMusicStudio(){
        if(cloudMusicBusy())return
        val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(8),dp(16),dp(8))}
        val prefs=getSharedPreferences("cloud_music_studio",MODE_PRIVATE)
        panel.addView(TextView(this).apply{
            text="MiniMax Music3 via Upsampler's public Hugging Face Space. Generate sends the prompt to its shared GPU. Quotas and availability apply. No unlimited free guarantee. Browser generation and manual WAV import remain available."
        })
        fun selector(label:String,items:List<String>):Spinner{
            panel.addView(TextView(this).apply{text=label})
            return Spinner(this).apply{
                adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,items)
                panel.addView(this)
            }
        }
        val genre=selector("Prompt style",listOf("Surprise me")+MusicPromptGenerator.styles.map{it.name})
        genre.setSelection(prefs.getInt("genre",0).coerceIn(0,MusicPromptGenerator.styles.size))
        val duration=selector("Target duration",listOf("15 seconds","30 seconds"))
        duration.setSelection(prefs.getInt("duration",1).coerceIn(0,1))
        val brief=EditText(this).apply{
            hint="Instrumental prompt (editable)"
            inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines=5;maxLines=9;gravity=Gravity.TOP
            filters=arrayOf(android.text.InputFilter.LengthFilter(2000))
        }
        panel.addView(brief)
        fun newPrompt(){
            val style=genre.selectedItemPosition.coerceAtLeast(0)
            val key="sequence_$style"
            val n=prefs.getLong(key,0).coerceAtLeast(0)
            brief.setText(MusicPromptGenerator.prompt(style,n))
            prefs.edit().putLong(key,if(n==Long.MAX_VALUE)0 else n+1).putInt("genre",style).apply()
        }
        newPrompt()
        panel.addView(Button(this).apply{text="New unique prompt";setOnClickListener{newPrompt()}})
        panel.addView(TextView(this).apply{text="Optional Hugging Face read token (not stored; used only for this request)"})
        val token=EditText(this).apply{
            hint="hf_… (leave blank for anonymous access)"
            inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            isSingleLine=true;filters=arrayOf(android.text.InputFilter.LengthFilter(256))
        }
        panel.addView(token)
        fun saveOptions(){
            prefs.edit().putInt("genre",genre.selectedItemPosition).putInt("duration",duration.selectedItemPosition).apply()
        }
        fun openBrowser(){
            saveOptions()
            val clipboard=getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Music prompt",brief.text.toString().trim()))
            player.pause()
            try{startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(CloudMusicImport.URL)).addCategory(Intent.CATEGORY_BROWSABLE))}
            catch(e:Exception){AlertDialog.Builder(this).setTitle("Browser unavailable").setMessage(CloudMusicImport.URL).setPositiveButton("OK",null).show()}
        }
        val dialog=AlertDialog.Builder(this).setTitle("AI Music Generator • Music3")
            .setView(ScrollView(this).apply{addView(panel)})
            .setPositiveButton("Generate",null).setNeutralButton("Browser fallback",null)
            .setNegativeButton("Close",null).create()
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
            val text=brief.text.toString().trim()
            if(text.isEmpty()){Toast.makeText(this,"Enter a music prompt",Toast.LENGTH_SHORT).show();return@setOnClickListener}
            if(cloudMusicBusy())return@setOnClickListener
            val client=try{Music3Client(token.text.toString().trim())}catch(e:IllegalArgumentException){
                Toast.makeText(this,e.message,Toast.LENGTH_LONG).show();return@setOnClickListener
            }
            saveOptions()
            val seconds=if(duration.selectedItemPosition==0)15 else 30
            val seed=Random.nextInt(0,Int.MAX_VALUE)
            token.text.clear();dialog.dismiss()
            loadCloudMusic("Generating AI music…"){target,check,status->
                client.generate(text,seconds,seed,target,check,status)
            }
        }
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener{
            if(!cloudMusicBusy()){openBrowser();token.text.clear();dialog.dismiss()}
        }
    }

    private fun importCloudMusic(source:Uri){
        loadCloudMusic("Copying downloaded WAV…"){target,check,_->
            requireNotNull(contentResolver.openInputStream(source)){"Cannot open selected WAV"}.use{input->
                target.outputStream().buffered().use{out->CloudMusicImport.copy(input,out,check=check)}
            }
        }
    }
    private fun loadCloudMusic(initialMessage:String,stage:(File,()->Unit,(String)->Unit)->Unit){
        if(cloudMusicBusy())return
        player.pause()
        val wasReady=ready
        ready=false;sync()
        val progress=AlertDialog.Builder(this).setTitle("Import AI music")
            .setMessage(initialMessage).setCancelable(false)
            .setNegativeButton("Cancel"){_,_->job?.cancel()}.show()
        job=lifecycleScope.launch{
            var file:File?=null
            var committed=false
            try{
                val target=File.createTempFile("beatball-cloud-",".wav",cacheDir);file=target
                val (detected,map)=withContext(Dispatchers.IO){
                    val ctx=currentCoroutineContext()
                    val status:(String)->Unit={message->runOnUiThread{if(progress.isShowing)progress.setMessage(message)}}
                    stage(target,{ctx.ensureActive()},status)
                    ctx.ensureActive();status("Validating WAV and analysing musical events…")
                    val header=CloudMusicImport.inspect(target){ctx.ensureActive()}
                    val pcm=AudioDecoder.decode(this@MainActivity,Uri.fromFile(target),AudioDurationPolicy.MEDIA_SECONDS,requireComplete=true)
                    require(pcm.samples.isNotEmpty() && kotlin.math.abs(pcm.samples.size.toDouble()/pcm.sampleRate-header.duration)<.025){"WAV could not be decoded completely"}
                    val music=MusicIntelligence.analyze(pcm.samples,pcm.sampleRate){ctx.ensureActive()}
                    val beats=BeatDetector.analyze(pcm.samples,pcm.sampleRate)
                    ctx.ensureActive()
                    require(music.notes.size>=2){"Not enough detected musical events; try another generated track"}
                    beats to music
                }
                currentCoroutineContext().ensureActive()
                layoutJob?.cancel()
                val uri=Uri.fromFile(target)
                val oldUri=currentAudioUri
                try{player.load(uri)}catch(e:Exception){
                    if(oldUri!=null)runCatching{player.load(oldUri)}
                    throw e
                }
                ExportController.releaseGeneratedAudio(generatedAudio)
                generatedAudio=target;committed=true
                score=null;savedRun=null;analysis=detected;musicMap=map
                currentAudioUri=uri;currentDurationSec=map.duration;beatView.totalDuration=map.duration
                sessionPhysics=true;sessionMusicMode=MusicMode.COMBINED;sessionAdaptive=true;applySessionOptions()
                if(!settings.pathSeedLocked && settings.pathMode!=PathMode.PRESET)settings.seed=Random.nextLong()
                repick()
                Toast.makeText(this@MainActivity,"AI music imported • ${map.notes.size} detected cues",Toast.LENGTH_LONG).show()
            }catch(e:CancellationException){throw e}
            catch(e:Exception){
                if(!committed)ready=wasReady && currentAudioUri!=null
                AlertDialog.Builder(this@MainActivity).setTitle("AI music import failed")
                    .setMessage((e.message?:e.javaClass.simpleName)+"\n\nYou can use Music Studio → Browser fallback or import a downloaded WAV.")
                    .setPositiveButton("OK",null).show()
            }finally{
                if(!committed){file?.delete();ready=wasReady && currentAudioUri!=null}
                progress.dismiss();sync()
            }
        }
    }

    private fun showNativeMusicStudio() {
        if(ExportController.isRunning) return
        val profiles=NativeMusicComposer.profiles
        val previous=musicMap?.pocketScore
        val initialIndex=profiles.indexOfFirst{it.name==previous?.style}.coerceAtLeast(0)
        val panel=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(8),dp(16),dp(8))}
        fun field(label:String,value:String,number:Boolean=false):EditText {
            panel.addView(TextView(this).apply{text=label})
            return EditText(this).apply {
                setText(value);inputType=if(number) InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                panel.addView(this)
            }
        }
        fun selector(label:String,items:List<String>):Spinner {
            panel.addView(TextView(this).apply{text=label})
            return Spinner(this).apply {
                adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,items)
                panel.addView(this)
            }
        }
        val style=selector("Music genre",profiles.map{it.name})
        style.setSelection(initialIndex)
        val bpm=field("BPM (50–180)",(previous?.bpm?:profiles[initialIndex].bpm).toString(),true)
        val length=field("Duration (8–90 seconds)",(previous?.let{(it.samples/it.sampleRate).toInt()}?.coerceIn(8,90)?:30).toString(),true)
        val seed=field("Music seed",(previous?.seed?:Random.nextInt(1,Int.MAX_VALUE).toLong()).toString(),true)
        val prompt=field("Gemini music brief • instrumental only",GenreMusicBriefs.brief(profiles[initialIndex].name))
        prompt.minLines=5;prompt.maxLines=10;prompt.gravity=Gravity.TOP
        panel.addView(Button(this).apply {
            text="Reset genre brief"
            setOnClickListener{prompt.setText(GenreMusicBriefs.brief(profiles[style.selectedItemPosition].name))}
        })
        var lastStyle=initialIndex
        style.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
            override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){
                if(position!=lastStyle){bpm.setText(profiles[position].bpm.toString());prompt.setText(GenreMusicBriefs.brief(profiles[position].name));lastStyle=position}
            }
            override fun onNothingSelected(parent:AdapterView<*>?)=Unit
        }
        val complexity=selector("Musical complexity",GenreMusicBriefs.complexities)
        complexity.setSelection(1)
        val regeneration=selector("AI composition scope",listOf("Full track","Regenerate melody + harmony","Regenerate bass + percussion"))
        panel.addView(TextView(this).apply {
            text="Gemini writes every note, instrument, timing and velocity. Native synthesizer renders the score. Selective regeneration keeps the other layers of the current track. Long tracks use multiple API requests; quota may apply."
        })
        fun submit(ai:Boolean):Boolean{
            val b=bpm.text.toString().toIntOrNull();val d=length.text.toString().toIntOrNull();val k=seed.text.toString().toLongOrNull()
            if(b==null || b !in 50..180 || d==null || d !in 8..90 || k==null){
                Toast.makeText(this,"Check BPM, duration and seed",Toast.LENGTH_LONG).show();return false
            }
            if(ai&&!gemini.hasKey){Toast.makeText(this,R.string.ai_key_missing,Toast.LENGTH_LONG).show();return false}
            val profile=profiles[style.selectedItemPosition]
            val part=if(ai) com.pxr.beatball.ai.GeminiMusicComposer.Part.entries[regeneration.selectedItemPosition] else com.pxr.beatball.ai.GeminiMusicComposer.Part.FULL
            if(ai && prompt.text.toString().trim().length !in 1..4000){
                Toast.makeText(this,"Brief must contain 1–4000 characters",Toast.LENGTH_LONG).show();return false
            }
            if(part!=com.pxr.beatball.ai.GeminiMusicComposer.Part.FULL &&
                (previous==null || previous.style!=profile.name || previous.bpm!=b || previous.samples!=d*44100L)){
                Toast.makeText(this,"Selective regeneration requires the same genre, BPM and exact duration as the current score",Toast.LENGTH_LONG).show();return false
            }
            generateNativeMusic(profile,b,d,k,if(ai)prompt.text.toString().trim() else null,
                GenreMusicBriefs.complexities[complexity.selectedItemPosition],part,previous)
            return true
        }
        val scroll=ScrollView(this).apply{addView(panel)}
        val dialog=AlertDialog.Builder(this).setTitle("Music Studio • instrumental")
            .setView(scroll).setPositiveButton("Offline",null).setNeutralButton("Gemini Full Score",null)
            .setNegativeButton("Cancel",null).create()
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{if(submit(false))dialog.dismiss()}
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener{if(submit(true))dialog.dismiss()}
    }
    private fun generateNativeMusic(profile:NativeMusicComposer.Profile,bpm:Int,seconds:Int,seed:Long,brief:String?,
        complexity:String,part:com.pxr.beatball.ai.GeminiMusicComposer.Part,previous:PocketScore?) {
        aiJob?.cancel();job?.cancel();layoutJob?.cancel();player.pause()
        val wasReady=ready
        ready=false;sync()
        info.text=if(brief==null)"Composing instrumental…" else "Gemini composing full instrumental score…"
        job=lifecycleScope.launch {
            var file:File?=null
            try {
                val target=File.createTempFile("beatball-pocket-native-",".wav",cacheDir);file=target
                val (native,detected,hybrid)=withContext(Dispatchers.IO) {
                    val ctx=currentCoroutineContext()
                    val native=if(brief!=null) com.pxr.beatball.ai.GeminiMusicComposer.compose(
                        gemini.readKey() ?: throw GeminiPlanner.RequestError(GeminiPlanner.Failure.MISSING),
                        gemini.model,profile.name,bpm,seconds,seed,brief,complexity,part,previous,
                        {ctx.ensureActive()}) else NativeMusicComposer.compose(profile,bpm,seconds,seed)
                    ctx.ensureActive()
                    val pcm=NativeMusicComposer.render(native,target){ctx.ensureActive()}
                    val map=MusicIntelligence.analyze(pcm.samples,pcm.sampleRate){ctx.ensureActive()}
                    Triple(native,BeatDetector.analyze(pcm.samples,pcm.sampleRate),HybridMusicMapBuilder.build(native,map))
                }
                player.release();ExportController.releaseGeneratedAudio(generatedAudio)
                score=null;savedRun=null
                val uri=Uri.fromFile(target);player.load(uri);generatedAudio=target
                currentAudioUri=uri;currentDurationSec=hybrid.duration;beatView.totalDuration=currentDurationSec
                analysis=detected;musicMap=hybrid
                sessionPhysics=true;sessionMusicMode=null;sessionAdaptive=false;applySessionOptions()
                if(!settings.pathSeedLocked && settings.pathMode!=PathMode.PRESET)settings.seed=Random.nextLong()
                repick()
                Toast.makeText(this@MainActivity,"${native.style}: ${native.notes.size} exact notes • ${native.bpm} BPM",Toast.LENGTH_LONG).show()
            } catch(e:CancellationException){throw e}
            catch(e:Exception){
                ready=wasReady && currentAudioUri!=null
                val message="Music generation failed: "+(e.message ?: e.javaClass.simpleName)
                sync();info.text=message
                AlertDialog.Builder(this@MainActivity).setTitle("Music generation failed").setMessage(message).setPositiveButton("OK",null).show()
            }
            finally{if(file!=generatedAudio)file?.delete()}
        }
    }

    private fun generateRun(
        plan: RunPlan? = null, seconds: Int = duration, sectionSeconds: Int = sceneLength,
        seed: Long = Random.nextLong(),
        path: PathStyle = if (plan == null) settings.path else PathStyle.AUTO
    ) {
        clearSource()
        settings.path = path
        pathChoice.setSelection(path.ordinal)
        if(!settings.pathSeedLocked && settings.pathMode!=PathMode.PRESET)settings.seed=Random.nextLong()
        val initialLayoutSeed = settings.seed
        val initialDesign=settings.pathDesign
        if (plan != null) {
            // Respect the user's background override (including an applied AI texture).
            // AUTO still follows the generated scene plan.
            settings.shot = ShotMode.THEME
            beatView.setShot(ShotMode.THEME)
            cameraChoice.setSelection(ShotMode.THEME.ordinal)
        }
        info.setText(R.string.generating_run)
        job = lifecycleScope.launch {
            var audio: File? = null
            try {
                val file = File.createTempFile("beatball-original-", ".wav", cacheDir)
                audio = file
                val (generated, timeline) = withContext(Dispatchers.Default) {
                    val context = currentCoroutineContext()
                    val generated = GeneratedScore.create(seconds, sectionSeconds, seed, plan)
                    ScoreAudio.write(generated, file) { context.ensureActive() }
                    generated to generated.timeline(path,initialLayoutSeed,initialDesign)
                }
                val fileUri = Uri.fromFile(file)
                player.load(fileUri)
                generatedAudio = file
                currentAudioUri = fileUri
                currentDurationSec = generated.seconds.toDouble()
                currentTimeline = timeline
                score = generated
                savedRun = SavedRun(seconds, sectionSeconds, seed, path, plan)
                beatView.totalDuration = currentDurationSec
                beatView.setTimeline(timeline)
                ready = true
                val stats = getString(R.string.generated_stats, generated.seconds, generated.sections, generated.bpm)
                info.text = if (plan == null) stats else "${plan.title}\n$stats"
                if (plan != null) {
                    activePlan = plan
                    planDuration = seconds
                    planInterval = sectionSeconds
                    planSeed = seed
                }
                if (settings.path != path || settings.seed != initialLayoutSeed || settings.pathDesign!=initialDesign) rebuildTimeline() else sync()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                player.release()
                ready = false
                info.setText(R.string.generate_error)
                sync()
            } finally {
                if (audio != generatedAudio) audio?.delete()
            }
        }
    }

    private fun chooseExport() {
        if (!ready || exporting) return
        val run = savedRun
        val options = Export.entries.filter { opt ->
            when {
                opt == Export.VIDEO || opt == Export.STILL -> true
                opt == Export.AUDIO -> generatedAudio != null
                run == null -> false
                else -> run.plan != null || opt.part == RunPart.FULL
            }
        }
        val tag = run?.seed?.toULong()?.toString(16) ?: (System.currentTimeMillis() and 0xfffff).toString(16)
        MaterialAlertDialogBuilder(this).setTitle(R.string.save_assets)
            .setItems(options.map { getString(it.title) }.toTypedArray()) { _, index ->
                val option = options[index]
                pendingExport = option
                val filename = "beatball-${option.name.lowercase()}-$tag"
                exportPicker.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = option.mime
                    putExtra(Intent.EXTRA_TITLE, "$filename.${option.extension}")
                })
            }.show()
    }

    private fun writeExport(uri: Uri, mode: Export) {
        if (mode == Export.VIDEO) {
            startMp4Export(targetUri = uri)
            return
        }
        val run = savedRun
        if (mode != Export.STILL && mode != Export.AUDIO && run == null) return
        val audio = generatedAudio
        val frame = if (mode == Export.STILL) beatView.captureFrame() else null
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri, "wt").use { stream ->
                        val out = requireNotNull(stream)
                        when (mode) {
                            Export.AUDIO -> requireNotNull(audio).inputStream().use { it.copyTo(out) }
                            Export.STILL -> check(requireNotNull(frame).compress(Bitmap.CompressFormat.PNG, 100, out))
                            else -> out.write(RunFile.encode(requireNotNull(run), requireNotNull(mode.part)).toByteArray())
                        }
                    }
                }
                Toast.makeText(this@MainActivity, R.string.asset_saved, Toast.LENGTH_SHORT).show()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, R.string.asset_save_error, Toast.LENGTH_LONG).show()
            } finally {
                frame?.recycle()
            }
        }
    }

    private fun openRun(uri: Uri) {
        val current = savedRun
        lifecycleScope.launch {
            try {
                val run = withContext(Dispatchers.IO) {
                    val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                        val buffer = CharArray(128_000)
                        var size = 0
                        while (size < buffer.size) {
                            val read = reader.read(buffer, size, buffer.size - size)
                            if (read < 0) break
                            size += read
                        }
                        require(size < buffer.size)
                        String(buffer, 0, size)
                    } ?: error("Missing run file")
                    RunFile.decode(text, current)
                }
                generateRun(run.plan, run.seconds, run.interval, run.seed, run.path)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, R.string.asset_open_error, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showPrompt() {
        if (!gemini.hasKey) {
            showAiSettings()
            return
        }
        if (aiJob?.isActive == true) {
            info.setText(R.string.ai_working)
            return
        }
        val field = EditText(this).apply {
            setHint(R.string.ai_prompt_hint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            gravity = Gravity.TOP or Gravity.START
            minLines = 3
            maxLines = 7
            isVerticalScrollBarEnabled = true
            filters = arrayOf(android.text.InputFilter.LengthFilter(2000))
        }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(4))
            addView(TextView(this@MainActivity).apply {
                setText(R.string.ai_prompt_privacy)
                textSize = 13f
            }, LinearLayout.LayoutParams(-1, -2))
            addView(field, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        }
        // The footer belongs to the dialog; only the editor and its help text scroll.
        val content = ScrollView(this).apply {
            isFillViewport = false
            addView(body)
        }
        field.setOnTouchListener { view, event ->
            if (event.actionMasked == android.view.MotionEvent.ACTION_DOWN &&
                (view.canScrollVertically(1) || view.canScrollVertically(-1))) {
                view.parent.requestDisallowInterceptTouchEvent(true)
            }
            if (event.actionMasked == android.view.MotionEvent.ACTION_UP ||
                event.actionMasked == android.view.MotionEvent.ACTION_CANCEL) {
                view.parent.requestDisallowInterceptTouchEvent(false)
            }
            false
        }
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.ai_describe)
            .setView(content)
            .setPositiveButton(R.string.ai_create, null)
            .setNegativeButton(android.R.string.cancel, null)
        if (activePlan != null) dialog.setNeutralButton(R.string.ai_revise, null)
        val shown = dialog.show()
        shown.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
        )
        fun submit(revise: Boolean) {
            val prompt = field.text.toString().trim()
            if (prompt.isEmpty()) { field.error = getString(R.string.ai_prompt_required); return }
            shown.dismiss()
            requestPlan(prompt, revise)
        }
        shown.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { submit(false) }
        if (activePlan != null) shown.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { submit(true) }
    }

    private fun requestPlan(prompt: String, revise: Boolean) {
        val previous = if (revise) activePlan else null
        val seconds = if (previous == null) duration else planDuration
        val interval = if (previous == null) sceneLength else planInterval
        val seed = if (previous == null) Random.nextLong() else planSeed
        val count = (seconds + interval - 1) / interval
        info.setText(R.string.ai_working)
        aiJob = lifecycleScope.launch {
            try {
                val plan = withContext(Dispatchers.IO) {
                    val key = gemini.readKey() ?: throw GeminiPlanner.RequestError(GeminiPlanner.Failure.MISSING)
                    GeminiPlanner.plan(key, gemini.model, prompt, seconds, count, previous)
                }
                aiJob = null
                generateRun(plan, seconds, interval, seed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                info.text = aiError(e)
            }
        }
    }

    private fun showAiSettings() {
        val fields = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(6), dp(22), 0)
        }
        val storage = TextView(this).apply {
            setText(if (gemini.hasKey) R.string.ai_key_saved else R.string.ai_key_missing)
            setTextColor(0xffc9d8f8.toInt())
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                setColor(0xff282d40.toInt())
                cornerRadius = dp(14).toFloat()
            }
        }
        val status = TextView(this).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            setPadding(0, dp(8), 0, dp(4))
            visibility = View.GONE
        }
        fun showStatus(label: Int) {
            status.setText(label)
            status.visibility = View.VISIBLE
        }
        val key = TextInputEditText(this).apply {
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            transformationMethod = android.text.method.PasswordTransformationMethod.getInstance()
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            isSaveEnabled = false
        }
        val model = TextInputEditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            isSingleLine = true
            setText(gemini.model)
        }
        val test = MaterialButton(this).apply { setText(R.string.ai_test) }
        val discover = MaterialButton(this).apply { setText(R.string.ai_models) }
        fun outlinedField(label: Int, input: TextInputEditText) {
            val layout = TextInputLayout(this).apply {
                boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
                hint = getString(label)
                addView(input, LinearLayout.LayoutParams(-1, -2))
            }
            fields.addView(layout, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        }
        fields.addView(storage)
        outlinedField(R.string.ai_key_hint, key)
        outlinedField(R.string.ai_model_hint, model)
        fields.addView(discover)
        fields.addView(test)
        fields.addView(status)
        val content = ScrollView(this).apply { addView(fields) }
        val dialog = MaterialAlertDialogBuilder(this).setTitle(R.string.ai_settings).setView(content)
            .setPositiveButton(R.string.ai_save, null).setNeutralButton(R.string.ai_clear, null)
            .setNegativeButton(android.R.string.cancel, null).show()
        val saveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        val clearButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
        var settingsJob: Job? = null
        var writing = false
        fun <T> changeSettings(write: Boolean = false, showResult: (T) -> Unit, action: suspend () -> T) {
            saveButton.isEnabled = false
            writing = write
            clearButton.isEnabled = !write
            test.isEnabled = false
            discover.isEnabled = false
            settingsJob = lifecycleScope.launch {
                try {
                    val message = withContext(Dispatchers.IO) { action() }
                    if (dialog.isShowing) showResult(message)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (dialog.isShowing) {
                        status.text = aiError(e)
                        status.visibility = View.VISIBLE
                    }
                } finally {
                    if (settingsJob === coroutineContext[Job]) {
                        writing = false
                        saveButton.isEnabled = true
                        clearButton.isEnabled = true
                        test.isEnabled = true
                        discover.isEnabled = true
                    }
                }
            }
        }
        fun modelName(): String? {
            val value = model.text.toString().trim().removePrefix("models/")
            if (GeminiSettings.MODEL_PATTERN.matches(value)) return value
            model.error = getString(R.string.ai_bad_model)
            return null
        }
        saveButton.setOnClickListener {
            val name = modelName() ?: return@setOnClickListener
            val replacement = GeminiSettings.normalizeKey(key.text.toString())
            changeSettings(true, { _: Unit -> dialog.dismiss() }) { gemini.save(name, replacement) }
        }
        clearButton.setOnClickListener {
            if (writing) return@setOnClickListener
            settingsJob?.cancel()
            aiJob?.cancel()
            key.text?.clear()
            changeSettings(true, { _: Unit ->
                storage.setText(R.string.ai_key_missing)
                showStatus(R.string.ai_key_cleared)
            }) { gemini.clearKey() }
        }
        test.setOnClickListener {
            val name = modelName() ?: return@setOnClickListener
            val typed = GeminiSettings.normalizeKey(key.text.toString())
            showStatus(R.string.ai_testing)
            changeSettings(showResult = { message: Int -> showStatus(message) }) {
                val candidate = typed.ifEmpty { gemini.readKey().orEmpty() }
                if (candidate.isEmpty()) throw GeminiPlanner.RequestError(GeminiPlanner.Failure.MISSING)
                GeminiPlanner.test(candidate, name)
                R.string.ai_test_success
            }
        }
        discover.setOnClickListener {
            val typed = GeminiSettings.normalizeKey(key.text.toString())
            showStatus(R.string.ai_testing)
            changeSettings(showResult = { names: List<String> ->
                showStatus(R.string.ai_choose_model)
                MaterialAlertDialogBuilder(this).setTitle(R.string.ai_choose_model)
                    .setItems(names.toTypedArray()) { _, index -> model.setText(names[index]) }.show()
            }) {
                val candidate = typed.ifEmpty { gemini.readKey().orEmpty() }
                GeminiPlanner.availableModels(candidate)
            }
        }
        dialog.setOnDismissListener { key.text?.clear(); if (!writing) settingsJob?.cancel() }
    }

    private fun aiError(e: Exception): CharSequence {
        val error = e as? GeminiPlanner.RequestError
        val label = when (error?.failure) {
        GeminiPlanner.Failure.KEY -> R.string.ai_bad_key
        GeminiPlanner.Failure.MISSING -> R.string.ai_key_missing
        GeminiPlanner.Failure.FORMAT -> R.string.ai_bad_key_format
        GeminiPlanner.Failure.STORAGE -> R.string.ai_storage_error
        GeminiPlanner.Failure.ACCESS -> R.string.ai_access
        GeminiPlanner.Failure.QUOTA -> R.string.ai_quota
        GeminiPlanner.Failure.MODEL -> R.string.ai_bad_model
        GeminiPlanner.Failure.NETWORK -> R.string.ai_network
        GeminiPlanner.Failure.RESPONSE -> R.string.ai_response
        GeminiPlanner.Failure.SERVICE -> R.string.ai_service
        null -> R.string.ai_storage_error
        }
        val code = error?.httpStatus ?: return getString(label)
        val reason = error.reason?.let { " · $it" }.orEmpty()
        return "${getString(label)}\nHTTP $code$reason"
    }

    private fun repick() {
        if(musicMap?.pocketScore?.style=="Song to Piano"){rebuildTimeline();return}
        val a=analysis?:return
        player.reset()
        result=BeatDetector.pick(a,sensitivity,settings.hitMode)
        rebuildTimeline()
    }
    private fun rebuildTimeline() {
        val generated = score
        val r = result
        val a = analysis
        val musical=musicMap
        val piano=musical?.takeIf{it.pocketScore?.style=="Song to Piano"}
        if (piano==null && generated == null && (r == null || a == null)) return
        val path = settings.path
        val seed = settings.seed
        val design=settings.pathDesign
        layoutJob?.cancel()
        player.pause()
        ready = false
        sync()
        layoutJob = lifecycleScope.launch {
            val timeline = withContext(Dispatchers.Default) {
                if(piano!=null){
                    PianoArrangement.timeline(piano,path,seed,design)
                }else if (generated != null) {
                    generated.timeline(path, seed, design)
                } else {
                    checkNotNull(r)
                    checkNotNull(a)
                    val peak = a.flux.maxOrNull()?.coerceAtLeast(1e-9) ?: 1.0
                    val strengths = DoubleArray(r.beats.size) { i ->
                        val frame = ((r.beats[i] - a.windowOffset) / a.hopTime).roundToInt().coerceIn(0, a.flux.lastIndex)
                        (.35 + .65 * kotlin.math.sqrt(a.flux[frame] / peak)).coerceIn(.35, 1.0)
                    }
                    Timeline(r.beats, path, seed, strengths, music=musical,pathDesign=design)
                }
            }
            currentTimeline = timeline
            savedRun = savedRun?.copy(path=path)
            beatView.setTimeline(timeline)
            ready = timeline.beats.size >= 2 || ((activeStudioOptions().physicsV2.musicFirst || activeStudioOptions().physicsV2.adaptiveMusic) && (timeline.music?.notes?.size ?: 0)>=2)
            if(piano!=null){info.text=if(activeStudioOptions().physicsV2.enabled)beatView.physicsV2Status() else "Piano • ${timeline.beats.size} feasible anchors"}
            else if (r != null || generated != null) {
                info.text = if (activeStudioOptions().physicsV2.enabled && (activeStudioOptions().physicsV2.musicFirst || activeStudioOptions().physicsV2.adaptiveMusic)) beatView.physicsV2Status()
                else if (ready) getString(R.string.stats, r?.beats?.size ?: timeline.beats.size, r?.bpm ?: generated?.bpm ?: 0) else getString(R.string.not_enough)
            }
            sync()
        }
    }
    private fun showPropDirectionDialog() {
        if(aiBackgroundJob?.isActive==true || exporting || ExportController.isRunning) return
        if(beatView.planarCourse) {
            Toast.makeText(this,"Prop direction supports Vertical wall only",Toast.LENGTH_LONG).show()
            return
        }
        if(!gemini.hasKey) {
            Toast.makeText(this,R.string.ai_key_missing,Toast.LENGTH_LONG).show()
            return
        }
        val brief=EditText(this).apply {
            hint="Describe the shelf composition"
            setText("Elegant sparse brass speakers on alternating sides")
            filters=arrayOf(android.text.InputFilter.LengthFilter(1200))
        }
        MaterialAlertDialogBuilder(this).setTitle("AI prop director (optional)")
            .setMessage("Uses the existing Gemini text model. One request may use quota. Existing speakers and figurines only; the engine chooses safe positions. No changes to music, camera or physics.")
            .setView(brief).setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton("Plan") { _,_ ->
                val text=brief.text.toString().trim()
                if(text.isBlank()) return@setPositiveButton
                aiBackgroundJob=lifecycleScope.launch {
                    val progress=MaterialAlertDialogBuilder(this@MainActivity).setTitle("Planning props")
                        .setMessage("Current scene stays unchanged.")
                        .setNegativeButton(android.R.string.cancel){_,_->aiBackgroundJob?.cancel()}
                        .setCancelable(false).show()
                    try {
                        val direction=withContext(Dispatchers.IO) {
                            val key=gemini.readKey() ?: throw GeminiPlanner.RequestError(GeminiPlanner.Failure.MISSING)
                            GeminiPlanner.directProps(key,gemini.model,text)
                        }
                        progress.dismiss()
                        MaterialAlertDialogBuilder(this@MainActivity).setTitle("Review prop direction")
                            .setMessage("Props: ${direction.kind.name}\nDensity: ${direction.density.name}\nArrangement: ${direction.arrangement.name}\nFinish: ${direction.finish.name}\n\nApplies to Vertical wall; reset anytime.")
                            .setNegativeButton(android.R.string.cancel,null)
                            .setPositiveButton("Apply"){_,_->
                                if(!beatView.planarCourse && !ExportController.isRunning)
                                    beatView.applyPropDirection(direction)
                            }.show()
                    } catch(e: CancellationException) { throw e }
                    catch(e: Exception) {
                        Toast.makeText(this@MainActivity,"${aiError(e)}. Previous props unchanged.",Toast.LENGTH_LONG).show()
                    } finally { progress.dismiss() }
                }
            }.show()
    }

    private fun showAiBackgroundDialog() {
        if(aiBackgroundJob?.isActive==true || exporting || ExportController.isRunning) return
        if(!gemini.hasKey) {
            Toast.makeText(this,R.string.ai_key_missing,Toast.LENGTH_LONG).show()
            return
        }
        val panel=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(8),dp(20),dp(8)) }
        val brief=EditText(this).apply {
            hint="Describe the wall material"
            setText("Elegant blue acoustic studio wall, subtle brushed brass details")
            filters=arrayOf(android.text.InputFilter.LengthFilter(1200))
        }
        val model=EditText(this).apply {
            hint="Image model";setSingleLine(true)
            setText(com.pxr.beatball.ai.BackgroundPrompt.DEFAULT_MODEL)
        }
        panel.addView(brief);panel.addView(model)
        MaterialAlertDialogBuilder(this).setTitle("AI background (optional)")
            .setMessage("One image request may use paid Gemini quota. Only the text brief is sent. Preview before applying; music, physics and built-in themes stay unchanged.")
            .setView(panel).setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton("Generate") { _,_ ->
                val text=brief.text.toString().trim()
                val imageModel=model.text.toString().trim()
                if(text.isBlank() || !GeminiSettings.MODEL_PATTERN.matches(imageModel)) {
                    Toast.makeText(this,"Enter a brief and valid image model",Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                aiBackgroundJob=lifecycleScope.launch {
                    val progress=MaterialAlertDialogBuilder(this@MainActivity)
                        .setTitle("Generating wall texture")
                        .setMessage("The current background will stay unchanged until you apply the result.")
                        .setNegativeButton(android.R.string.cancel){_,_->aiBackgroundJob?.cancel()}
                        .setCancelable(false).show()
                    try {
                        val file=withContext(Dispatchers.IO) {
                            val key=gemini.readKey() ?: throw GeminiPlanner.RequestError(GeminiPlanner.Failure.MISSING)
                            com.pxr.beatball.ai.GeminiBackground.generate(this@MainActivity,key,imageModel,text)
                        }
                        progress.dismiss()
                        val bitmap=requireNotNull(android.graphics.BitmapFactory.decodeFile(file.absolutePath))
                        val preview=android.widget.ImageView(this@MainActivity).apply {
                            setImageBitmap(bitmap);adjustViewBounds=true;maxHeight=dp(360)
                            scaleType=android.widget.ImageView.ScaleType.FIT_CENTER
                        }
                        val dialog=MaterialAlertDialogBuilder(this@MainActivity)
                            .setTitle("Preview AI background").setView(preview)
                            .setNegativeButton(android.R.string.cancel,null)
                            .setPositiveButton("Apply"){_,_->
                                if(!beatView.applyAiBackground(file.absolutePath))
                                    Toast.makeText(this@MainActivity,"Could not load texture; previous background kept",Toast.LENGTH_LONG).show()
                            }.create()
                        dialog.setOnDismissListener { preview.setImageDrawable(null);bitmap.recycle() }
                        dialog.show()
                    } catch(e: CancellationException) { throw e }
                    catch(e: Exception) {
                        val detail=if(e is GeminiPlanner.RequestError) aiError(e) else "Unable to decode or store the image"
                        Toast.makeText(this@MainActivity,"$detail. Previous background unchanged.",Toast.LENGTH_LONG).show()
                    } finally { progress.dismiss() }
                }
            }.show()
    }

    private fun startMp4Export(targetUri: Uri? = null) {
        if (!ready || ExportController.isRunning) return
        if(!beatView.physicsV2Ready()) { Toast.makeText(this,beatView.physicsV2Status(),Toast.LENGTH_LONG).show();return }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        player.pause()
        val bgOverride = BackgroundId.values().firstOrNull { it.name == settings.backgroundId }
        val scoreDur = score?.seconds?.toDouble() ?: 0.0
        val beatDur = (currentTimeline.beats.lastOrNull() ?: 0.0) + 1.5
        val dur = if(currentAudioUri!=null && currentDurationSec>0.0) currentDurationSec
            else maxOf(scoreDur,currentDurationSec,beatDur).coerceAtLeast(2.0)
        val req = VideoExporter.Request(
            timeline = currentTimeline,
            theme = ThemeRegistry.find(settings.themeId),
            backgroundOverride = bgOverride,
            shot = settings.shot,
            filter = settings.filter,
            transition = settings.transition,
            zoom = beatView.zoom,
            trailLength = beatView.trailLength,
            offset = beatView.offset,
            overlayConfig = beatView.overlayConfig,
            audioUri = currentAudioUri,
            durationSec = dur,
            realisticMode = beatView.realisticMode,
            mechanicalAudio = (beatView.realisticMode || activeStudioOptions().physicsV2.enabled) && mechanicalAudioExport,
            planarCourse = beatView.planarCourse,
            aiBackgroundPath = beatView.aiBackgroundPath,
            propDirection = beatView.propDirection,
            presetSelection = settings.presetSelection(),
            studioOptions = activeStudioOptions()
        )
        val label = beatView.overlayConfig.title.ifBlank { score?.plan?.title.orEmpty() }
        ExportController.startMp4Export(this, req, targetUri, label)
    }

    private fun sync(){ if(!::play.isInitialized)return; play.setText(if(player.playing)R.string.pause else R.string.play); play.isEnabled=ready && player.isReady && !exporting && beatView.physicsV2Ready(); if (::exportButton.isInitialized) exportButton.isEnabled = ready && !exporting; if (::exportMp4Button.isInitialized) exportMp4Button.isEnabled = ready && !exporting && beatView.physicsV2Ready(); restart.isEnabled=play.isEnabled; if(player.playing || exporting)window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); beatView.invalidate() }
    private fun dp(n:Int)=(n*resources.displayMetrics.density+.5f).toInt()
    override fun onStop(){super.onStop(); if (!settings.backgroundAudio) player.pause()}
    override fun onDestroy(){
        ExportController.removeListener(exportListener)
        aiBackgroundJob?.cancel(); aiJob?.cancel(); job?.cancel(); exportJob?.cancel(); layoutJob?.cancel(); player.release()
        if (!isChangingConfigurations) ExportController.releaseGeneratedAudio(generatedAudio)
        super.onDestroy()
    }
}
