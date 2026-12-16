package com.pxr.beatball.audio

import android.content.Context
import android.media.*
import android.net.Uri
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.nio.ByteOrder

object AudioDecoder {
    data class Pcm(val samples: FloatArray, val sampleRate: Int)
    suspend fun decode(context: Context, uri: Uri, maxSeconds: Int = AudioDurationPolicy.PIANO_SECONDS, startSeconds:Double?=null, portionSeconds:Double=maxSeconds.toDouble(), stereo:Boolean=false, requireComplete:Boolean=false): Pcm {
        require(maxSeconds in 1..AudioDurationPolicy.MEDIA_SECONDS)
        require(startSeconds==null || (startSeconds.isFinite() && startSeconds>=0 && portionSeconds.isFinite() && portionSeconds in .5..AudioDurationPolicy.PIANO_SECONDS.toDouble()))
        val startUs=((startSeconds?:0.0)*1_000_000).toLong()
        var endUs=if(startSeconds!=null)startUs+(portionSeconds*1_000_000).toLong() else maxSeconds*1_000_000L
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: error("No audio track")
            val format = extractor.getTrackFormat(track)
            extractor.selectTrack(track)
            if(requireComplete && startSeconds==null && format.containsKey(MediaFormat.KEY_DURATION)) {
                val durationUs=format.getLong(MediaFormat.KEY_DURATION)
                if(durationUs>0) require(durationUs<=maxSeconds*1_000_000L) { "Audio exceeds the supported $maxSeconds-second limit" }
            }
            if(startSeconds==null) endUs += extractor.sampleTime.coerceAtLeast(0L)
            var originUs:Long?=if(startSeconds!=null) startUs else null
            if(startSeconds!=null)extractor.seekTo(startUs,MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val decoder = MediaCodec.createDecoderByType(requireNotNull(format.getString(MediaFormat.KEY_MIME)))
            codec = decoder; decoder.configure(format, null, null, 0); decoder.start()
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var encoding = AudioFormat.ENCODING_PCM_16BIT
            var samples = FloatArray((if(startSeconds==null)rate*maxSeconds else kotlin.math.ceil(rate*portionSeconds).toInt())*(if(stereo)2 else 1))
            val outputChannels=if(stereo)2 else 1
            var size = 0; var inputDone = false; var outputDone = false
            val info = MediaCodec.BufferInfo()
            while (!outputDone && size < samples.size/outputChannels) {
                currentCoroutineContext().ensureActive()
                if (!inputDone) {
                    val index = decoder.dequeueInputBuffer(10_000)
                    if (index >= 0) {
                        val buffer = requireNotNull(decoder.getInputBuffer(index)); buffer.clear()
                        val bytes = extractor.readSampleData(buffer, 0)
                        if (bytes < 0 || extractor.sampleTime >= endUs) {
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
                        if (newRate != rate) { check(size == 0); rate = newRate; samples = FloatArray((if(startSeconds==null)rate*maxSeconds else kotlin.math.ceil(rate*portionSeconds).toInt())*(if(stereo)2 else 1)) }
                        channels = output.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        encoding = if (output.containsKey(MediaFormat.KEY_PCM_ENCODING)) output.getInteger(MediaFormat.KEY_PCM_ENCODING) else AudioFormat.ENCODING_PCM_16BIT
                        require(encoding == AudioFormat.ENCODING_PCM_16BIT || encoding == AudioFormat.ENCODING_PCM_FLOAT)
                    }
                    else -> if (index >= 0) {
                        val buffer = requireNotNull(decoder.getOutputBuffer(index)).order(ByteOrder.nativeOrder())
                        buffer.position(info.offset); buffer.limit(info.offset + info.size)
                        val bytesPerSample = if (encoding == AudioFormat.ENCODING_PCM_FLOAT) 4 else 2
                        if(info.size>0 && originUs==null) originUs=info.presentationTimeUs
                        var frameIndex=AudioTiming.frameIndex(info.presentationTimeUs,originUs?:info.presentationTimeUs,rate)
                        // Ignore rounding jitter of one frame, but preserve genuine PTS gaps.
                        if(size>0 && kotlin.math.abs(frameIndex.toLong()-size)<=1L) frameIndex=size
                        while (buffer.remaining() >= channels * bytesPerSample && frameIndex < samples.size/outputChannels) {
                            var sum=0f;var l=0f;var r=0f
                            repeat(channels){ch->
                                val x=if(bytesPerSample==4)buffer.float else buffer.short/32768f
                                sum+=x/channels
                                if(ch==0)l=x
                                if(ch==1)r=x
                            }
                            if(frameIndex>=0 && frameIndex>=size){
                                if(stereo){
                                    samples[frameIndex*2]=if(channels<=2)l else sum
                                    samples[frameIndex*2+1]=when(channels){1->l;2->r;else->sum}
                                }else samples[frameIndex]=sum
                                size=maxOf(size,frameIndex+1)
                            }
                            frameIndex++
                        }
                        outputDone = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                        decoder.releaseOutputBuffer(index, false)
                    }
                }
            }
            if(requireComplete && startSeconds==null && size>=samples.size/outputChannels && extractor.sampleTime>=0 && extractor.sampleTime>=endUs) {
                error("Audio reaches the $maxSeconds-second limit; select a shorter source")
            }
            require(startSeconds==null || size>0){"Selected portion contains no decodable audio"}
            return Pcm(samples.copyOf(size*outputChannels), rate)
        } finally { codec?.release(); extractor.release() }
    }
}
