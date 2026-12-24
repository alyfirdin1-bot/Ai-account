package com.example.ai

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import android.view.Surface
import com.example.data.Monitor2DCharacterMood
import com.example.data.Monitor2DDiagramType
import com.example.data.Monitor2DExplainerProject
import com.example.data.Monitor2DScene
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private const val TAG = "LiveScreen2DRenderer"
private const val AUDIO_SAMPLE_RATE = 24_000
private const val AUDIO_BIT_RATE = 96_000
private const val VIDEO_FPS = 12

/**
 * Native Android 2D Vector Canvas + H.264 Video & AAC Audio Muxer for Live Screen Monitor Explainers.
 *
 * Syncs each 2D scene's exact duration to its synthesized ElevenLabs/TTS voice audio track,
 * renders animated vector graphics + Bengali subtitles, and muxes both video & audio into MP4.
 */
object LiveScreen2DRenderer {

    private data class SceneTiming(
        val scene: Monitor2DScene,
        val durationMs: Long,
        val frameCount: Int,
        val audioFile: File?
    )

    suspend fun exportExplainerMp4(
        context: Context,
        project: Monitor2DExplainerProject,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.Default) {
        val scenes = project.scenes
        if (scenes.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("রেন্ডার করার মতো কোনো 2D সিন নেই।"))
        }

        val outDir = File(context.filesDir, "video_studio_exports").apply { mkdirs() }
        val videoTmp = File(outDir, "monitor2d_${project.id}.video.tmp.mp4")
        val audioTmp = File(outDir, "monitor2d_${project.id}.audio.tmp.mp4")
        val muxTmp = File(outDir, "monitor2d_${project.id}.mux.tmp.mp4")
        val finalFile = File(outDir, "monitor2d_${project.id}.mp4")

        listOf(videoTmp, audioTmp, muxTmp).forEach { if (it.exists()) it.delete() }

        try {
            val timings = scenes.map { sc ->
                val audioFile = sc.audioPath.takeIf { it.isNotBlank() }?.let { File(it) }
                    ?.takeIf { it.exists() && it.length() > 128L }
                val durMs = resolveSceneDurationMs(sc, audioFile)
                val frames = ((durMs / 1000.0) * VIDEO_FPS).roundToInt().coerceIn(22, 360)
                val exactMs = (frames * 1000L) / VIDEO_FPS
                SceneTiming(
                    scene = sc,
                    durationMs = exactMs,
                    frameCount = frames,
                    audioFile = audioFile
                )
            }

            // 1. Render H.264 Video Track synced to scene durations (0%..72%)
            renderVideoTrack(
                project = project,
                timings = timings,
                outFile = videoTmp,
                onProgress = { p -> onProgress(p * 0.72f) }
            )

            // 2. If any scene has synthesized voice audio, decode/stitch PCM -> AAC -> Mux (72%..98%)
            val hasAnyAudio = timings.any { it.audioFile != null }
            val muxSucceeded = if (hasAnyAudio) {
                runCatching {
                    onProgress(0.76f)
                    val aacOk = encodeStitchedAudioTrack(timings, audioTmp) { ap ->
                        onProgress(0.76f + ap * 0.16f)
                    }
                    if (aacOk && audioTmp.exists() && audioTmp.length() > 256L) {
                        muxVideoAndAudio(videoTmp, audioTmp, muxTmp)
                        true
                    } else {
                        false
                    }
                }.getOrElse { err ->
                    Log.w(TAG, "Audio mux fallback to silent 2D video: ${err.message}", err)
                    false
                }
            } else {
                false
            }

            val chosenSource = if (muxSucceeded && muxTmp.exists() && muxTmp.length() > 512L) {
                muxTmp
            } else {
                videoTmp
            }

            if (finalFile.exists()) finalFile.delete()
            if (!chosenSource.renameTo(finalFile)) {
                chosenSource.copyTo(finalFile, overwrite = true)
            }
            onProgress(1f)
            Result.success(finalFile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Monitor 2D MP4 export failed", e)
            Result.failure(Exception("2D MP4 তৈরি করা যায়নি: ${e.localizedMessage ?: "এনকোডার ত্রুটি"}"))
        } finally {
            listOf(videoTmp, audioTmp, muxTmp).forEach { runCatching { if (it.exists()) it.delete() } }
        }
    }

