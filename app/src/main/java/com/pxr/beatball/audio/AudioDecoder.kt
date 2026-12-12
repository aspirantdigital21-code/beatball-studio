package com.pxr.beatball.audio

import android.content.Context
import android.media.*
import android.net.Uri
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.nio.ByteOrder

object AudioDecoder {
    data class Pcm(val samples: FloatArray, val sampleRate: Int)
    suspend fun decode(context: Context, uri: Uri, maxSeconds: Int = BeatDetector.MAX_ANALYSIS_SECONDS): Pcm {
        require(maxSeconds in 1..185)
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: error("No audio track")
            val format = extractor.getTrackFormat(track)
            extractor.selectTrack(track)
            val decoder = MediaCodec.createDecoderByType(requireNotNull(format.getString(MediaFormat.KEY_MIME)))
            codec = decoder; decoder.configure(format, null, null, 0); decoder.start()
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var encoding = AudioFormat.ENCODING_PCM_16BIT
            var samples = FloatArray(rate * maxSeconds)
            var size = 0; var inputDone = false; var outputDone = false
            val info = MediaCodec.BufferInfo()
            while (!outputDone && size < samples.size) {
                currentCoroutineContext().ensureActive()
                if (!inputDone) {
                    val index = decoder.dequeueInputBuffer(10_000)
                    if (index >= 0) {
                        val buffer = requireNotNull(decoder.getInputBuffer(index)); buffer.clear()
                        val bytes = extractor.readSampleData(buffer, 0)
                        if (bytes < 0 || extractor.sampleTime >= maxSeconds * 1_000_000L) {
                            decoder.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputDone = true
                        } else {
                            decoder.queueInputBuffer(index, 0, bytes, extractor.sampleTime, 0); extractor.advance()
                        }
                    }
                }
                when (val index = decoder.dequeueOutputBuffer(info, 10_000)) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val output = decoder.outputFormat
                        val newRate = output.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        if (newRate != rate) { check(size == 0); rate = newRate; samples = FloatArray(rate * maxSeconds) }
                        channels = output.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        encoding = if (output.containsKey(MediaFormat.KEY_PCM_ENCODING)) output.getInteger(MediaFormat.KEY_PCM_ENCODING) else AudioFormat.ENCODING_PCM_16BIT
                        require(encoding == AudioFormat.ENCODING_PCM_16BIT || encoding == AudioFormat.ENCODING_PCM_FLOAT)
                    }
                    else -> if (index >= 0) {
                        val buffer = requireNotNull(decoder.getOutputBuffer(index)).order(ByteOrder.nativeOrder())
                        buffer.position(info.offset); buffer.limit(info.offset + info.size)
                        val bytesPerSample = if (encoding == AudioFormat.ENCODING_PCM_FLOAT) 4 else 2
                        while (buffer.remaining() >= channels * bytesPerSample && size < samples.size) {
                            var sum = 0f
                            repeat(channels) { sum += (if (bytesPerSample == 4) buffer.float else buffer.short / 32768f) / channels }
                            samples[size++] = sum
                        }
                        outputDone = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                        decoder.releaseOutputBuffer(index, false)
                    }
                }
            }
            return Pcm(samples.copyOf(size), rate)
        } finally { codec?.release(); extractor.release() }
    }
}
