package com.pxr.beatball.export

import android.content.ContentValues
import android.content.Context
import android.media.*
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import com.pxr.beatball.audio.AudioDecoder
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.render.OverlayConfig
import com.pxr.beatball.render.Renderer
import com.pxr.beatball.render.SceneFilter
import com.pxr.beatball.render.ShotMode
import com.pxr.beatball.theme.BackgroundId
import com.pxr.beatball.theme.Theme
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ceil
import kotlin.math.min

object VideoExporter {
    data class Request(
        val timeline: Timeline,
        val theme: Theme,
        val backgroundOverride: BackgroundId?,
        val shot: ShotMode,
        val filter: SceneFilter,
        val zoom: Float,
        val trailLength: Int,
        val offset: Double,
        val overlayConfig: OverlayConfig,
        val audioUri: Uri?,
        val durationSec: Double,
        val width: Int = 1080,
        val height: Int = 1920,
        val fps: Int = 60,
        val bitRate: Int = 10_000_000
    )

    private data class AudioPacket(val offset: Int, val size: Int, val ptsUs: Long, val flags: Int)
    private data class PreparedAudio(val format: MediaFormat, val bytes: ByteArray, val packets: List<AudioPacket>)
    private data class MuxerHandle(val uri: Uri, val muxer: MediaMuxer, val pfd: ParcelFileDescriptor?)

    suspend fun export(
        context: Context,
        req: Request,
        onProgress: (Float) -> Unit
    ): Uri {
        val totalFrames = ceil(req.durationSec * req.fps).toInt().coerceAtLeast(1)
        val fileName = "BeatBall_${System.currentTimeMillis()}.mp4"

        val preparedAudio: PreparedAudio? = if (req.audioUri != null) {
            runCatching { prepareAudio(context, req.audioUri, req.durationSec) }.getOrNull()
        } else null

        val handle = createMuxer(context, fileName)
        val muxer = handle.muxer
        val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, req.width, req.height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, req.bitRate)
            setInteger(MediaFormat.KEY_FRAME_RATE, req.fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        encoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val surface = encoder.createInputSurface()
        encoder.start()

        val renderer = Renderer().apply {
            setTheme(req.theme)
            setBackground(req.backgroundOverride)
            setShot(req.shot)
            setFilter(req.filter)
            smoothPlayback = false
            setTimeline(req.timeline)
            zoom = req.zoom
            trailLength = req.trailLength
            overlayConfig = req.overlayConfig
            totalDuration = req.durationSec
            resize(req.width, req.height)
        }

        var videoTrack = -1
        var audioTrack = -1
        var muxerStarted = false
        val bufferInfo = MediaCodec.BufferInfo()
        var videoPtsIndex = 0L
        val frameDurationUs = 1_000_000L / req.fps

        fun drainVideo(eos: Boolean) {
            if (eos) encoder.signalEndOfInputStream()
            while (true) {
                val idx = encoder.dequeueOutputBuffer(bufferInfo, if (eos) 10_000 else 0)
                when {
                    idx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!eos) return
                    idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        videoTrack = muxer.addTrack(encoder.outputFormat)
                        if (preparedAudio != null) {
                            audioTrack = muxer.addTrack(preparedAudio.format)
                        }
                        muxer.start()
                        muxerStarted = true
                    }
                    idx >= 0 -> {
                        val encoded = encoder.getOutputBuffer(idx)
                        if (encoded != null && bufferInfo.size > 0 &&
                            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && muxerStarted
                        ) {
                            encoded.position(bufferInfo.offset)
                            encoded.limit(bufferInfo.offset + bufferInfo.size)
                            val outInfo = MediaCodec.BufferInfo().apply {
                                offset = bufferInfo.offset
                                size = bufferInfo.size
                                presentationTimeUs = videoPtsIndex * frameDurationUs
                                flags = bufferInfo.flags
                            }
                            videoPtsIndex++
                            muxer.writeSampleData(videoTrack, encoded, outInfo)
                        }
                        encoder.releaseOutputBuffer(idx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return
                    }
                }
            }
        }