    private fun resolveSceneDurationMs(scene: Monitor2DScene, audioFile: File?): Long {
        if (scene.audioDurationMs > 400L) return scene.audioDurationMs.coerceIn(1_800L, 28_000L)
        if (audioFile != null) {
            val mmr = MediaMetadataRetriever()
            val probed = try {
                mmr.setDataSource(audioFile.absolutePath)
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } catch (_: Exception) {
                0L
            } finally {
                runCatching { mmr.release() }
            }
            if (probed > 400L) return probed.coerceIn(1_800L, 28_000L)
        }
        return (scene.narrationBn.trim().length * 78L).coerceIn(2_600L, 14_000L)
    }

    private fun renderVideoTrack(
        project: Monitor2DExplainerProject,
        timings: List<SceneTiming>,
        outFile: File,
        onProgress: (Float) -> Unit
    ) {
        val width = 960
        val height = 540
        val bitRate = 2_000_000

        var codec: MediaCodec? = null
        var inputSurface: Surface? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
                setInteger(MediaFormat.KEY_FRAME_RATE, VIDEO_FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = codec.createInputSurface()
            codec.start()

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            val bufferInfo = MediaCodec.BufferInfo()
            var encodedFrameIdx = 0L

            fun drainEncoder(encoder: MediaCodec, mp4Muxer: MediaMuxer, endOfStream: Boolean) {
                if (endOfStream) encoder.signalEndOfInputStream()
                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) break
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (muxerStarted) error("Encoder output format changed twice")
                            trackIndex = mp4Muxer.addTrack(encoder.outputFormat)
                            mp4Muxer.start()
                            muxerStarted = true
                        }
                        outIdx >= 0 -> {
                            val encoded = encoder.getOutputBuffer(outIdx)
                            if (encoded != null && bufferInfo.size > 0 &&
                                (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && muxerStarted
                            ) {
                                encoded.position(bufferInfo.offset)
                                encoded.limit(bufferInfo.offset + bufferInfo.size)
                                // Deterministic monotonic PTS so video duration stays 100% locked to voice length
                                bufferInfo.presentationTimeUs = (encodedFrameIdx * 1_000_000L) / VIDEO_FPS
                                encodedFrameIdx++
                                mp4Muxer.writeSampleData(trackIndex, encoded, bufferInfo)
                            }
                            encoder.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            val totalFrames = timings.sumOf { it.frameCount }.coerceAtLeast(1)
            var frameCounter = 0

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 24f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val narrationPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F1F5F9")
                textSize = 21f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            val nodeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#06101F")
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            val sourceBadge = when {
                project.sourceUrl.isNotBlank() -> "🌐 ওয়েব + 2D"
                project.screenSummarySnippet.isNotBlank() -> "📱 স্ক্রিন + 2D"
                else -> "🌐 লাইভ সার্চ + 2D"
            }

            for (timing in timings) {
                val scene = timing.scene
                val framesPerScene = timing.frameCount
                for (f in 0 until framesPerScene) {
                    val t = f.toFloat() / max(1, framesPerScene - 1).toFloat()
                    val globalT = (frameCounter.toFloat() / max(1, totalFrames - 1).toFloat()).coerceIn(0f, 1f)
                    val animLoopT = ((f % 32) / 31f)

                    val canvas = inputSurface.lockCanvas(null)
                    try {
                        drawMonitor2DSceneFrame(
                            canvas = canvas,
                            width = width.toFloat(),
                            height = height.toFloat(),
                            scene = scene,
                            totalScenes = timings.size,
                            progressT = t,
                            loopT = animLoopT,
                            globalT = globalT,
                            sourceBadge = sourceBadge,
                            titlePaint = titlePaint,
                            narrationPaint = narrationPaint,
                            nodeTextPaint = nodeTextPaint,
                            badgeTextPaint = badgeTextPaint
                        )
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }

                    drainEncoder(codec, muxer, endOfStream = false)
                    frameCounter++
                    if (frameCounter % 4 == 0 || frameCounter == totalFrames) {
                        onProgress(frameCounter.toFloat() / totalFrames.toFloat())
                    }
                }
            }

            drainEncoder(codec, muxer, endOfStream = true)
        } finally {
            runCatching { inputSurface?.release() }
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { if (muxerStarted) muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    private fun encodeStitchedAudioTrack(
        timings: List<SceneTiming>,
        outFile: File,
        onProgress: (Float) -> Unit
    ): Boolean {
        val totalSamples = timings.sumOf { ((it.durationMs * AUDIO_SAMPLE_RATE) / 1000L).toInt() }
        if (totalSamples <= 0) return false

        val pcmBuffer = ShortArray(totalSamples)
        var writeOffset = 0
        timings.forEachIndexed { idx, timing ->
            val targetSamples = ((timing.durationMs * AUDIO_SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1)
            val file = timing.audioFile
            if (file != null) {
                val decoded = decodeAudioFileToMonoPcm(file, AUDIO_SAMPLE_RATE)
                val copyLen = minOf(decoded.size, targetSamples)
                for (i in 0 until copyLen) {
                    if (writeOffset + i < pcmBuffer.size) {
                        pcmBuffer[writeOffset + i] = decoded[i]
                    }
                }
            }
            writeOffset += targetSamples
            onProgress((idx + 1).toFloat() / timings.size.toFloat() * 0.5f)
        }

        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            val aacFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, AUDIO_SAMPLE_RATE, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BIT_RATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            codec.configure(aacFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var audioTrackIndex = -1
            val bufferInfo = MediaCodec.BufferInfo()

            var sampleCursor = 0
            var inputDone = false
            var outputDone = false
            val maxChunkShorts = 1024

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (sampleCursor >= pcmBuffer.size || inBuf == null) {
                            codec.queueInputBuffer(
                                inIdx,
                                0,
                                0,
                                (sampleCursor * 1_000_000L) / AUDIO_SAMPLE_RATE,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            inBuf.clear()
                            val chunkSamples = minOf(maxChunkShorts, pcmBuffer.size - sampleCursor, inBuf.capacity() / 2)
                            inBuf.order(ByteOrder.LITTLE_ENDIAN)
                            val shortView = inBuf.asShortBuffer()
                            shortView.put(pcmBuffer, sampleCursor, chunkSamples)
                            val ptsUs = (sampleCursor * 1_000_000L) / AUDIO_SAMPLE_RATE
                            codec.queueInputBuffer(inIdx, 0, chunkSamples * 2, ptsUs, 0)
                            sampleCursor += chunkSamples
                            onProgress(0.5f + (sampleCursor.toFloat() / pcmBuffer.size.toFloat()) * 0.5f)
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            audioTrackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    outIdx >= 0 -> {
                        val encoded = codec.getOutputBuffer(outIdx)
                        if (encoded != null && bufferInfo.size > 0 &&
                            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && muxerStarted
                        ) {
                            encoded.position(bufferInfo.offset)
                            encoded.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(audioTrackIndex, encoded, bufferInfo)
                        }
                        val eos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        codec.releaseOutputBuffer(outIdx, false)
                        if (eos) outputDone = true
                    }
                }
            }
            return muxerStarted
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { if (muxerStarted) muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    private fun decodeAudioFileToMonoPcm(file: File, targetRate: Int): ShortArray {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        try {
            extractor.setDataSource(file.absolutePath)
            var trackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    trackFormat = fmt
                    break
                }
            }
            if (trackIndex < 0 || trackFormat == null) return ShortArray(0)

            extractor.selectTrack(trackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME) ?: return ShortArray(0)
            var srcRate = trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var srcChannels = trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

            decoder = MediaCodec.createDecoderByType(mime)
            decoder.configure(trackFormat, null, null, 0)
            decoder.start()

            val bufferInfo = MediaCodec.BufferInfo()
            val rawMonoBytes = ByteArrayOutputStream()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(8_000L)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)
                        val sampleSize = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                        if (sampleSize < 0) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(bufferInfo, 8_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = decoder.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            srcChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = decoder.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val chunk = ByteArray(bufferInfo.size)
                            outBuf.get(chunk)
                            val shortBuf = ByteBuffer.wrap(chunk).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val totalShorts = shortBuf.remaining()
                            val frames = totalShorts / srcChannels
                            val monoOut = ByteBuffer.allocate(frames * 2).order(ByteOrder.LITTLE_ENDIAN)
                            for (f in 0 until frames) {
                                var sum = 0
                                for (c in 0 until srcChannels) {
                                    sum += shortBuf.get().toInt()
                                }
                                monoOut.putShort((sum / srcChannels).toShort())
                            }
                            rawMonoBytes.write(monoOut.array())
                        }
                        val eos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        decoder.releaseOutputBuffer(outIdx, false)
                        if (eos) outputDone = true
                    }
                }
            }

            val bytes = rawMonoBytes.toByteArray()
            if (bytes.size < 2) return ShortArray(0)
            val srcShortCount = bytes.size / 2
            val srcSb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val srcSamples = ShortArray(srcShortCount)
            srcSb.get(srcSamples)

            if (srcRate == targetRate || srcRate <= 0) return srcSamples
            val outLen = ((srcSamples.size.toLong() * targetRate) / srcRate.toLong()).toInt().coerceAtLeast(1)
            val ratio = srcSamples.size.toDouble() / outLen.toDouble()
            return ShortArray(outLen) { idx ->
                val pos = idx * ratio
                val i0 = pos.toInt().coerceIn(0, srcSamples.lastIndex)
                val i1 = (i0 + 1).coerceAtMost(srcSamples.lastIndex)
                val frac = pos - i0
                ((srcSamples[i0] * (1.0 - frac)) + (srcSamples[i1] * frac)).roundToInt().toShort()
            }
        } catch (e: Exception) {
            Log.w(TAG, "decodeAudioFileToMonoPcm failed for ${file.name}: ${e.message}")
            return ShortArray(0)
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun muxVideoAndAudio(videoFile: File, audioFile: File, outFile: File) {
        val vExtractor = MediaExtractor()
        val aExtractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        try {
            vExtractor.setDataSource(videoFile.absolutePath)
            aExtractor.setDataSource(audioFile.absolutePath)

            var vSrcTrack = -1
            var vFormat: MediaFormat? = null
            for (i in 0 until vExtractor.trackCount) {
                val fmt = vExtractor.getTrackFormat(i)
                if (fmt.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("video/")) {
                    vSrcTrack = i
                    vFormat = fmt
                    break
                }
            }

            var aSrcTrack = -1
            var aFormat: MediaFormat? = null
            for (i in 0 until aExtractor.trackCount) {
                val fmt = aExtractor.getTrackFormat(i)
                if (fmt.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/")) {
                    aSrcTrack = i
                    aFormat = fmt
                    break
                }
            }

            if (vSrcTrack < 0 || vFormat == null || aSrcTrack < 0 || aFormat == null) {
                error("Missing video or audio track during mux")
            }

            vExtractor.selectTrack(vSrcTrack)
            aExtractor.selectTrack(aSrcTrack)

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val vOutTrack = muxer.addTrack(vFormat)
            val aOutTrack = muxer.addTrack(aFormat)
            muxer.start()
            muxerStarted = true

            val buf = ByteBuffer.allocate(512 * 1024)
            val info = MediaCodec.BufferInfo()

            while (true) {
                buf.clear()
                val size = vExtractor.readSampleData(buf, 0)
                if (size < 0) break
                info.offset = 0
                info.size = size
                info.presentationTimeUs = vExtractor.sampleTime
                info.flags = if ((vExtractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                muxer.writeSampleData(vOutTrack, buf, info)
                vExtractor.advance()
            }

            while (true) {
                buf.clear()
                val size = aExtractor.readSampleData(buf, 0)
                if (size < 0) break
                info.offset = 0
                info.size = size
                info.presentationTimeUs = aExtractor.sampleTime
                info.flags = if ((aExtractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                muxer.writeSampleData(aOutTrack, buf, info)
                aExtractor.advance()
            }
        } finally {
            runCatching { if (muxerStarted) muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { vExtractor.release() }
            runCatching { aExtractor.release() }
        }
    }

    private fun drawMonitor2DSceneFrame(
        canvas: Canvas,
        width: Float,
        height: Float,
        scene: Monitor2DScene,
        totalScenes: Int,
        progressT: Float,
        loopT: Float,
        globalT: Float,
        sourceBadge: String,
        titlePaint: TextPaint,
        narrationPaint: TextPaint,
        nodeTextPaint: TextPaint,
        badgeTextPaint: Paint
    ) {
        val accent = scene.accentHex.toInt()
        val accentR = Color.red(accent)
        val accentG = Color.green(accent)
        val accentB = Color.blue(accent)

        // 1. Cyber Dark Background + Grid
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width, height,
                intArrayOf(
                    Color.parseColor("#050B18"),
                    Color.parseColor("#0C1930"),
                    Color.rgb((accentR * 0.20f).roundToInt(), (accentG * 0.20f).roundToInt(), (accentB * 0.30f).roundToInt())
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width, height, bgPaint)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(26, accentR, accentG, accentB)
            strokeWidth = 1.5f
        }
        val stepPx = 48f
        var gx = 0f
        while (gx < width) {
            canvas.drawLine(gx, 0f, gx, height, gridPaint)
            gx += stepPx
        }
        var gy = 0f
        while (gy < height) {
            canvas.drawLine(0f, gy, width, gy, gridPaint)
            gy += stepPx
        }

        val pad = 28f

        // 2. Top Badge + Source Chip
        val headerLabel = "ধাপ ${scene.stepNumber}/$totalScenes  •  ${scene.titleBn}"
        val headerW = badgeTextPaint.measureText(headerLabel).coerceAtMost(width * 0.65f) + 32f
        val badgeRect = RectF(pad, 20f, pad + headerW, 56f)
        canvas.drawRoundRect(badgeRect, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
        canvas.drawText(headerLabel.take(36), pad + 16f, 44f, badgeTextPaint)

        val voiceBadge = if (scene.voiceSourceLabel.isNotBlank()) "🎙️ ${scene.voiceSourceLabel}" else sourceBadge
        val rightText = "$voiceBadge  •  ${scene.diagramType.labelBn}"
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 16f
        }
        val rw = rightPaint.measureText(rightText)
        canvas.drawText(rightText, width - pad - rw, 44f, rightPaint)

        // 3. Left 2D Presenter Character (Vector Animated + Voice Lip-Sync)
        draw2DPresenterCharacter(
            canvas = canvas,
            centerX = 135f,
            centerY = 215f,
            accent = accent,
            mood = scene.characterMood,
            t = loopT
        )

        // 4. Right 2D Flowchart / Timeline / Concept Nodes + Animated Glowing Arrows
        draw2DDiagramNodes(
            canvas = canvas,
            boardRect = RectF(260f, 76f, width - pad, 345f),
            nodes = scene.nodeLabels.ifEmpty { listOf(scene.titleBn, "বিশ্লেষণ", "ফলাফল") },
            diagramType = scene.diagramType,
            accent = accent,
            progressT = progressT,
            loopT = loopT,
            nodeTextPaint = nodeTextPaint
        )

        // 5. Bottom Subtitle Card with Bengali Narration
        val cardRect = RectF(pad, 360f, width - pad, height - 24f)
        canvas.drawRoundRect(
            cardRect,
            20f,
            20f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 8, 15, 30) }
        )
        canvas.drawRoundRect(
            cardRect,
            20f,
            20f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = Color.argb(145, accentR, accentG, accentB)
            }
        )

        val textW = (cardRect.width() - 32f).toInt().coerceAtLeast(120)
        val fadeIn = (progressT * 6f).coerceIn(0.4f, 1f)
        narrationPaint.alpha = (fadeIn * 255).roundToInt()
        val narrLayout = StaticLayout.Builder
            .obtain(scene.narrationBn, 0, scene.narrationBn.length, narrationPaint, textW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.12f)
            .setMaxLines(4)
            .build()
        canvas.save()
        canvas.translate(cardRect.left + 16f, cardRect.top + 14f)
        narrLayout.draw(canvas)
        canvas.restore()

        // Watermark cue bottom-right
        titlePaint.alpha = 180
        val cueTxt = "▶ ${scene.visualCueBn.ifBlank { scene.characterMood.labelBn }}".take(36)
        val cuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cw = cuePaint.measureText(cueTxt)
        canvas.drawText(cueTxt, cardRect.right - 16f - cw, cardRect.bottom - 12f, cuePaint)

        // 6. Global Progress Bar
        val barY = height - 10f
        canvas.drawRoundRect(
            RectF(pad, barY - 5f, width - pad, barY),
            3f,
            3f,
            Paint().apply { color = Color.argb(80, 255, 255, 255) }
        )
        canvas.drawRoundRect(
            RectF(pad, barY - 5f, pad + (width - pad * 2f) * globalT, barY),
            3f,
            3f,
            Paint().apply { color = accent }
        )
    }

    private fun draw2DPresenterCharacter(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        accent: Int,
        mood: Monitor2DCharacterMood,
        t: Float
    ) {
        val bobY = (sin(t * 2.0 * PI) * 6.0).toFloat()
        val cy = centerY + bobY
        val accentR = Color.red(accent)
        val accentG = Color.green(accent)
        val accentB = Color.blue(accent)

        canvas.drawCircle(
            centerX,
            cy,
            88f + abs(sin(t * 6.0 * PI)).toFloat() * 6f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(46, accentR, accentG, accentB)
            }
        )
        canvas.drawCircle(
            centerX,
            cy,
            68f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = Color.argb(135, accentR, accentG, accentB)
            }
        )

        val torsoRect = RectF(centerX - 38f, cy + 28f, centerX + 38f, cy + 102f)
        canvas.drawRoundRect(
            torsoRect,
            26f,
            26f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B") }
        )
        canvas.drawRoundRect(
            torsoRect,
            26f,
            26f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = accent
            }
        )

        val armWave = (sin(t * 4.0 * PI) * 10.0).toFloat()
        val handX = when (mood) {
            Monitor2DCharacterMood.POINTING, Monitor2DCharacterMood.EXPLAIN -> centerX + 74f
            Monitor2DCharacterMood.CELEBRATE, Monitor2DCharacterMood.EXCITED -> centerX + 62f
            Monitor2DCharacterMood.THINKING -> centerX + 26f
        }
        val handY = when (mood) {
            Monitor2DCharacterMood.CELEBRATE, Monitor2DCharacterMood.EXCITED -> cy - 16f + armWave
            Monitor2DCharacterMood.THINKING -> cy + 18f
            else -> cy + 24f + armWave * 0.6f
        }
        val armPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            strokeWidth = 10f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(centerX + 32f, cy + 46f, handX, handY, armPaint)
        canvas.drawCircle(handX, handY, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FDE68A") })

        val earPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawRoundRect(RectF(centerX - 30f, cy - 82f, centerX - 14f, cy - 36f), 8f, 8f, earPaint)
        canvas.drawRoundRect(RectF(centerX + 14f, cy - 82f, centerX + 30f, cy - 36f), 8f, 8f, earPaint)

        canvas.drawCircle(
            centerX,
            cy - 12f,
            40f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFE4C4") }
        )
        val hairPath = Path().apply {
            addArc(RectF(centerX - 41f, cy - 54f, centerX + 41f, cy + 12f), 185f, 170f)
        }
        canvas.drawPath(
            hairPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
        )

        val blinking = t in 0.44f..0.52f
        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            strokeWidth = 4f
            strokeCap = Paint.Cap.ROUND
        }
        if (blinking) {
            canvas.drawLine(centerX - 20f, cy - 12f, centerX - 8f, cy - 12f, eyePaint)
            canvas.drawLine(centerX + 8f, cy - 12f, centerX + 20f, cy - 12f, eyePaint)
        } else {
            canvas.drawCircle(centerX - 14f, cy - 12f, 5.5f, eyePaint)
            canvas.drawCircle(centerX + 14f, cy - 12f, 5.5f, eyePaint)
            val sparkle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawCircle(centerX - 15.5f, cy - 14f, 2f, sparkle)
            canvas.drawCircle(centerX + 12.5f, cy - 14f, 2f, sparkle)
        }

        val mouthOpen = 3.5f + abs(sin(t * 8.0 * PI)).toFloat() * 8.5f
        canvas.drawOval(
            RectF(centerX - 9f, cy + 4f, centerX + 9f, cy + 4f + mouthOpen),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FB7185") }
        )
    }

    private fun draw2DDiagramNodes(
        canvas: Canvas,
        boardRect: RectF,
        nodes: List<String>,
        diagramType: Monitor2DDiagramType,
        accent: Int,
        progressT: Float,
        loopT: Float,
        nodeTextPaint: TextPaint
    ) {
        canvas.drawRoundRect(
            boardRect,
            22f,
            22f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(145, 15, 23, 42) }
        )
        canvas.drawRoundRect(
            boardRect,
            22f,
            22f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = Color.argb(110, Color.red(accent), Color.green(accent), Color.blue(accent))
            }
        )

        val count = nodes.size.coerceIn(1, 4)
        val activeIndex = ((progressT * count).toInt()).coerceIn(0, count - 1)
        val rects = mutableListOf<RectF>()

        val innerPadX = 24f
        val innerPadY = 26f
        val availW = boardRect.width() - innerPadX * 2f
        val availH = boardRect.height() - innerPadY * 2f

        if (diagramType == Monitor2DDiagramType.CAUSE_EFFECT && count >= 2) {
            val boxW = (availW - 54f) / 2f
            val boxH = 88f
            for (i in 0 until count) {
                val isLeft = i < (count + 1) / 2
                val colX = if (isLeft) boardRect.left + innerPadX else boardRect.left + innerPadX + boxW + 54f
                val rowIdx = if (isLeft) i else i - (count + 1) / 2
                val rowY = boardRect.top + innerPadY + rowIdx * (boxH + 22f)
                rects.add(RectF(colX, rowY, colX + boxW, rowY + boxH))
            }
        } else if (count <= 3) {
            val gap = 30f
            val boxW = (availW - gap * (count - 1)) / count
            val boxH = 112f
            val baseY = boardRect.centerY() - boxH / 2f
            for (i in 0 until count) {
                val left = boardRect.left + innerPadX + i * (boxW + gap)
                val offset = if (diagramType == Monitor2DDiagramType.PROCESS_FLOW && i % 2 == 1) 18f else 0f
                rects.add(RectF(left, baseY + offset - 8f, left + boxW, baseY + offset - 8f + boxH))
            }
        } else {
            val gapX = 40f
            val gapY = 34f
            val boxW = (availW - gapX) / 2f
            val boxH = (availH - gapY) / 2f
            for (i in 0 until count) {
                val col = if (i == 0 || i == 3) 0 else 1
                val row = i / 2
                val left = boardRect.left + innerPadX + col * (boxW + gapX)
                val top = boardRect.top + innerPadY + row * (boxH + gapY)
                rects.add(RectF(left, top, left + boxW, top + boxH))
            }
        }

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            strokeWidth = 3.5f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(12f, 8f), -loopT * 48f)
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

