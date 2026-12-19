package com.example.ai

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import android.view.Surface
import androidx.core.content.FileProvider
import com.example.data.VideoCrewRole
import com.example.data.VideoPlatform
import com.example.data.VideoStudioCharacterVoice
import com.example.data.VideoStudioProject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "VideoSceneRenderer"

data class VideoPreviewScene(
    val index: Int,
    val titleBn: String,
    val speakerName: String,
    val narrationText: String,
    val motionLabelBn: String,
    val accentHex: Long,
    val durationMs: Long,
    val imagePath: String = ""
)

object VideoStudioSceneRenderer {

    private val sceneAccents = listOf(
        0xFF2DD4BFL,
        0xFF38BDF8L,
        0xFFFBBF24L,
        0xFFFB7185L,
        0xFF34D399L,
        0xFFA78BFAL
    )

    private val motionStyles = listOf(
        "জুম-ইন • সিনেমাটিক",
        "প্যান ডান • ডাইনামিক",
        "স্লো পুল-ব্যাক • ফোকাস",
        "জুম-ইন • হুক কাট",
        "প্যান বাম • স্মুথ"
    )

    /**
     * Converts the project's AI crew outputs (Hook, Storyboard, Dialogue, Script, Captions)
     * into ordered playable video scenes so users can immediately watch and hear what was created.
     */
    fun buildScenes(
        project: VideoStudioProject,
        characterVoices: List<VideoStudioCharacterVoice>
    ): List<VideoPreviewScene> {
        val thumb = project.thumbnailPath.takeIf { it.isNotBlank() && File(it).exists() }.orEmpty()
        val scenes = mutableListOf<VideoPreviewScene>()

        // 1. Opening Hook scene (from Hook Specialist if available)
        val hookText = project.deliverableFor(VideoCrewRole.HOOK_SPECIALIST).outputText
            .lineSequence()
            .map { it.trim().removePrefix("-").removePrefix("*").replace("**", "").trim() }
            .firstOrNull { it.length >= 16 && !it.startsWith("#") }
            .orEmpty()
        if (hookText.isNotBlank()) {
            scenes.add(
                VideoPreviewScene(
                    index = 0,
                    titleBn = "ওপেনিং হুক",
                    speakerName = "নাদিয়া • হুক",
                    narrationText = hookText.take(180),
                    motionLabelBn = "জুম-ইন • হাই রিটেনশন",
                    accentHex = 0xFFFB7185L,
                    durationMs = estimateDurationMs(hookText),
                    imagePath = thumb
                )
            )
        }

        // 2. Character Dialogue / Voiceover scenes (from Multi-Voice Actor)
        if (characterVoices.isNotEmpty()) {
            characterVoices.take(8).forEachIndexed { idx, line ->
                scenes.add(
                    VideoPreviewScene(
                        index = scenes.size,
                        titleBn = "সংলাপ ${idx + 1}",
                        speakerName = line.characterName,
                        narrationText = line.dialogueText.take(200),
                        motionLabelBn = motionStyles[idx % motionStyles.size],
                        accentHex = sceneAccents[(idx + 1) % sceneAccents.size],
                        durationMs = estimateDurationMs(line.dialogueText),
                        imagePath = thumb
                    )
                )
            }
        } else {
            // 3. Fallback to Storyboard or Script segments if voice actor hasn't run yet
            val sourceText = project.deliverableFor(VideoCrewRole.STORYBOARD_ARTIST).outputText
                .ifBlank { project.deliverableFor(VideoCrewRole.SCRIPT_DIRECTOR).outputText }
                .ifBlank { project.deliverableFor(VideoCrewRole.CAPTION_WRITER).outputText }

            val paragraphs = sourceText.lineSequence()
                .map { it.trim().replace("**", "").removePrefix("-").removePrefix("*").trim() }
                .filter { it.length >= 18 && !it.startsWith("#") && !it.startsWith("IMAGE_PROMPT") }
                .take(6)
                .toList()

            paragraphs.forEachIndexed { idx, text ->
                scenes.add(
                    VideoPreviewScene(
                        index = scenes.size,
                        titleBn = "সিন ${idx + 1}",
                        speakerName = "তানভীর • স্ক্রিপ্ট",
                        narrationText = text.take(200),
                        motionLabelBn = motionStyles[idx % motionStyles.size],
                        accentHex = sceneAccents[idx % sceneAccents.size],
                        durationMs = estimateDurationMs(text),
                        imagePath = thumb
                    )
                )
            }
        }

        // 4. Always provide a polished starter preview so the player box is never blank
        if (scenes.isEmpty()) {
            scenes.add(
                VideoPreviewScene(
                    index = 0,
                    titleBn = "ইন্ট্রো",
                    speakerName = project.platform.labelBn,
                    narrationText = project.title,
                    motionLabelBn = "জুম-ইন • সিনেমাটিক",
                    accentHex = 0xFF2DD4BFL,
                    durationMs = 3_800L,
                    imagePath = thumb
                )
            )
            scenes.add(
                VideoPreviewScene(
                    index = 1,
                    titleBn = "মূল বিষয়",
                    speakerName = "প্রোডাকশন স্টুডিও",
                    narrationText = project.topic.ifBlank { "আপনার ভিডিওর স্ক্রিপ্ট তৈরি হচ্ছে..." },
                    motionLabelBn = "প্যান ডান • ডাইনামিক",
                    accentHex = 0xFF38BDF8L,
                    durationMs = 4_200L,
                    imagePath = thumb
                )
            )
            scenes.add(
                VideoPreviewScene(
                    index = 2,
                    titleBn = "সমাপ্তি • CTA",
                    speakerName = "জাহিদ • প্রডিউসার",
                    narrationText = "১৮ জন AI দিয়ে স্ক্রিপ্ট ও থাম্বনেইল বানিয়ে পূর্ণাঙ্গ MP4 এক্সপোর্ট করুন।",
                    motionLabelBn = "স্লো পুল-ব্যাক",
                    accentHex = 0xFFFBBF24L,
                    durationMs = 3_800L,
                    imagePath = thumb
                )
            )
        }

        // Re-index sequentially
        return scenes.mapIndexed { idx, s -> s.copy(index = idx) }
    }

