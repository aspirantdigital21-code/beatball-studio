package com.pxr.beatball.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.*
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.view.Surface
import com.pxr.beatball.audio.AudioDecoder
import com.pxr.beatball.audio.MechanicalAudio
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.render.OverlayConfig
import com.pxr.beatball.render.Renderer
import com.pxr.beatball.render.SceneFilter
import com.pxr.beatball.render.ShotMode
import com.pxr.beatball.render.OverlayRenderer
import com.pxr.beatball.render.TransitionStyle
import com.pxr.beatball.render.backgrounds.BackgroundSequence
import com.pxr.beatball.render3d.FilamentStage
import java.util.concurrent.Executors
import kotlin.math.exp
import com.pxr.beatball.theme.BackgroundId
import com.pxr.beatball.theme.Theme
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

import com.pxr.beatball.theme.styles.PresetSelection
import com.pxr.beatball.theme.styles.StudioOptions

object VideoExporter {
    data class Request(
        val timeline: Timeline,
        val theme: Theme,
        val backgroundOverride: BackgroundId?,
        val shot: ShotMode,
        val filter: SceneFilter,
        val transition: TransitionStyle = TransitionStyle.CROSSFADE,
        val zoom: Float,
        val trailLength: Int,
        val offset: Double,
        val overlayConfig: OverlayConfig,
        val audioUri: Uri?,
        val durationSec: Double,
        val width: Int = 1080,
        val height: Int = 1920,
        val fps: Int = 60,
        val bitRate: Int = 12_000_000,
        val realisticMode: Boolean = false,
        val mechanicalAudio: Boolean = false,
        val planarCourse: Boolean = false,
        val aiBackgroundPath: String? = null,
        val propDirection: com.pxr.beatball.engine.PropDirection? = null,
        val presetSelection: PresetSelection = PresetSelection(),
        val studioOptions: StudioOptions = StudioOptions()
    )

    private data class AudioPacket(val offset: Int, val size: Int, val ptsUs: Long, val flags: Int)
    private data class PreparedAudio(val format: MediaFormat, val bytes: ByteArray, val packets: List<AudioPacket>)
    private data class MuxerHandle(val uri: Uri, val muxer: MediaMuxer, val pfd: ParcelFileDescriptor?)

    /** Saves directly to Movies/BeatBall via MediaStore. */
    suspend fun export(
        context: Context,
        req: Request,
        onProgress: (Float) -> Unit
    ): Uri {
        val fileName = "BeatBall_${System.currentTimeMillis()}.mp4"
        val handle = createMediaStoreMuxer(context, fileName)
        try {
            val result=runOnExportThread(context,handle,req,onProgress)
            if(Build.VERSION.SDK_INT>=29 && result.scheme=="content") {
                val values=ContentValues().apply{put(MediaStore.Video.Media.IS_PENDING,0)}
                check(context.contentResolver.update(result,values,null,null)>0){"Could not publish exported video"}
            }
            onProgress(1f)
            return result
        }
        catch(e:Throwable) {
            // This destination was created by this export, not selected by the user.
            runCatching { if(handle.uri.scheme=="file") File(requireNotNull(handle.uri.path)).delete() else context.contentResolver.delete(handle.uri,null,null) }
            throw e
        }
    }

    /** Saves directly to any user-chosen SAF document Uri (Save assets -> Video MP4). */
    suspend fun exportToUri(
        context: Context,
        targetUri: Uri,
        req: Request,
        onProgress: (Float) -> Unit
    ): Uri {
        val pfd = requireNotNull(context.contentResolver.openFileDescriptor(targetUri, "rw")) {
            "Could not open destination file"
        }
        val muxer = try { MediaMuxer(pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4) }
        catch(e:Throwable){pfd.close();throw e}
        val result=runOnExportThread(context,MuxerHandle(targetUri,muxer,pfd),req,onProgress)
        onProgress(1f)
        return result
    }

    private suspend fun runOnExportThread(context:Context,handle:MuxerHandle,req:Request,onProgress:(Float)->Unit):Uri {
        // Filament objects must be created, used and destroyed on one thread.
        val dispatcher=Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        var entered=false
        try{return withContext(dispatcher){entered=true;runExport(context,handle,req,onProgress)}}
        finally {
            dispatcher.close()
            if(!entered){runCatching{handle.muxer.release()};runCatching{handle.pfd?.close()}}
        }
    }