        for (i in 0 until rects.size - 1) {
            val a = rects[i]
            val b = rects[i + 1]
            val startX = a.centerX()
            val startY = a.centerY()
            val endX = b.centerX()
            val endY = b.centerY()
            canvas.drawLine(startX, startY, endX, endY, linePaint)

            val localPulse = ((loopT * 2f) % 1f)
            val px = startX + (endX - startX) * localPulse
            val py = startY + (endY - startY) * localPulse
            canvas.drawCircle(px, py, 6f, dotPaint)
        }

        rects.forEachIndexed { idx, r ->
            val isActive = idx == activeIndex
            val scale = if (isActive) 1.04f else 1.0f
            val cx = r.centerX()
            val cy = r.centerY()
            val hw = r.width() * scale / 2f
            val hh = r.height() * scale / 2f
            val scaledRect = RectF(cx - hw, cy - hh, cx + hw, cy + hh)

            canvas.drawRoundRect(
                scaledRect,
                16f,
                16f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isActive) Color.argb(235, 19, 41, 68) else Color.argb(225, 12, 24, 46)
                }
            )
            canvas.drawRoundRect(
                scaledRect,
                16f,
                16f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = if (isActive) 3.5f else 1.8f
                    color = if (isActive) accent else Color.argb(140, 148, 163, 184)
                }
            )

            val numCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isActive) accent else Color.parseColor("#334155")
            }
            canvas.drawCircle(scaledRect.left + 20f, scaledRect.top + 20f, 12f, numCirclePaint)
            val numTxtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isActive) Color.parseColor("#06101F") else Color.WHITE
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("${idx + 1}", scaledRect.left + 20f, scaledRect.top + 25f, numTxtPaint)

            val label = nodes[idx]
            val innerW = (scaledRect.width() - 24f).toInt().coerceAtLeast(60)
            val layout = StaticLayout.Builder
                .obtain(label, 0, label.length, nodeTextPaint, innerW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(2)
                .build()
            canvas.save()
            canvas.translate(scaledRect.left + 12f, scaledRect.top + 36f)
            layout.draw(canvas)
            canvas.restore()
        }
    }
}