        try {
            for (frame in 0 until totalFrames) {
                currentCoroutineContext().ensureActive()
                val t = frame.toDouble() / req.fps + req.offset
                val canvas = if (Build.VERSION.SDK_INT >= 23) surface.lockHardwareCanvas() else surface.lockCanvas(null)
                try {
                    renderer.draw(canvas, req.width, req.height, t, started = true)
                } finally {
                    surface.unlockCanvasAndPost(canvas)
                }
                drainVideo(eos = false)
                if (frame % 6 == 0 || frame == totalFrames - 1) {
                    onProgress((frame + 1f) / totalFrames * if (preparedAudio != null) 0.94f else 1f)
                }
            }
            drainVideo(eos = true)

            if (muxerStarted && preparedAudio != null && audioTrack >= 0) {
                val buf = ByteBuffer.wrap(preparedAudio.bytes)
                val info = MediaCodec.BufferInfo()
                for (pkt in preparedAudio.packets) {
                    buf.position(pkt.offset)
                    buf.limit(pkt.offset + pkt.size)
                    info.set(pkt.offset, pkt.size, pkt.ptsUs, pkt.flags)
                    muxer.writeSampleData(audioTrack, buf, info)
                }
                onProgress(1f)
            }
        } finally {
            runCatching { encoder.stop() }
            encoder.release()
            surface.release()
            if (muxerStarted) runCatching { muxer.stop() }
            muxer.release()
            runCatching { handle.pfd?.close() }
        }
        return handle.uri
    }

    private suspend fun prepareAudio(context: Context, uri: Uri, durationSec: Double): PreparedAudio? {
        val maxUs = (durationSec * 1_000_000.0).toLong()
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            for (t in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(t)
                if (fmt.getString(MediaFormat.KEY_MIME) == MediaFormat.MIMETYPE_AUDIO_AAC) {
                    extractor.selectTrack(t)
                    val out = ByteArrayOutputStream()
                    val packets = ArrayList<AudioPacket>()
                    val buf = ByteBuffer.allocate(256 * 1024)
                    val tmp = ByteArray(256 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val size = extractor.readSampleData(buf, 0)
                        val pts = extractor.sampleTime
                        if (size < 0 || pts > maxUs) break
                        buf.position(0)
                        buf.get(tmp, 0, size)
                        val off = out.size()
                        out.write(tmp, 0, size)
                        packets.add(AudioPacket(off, size, pts, extractor.sampleFlags))
                        extractor.advance()
                    }
                    return PreparedAudio(fmt, out.toByteArray(), packets)
                }
            }
        } finally {
            extractor.release()
        }

        val pcm = AudioDecoder.decode(context, uri)
        val maxSamples = min(pcm.samples.size, (durationSec * pcm.sampleRate).toInt())
        if (maxSamples <= 0) return null

        val aacFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, pcm.sampleRate, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024)
        }
        val aac = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        aac.configure(aacFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        aac.start()

        val out = ByteArrayOutputStream()
        val packets = ArrayList<AudioPacket>()
        var outFormat: MediaFormat? = null
        val info = MediaCodec.BufferInfo()
        var samplePos = 0
        var inputDone = false
        var outputDone = false

        try {
            while (!outputDone) {
                currentCoroutineContext().ensureActive()
                if (!inputDone) {
                    val inIdx = aac.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = requireNotNull(aac.getInputBuffer(inIdx)).order(ByteOrder.nativeOrder())
                        inBuf.clear()
                        val count = min(inBuf.capacity() / 2, maxSamples - samplePos)
                        if (count <= 0) {
                            aac.queueInputBuffer(inIdx, 0, 0, (samplePos * 1_000_000L) / pcm.sampleRate, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val pts = (samplePos * 1_000_000L) / pcm.sampleRate
                            for (i in 0 until count) {
                                val s = (pcm.samples[samplePos + i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                                inBuf.putShort(s)
                            }
                            samplePos += count
                            aac.queueInputBuffer(inIdx, 0, count * 2, pts, 0)
                        }
                    }
                }
                val outIdx = aac.dequeueOutputBuffer(info, 10_000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> outFormat = aac.outputFormat
                    outIdx >= 0 -> {
                        val enc = aac.getOutputBuffer(outIdx)
                        if (enc != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            enc.position(info.offset)
                            enc.limit(info.offset + info.size)
                            val chunk = ByteArray(info.size)
                            enc.get(chunk)
                            val off = out.size()
                            out.write(chunk)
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

    private fun createMuxer(context: Context, fileName: String): MuxerHandle {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/BeatBall")
            }
            val uri = requireNotNull(context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values))
            val pfd = requireNotNull(context.contentResolver.openFileDescriptor(uri, "rw"))
            MuxerHandle(uri, MediaMuxer(pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4), pfd)
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "BeatBall").apply { mkdirs() }
            val file = File(dir, fileName)
            MuxerHandle(Uri.fromFile(file), MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4), null)
        }
    }
}