    private fun estimateDurationMs(text: String): Long {
        val approx = text.length * 72L
        return approx.coerceIn(3_200L, 6_500L)
    }

    /**
     * Renders a real playable H.264 `.mp4` video file from the project's scenes using native
     * Android MediaCodec + MediaMuxer (no FFmpeg or external dependencies required).
     */
    suspend fun exportSlideshowMp4(
        context: Context,
        project: VideoStudioProject,
        scenes: List<VideoPreviewScene>,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.Default) {
        if (scenes.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("রেন্ডার করার মতো কোনো সিন পাওয়া যায়নি।"))
        }

        val isPortrait = project.platform == VideoPlatform.SHORTS_REELS ||
            project.platform == VideoPlatform.TIKTOK
        val width = if (isPortrait) 540 else 960
        val height = if (isPortrait) 960 else 540
        val fps = 12
        val bitRate = 1_800_000
        val framesPerScene = 28 // ~2.3s per scene keeps export crisp and snappy on mobile

        val outDir = File(context.filesDir, "video_studio_exports").apply { mkdirs() }
        val tmpFile = File(outDir, "video_${project.id}.tmp.mp4")
        val finalFile = File(outDir, "video_${project.id}.mp4")
        if (tmpFile.exists()) tmpFile.delete()

        val thumbBmp: Bitmap? = project.thumbnailPath
            .takeIf { it.isNotBlank() && File(it).exists() }
            ?.let { path -> runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }

        var codec: MediaCodec? = null
        var inputSurface: Surface? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = codec.createInputSurface()
            codec.start()

