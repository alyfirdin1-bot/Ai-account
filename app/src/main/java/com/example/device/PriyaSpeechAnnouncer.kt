package com.example.device

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.AppStateBus
import com.example.data.LiveVoiceState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue

private const val TAG = "PriyaSpeech"

/**
 * Reliable queued Bengali/English Text-to-Speech announcer for incoming WhatsApp/Messenger messages
 * and automated reply confirmations. Safely buffers utterances before TTS initialization finishes
 * and ducks background media via AudioFocus while speaking.
 */
class PriyaSpeechAnnouncer(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val pendingQueue = ConcurrentLinkedQueue<Pair<String, Boolean>>()
    private val fileSynthCallbacks = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private val lock = Any()

    @Volatile
    private var tts: TextToSpeech? = null

    @Volatile
    private var isInitializing = false

    @Volatile
    private var isReady = false

    private var activeFocusRequest: AudioFocusRequest? = null

    fun warmup() {
        ensureInitialized()
    }

    fun speak(text: String, flushCurrent: Boolean = false) {
        val clean = text.trim()
        if (clean.isEmpty()) return

        // Avoid talking directly over an active Gemini Live audio response
        if (AppStateBus.liveState.value is LiveVoiceState.Speaking && !flushCurrent) {
            return
        }

        val estimatedDurationMs = (clean.length * 75L).coerceIn(1600L, 12_000L)
        AppStateBus.triggerPreviewSpeech(estimatedDurationMs)

        ensureInitialized()
        if (!isReady || tts == null) {
            if (flushCurrent) pendingQueue.clear()
            pendingQueue.offer(clean to flushCurrent)
            return
        }

        speakInternal(clean, flushCurrent)
    }

    fun speakWithVoiceStyle(
        text: String,
        pitch: Float = 1.05f,
        rate: Float = 1.02f,
        flushCurrent: Boolean = false
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return

        val estimatedDurationMs = (clean.length * 75L).coerceIn(1600L, 14_000L)
        AppStateBus.triggerPreviewSpeech(estimatedDurationMs)

        ensureInitialized()
        val engine = tts
        if (!isReady || engine == null) {
            if (flushCurrent) pendingQueue.clear()
            pendingQueue.offer(clean to flushCurrent)
            return
        }
        try {
            engine.setPitch(pitch.coerceIn(0.65f, 1.45f))
            engine.setSpeechRate(rate.coerceIn(0.75f, 1.35f))
        } catch (_: Exception) {
        }
        speakInternal(clean, flushCurrent)
    }

    fun stop() {
        pendingQueue.clear()
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        AppStateBus.setTtsSpeaking(false)
        abandonAudioFocus()
    }

    suspend fun synthesizeToFileSuspending(text: String, outFile: File): Boolean = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) return@withContext false
        ensureInitialized()
        var waitMs = 0
        while ((!isReady || tts == null) && waitMs < 4000) {
            delay(100)
            waitMs += 100
        }
        val engine = tts ?: return@withContext false
        outFile.parentFile?.mkdirs()
        if (outFile.exists()) outFile.delete()
        val uid = "priya_file_${UUID.randomUUID()}"
        val deferred = CompletableDeferred<Boolean>()
        fileSynthCallbacks[uid] = deferred
        try {
            val status = engine.synthesizeToFile(clean.take(1500), null, outFile, uid)
            if (status != TextToSpeech.SUCCESS) {
                fileSynthCallbacks.remove(uid)
                return@withContext false
            }
            val ok = withTimeoutOrNull(18_000L) { deferred.await() } ?: false
            ok && outFile.exists() && outFile.length() > 256L
        } catch (e: Exception) {
            Log.w(TAG, "synthesizeToFileSuspending failed: ${e.message}")
            false
        } finally {
            fileSynthCallbacks.remove(uid)
        }
    }

    private fun ensureInitialized() {
        if (isReady && tts != null) return
        synchronized(lock) {
            if (isReady && tts != null || isInitializing) return
            isInitializing = true
            try {
                tts = TextToSpeech(context.applicationContext) { status ->
                    isInitializing = false
                    if (status == TextToSpeech.SUCCESS) {
                        val engine = tts
                        if (engine != null) {
                            configureLanguage(engine)
                            attachUtteranceListener(engine)
                            isReady = true
                            flushPendingQueue()
                        }
                    } else {
                        Log.w(TAG, "TextToSpeech init failed with status=$status")
                        isReady = false
                    }
                }
            } catch (e: Exception) {
                isInitializing = false
                isReady = false
                Log.e(TAG, "Failed to initialize TextToSpeech", e)
            }
        }
    }

    private fun configureLanguage(engine: TextToSpeech) {
        val candidates = listOf(
            Locale("bn", "BD"),
            Locale("bn", "IN"),
            Locale.ENGLISH,
            Locale.getDefault()
        )
        for (locale in candidates) {
            val res = engine.setLanguage(locale)
            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                break
            }
        }
        engine.setSpeechRate(1.02f)
        engine.setPitch(1.05f)
    }

    private fun attachUtteranceListener(engine: TextToSpeech) {
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId != null && fileSynthCallbacks.containsKey(utteranceId)) return
                requestDuckAudioFocus()
                AppStateBus.setTtsSpeaking(true)
            }

            override fun onDone(utteranceId: String?) {
                val cb = utteranceId?.let { fileSynthCallbacks.remove(it) }
                if (cb != null) {
                    cb.complete(true)
                    return
                }
                AppStateBus.setTtsSpeaking(false)
                abandonAudioFocus()
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                val cb = utteranceId?.let { fileSynthCallbacks.remove(it) }
                if (cb != null) {
                    cb.complete(false)
                    return
                }
                AppStateBus.setTtsSpeaking(false)
                abandonAudioFocus()
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                val cb = utteranceId?.let { fileSynthCallbacks.remove(it) }
                if (cb != null) {
                    cb.complete(false)
                    return
                }
                AppStateBus.setTtsSpeaking(false)
                abandonAudioFocus()
            }
        })
    }

    private fun flushPendingQueue() {
        while (true) {
            val next = pendingQueue.poll() ?: break
            speakInternal(next.first, next.second)
        }
    }

    private fun speakInternal(text: String, flushCurrent: Boolean) {
        val engine = tts ?: return
        val mode = if (flushCurrent) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        val utteranceId = "priya_msg_${UUID.randomUUID()}"
        try {
            engine.speak(text, mode, null, utteranceId)
        } catch (e: Exception) {
            Log.e(TAG, "TTS speak failed", e)
        }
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
