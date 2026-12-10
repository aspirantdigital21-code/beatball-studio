package com.pxr.beatball

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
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
import com.google.android.material.button.MaterialButton
import com.pxr.beatball.audio.*
import com.pxr.beatball.engine.PathStyle
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.export.VideoExporter
import com.pxr.beatball.render.BeatView
import com.pxr.beatball.render.OverlayConfig
import com.pxr.beatball.theme.BackgroundId
import com.pxr.beatball.theme.ThemeRegistry
import com.pxr.beatball.ui.SettingsStore
import com.pxr.beatball.ui.ThemeChipsAdapter
import kotlinx.coroutines.*
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {
    private lateinit var player: PlayerController
    private lateinit var beatView: BeatView
    private lateinit var play: Button
    private lateinit var restart: Button
    private lateinit var exportBtn: Button
    private lateinit var info: TextView
    private var analysis: BeatDetector.Analysis? = null
    private var midiData: MidiParser.TrackData? = null
    private var currentUri: Uri? = null
    private var currentPcm: AudioDecoder.Pcm? = null
    private var currentTimeline: Timeline = Timeline(doubleArrayOf())
    private var currentDurationSec = 0.0
    private var job: Job? = null
    private var exportJob: Job? = null
    private lateinit var settings: SettingsStore
    private var sensitivity = 1.1
    private var result: BeatDetector.Result? = null
    private var ready = false
    private var exporting = false

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            job?.cancel()
            exportJob?.cancel()
            exporting = false
            player.release()
            ready = false
            analysis = null
            midiData = null
            currentPcm = null
            result = null
            currentUri = uri
            sync()
            beatView.setTimeline(Timeline(doubleArrayOf()))
            info.setText(R.string.decoding)
            job = lifecycleScope.launch {
                try {
                    if (MidiParser.isMidi(this@MainActivity, uri)) {
                        val midi = withContext(Dispatchers.Default) { MidiParser.parse(this@MainActivity, uri) }
                        midiData = midi
                        currentDurationSec = midi.duration
                        rebuildTimeline()
                        player.load(uri)
                    } else {
                        val (pcm, a) = withContext(Dispatchers.Default) {
                            val decoded = AudioDecoder.decode(this@MainActivity, uri)
                            decoded to BeatDetector.analyze(decoded.samples, decoded.sampleRate, settings.band)
                        }
                        currentPcm = pcm
                        currentDurationSec = pcm.samples.size.toDouble() / pcm.sampleRate
                        analysis = a
                        repick()
                        player.load(uri)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ready = false
                    player.release()
                    sync()
                    info.setText(R.string.decode_error)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        settings = SettingsStore(this)
        sensitivity = settings.sensitivity * .05
        player = PlayerController(this) { sync() }
        val root = FrameLayout(this)
        beatView = BeatView(this, { player.time }, { player.playing }, { player.started })
        root.addView(beatView, FrameLayout.LayoutParams(-1, -1))
        beatView.offset = (settings.offset - 40) * .005
        beatView.zoom = .75f + settings.zoom * .01f
        beatView.trailLength = settings.trail
        beatView.overlayConfig = OverlayConfig(title = settings.overlayTitle, showCounter = settings.overlayTitle.isNotBlank())
        beatView.setTheme(ThemeRegistry.find(settings.themeId))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                setColor(0xe610121a.toInt())
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), 0x22ffffff)
            }
        }
        val params = FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(dp(8), 0, dp(8), dp(20)) }
        val scroll = ScrollView(this).apply {
            isFillViewport = false
            isVerticalScrollBarEnabled = false
            addView(controls)
        }
        root.addView(scroll, params)

        val row = LinearLayout(this)
        controls.addView(row)
        val tinted = mutableListOf<Button>()
        val sliders = mutableListOf<SeekBar>()
        fun accent(color: Int) {
            val disabled = 0xff48454e.toInt()
            for (b in tinted) {
                b.backgroundTintList = ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()), intArrayOf(disabled, color))
                b.setTextColor(0xff16151b.toInt())
            }
            for (s in sliders) {
                s.thumbTintList = ColorStateList.valueOf(color)
                s.progressTintList = ColorStateList.valueOf(color)
            }
        }
        fun button(label: Int, container: LinearLayout = row, action: () -> Unit): Button =
            MaterialButton(this).apply {
                cornerRadius = dp(12)
                tinted.add(this)
                setText(label)
                setOnClickListener { action() }
                container.addView(this, LinearLayout.LayoutParams(0, -2, 1f))
            }

        button(R.string.pick_song) { picker.launch(arrayOf("audio/*", "audio/midi", "audio/x-midi", "application/octet-stream")) }
        play = button(R.string.play) { if (ready) player.toggle() }
        restart = button(R.string.restart) { if (ready) player.restart() }

        val exportRow = LinearLayout(this)
        controls.addView(exportRow)
        exportBtn = button(R.string.export_mp4, exportRow) { startExport() }

        controls.addView(ThemeChipsAdapter(this, settings.themeId) { theme ->
            settings.themeId = theme.id
            beatView.setTheme(theme)
            accent(theme.accent)
        })

        val backgroundIds = BackgroundId.values()
        val backgroundNames = intArrayOf(
            R.string.bg_auto, R.string.bg_tiles, R.string.bg_marble, R.string.bg_grid,
            R.string.bg_stars, R.string.bg_waves, R.string.bg_rangoli, R.string.bg_bubbles
        )
        val backgroundRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        controls.addView(backgroundRow)
        backgroundRow.addView(TextView(this).apply { setText(R.string.background) }, LinearLayout.LayoutParams(dp(105), -2))
        val backgroundSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, backgroundNames.map { getString(it) })
            setSelection(backgroundIds.indexOfFirst { it.name == settings.backgroundId } + 1)
        }
        backgroundRow.addView(backgroundSpinner, LinearLayout.LayoutParams(0, -2, 1f))
        beatView.setBackground(backgroundIds.firstOrNull { it.name == settings.backgroundId })
        backgroundSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) {}
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                val selected = backgroundIds.getOrNull(position - 1)
                settings.backgroundId = selected?.name ?: "AUTO"
                beatView.setBackground(selected)
            }
        }

        val paths = PathStyle.values()
        val pathLabels = intArrayOf(
            R.string.path_classic, R.string.path_auto, R.string.path_zigzag, R.string.path_circle,
            R.string.path_spiral, R.string.path_wave, R.string.path_free, R.string.path_fall
        )
        val pathRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        controls.addView(pathRow)
        pathRow.addView(TextView(this).apply { setText(R.string.path_style) }, LinearLayout.LayoutParams(dp(105), -2))
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, pathLabels.map { getString(it) })
            setSelection(paths.indexOf(settings.path))
        }
        pathRow.addView(spinner, LinearLayout.LayoutParams(0, -2, 1f))
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) {}
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                if (settings.path != paths[position]) {
                    settings.path = paths[position]
                    rebuildTimeline()
                }
            }
        }
        pathRow.addView(Button(this).apply {
            setText(R.string.new_path)
            setOnClickListener {
                settings.seed = (settings.seed + 1) and 0xffffffffL
                rebuildTimeline()
            }
        })

        val modeRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        controls.addView(modeRow)
        val fastCheck = CheckBox(this).apply {
            setText(R.string.fast_notes)
            isChecked = settings.fastNotes
            setOnCheckedChangeListener { _, checked ->
                settings.fastNotes = checked
                repick()
            }
        }
        modeRow.addView(fastCheck, LinearLayout.LayoutParams(0, -2, 1f))

        val bands = BeatDetector.BandPreset.values()
        val bandLabels = intArrayOf(R.string.band_full, R.string.band_bass, R.string.band_melody)
        val bandSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, bandLabels.map { getString(it) })
            setSelection(bands.indexOf(settings.band))
        }
        bandSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) {}
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                if (settings.band != bands[position]) {
                    settings.band = bands[position]
                    reanalyzeBand()
                }
            }
        }
        modeRow.addView(bandSpinner, LinearLayout.LayoutParams(0, -2, 1f))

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
                    beatView.overlayConfig = OverlayConfig(title = txt, showCounter = txt.isNotBlank())
                }
            })
        }
        controls.addView(titleInput)

        fun slider(label: Int, max: Int, initial: Int, changed: (Int) -> Unit) {
            val r = LinearLayout(this)
            controls.addView(r)
            r.gravity = Gravity.CENTER_VERTICAL
            r.addView(TextView(this).apply { setText(label) }, LinearLayout.LayoutParams(dp(105), -2))
            r.addView(SeekBar(this).apply {
                sliders.add(this)
                this.max = max
                progress = initial
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) { if (fromUser) changed(value) }
                    override fun onStartTrackingTouch(bar: SeekBar?) {}
                    override fun onStopTrackingTouch(bar: SeekBar?) {}
                })
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        slider(R.string.sensitivity, 60, settings.sensitivity) { settings.sensitivity = it; sensitivity = it * .05; repick() }
        slider(R.string.offset, 80, settings.offset) { settings.offset = it; beatView.offset = (it - 40) * .005 }
        slider(R.string.zoom, 50, settings.zoom) { settings.zoom = it; beatView.zoom = .75f + it * .01f }
        slider(R.string.trail_length, 46, settings.trail) { settings.trail = it; beatView.trailLength = it }

        accent(ThemeRegistry.find(settings.themeId).accent)
        info = TextView(this).apply { setText(R.string.empty); setTextColor(Color.LTGRAY) }
        controls.addView(info)
        beatView.setOnClickListener { scroll.visibility = if (scroll.visibility == View.VISIBLE) View.GONE else View.VISIBLE }
        setContentView(root)
        sync()
    }

    private fun reanalyzeBand() {
        val pcm = currentPcm ?: return
        job?.cancel()
        info.setText(R.string.decoding)
        job = lifecycleScope.launch {
            analysis = withContext(Dispatchers.Default) {
                BeatDetector.analyze(pcm.samples, pcm.sampleRate, settings.band)
            }
            repick()
        }
    }

    private fun repick() {
        val a = analysis ?: return
        player.reset()
        val gap = if (settings.fastNotes) BeatDetector.MIN_GAP_FAST else BeatDetector.MIN_GAP
        result = BeatDetector.pick(a, sensitivity, gap)
        rebuildTimeline()
    }

    private fun rebuildTimeline() {
        val midi = midiData
        if (midi != null) {
            ready = midi.beats.size >= 2
            currentTimeline = Timeline(midi.beats, settings.path, settings.seed, midi.strengths, midi.pitches)
            beatView.totalDuration = midi.duration
            beatView.setTimeline(currentTimeline)
            info.text = if (ready) getString(R.string.stats, midi.beats.size, midi.bpm) else getString(R.string.not_enough)
            sync()
            return
        }
        val r = result ?: return
        val a = analysis ?: return
        ready = r.beats.size >= 2
        val peak = a.flux.maxOrNull()?.coerceAtLeast(1e-9) ?: 1.0
        val strengths = DoubleArray(r.beats.size) { i ->
            val frame = (r.beats[i] / a.hopTime).roundToInt().coerceIn(0, a.flux.lastIndex)
            (.35 + .65 * kotlin.math.sqrt(a.flux[frame] / peak)).coerceIn(.35, 1.0)
        }
        currentTimeline = Timeline(r.beats, settings.path, settings.seed, strengths)
        beatView.totalDuration = currentDurationSec
        beatView.setTimeline(currentTimeline)
        info.text = if (ready) getString(R.string.stats, r.beats.size, r.bpm) else getString(R.string.not_enough)
        sync()
    }

    private fun startExport() {
        if (!ready || exporting) return
        player.pause()
        exporting = true
        sync()
        val bgOverride = BackgroundId.values().firstOrNull { it.name == settings.backgroundId }
        val req = VideoExporter.Request(
            timeline = currentTimeline,
            theme = ThemeRegistry.find(settings.themeId),
            backgroundOverride = bgOverride,
            zoom = beatView.zoom,
            trailLength = beatView.trailLength,
            offset = beatView.offset,
            overlayConfig = beatView.overlayConfig,
            audioUri = currentUri,
            durationSec = currentDurationSec.coerceAtLeast((currentTimeline.beats.lastOrNull() ?: 0.0) + 1.5)
        )
        exportJob = lifecycleScope.launch {
            try {
                withContext(Dispatchers.Default) {
                    VideoExporter.export(this@MainActivity, req) { progress ->
                        runOnUiThread { info.text = getString(R.string.exporting, (progress * 100).roundToInt()) }
                    }
                }
                info.setText(R.string.exported)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                info.text = getString(R.string.export_error, e.message ?: "error")
            } finally {
                exporting = false
                sync()
            }
        }
    }

    private fun sync() {
        if (!::play.isInitialized) return
        play.setText(if (player.playing) R.string.pause else R.string.play)
        play.isEnabled = ready && !exporting
        restart.isEnabled = ready && !exporting
        exportBtn.isEnabled = ready && !exporting
        if (player.playing || exporting) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        beatView.invalidate()
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density + .5f).toInt()
    override fun onStop() { super.onStop(); player.pause() }
    override fun onDestroy() { job?.cancel(); exportJob?.cancel(); player.release(); super.onDestroy() }
}
