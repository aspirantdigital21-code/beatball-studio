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
import com.pxr.beatball.engine.GeneratedScore
import android.net.Uri
import java.io.File
import kotlin.random.Random
import com.pxr.beatball.ui.SettingsStore
import com.pxr.beatball.ui.ThemeChipsAdapter
import com.pxr.beatball.theme.ThemeRegistry
import com.pxr.beatball.theme.BackgroundId
import android.content.res.ColorStateList
import com.google.android.material.button.MaterialButton
import kotlin.math.roundToInt
import com.pxr.beatball.render.BeatView
import com.pxr.beatball.render.SceneFilter
import com.pxr.beatball.render.ShotMode
import kotlinx.coroutines.*

class MainActivity : AppCompatActivity() {
    private lateinit var player: PlayerController
    private lateinit var beatView: BeatView
    private lateinit var play: Button
    private lateinit var restart: Button
    private lateinit var info: TextView
    private var analysis: BeatDetector.Analysis? = null
    private var job: Job? = null
    private var layoutJob: Job? = null
    private var score: GeneratedScore? = null
    private var generatedAudio: File? = null
    private var duration = 30
    private var sceneLength = 8
    private lateinit var settings: SettingsStore
    private var sensitivity = 1.1
    private var result: BeatDetector.Result? = null
    private var ready = false
    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            clearSource()
            info.setText(R.string.decoding)
            job = lifecycleScope.launch {
                try {
                    val a = withContext(Dispatchers.Default) {
                        val pcm=AudioDecoder.decode(this@MainActivity,uri); BeatDetector.analyze(pcm.samples,pcm.sampleRate)
                    }
                    analysis=a; repick(); player.load(uri)
                } catch(e: CancellationException){throw e} catch(e: Exception){ready=false; player.release(); sync(); info.setText(R.string.decode_error)}
            }
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window,false)
        WindowInsetsControllerCompat(window,window.decorView).apply { hide(WindowInsetsCompat.Type.systemBars()); systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE }
        settings=SettingsStore(this); sensitivity=settings.sensitivity*.05
        player=PlayerController(this){sync()}
        val root=FrameLayout(this); beatView=BeatView(this,{player.time},{player.playing},{player.started}); root.addView(beatView,FrameLayout.LayoutParams(-1,-1))
        beatView.offset=(settings.offset-40)*.005; beatView.zoom=.75f+settings.zoom*.01f; beatView.trailLength=settings.trail
        beatView.setTheme(ThemeRegistry.find(settings.themeId))
        val controls=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(12),dp(10),dp(12),dp(10)); background=GradientDrawable().apply { setColor(0xe610121a.toInt()); cornerRadius=dp(22).toFloat(); setStroke(dp(1),0x22ffffff) } }
        val params=FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM).apply { setMargins(dp(8),0,dp(8),dp(20)) }
        val scroll = ScrollView(this).apply {
            isFillViewport = false
            addView(controls)
        }
        // Keep a visible stage even when all the editing controls are expanded.
        controls.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
            val cap = (root.height * .48f).toInt()
            val height = (bottom - top).coerceAtMost(cap)
            if (height > 0 && scroll.layoutParams.height != height) {
                scroll.layoutParams = scroll.layoutParams.apply { this.height = height }
            }
        }
        root.addView(scroll,params)
        val row=LinearLayout(this); controls.addView(row)
        val tinted=mutableListOf<Button>()
        val sliders=mutableListOf<SeekBar>()
        fun accent(color:Int){
            val disabled=0xff48454e.toInt()
            for(b in tinted){b.backgroundTintList=ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled),intArrayOf()),intArrayOf(disabled,color));b.setTextColor(0xff16151b.toInt())}
            for(s in sliders){s.thumbTintList=ColorStateList.valueOf(color);s.progressTintList=ColorStateList.valueOf(color)}
        }
        fun button(label: Int,action: ()->Unit): Button = MaterialButton(this).apply { cornerRadius=dp(12);tinted.add(this);setText(label); setOnClickListener{action()}; row.addView(this,LinearLayout.LayoutParams(0,-2,1f)) }
        button(R.string.pick_song){picker.launch(arrayOf("audio/*"))}; play=button(R.string.play){if(ready)player.toggle()}; restart=button(R.string.restart){if(ready)player.restart()}
        val generate = MaterialButton(this).apply {
            setText(R.string.generate_run)
            cornerRadius = dp(12)
            tinted.add(this)
            setOnClickListener { generateRun() }
        }
        controls.addView(generate, LinearLayout.LayoutParams(-1, -2))
        info = TextView(this).apply {
            setText(R.string.empty)
            setTextColor(Color.LTGRAY)
        }
        controls.addView(info)
        controls.addView(ThemeChipsAdapter(this,settings.themeId){theme -> settings.themeId=theme.id;beatView.setTheme(theme);accent(theme.accent)})
        fun <T> option(label: Int, values: List<T>, labels: List<Int>, selected: T, change: (T) -> Unit) {
            val optionRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            controls.addView(optionRow)
            optionRow.addView(TextView(this).apply { setText(label) }, LinearLayout.LayoutParams(dp(105), -2))
            optionRow.addView(Spinner(this).apply {
                adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                    labels.map { getString(it) })
                setSelection(values.indexOf(selected))
                onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                    override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                    override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                        change(values[position])
                    }
                }
            }, LinearLayout.LayoutParams(0, dp(44), 1f))
        }
        option(R.string.run_length, listOf(15, 30, 60, 120, 180),
            listOf(R.string.seconds_15, R.string.seconds_30, R.string.seconds_60, R.string.seconds_120, R.string.seconds_180), duration) {
            duration = it
        }
        option(R.string.scene_length, listOf(4, 8, 16, 30, 60, 120),
            listOf(R.string.seconds_4, R.string.seconds_8, R.string.seconds_16, R.string.seconds_30, R.string.seconds_60, R.string.seconds_120), sceneLength) {
            sceneLength = it
        }
        beatView.setShot(settings.shot)
        beatView.setFilter(settings.filter)
        beatView.setSmoothPlayback(settings.smoothPlayback)
        option(R.string.render_quality, listOf(true, false),
            listOf(R.string.quality_smooth, R.string.quality_full), settings.smoothPlayback) {
            if (settings.smoothPlayback != it) {
                settings.smoothPlayback = it
                beatView.setSmoothPlayback(it)
            }
        }
        option(R.string.shot, ShotMode.entries, ShotMode.entries.map { it.label }, settings.shot) {
            if (settings.shot != it) { settings.shot = it; beatView.setShot(it) }
        }
        option(R.string.filter, SceneFilter.entries, SceneFilter.entries.map { it.label }, settings.filter) {
            if (settings.filter != it) { settings.filter = it; beatView.setFilter(it) }
        }
        option(R.string.hits, BeatDetector.HitMode.entries,
            listOf(R.string.hits_balanced, R.string.hits_melody, R.string.hits_accents), settings.hitMode) {
            if (settings.hitMode != it) { settings.hitMode = it; repick() }
        }
        val backgroundIds=BackgroundId.values()
        val backgroundNames=intArrayOf(R.string.bg_auto,R.string.bg_tiles,R.string.bg_marble,R.string.bg_grid,R.string.bg_stars,R.string.bg_waves,R.string.bg_rangoli,R.string.bg_bubbles)
        val backgroundRow=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
        controls.addView(backgroundRow)
        backgroundRow.addView(TextView(this).apply{setText(R.string.background)},LinearLayout.LayoutParams(dp(105),-2))
        val backgroundSpinner=Spinner(this).apply{
            adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,backgroundNames.map{getString(it)})
            setSelection(backgroundIds.indexOfFirst{it.name==settings.backgroundId}+1)
        }
        backgroundRow.addView(backgroundSpinner,LinearLayout.LayoutParams(0,-2,1f))
        beatView.setBackground(backgroundIds.firstOrNull{it.name==settings.backgroundId})
        backgroundSpinner.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
            override fun onNothingSelected(parent:AdapterView<*>?){}
            override fun onItemSelected(parent:AdapterView<*>?,v:View?,position:Int,id:Long){
                val selected=backgroundIds.getOrNull(position-1)
                settings.backgroundId=selected?.name?:"AUTO";beatView.setBackground(selected)
            }
        }
        val paths=PathStyle.values()
        val pathLabels=intArrayOf(R.string.path_classic,R.string.path_auto,R.string.path_zigzag,R.string.path_circle,R.string.path_spiral,R.string.path_wave,R.string.path_free,R.string.path_switchback,R.string.path_braid)
        val pathRow=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL }
        controls.addView(pathRow)
        pathRow.addView(TextView(this).apply { setText(R.string.path_style) },LinearLayout.LayoutParams(dp(105),-2))
        val spinner=Spinner(this).apply {
            adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,pathLabels.map { getString(it) })
            setSelection(paths.indexOf(settings.path))
        }
        pathRow.addView(spinner,LinearLayout.LayoutParams(0,-2,1f))
        spinner.onItemSelectedListener=object:AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent:AdapterView<*>?) {}
            override fun onItemSelected(parent:AdapterView<*>?,v:View?,position:Int,id:Long) {
                if(settings.path != paths[position]) { settings.path=paths[position]; rebuildTimeline() }
            }
        }
        pathRow.addView(Button(this).apply { setText(R.string.new_path); setOnClickListener { settings.seed=(settings.seed+1) and 0xffffffffL; rebuildTimeline() } })
        fun slider(label: Int,max: Int,initial: Int,changed:(Int)->Unit) { val r=LinearLayout(this); controls.addView(r); r.gravity=Gravity.CENTER_VERTICAL; r.addView(TextView(this).apply { setText(label) },LinearLayout.LayoutParams(dp(105),-2)); r.addView(SeekBar(this).apply { sliders.add(this);this.max=max; progress=initial; setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(bar:SeekBar?,value:Int,fromUser:Boolean){if(fromUser)changed(value)}; override fun onStartTrackingTouch(bar:SeekBar?){}; override fun onStopTrackingTouch(bar:SeekBar?){} }) },LinearLayout.LayoutParams(0,-2,1f)) }
        slider(R.string.sensitivity,60,settings.sensitivity){settings.sensitivity=it; sensitivity=it*.05; repick()}
        slider(R.string.offset,80,settings.offset){settings.offset=it; beatView.offset=(it-40)*.005}
        slider(R.string.zoom,50,settings.zoom){settings.zoom=it; beatView.zoom=.75f+it*.01f}
        slider(R.string.trail_length,46,settings.trail){settings.trail=it; beatView.trailLength=it}
        accent(ThemeRegistry.find(settings.themeId).accent)
        beatView.setOnClickListener { scroll.visibility=if(scroll.visibility==View.VISIBLE) View.GONE else View.VISIBLE }
        setContentView(root); sync()
    }
    private fun clearSource() {
        job?.cancel()
        layoutJob?.cancel()
        player.release()
        generatedAudio?.delete()
        generatedAudio = null
        score = null
        analysis = null
        result = null
        ready = false
        beatView.setTimeline(Timeline(doubleArrayOf()))
        sync()
    }

    private fun generateRun() {
        clearSource()
        info.setText(R.string.generating_run)
        val seconds = duration
        val sectionSeconds = sceneLength
        val path = settings.path
        job = lifecycleScope.launch {
            var audio: File? = null
            try {
                val file = File.createTempFile("beatball-original-", ".wav", cacheDir)
                audio = file
                val (generated, timeline) = withContext(Dispatchers.Default) {
                    val context = currentCoroutineContext()
                    val generated = GeneratedScore.create(seconds, sectionSeconds, Random.nextLong())
                    ScoreAudio.write(generated, file) { context.ensureActive() }
                    generated to generated.timeline(path)
                }
                player.load(Uri.fromFile(file))
                generatedAudio = file
                score = generated
                beatView.setTimeline(timeline)
                ready = true
                info.text = getString(R.string.generated_stats, generated.seconds, generated.sections, generated.bpm)
                sync()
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

    private fun repick() {
        val a=analysis?:return
        player.reset()
        result=BeatDetector.pick(a,sensitivity,settings.hitMode)
        rebuildTimeline()
    }
    private fun rebuildTimeline() {
        val generated = score
        val r = result
        val a = analysis
        if (generated == null && (r == null || a == null)) return
        val path = settings.path
        val seed = settings.seed
        layoutJob?.cancel()
        layoutJob = lifecycleScope.launch {
            val timeline = withContext(Dispatchers.Default) {
                if (generated != null) {
                    generated.timeline(path, generated.seed xor seed)
                } else {
                    checkNotNull(r)
                    checkNotNull(a)
                    val peak = a.flux.maxOrNull()?.coerceAtLeast(1e-9) ?: 1.0
                    val strengths = DoubleArray(r.beats.size) { i ->
                        val frame = ((r.beats[i] - a.windowOffset) / a.hopTime).roundToInt().coerceIn(0, a.flux.lastIndex)
                        (.35 + .65 * kotlin.math.sqrt(a.flux[frame] / peak)).coerceIn(.35, 1.0)
                    }
                    Timeline(r.beats, path, seed, strengths)
                }
            }
            beatView.setTimeline(timeline)
            ready = timeline.beats.size >= 2
            if (r != null) {
                info.text = if (ready) getString(R.string.stats, r.beats.size, r.bpm) else getString(R.string.not_enough)
            }
            sync()
        }
    }
    private fun sync(){ if(!::play.isInitialized)return; play.setText(if(player.playing)R.string.pause else R.string.play); play.isEnabled=ready && player.isReady; restart.isEnabled=play.isEnabled; if(player.playing)window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); beatView.invalidate() }
    private fun dp(n:Int)=(n*resources.displayMetrics.density+.5f).toInt()
    override fun onStop(){super.onStop(); player.pause()}
    override fun onDestroy(){job?.cancel(); layoutJob?.cancel(); player.release(); generatedAudio?.delete(); super.onDestroy()}
}