    private suspend fun runExport(
        context: Context,
        handle: MuxerHandle,
        req: Request,
        onProgress: (Float) -> Unit
    ): Uri {
        val cleanup=java.util.ArrayDeque<()->Unit>()
        val muxer=handle.muxer
        var muxerStarted=false
        val coroutine=currentCoroutineContext()
        try {
        val safeDuration = if(req.audioUri!=null) req.durationSec.coerceAtLeast(1.0/req.fps)
            else max(2.0, req.durationSec)
        com.pxr.beatball.audio.AudioDurationPolicy.requireMediaDuration(safeDuration)
        require(req.width>0 && req.height>0 && req.width.toLong()*req.height<=3840L*2160 && req.bitRate>0)
        val clock=ExportFrameClock(safeDuration,req.fps,req.offset)
        val totalFrames=clock.count

        onProgress(0.01f)
        var preparedAudio: PreparedAudio? = if (req.audioUri != null && !req.mechanicalAudio) {
            try { prepareAudio(context, req.audioUri, safeDuration) } catch(e:kotlinx.coroutines.CancellationException) { throw e } catch(e:Exception) { null }
        } else null

        val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, req.width, req.height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, req.bitRate)
            setInteger(MediaFormat.KEY_FRAME_RATE, req.fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            if (Build.VERSION.SDK_INT >= 29) {
                setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
            }
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        cleanup.addFirst{runCatching{encoder.stop()};encoder.release()}
        encoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = encoder.createInputSurface()
        cleanup.addFirst{inputSurface.release()}
        encoder.start()

        // Run EglSurfaceUploader on its own single-thread executor so its EGL context NEVER collides with Filament 3D!
        val eglExec = Executors.newSingleThreadExecutor()
        cleanup.addFirst{eglExec.shutdownNow()}
        val egl = eglExec.submit<EglSurfaceUploader> {
            EglSurfaceUploader(inputSurface, req.width, req.height)
        }.get()
        cleanup.addFirst{eglExec.submit{egl.release()}.get(5,TimeUnit.SECONDS)}
        val bitmap = Bitmap.createBitmap(req.width, req.height, Bitmap.Config.ARGB_8888)
        cleanup.addFirst{bitmap.recycle()}
        val canvas = Canvas(bitmap)
        val hud = OverlayRenderer()

        val stage3d = runCatching {
            FilamentStage(context, req.width, req.height).apply {
                cleanup.addFirst{destroy()}
                setTheme(req.theme)
                setPresetSelection(req.presetSelection)
                setStudioOptions(req.studioOptions)
                setPlanarCourse(req.planarCourse)
                setRealisticMode(req.realisticMode)
                setBackground(req.backgroundOverride)
                propDirection=req.propDirection
                if(!setAiBackground(req.aiBackgroundPath)) { error("AI background unavailable") }
                setShot(req.shot)
                setFilter(req.filter)
                setTransition(req.transition)
                smoothPlayback = false
                setTimeline(req.timeline)
                if(!physicsV2Ready()) { val reason=physicsV2Status();error(reason) }
                zoom = req.zoom
                trailLength = req.trailLength
                totalDuration = safeDuration
            }
        }.getOrNull()

        val fallback2d = if (stage3d == null) {
            Renderer().apply {
                setTheme(req.theme)
                setPresetSelection(req.presetSelection)
                setBackground(req.backgroundOverride)
                setShot(req.shot)
                setFilter(req.filter)
                setTransition(req.transition)
                smoothPlayback = false
                setTimeline(req.timeline)
                zoom = req.zoom
                trailLength = req.trailLength
                overlayConfig = req.overlayConfig
                totalDuration = safeDuration
                resize(req.width, req.height)
            }
        } else null

        var videoTrack = -1
        var audioTrack = -1
        val bufferInfo = MediaCodec.BufferInfo()
        val outInfo=MediaCodec.BufferInfo()
        var lastVideoPtsUs = -1L

        fun drainVideo(eos: Boolean) {
            if (eos) encoder.signalEndOfInputStream()
            val timeoutUs = if (eos) 10_000L else 0L
            val watchdog=ExportWatchdog(30_000_000_000L)
            while (true) {
                coroutine.ensureActive()
                val idx = encoder.dequeueOutputBuffer(bufferInfo, timeoutUs)
                when {
                    idx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!eos) return else watchdog.check("Video EOS")
                    idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        watchdog.progress()
                        if (!muxerStarted) {
                            videoTrack = muxer.addTrack(encoder.outputFormat)
                            preparedAudio?.let { audioTrack = muxer.addTrack(it.format) }
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    idx >= 0 -> {
                        watchdog.progress()
                        val encoded = encoder.getOutputBuffer(idx)
                        if (encoded != null && bufferInfo.size > 0 &&
                            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && muxerStarted
                        ) {
                            encoded.position(bufferInfo.offset)
                            encoded.limit(bufferInfo.offset + bufferInfo.size)
                            val ptsUs = if (bufferInfo.presentationTimeUs > lastVideoPtsUs) {
                                bufferInfo.presentationTimeUs
                            } else {
                                lastVideoPtsUs + 1L
                            }
                            lastVideoPtsUs = ptsUs
                            outInfo.set(bufferInfo.offset, bufferInfo.size, ptsUs, bufferInfo.flags)
                            muxer.writeSampleData(videoTrack, encoded, outInfo)
                        }
                        encoder.releaseOutputBuffer(idx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return
                    }
                }
            }
        }

            check(!(req.realisticMode || req.planarCourse || req.aiBackgroundPath!=null || req.propDirection!=null || req.studioOptions.needs3d) || stage3d != null) {
                "Selected 3D course could not be initialized; refusing a mismatched 2D export"
            }
            if(req.audioUri!=null && !req.mechanicalAudio)
                checkNotNull(preparedAudio) { "Source audio could not be prepared; refusing silent export" }
            if (req.mechanicalAudio) {
                val events = stage3d?.mechanicalEvents(req.offset).orEmpty()
                val uri = req.audioUri
                if (events.isEmpty()) {
                    if (uri != null) preparedAudio = requireNotNull(prepareAudio(context,uri,safeDuration)) { "Unable to prepare source audio" }
                } else {
                    com.pxr.beatball.audio.AudioDurationPolicy.requireMediaDuration(safeDuration)
                    val source = if (uri != null) requireNotNull(decodeAudioForExport(context,uri,safeDuration)) { "Unable to decode source audio" }
                        else AudioDecoder.Pcm(FloatArray(0),48_000)
                    val coroutine = currentCoroutineContext()
                    val mixed = MechanicalAudio.mixChannels(source.samples,source.sampleRate,safeDuration,events,2) { coroutine.ensureActive() }
                    preparedAudio = requireNotNull(encodePcm(AudioDecoder.Pcm(mixed,source.sampleRate),safeDuration,2)) { "Unable to encode mechanical audio" }
                }
            }
            for (frame in 0 until totalFrames) {
                currentCoroutineContext().ensureActive()
                val t=clock.sceneTime(frame)
                val ptsNs=clock.ptsNanos(frame)
                if (stage3d != null) {
                    stage3d.renderToBitmap(t, started = true, bitmap, ptsNs)
                    val score = req.timeline.score
                    val bi = req.timeline.beatIndex(t)
                    val sec = if (score != null && req.timeline.beats.size >= 2) score.hits[max(0, bi)].section else BackgroundSequence.section(bi)
                    val secCount = score?.sections ?: max(1, (req.timeline.beats.size + 15) / 16)
                    val since = if (bi >= 0) t - req.timeline.beats[bi] else 9.0
                    val pulse = exp(-since * 7.0) * req.timeline.impactAt(bi)
                    val activeAccent = score?.plan?.scenes?.getOrNull(sec)?.palette?.accent ?: req.theme.accent
                    val effectiveTitle = req.overlayConfig.title
                    val startBeat = if (score != null) {
                        var k = max(0, bi)
                        while (k > 0 && score.hits[k - 1].section == sec) k--
                        k
                    } else sec * BackgroundSequence.SECTION_BEATS
                    val secAge = if (bi >= 0 && startBeat in req.timeline.beats.indices) (t - req.timeline.beats[startBeat]).coerceAtLeast(0.0) else 9.0
                    val inst = score?.hits?.getOrNull(max(0, bi))?.instrument
                    hud.draw(
                        canvas, req.width, req.height, t, safeDuration, bi, pulse, activeAccent,
                        req.overlayConfig.copy(title = effectiveTitle),
                        section = sec, sectionCount = secCount, instrument = inst, sectionAge = secAge,
                        presentationTime = frame.toDouble() / req.fps
                    )
                } else {
                    fallback2d?.draw(canvas, req.width, req.height, t, started = true, presentationTime = frame.toDouble() / req.fps)
                }
                // Upload on isolated EGL thread with exact 60fps presentation timestamp
                val upload=eglExec.submit { egl.drawBitmap(bitmap,ptsNs) }
                val uploadWatchdog=ExportWatchdog(30_000_000_000L)
                try{
                    while(true){
                        coroutine.ensureActive()
                        try{upload.get(20,TimeUnit.MILLISECONDS);break}
                        catch(_:TimeoutException){drainVideo(eos=false);uploadWatchdog.check("Encoder surface upload")}
                    }
                }catch(e:Throwable){upload.cancel(true);throw e}
                drainVideo(eos = false)
                if (frame % 6 == 0 || frame == totalFrames - 1) {
                    val ratio = (frame + 1f) / totalFrames
                    onProgress(0.02f + ratio * if (preparedAudio != null) 0.92f else 0.98f)
                }
            }
            drainVideo(eos = true)

            val finalAudio = preparedAudio
            if (muxerStarted && finalAudio != null && audioTrack >= 0) {
                val buf = ByteBuffer.wrap(finalAudio.bytes)
                val info = MediaCodec.BufferInfo()
                var lastAudioPts = -1L
                val firstAudioPts=finalAudio.packets.firstOrNull()?.ptsUs?:0L
                for (pkt in finalAudio.packets) {
                    currentCoroutineContext().ensureActive()
                    val relative=pkt.ptsUs-firstAudioPts
                    val pts = if (relative > lastAudioPts) relative else lastAudioPts + 1L
                    lastAudioPts = pts
                    buf.position(pkt.offset)
                    buf.limit(pkt.offset + pkt.size)
                    info.set(pkt.offset, pkt.size, pts, pkt.flags)
                    muxer.writeSampleData(audioTrack, buf, info)
                }
                onProgress(.99f)
            }
            coroutine.ensureActive()
            check(muxerStarted){"Video encoder did not produce an output track"}
            muxer.stop()
            muxerStarted=false
            return handle.uri
        } finally {
            while(cleanup.isNotEmpty())runCatching{cleanup.removeFirst().invoke()}
            if(muxerStarted)runCatching{muxer.stop()}
            runCatching{muxer.release()}
            runCatching{handle.pfd?.close()}
        }
    }

    private suspend fun prepareAudio(context: Context, uri: Uri, durationSec: Double): PreparedAudio? {
        if(uri.scheme=="file" && uri.path!=null) {
            val f=File(requireNotNull(uri.path))
            if(f.name.startsWith("beatball-pocket-")) {
                val ctx=currentCoroutineContext()
                val pcm=com.pxr.beatball.audio.PocketScoreImporter.readWav(f,{ctx.ensureActive()},true)
                return encodePcm(pcm,durationSec,2)
            }
        }
        val maxUs = (durationSec * 1_000_000.0).toLong()
        val extractor = MediaExtractor()
        try {
            if (uri.scheme == "file" && uri.path != null) {
                extractor.setDataSource(requireNotNull(uri.path))
            } else {
                extractor.setDataSource(context, uri, null)
            }
            for (t in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(t)
                if (fmt.getString(MediaFormat.KEY_MIME) == MediaFormat.MIMETYPE_AUDIO_AAC &&
                    (!fmt.containsKey(MediaFormat.KEY_ENCODER_DELAY) || fmt.getInteger(MediaFormat.KEY_ENCODER_DELAY)==0) &&
                    (!fmt.containsKey(MediaFormat.KEY_ENCODER_PADDING) || fmt.getInteger(MediaFormat.KEY_ENCODER_PADDING)==0)) {
                    extractor.selectTrack(t)
                    val out = ByteArrayOutputStream()
                    val packets = ArrayList<AudioPacket>()
                    val buf = ByteBuffer.allocate(256 * 1024)
                    val tmp = ByteArray(256 * 1024)
                    var originUs:Long?=null
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val size = extractor.readSampleData(buf, 0)
                        val sourcePts = extractor.sampleTime
                        if (size < 0 || sourcePts < 0) break
                        if(originUs==null) originUs=sourcePts
                        val pts=com.pxr.beatball.audio.AudioTiming.normalizedPts(sourcePts,requireNotNull(originUs))
                        if (pts >= maxUs) break
                        buf.position(0)
                        buf.get(tmp, 0, size)
                        val off = out.size()
                        out.write(tmp, 0, size)
                        packets.add(AudioPacket(off, size, pts, extractor.sampleFlags))
                        extractor.advance()
                    }
                    if (packets.isNotEmpty()) return PreparedAudio(fmt, out.toByteArray(), packets)
                }
            }
        } finally {
            extractor.release()
        }

        val pcm = decodeAudioForExport(context, uri, durationSec) ?: return null
        return encodePcm(pcm,durationSec,2)
    }

