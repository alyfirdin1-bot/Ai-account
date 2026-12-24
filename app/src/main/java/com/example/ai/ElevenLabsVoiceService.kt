package com.example.ai

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.os.Build
import android.util.Log
import com.example.data.AppStateBus
import com.example.data.VideoStudioCharacterVoice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.resume

private const val TAG = "ElevenLabsVoice"
private const val ELEVENLABS_BASE_URL = "https://api.elevenlabs.io/v1"
const val DEFAULT_ELEVENLABS_MODEL = "eleven_multilingual_v2"
const val FLASH_ELEVENLABS_MODEL = "eleven_flash_v2_5"

data class ElevenLabsModelOption(
    val id: String,
    val labelBn: String,
    val noteBn: String
)

val ELEVENLABS_MODEL_OPTIONS = listOf(
    ElevenLabsModelOption(
        id = DEFAULT_ELEVENLABS_MODEL,
        labelBn = "Multilingual v2",
        noteBn = "সর্বোচ্চ বাংলা মান"
    ),
    ElevenLabsModelOption(
        id = FLASH_ELEVENLABS_MODEL,
        labelBn = "Flash v2.5",
        noteBn = "দ্রুত ও কম ক্রেডিট"
    )
)

data class ElevenLabsQuota(
    val usedCharacters: Int,
    val limitCharacters: Int,
    val tier: String = ""
) {
    val remainingCharacters: Int get() = (limitCharacters - usedCharacters).coerceAtLeast(0)
    val usageFraction: Float get() = if (limitCharacters > 0) (usedCharacters.toFloat() / limitCharacters).coerceIn(0f, 1f) else 0f
}

data class ElevenLabsVoice(
    val voiceId: String,
    val name: String,
    val category: String = "",
    val descriptorLabel: String = "",
    val previewUrl: String = ""
)

/**
 * Direct REST client for ElevenLabs Text-to-Speech (plain HTTP with user-supplied `xi-api-key`).
 * Caches generated MP3 clips locally in `cacheDir/elevenlabs` so replaying lines never wastes credits.
 * Never embeds or logs raw API keys.
 */