            muxer = MediaMuxer(tmpFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            val bufferInfo = MediaCodec.BufferInfo()

            fun drainEncoder(encoder: MediaCodec, mp4Muxer: MediaMuxer, endOfStream: Boolean) {
                if (endOfStream) {
                    encoder.signalEndOfInputStream()
                }
                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (muxerStarted) error("Encoder output format changed twice")
                            trackIndex = mp4Muxer.addTrack(encoder.outputFormat)
                            mp4Muxer.start()
                            muxerStarted = true
                        }
                        outIdx >= 0 -> {
                            val encoded = encoder.getOutputBuffer(outIdx)
                            if (encoded != null && bufferInfo.size > 0 && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && muxerStarted) {
                                encoded.position(bufferInfo.offset)
                                encoded.limit(bufferInfo.offset + bufferInfo.size)
                                mp4Muxer.writeSampleData(trackIndex, encoded, bufferInfo)
                            }
                            encoder.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            val totalFrames = scenes.size * framesPerScene
            var frameCounter = 0

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = if (isPortrait) 34f else 30f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F1F5F9")
                textSize = if (isPortrait) 29f else 26f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0B1120")
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#94A3B8")
                textSize = 20f
            }

            for ((sIdx, scene) in scenes.withIndex()) {
                val accentInt = scene.accentHex.toInt()
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, width.toFloat(), height.toFloat(),
                        intArrayOf(Color.parseColor("#07101E"), Color.parseColor("#111C35"), blendDark(accentInt)),
                        null, Shader.TileMode.CLAMP
                    )
                }

                for (f in 0 until framesPerScene) {
                    val t = f.toFloat() / max(1, framesPerScene - 1).toFloat()
                    val globalT = (frameCounter.toFloat() / max(1, totalFrames - 1).toFloat()).coerceIn(0f, 1f)

                    val canvas: Canvas = inputSurface.lockCanvas(null)
                    try {
                        // Background fill + gradient
                        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

                        // Ken Burns animated thumbnail image if present
                        if (thumbBmp != null && !thumbBmp.isRecycled) {
                            val zoom = 1.0f + (if (sIdx % 2 == 0) t * 0.09f else (1f - t) * 0.09f)
                            val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                                alpha = (210 + (t * 25).roundToInt()).coerceAtMost(240)
                            }
                            drawCenterCropZoomed(canvas, thumbBmp, width.toFloat(), height.toFloat(), zoom, bmpPaint)
                        }

                        // Cinematic dark scrim for crisp Bengali subtitle legibility
                        val scrim = Paint().apply {
                            shader = LinearGradient(
                                0f, 0f, 0f, height.toFloat(),
                                intArrayOf(
                                    Color.argb(145, 7, 16, 30),
                                    Color.argb(70, 7, 16, 30),
                                    Color.argb(230, 5, 11, 22)
                                ),
                                floatArrayOf(0f, 0.42f, 1f),
                                Shader.TileMode.CLAMP
                            )
                        }
                        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrim)

                        val pad = if (isPortrait) 36f else 48f