    private suspend fun encodePcm(pcm: AudioDecoder.Pcm,durationSec: Double,channels: Int=1): PreparedAudio? {
        require(channels in 1..2)
        val maxSamples = min(pcm.samples.size/channels, kotlin.math.round(durationSec * pcm.sampleRate).toInt())
        if (maxSamples <= 0) return null

        val aacFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, pcm.sampleRate, channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, if(channels==2) 192_000 else 128_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024)
        }
        val aac = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        try { aac.configure(aacFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE); aac.start() }
        catch(e:Throwable){aac.release();throw e}

        val out = ByteArrayOutputStream()
        val packets = ArrayList<AudioPacket>()
        var outFormat: MediaFormat? = null
        val info = MediaCodec.BufferInfo()
        var samplePos = 0
        var inputDone = false
        var outputDone = false
        val watchdog=ExportWatchdog(30_000_000_000L)
        val packetScratch=ByteArray(64*1024)

        try {
            while (!outputDone) {
                currentCoroutineContext().ensureActive()
                watchdog.check("AAC encoder")
                if (!inputDone) {
                    val inIdx = aac.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        watchdog.progress()
                        val inBuf = requireNotNull(aac.getInputBuffer(inIdx)).order(ByteOrder.nativeOrder())
                        inBuf.clear()
                        val count = min(inBuf.capacity() / (2*channels), maxSamples - samplePos)
                        if (count <= 0) {
                            aac.queueInputBuffer(inIdx, 0, 0, (samplePos * 1_000_000L) / pcm.sampleRate, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val pts = (samplePos * 1_000_000L) / pcm.sampleRate
                            for (i in 0 until count*channels) {
                                val s = (pcm.samples[samplePos*channels + i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                                inBuf.putShort(s)
                            }
                            samplePos += count
                            aac.queueInputBuffer(inIdx, 0, count * 2 * channels, pts, 0)
                        }
                    }
                }
                val outIdx = aac.dequeueOutputBuffer(info, 10_000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {outFormat = aac.outputFormat;watchdog.progress()}
                    outIdx >= 0 -> {
                        watchdog.progress()
                        val enc = aac.getOutputBuffer(outIdx)
                        if (enc != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            enc.position(info.offset)
                            enc.limit(info.offset + info.size)
                            val off = out.size()
                            var remaining=info.size
                            while(remaining>0){
                                val n=min(remaining,packetScratch.size)
                                enc.get(packetScratch,0,n);out.write(packetScratch,0,n);remaining-=n
                            }
                            packets.add(AudioPacket(off, info.size, info.presentationTimeUs, info.flags))
                        }
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                        aac.releaseOutputBuffer(outIdx, false)
                    }
                }
            }
        } finally {
            runCatching { aac.stop() }
            aac.release()
        }
        return outFormat?.let { PreparedAudio(it, out.toByteArray(), packets) }
    }

    private suspend fun decodeAudioForExport(context: Context, uri: Uri, durationSec: Double): AudioDecoder.Pcm? {
        // The platform decoder handles WAV chunk layouts and preserves stereo.
        com.pxr.beatball.audio.AudioDurationPolicy.requireMediaDuration(durationSec)
        return AudioDecoder.decode(context,uri,ceil(durationSec).toInt().coerceIn(1,com.pxr.beatball.audio.AudioDurationPolicy.MEDIA_SECONDS),stereo=true)
    }

    private fun createMediaStoreMuxer(context: Context, fileName: String): MuxerHandle {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/BeatBall")
                put(MediaStore.Video.Media.IS_PENDING,1)
            }
            val uri = requireNotNull(context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values))
            var pfd:ParcelFileDescriptor?=null
            try {
                val opened=requireNotNull(context.contentResolver.openFileDescriptor(uri,"rw"))
                pfd=opened
                MuxerHandle(uri,MediaMuxer(opened.fileDescriptor,MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4),opened)
            }catch(e:Throwable){runCatching{pfd?.close()};runCatching{context.contentResolver.delete(uri,null,null)};throw e}
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "BeatBall").apply { mkdirs() }
            val file = File(dir, fileName)
            MuxerHandle(Uri.fromFile(file), MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4), null)
        }
    }

    /** Uploads ARGB_8888 Bitmaps into MediaCodec InputSurface with exact deterministic EGL timestamps. */
    private class EglSurfaceUploader(surface: Surface, private val width: Int, private val height: Int) {
        private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var context: EGLContext = EGL14.EGL_NO_CONTEXT
        private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        private var program = 0
        private var textureId = 0
        private var textureInitialized = false
        private val posHandle: Int
        private val texHandle: Int
        private val samplerHandle: Int
        private val vertexBuf: FloatBuffer
        private val texBuf: FloatBuffer

        init {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            require(display != EGL14.EGL_NO_DISPLAY) { "EGL display unavailable" }
            val version = IntArray(2)
            require(EGL14.eglInitialize(display, version, 0, version, 1)) { "EGL init failed" }

            val configAttribs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                0x3142, 1, // EGL_RECORDABLE_ANDROID
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            require(EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0) && numConfigs[0] > 0) {
                "No recordable EGL config"
            }

            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            require(context != EGL14.EGL_NO_CONTEXT) { "EGL context failed" }

            eglSurface = EGL14.eglCreateWindowSurface(display, configs[0], surface, intArrayOf(EGL14.EGL_NONE), 0)
            require(eglSurface != EGL14.EGL_NO_SURFACE) { "EGL surface failed" }
            require(EGL14.eglMakeCurrent(display, eglSurface, eglSurface, context)) { "eglMakeCurrent failed" }

            val vs = compileShader(
                GLES20.GL_VERTEX_SHADER,
                "attribute vec2 aPos; attribute vec2 aTex; varying vec2 vTex; " +
                    "void main() { gl_Position = vec4(aPos, 0.0, 1.0); vTex = aTex; }"
            )
            val fs = compileShader(
                GLES20.GL_FRAGMENT_SHADER,
                "precision mediump float; uniform sampler2D uTex; varying vec2 vTex; " +
                    "void main() { gl_FragColor = texture2D(uTex, vTex); }"
            )
            program = GLES20.glCreateProgram()
            GLES20.glAttachShader(program, vs)
            GLES20.glAttachShader(program, fs)
            GLES20.glLinkProgram(program)
            GLES20.glDeleteShader(vs)
            GLES20.glDeleteShader(fs)
            val linked=IntArray(1);GLES20.glGetProgramiv(program,GLES20.GL_LINK_STATUS,linked,0)
            check(linked[0]!=0){"Export shader link: ${GLES20.glGetProgramInfoLog(program)}"}

            posHandle = GLES20.glGetAttribLocation(program, "aPos")
            texHandle = GLES20.glGetAttribLocation(program, "aTex")
            samplerHandle = GLES20.glGetUniformLocation(program, "uTex")

            val tex = IntArray(1)
            GLES20.glGenTextures(1, tex, 0)
            textureId = tex[0]
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            val verts = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
            val coords = floatArrayOf(0f, 1f, 1f, 1f, 0f, 0f, 1f, 0f)
            vertexBuf = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(verts); position(0)
            }
            texBuf = ByteBuffer.allocateDirect(coords.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(coords); position(0)
            }
        }

        fun drawBitmap(bitmap: Bitmap, ptsNs: Long) {
            GLES20.glViewport(0, 0, width, height)
            GLES20.glUseProgram(program)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
            if (!textureInitialized) {
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
                textureInitialized = true
            } else {
                GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, bitmap)
            }
            GLES20.glUniform1i(samplerHandle, 0)
            GLES20.glEnableVertexAttribArray(posHandle)
            GLES20.glVertexAttribPointer(posHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuf)
            GLES20.glEnableVertexAttribArray(texHandle)
            GLES20.glVertexAttribPointer(texHandle, 2, GLES20.GL_FLOAT, false, 0, texBuf)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glDisableVertexAttribArray(posHandle)
            GLES20.glDisableVertexAttribArray(texHandle)

            check(EGLExt.eglPresentationTimeANDROID(display,eglSurface,ptsNs)){"EGL presentation timestamp rejected"}
            check(EGL14.eglSwapBuffers(display,eglSurface)){"Encoder surface swap failed"}
        }

        fun release() {
            if (textureId != 0) GLES20.glDeleteTextures(1, intArrayOf(textureId), 0)
            if (program != 0) GLES20.glDeleteProgram(program)
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, eglSurface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                EGL14.eglTerminate(display)
            }
        }

        private fun compileShader(type: Int, source: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            val status=IntArray(1);GLES20.glGetShaderiv(shader,GLES20.GL_COMPILE_STATUS,status,0)
            if(status[0]==0){val log=GLES20.glGetShaderInfoLog(shader);GLES20.glDeleteShader(shader);error("Export shader: $log")}
            return shader
        }
    }
}