class ElevenLabsVoiceService(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val cacheDir = File(context.cacheDir, "elevenlabs").apply { mkdirs() }

    private val playerLock = Any()

    @Volatile
    private var mediaPlayer: MediaPlayer? = null

    @Volatile
    private var sequenceJob: Job? = null

    private var activeFocusRequest: AudioFocusRequest? = null

    suspend fun fetchVoices(rawApiKey: String): Result<List<ElevenLabsVoice>> = withContext(Dispatchers.IO) {
        val apiKey = rawApiKey.trim()
        if (apiKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("ElevenLabs API কী খালি রাখা যাবে না।"))
        }

        var conn: HttpURLConnection? = null
        try {
            conn = (URL("$ELEVENLABS_BASE_URL/voices").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("xi-api-key", apiKey)
                setRequestProperty("Accept", "application/json")
            }

            val code = conn.responseCode
            val body = readBody(conn, isError = code !in 200..299)
            if (code !in 200..299) {
                return@withContext Result.failure(Exception(parseFriendlyError(code, body)))
            }

            val root = JSONObject(body)
            val voicesArr = root.optJSONArray("voices")
                ?: return@withContext Result.failure(Exception("ভয়েস তালিকা পাওয়া যায়নি।"))

            val list = buildList {
                for (i in 0 until voicesArr.length()) {
                    val v = voicesArr.optJSONObject(i) ?: continue
                    val id = v.optString("voice_id", "").trim()
                    val name = v.optString("name", "").trim()
                    if (id.isEmpty() || name.isEmpty()) continue
                    val category = v.optString("category", "")
                    val labelsObj = v.optJSONObject("labels")
                    val gender = labelsObj?.optString("gender", "")?.takeIf { it.isNotBlank() }
                    val accent = labelsObj?.optString("accent", "")?.takeIf { it.isNotBlank() }
                    val useCase = labelsObj?.optString("use_case", "")?.takeIf { it.isNotBlank() }
                    val desc = listOfNotNull(gender, accent, useCase).take(2).joinToString(" • ")
                    add(
                        ElevenLabsVoice(
                            voiceId = id,
                            name = name,
                            category = category,
                            descriptorLabel = desc,
                            previewUrl = v.optString("preview_url", "")
                        )
                    )
                }
            }
            if (list.isEmpty()) {
                Result.failure(Exception("এই অ্যাকাউন্টে কোনো ভয়েস পাওয়া যায়নি।"))
            } else {
                Result.success(list)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "fetchVoices failed: ${e.javaClass.simpleName}")
            Result.failure(Exception("ElevenLabs সার্ভারে সংযোগ করা যায়নি। ইন্টারনেট চেক করুন।"))
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun synthesizeToFile(
        rawApiKey: String,
        voiceId: String,
        text: String,
        modelId: String = DEFAULT_ELEVENLABS_MODEL
    ): Result<File> = withContext(Dispatchers.IO) {
        val apiKey = rawApiKey.trim()
        val cleanText = text.trim()
        if (apiKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("ElevenLabs API কী সেট করা নেই।"))
        }
        if (voiceId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("কোনো ভয়েস নির্বাচন করা হয়নি।"))
        }
        if (cleanText.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("ভয়েসওভারের লেখা খালি।"))
        }

        val cappedText = cleanText.take(1_800)
        val cacheKey = sha256("$voiceId|$modelId|$cappedText").take(24)
        val cachedFile = File(cacheDir, "tts_$cacheKey.mp3")
        if (cachedFile.exists() && cachedFile.length() > 512L) {
            return@withContext Result.success(cachedFile)
        }

        var conn: HttpURLConnection? = null
        try {
            val payload = JSONObject().apply {
                put("text", cappedText)
                put("model_id", modelId.ifBlank { DEFAULT_ELEVENLABS_MODEL })
                put(
                    "voice_settings",
                    JSONObject().apply {
                        put("stability", 0.45)
                        put("similarity_boost", 0.78)
                        put("style", 0.25)
                        put("use_speaker_boost", true)
                    }
                )
            }.toString()

            conn = (URL("$ELEVENLABS_BASE_URL/text-to-speech/$voiceId").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 35_000
                setRequestProperty("xi-api-key", apiKey)
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "audio/mpeg")
            }

            conn.outputStream.use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
                out.flush()
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = readBody(conn, isError = true)
                return@withContext Result.failure(Exception(parseFriendlyError(code, errBody)))
            }

            val tmpFile = File(cacheDir, "tts_$cacheKey.tmp")
            conn.inputStream.use { input ->
                tmpFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (tmpFile.length() < 256L) {
                tmpFile.delete()
                return@withContext Result.failure(Exception("অডিও ফাইল তৈরি হয়নি। আবার চেষ্টা করুন।"))
            }
            if (!tmpFile.renameTo(cachedFile)) {
                tmpFile.copyTo(cachedFile, overwrite = true)
                tmpFile.delete()
            }
            trimCacheIfNeeded()
            Result.success(cachedFile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "synthesizeToFile failed: ${e.javaClass.simpleName}")
            Result.failure(Exception("ElevenLabs অডিও তৈরি ব্যর্থ হয়েছে। ইন্টারনেট বা ক্রেডিট চেক করুন।"))
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun synthesizeAndPlay(
        apiKey: String,
        voiceId: String,
        text: String,
        modelId: String = DEFAULT_ELEVENLABS_MODEL
    ): Result<File> {
        val fileResult = synthesizeToFile(apiKey, voiceId, text, modelId)
        val file = fileResult.getOrElse { return Result.failure(it) }
        playFileSuspending(file)
        return Result.success(file)
    }

    suspend fun playAudioFileSuspending(file: File) {
        if (file.exists() && file.length() > 128L) {
            playFileSuspending(file)
        }
    }

    fun probeAudioDurationMs(file: File, fallbackText: String = ""): Long {
        val estimated = (fallbackText.trim().length * 78L).coerceIn(2_400L, 14_000L)
        if (!file.exists() || file.length() < 128L) return estimated
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(file.absolutePath)
            val durStr = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val dur = durStr?.toLongOrNull() ?: 0L
            if (dur > 300L) dur else estimated
        } catch (_: Exception) {
            estimated
        } finally {
            runCatching { mmr.release() }
        }
    }

    fun playAllSequential(
        scope: CoroutineScope,
        apiKey: String,
        lines: List<VideoStudioCharacterVoice>,
        voiceIdPicker: (Int, VideoStudioCharacterVoice) -> String,
        modelId: String = DEFAULT_ELEVENLABS_MODEL,
        onLineStart: (Int, VideoStudioCharacterVoice) -> Unit,
        onFallbackLine: (VideoStudioCharacterVoice, String) -> Unit,
        onCompleted: () -> Unit
    ) {
        stop()
        sequenceJob = scope.launch {
            try {
                for ((idx, line) in lines.withIndex()) {
                    onLineStart(idx, line)
                    val chosenVoiceId = voiceIdPicker(idx, line)
                    val res = synthesizeAndPlay(
                        apiKey = apiKey,
                        voiceId = chosenVoiceId,
                        text = line.dialogueText,
                        modelId = modelId
                    )
                    res.onFailure { err ->
                        onFallbackLine(line, err.localizedMessage ?: "ElevenLabs ত্রুটি")
                    }
                }
            } finally {
                onCompleted()
            }
        }
    }

    suspend fun fetchSubscriptionQuota(rawApiKey: String): Result<ElevenLabsQuota> = withContext(Dispatchers.IO) {
        val apiKey = rawApiKey.trim()
        if (apiKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("API কী খালি।"))
        }
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("$ELEVENLABS_BASE_URL/user/subscription").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("xi-api-key", apiKey)
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val body = readBody(conn, isError = code !in 200..299)
            if (code !in 200..299) {
                return@withContext Result.failure(Exception(parseFriendlyError(code, body)))
            }
            val root = JSONObject(body)
            val used = root.optInt("character_count", 0).coerceAtLeast(0)
            val limit = root.optInt("character_limit", 0).coerceAtLeast(0)
            val tier = root.optString("tier", "")
            Result.success(ElevenLabsQuota(used, limit, tier))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "fetchSubscriptionQuota failed: ${e.javaClass.simpleName}")
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun generateSoundEffectAndPlay(
        rawApiKey: String,
        prompt: String,
        durationSeconds: Float = 3.0f
    ): Result<File> = withContext(Dispatchers.IO) {
        val apiKey = rawApiKey.trim()
        val cleanPrompt = prompt.trim()
        if (apiKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("আগে ElevenLabs API কী সংযুক্ত করুন।"))
        }
        if (cleanPrompt.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("সাউন্ড ইফেক্টের বর্ণনা লিখুন।"))
        }

        val cappedDur = durationSeconds.coerceIn(1.0f, 10.0f)
        val cacheKey = sha256("sfx|$cappedDur|${cleanPrompt.take(240)}").take(24)
        val cachedFile = File(cacheDir, "sfx_$cacheKey.mp3")
        if (cachedFile.exists() && cachedFile.length() > 512L) {
            playFileSuspending(cachedFile)
            return@withContext Result.success(cachedFile)
        }

        var conn: HttpURLConnection? = null
        try {
            val payload = JSONObject().apply {
                put("text", cleanPrompt.take(300))
                put("duration_seconds", cappedDur.toDouble())
                put("prompt_influence", 0.4)
            }.toString()

            conn = (URL("$ELEVENLABS_BASE_URL/sound-generation").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 40_000
                setRequestProperty("xi-api-key", apiKey)
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "audio/mpeg")
            }
            conn.outputStream.use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
                out.flush()
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = readBody(conn, isError = true)
                return@withContext Result.failure(Exception(parseFriendlyError(code, errBody)))
            }

            val tmpFile = File(cacheDir, "sfx_$cacheKey.tmp")
            conn.inputStream.use { input ->
                tmpFile.outputStream().use { output -> input.copyTo(output) }
            }
            if (tmpFile.length() < 256L) {
                tmpFile.delete()
                return@withContext Result.failure(Exception("সাউন্ড ইফেক্ট তৈরি হয়নি। আবার চেষ্টা করুন।"))
            }
            if (!tmpFile.renameTo(cachedFile)) {
                tmpFile.copyTo(cachedFile, overwrite = true)
                tmpFile.delete()
            }
            trimCacheIfNeeded()
            playFileSuspending(cachedFile)
            Result.success(cachedFile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "generateSoundEffectAndPlay failed: ${e.javaClass.simpleName}")
            Result.failure(Exception("সাউন্ড ইফেক্ট তৈরি ব্যর্থ হয়েছে। ইন্টারনেট বা ক্রেডিট চেক করুন।"))
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Clones a real voice on ElevenLabs using Instant Voice Cloning (`POST /v1/voices/add`).
     * Supports `.m4a`, `.mp3`, `.wav`, `.ogg`, `.webm` samples recorded from mic or picked via SAF.
     */
    suspend fun cloneVoiceFromAudio(
        rawApiKey: String,
        voiceName: String,
        audioFile: File,
        description: String = "Priya Live Screen Monitor Cloned Voice"
    ): Result<ElevenLabsVoice> = withContext(Dispatchers.IO) {
        val apiKey = rawApiKey.trim()
        val cleanName = voiceName.trim().take(48)
        if (apiKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("আগে ElevenLabs API কী সংযুক্ত করুন।"))
        }
        if (cleanName.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("নতুন ক্লোন ভয়েসের একটি নাম লিখুন।"))
        }
        if (!audioFile.exists() || audioFile.length() < 1024L) {
            return@withContext Result.failure(IllegalArgumentException("অডিও স্যাম্পল খালি বা খুবই ছোট (অন্তত ৫ সেকেন্ডের স্পষ্ট কণ্ঠ দিন)।"))
        }
        if (audioFile.length() > 10L * 1024L * 1024L) {
            return@withContext Result.failure(IllegalArgumentException("অডিও ফাইল ১০ MB-এর বেশি হতে পারবে না।"))
        }

        val boundary = "----PriyaVoiceClone${System.currentTimeMillis()}"
        val lineEnd = "\r\n"
        val mime = when (audioFile.extension.lowercase()) {
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "ogg" -> "audio/ogg"
            "webm" -> "audio/webm"
            else -> "audio/mp4"
        }

        var conn: HttpURLConnection? = null
        try {
            conn = (URL("$ELEVENLABS_BASE_URL/voices/add").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 20_000
                readTimeout = 45_000
                setRequestProperty("xi-api-key", apiKey)
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }

            conn.outputStream.use { rawOut ->
                fun writeTextPart(fieldName: String, value: String) {
                    val part = buildString {
                        append("--").append(boundary).append(lineEnd)
                        append("Content-Disposition: form-data; name=\"").append(fieldName).append("\"").append(lineEnd)
                        append("Content-Type: text/plain; charset=UTF-8").append(lineEnd).append(lineEnd)
                        append(value).append(lineEnd)
                    }
                    rawOut.write(part.toByteArray(Charsets.UTF_8))
                }

                writeTextPart("name", cleanName)
                writeTextPart("description", description.take(240))
                writeTextPart("remove_background_noise", "true")

                val fileHeader = buildString {
                    append("--").append(boundary).append(lineEnd)
                    append("Content-Disposition: form-data; name=\"files\"; filename=\"")
                    append(audioFile.name.replace("\"", "_"))
                    append("\"").append(lineEnd)
                    append("Content-Type: ").append(mime).append(lineEnd).append(lineEnd)
                }
                rawOut.write(fileHeader.toByteArray(Charsets.UTF_8))
                audioFile.inputStream().use { input ->
                    input.copyTo(rawOut, bufferSize = 8192)
                }
                rawOut.write(lineEnd.toByteArray(Charsets.UTF_8))
                rawOut.write("--$boundary--$lineEnd".toByteArray(Charsets.UTF_8))
                rawOut.flush()
            }

            val code = conn.responseCode
            val body = readBody(conn, isError = code !in 200..299)
            if (code !in 200..299) {
                val lower = body.lowercase()
                if ("can_not_use_instant_voice_cloning" in lower || "voice_cloning" in lower || "subscription" in lower) {
                    return@withContext Result.failure(
                        Exception("আপনার বর্তমান ElevenLabs অ্যাকাউন্ট প্ল্যানে Instant Voice Cloning চালু নেই (Starter বা প্রো প্ল্যান লাগে)। তবে আপনার অ্যাকাউন্টের সব রেডি ভয়েস দিয়ে অটো ভয়েস তৈরি কাজ করবে।")
                    )
                }
                return@withContext Result.failure(Exception(parseFriendlyError(code, body)))
            }

            val root = JSONObject(body)
            val newVoiceId = root.optString("voice_id", "").trim()
            if (newVoiceId.isEmpty()) {
                return@withContext Result.failure(Exception("ভয়েস ক্লোন হয়েছে কিন্তু Voice ID পাওয়া যায়নি। রিফ্রেশ করে দেখুন।"))
            }
            Result.success(
                ElevenLabsVoice(
                    voiceId = newVoiceId,
                    name = cleanName,
                    category = "cloned",
                    descriptorLabel = "ক্লোন করা কণ্ঠ"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "cloneVoiceFromAudio failed: ${e.javaClass.simpleName}", e)
            Result.failure(Exception("ভয়েস ক্লোন ব্যর্থ হয়েছে: ${e.localizedMessage ?: "নেটওয়ার্ক ত্রুটি"}"))
        } finally {
            conn?.disconnect()
        }
    }

    fun stop() {
        sequenceJob?.cancel()
        sequenceJob = null
        releasePlayer()
        AppStateBus.setTtsSpeaking(false)
        abandonAudioFocus()
    }

    private suspend fun playFileSuspending(file: File) = suspendCancellableCoroutine { cont ->
        releasePlayer()
        val player = MediaPlayer()
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            player.setDataSource(file.absolutePath)
            player.setOnPreparedListener { mp ->
                requestDuckAudioFocus()
                AppStateBus.setTtsSpeaking(true)
                mp.start()
            }
            player.setOnCompletionListener {
                releasePlayer()
                AppStateBus.setTtsSpeaking(false)
                abandonAudioFocus()
                if (cont.isActive) cont.resume(Unit)
            }
            player.setOnErrorListener { _, _, _ ->
                releasePlayer()
                AppStateBus.setTtsSpeaking(false)
                abandonAudioFocus()
                if (cont.isActive) cont.resume(Unit)
                true
            }
            synchronized(playerLock) {
                mediaPlayer = player
            }
            player.prepareAsync()
            cont.invokeOnCancellation {
                releasePlayer()
                AppStateBus.setTtsSpeaking(false)
                abandonAudioFocus()
            }
        } catch (e: Exception) {
            Log.w(TAG, "MediaPlayer failed: ${e.javaClass.simpleName}")
            releasePlayer()
            AppStateBus.setTtsSpeaking(false)
            abandonAudioFocus()
            if (cont.isActive) cont.resume(Unit)
        }
    }

    private fun releasePlayer() {
        synchronized(playerLock) {
            val mp = mediaPlayer
            mediaPlayer = null
            if (mp != null) {
                runCatching {
                    if (mp.isPlaying) mp.stop()
                }
                runCatching { mp.reset() }
                runCatching { mp.release() }
            }
        }
    }

    private fun trimCacheIfNeeded() {
        runCatching {
            val files = cacheDir.listFiles { f -> f.isFile && f.extension == "mp3" } ?: return
            if (files.size <= 35) return
            files.sortedBy { it.lastModified() }
                .take(files.size - 25)
                .forEach { it.delete() }
        }
    }

    private fun readBody(conn: HttpURLConnection, isError: Boolean): String {
        val stream = if (isError) conn.errorStream else conn.inputStream
        if (stream == null) return ""
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    private fun parseFriendlyError(httpCode: Int, rawBody: String): String {
        val serverMsg = runCatching {
            val root = JSONObject(rawBody)
            val detail = root.opt("detail")
            when (detail) {
                is JSONObject -> detail.optString("message", "")
                is String -> detail
                else -> ""
            }
        }.getOrDefault("")

        return when (httpCode) {
            401 -> "API কী সঠিক নয় অথবা বাতিল (Revoked) করা হয়েছে। ElevenLabs থেকে নতুন কী দিন।"
            403 -> "এই API কী-তে Voices/TTS অনুমতি চালু নেই। কী-এর পারমিশন চেক করুন।"
            429 -> "ElevenLabs ফ্রি ক্রেডিট বা রেট লিমিট শেষ হয়েছে। built-in ভয়েস চালু থাকবে।"
            402 -> "ElevenLabs ক্রেডিট শেষ হয়েছে। built-in ভয়েস ব্যবহার করা হচ্ছে।"
            else -> if (serverMsg.isNotBlank()) "ElevenLabs ত্রুটি ($httpCode): $serverMsg" else "ElevenLabs সার্ভার ত্রুটি (HTTP $httpCode)।"
        }
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun requestDuckAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .build()
                activeFocusRequest = req
                audioManager.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun abandonAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                activeFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                activeFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(null)
            }
        } catch (_: Exception) {
        }
    }
}