                        // Top header badge (Scene # + Title)
                        val badgeLabel = "${scene.index + 1}/${scenes.size}  •  ${scene.titleBn}"
                        val badgeW = pillTextPaint.measureText(badgeLabel) + 36f
                        val badgeRect = RectF(pad, pad, pad + badgeW, pad + 44f)
                        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentInt }
                        canvas.drawRoundRect(badgeRect, 22f, 22f, pillBg)
                        canvas.drawText(badgeLabel, pad + 18f, pad + 29f, pillTextPaint)

                        // Top right project platform
                        val platW = smallPaint.measureText(project.platform.labelBn)
                        canvas.drawText(project.platform.labelBn, width - pad - platW, pad + 29f, smallPaint)

                        // Bottom subtitle card
                        val cardTop = if (isPortrait) height * 0.56f else height * 0.50f
                        val cardRect = RectF(pad - 6f, cardTop, width - pad + 6f, height - pad - 24f)
                        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(190, 9, 17, 32) }
                        canvas.drawRoundRect(cardRect, 24f, 24f, cardBg)

                        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeWidth = 2.5f
                            color = Color.argb(140, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt))
                        }
                        canvas.drawRoundRect(cardRect, 24f, 24f, borderPaint)

                        // Speaker title line
                        val textWidth = (width - pad * 2 - 28f).toInt().coerceAtLeast(100)
                        val speakerLayout = StaticLayout.Builder
                            .obtain(scene.speakerName, 0, scene.speakerName.length, titlePaint, textWidth)
                            .setMaxLines(1)
                            .build()
                        canvas.save()
                        canvas.translate(pad + 14f, cardTop + 20f)
                        speakerLayout.draw(canvas)
                        canvas.restore()

                        // Fade-in narration subtitle text
                        val fadeIn = (t * 4.5f).coerceIn(0.25f, 1f)
                        bodyPaint.alpha = (fadeIn * 255).roundToInt()
                        val narrationLayout = StaticLayout.Builder
                            .obtain(scene.narrationText, 0, scene.narrationText.length, bodyPaint, textWidth)
                            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                            .setLineSpacing(6f, 1.12f)
                            .setMaxLines(if (isPortrait) 6 else 4)
                            .build()
                        canvas.save()
                        canvas.translate(pad + 14f, cardTop + 68f)
                        narrationLayout.draw(canvas)
                        canvas.restore()

                        // Global timeline progress bar along bottom edge
                        val barY = height - pad - 4f
                        val trackPaint = Paint().apply { color = Color.argb(90, 255, 255, 255) }
                        val fillPaint = Paint().apply { color = accentInt }
                        canvas.drawRoundRect(RectF(pad, barY - 6f, width - pad, barY), 4f, 4f, trackPaint)
                        val fillRight = pad + (width - pad * 2) * globalT
                        canvas.drawRoundRect(RectF(pad, barY - 6f, fillRight, barY), 4f, 4f, fillPaint)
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
            if (muxerStarted) {
                muxer.stop()
                muxerStarted = false
            }
            muxer.release()
            muxer = null
            codec.stop()
            codec.release()
            codec = null
            inputSurface.release()
            inputSurface = null

            if (finalFile.exists()) finalFile.delete()
            if (!tmpFile.renameTo(finalFile)) {
                tmpFile.copyTo(finalFile, overwrite = true)
                tmpFile.delete()
            }
            onProgress(1f)
            Result.success(finalFile)
        } catch (e: CancellationException) {
            tmpFile.delete()
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "MP4 export failed", e)
            tmpFile.delete()
            Result.failure(Exception("MP4 ভিডিও রেন্ডার করা যায়নি: ${e.localizedMessage ?: "এনকোডার ত্রুটি"}"))
        } finally {
            runCatching { inputSurface?.release() }
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { if (muxerStarted) muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { thumbBmp?.recycle() }
        }
    }

    suspend fun saveMp4ToGallery(context: Context, file: File, title: String): Result<Uri> =
        withContext(Dispatchers.IO) {
            if (!file.exists()) {
                return@withContext Result.failure(IllegalArgumentException("আগে MP4 ভিডিও তৈরি করুন।"))
            }
            try {
                val safeName = title.replace(Regex("[^a-zA-Z0-9\\u0980-\\u09FF_\\s-]"), "")
                    .trim().take(36).ifBlank { "PriyaVideo" }
                val fileName = "${safeName}_${System.currentTimeMillis()}.mp4"
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/PriyaVideoStudio")
                        put(MediaStore.Video.Media.IS_PENDING, 1)
                    }
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(Exception("গ্যালারিতে ফাইল তৈরি করা যায়নি।"))

                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(file).use { input -> input.copyTo(out) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                Result.success(uri)
            } catch (e: Exception) {
                Log.e(TAG, "saveMp4ToGallery failed", e)
                Result.failure(Exception("গ্যালারিতে সেভ করা যায়নি: ${e.localizedMessage}"))
            }
        }

    fun shareMp4(context: Context, file: File, title: String) {
        if (!file.exists()) return
        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "ভিডিও শেয়ার করুন").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.onFailure {
            Log.e(TAG, "shareMp4 failed", it)
        }
    }

    private fun drawCenterCropZoomed(
        canvas: Canvas,
        bmp: Bitmap,
        targetW: Float,
        targetH: Float,
        zoom: Float,
        paint: Paint
    ) {
        val bw = bmp.width.toFloat()
        val bh = bmp.height.toFloat()
        if (bw <= 0f || bh <= 0f) return
        val scale = max(targetW / bw, targetH / bh) * zoom
        val drawW = bw * scale
        val drawH = bh * scale
        val left = (targetW - drawW) / 2f
        val top = (targetH - drawH) / 2f
        canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), RectF(left, top, left + drawW, top + drawH), paint)
    }

    private fun blendDark(color: Int): Int {
        val r = (Color.red(color) * 0.28f).roundToInt()
        val g = (Color.green(color) * 0.28f).roundToInt()
        val b = (Color.blue(color) * 0.34f).roundToInt()
        return Color.rgb(r, g, b)
    }
}
