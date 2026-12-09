@file:OptIn(PublicPreviewAPI::class)

package com.example.ai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.AppStateBus
import com.example.data.AssistantSettings
import com.example.data.AssistantSettingsRepository
import com.example.data.AssistantVoice
import com.example.data.LiveVoiceState
import com.example.data.MessageRole
import com.example.data.VoiceGateStatus
import com.example.security.SosGuardianManager
import com.example.security.VoiceBiometricEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveServerContent
import com.google.firebase.ai.type.LiveServerGoAway
import com.google.firebase.ai.type.LiveServerToolCall
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.liveAudioConversationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max

private const val TAG = "PriyaLiveVoice"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val LIVE_PRIMARY_MODEL = "gemini-3.1-flash-live-preview"
private const val LIVE_FALLBACK_MODEL = "gemini-2.5-flash-native-audio-preview-12-2025"

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class PriyaLiveVoiceManager(
    private val context: Context,
    private val settingsRepository: AssistantSettingsRepository,
    val toolRegistry: AssistantToolRegistry,
    private val sosGuardianManager: SosGuardianManager? = null,
    private val voiceBiometricEngine: VoiceBiometricEngine? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var activeLiveSession: LiveSession? = null
    private var liveSessionJob: Job? = null
    private val isCustomAudioActive = AtomicBoolean(false)
    private val chatHistory = mutableListOf<Content>()

    @Volatile
    private var cachedSettings: AssistantSettings = AssistantSettings()

    private val _isTextBusy = MutableStateFlow(false)
    val isTextBusy: StateFlow<Boolean> = _isTextBusy.asStateFlow()

    init {
        scope.launch {
            settingsRepository.settingsFlow.collect { latest ->
                cachedSettings = latest
            }
        }
    }

    private fun buildSystemPrompt(memories: List<String>): Content {
        val memorySection = if (memories.isEmpty()) {
            ""
        } else {
            "\n- ইউজারের সংরক্ষিত স্মার্ট মেমোরি (প্রয়োজনে কাজে লাগাও):\n" +
                memories.joinToString("\n") { "  • $it" }
        }

        return content {
            text(
                """
                তুমি 'প্রিয়া' (Priya) — একজন বুদ্ধিমতী, আন্তরিক ও মিষ্টি কণ্ঠের বাংলা পার্সোনাল এআই ভয়েস অ্যাসিস্ট্যান্ট।
                - ইউজার যে ভাষায় কথা বলবে (বিশেষত স্বাভাবিক প্রমিত বাংলায়) সংক্ষিপ্ত, প্রাণবন্ত ও বন্ধুত্বপূর্ণ উত্তর দাও।
                - ইউজার ফোনে যেকোনো কাজ করতে বললেই সাথে সাথে উপযুক্ত টুল ফাংশন কল করো:
                  • কোনো অ্যাপ খোলা/ঢোকা: open_app ব্যবহার করো।
                  • অটোনোমাস UI এজেন্ট ("YouTube খুলে অমুক গান চালাও" বা "অ্যাপের ভেতর নির্দিষ্ট কাজ করো"): প্রথমে open_app বা search_anywhere চালাও, তারপর inspect_interactive_ui দিয়ে স্ক্রিনের বাটন/ইনপুট ও @(x%,y%) দেখো এবং click_text বা tap_screen_coordinates দিয়ে ধাপে ধাপে কাজ শেষ করো!
                  • অ্যাপ বন্ধ করা বা বের হওয়া ("অ্যাপ ক্লোজ করো", "বের হও", "হোমে যাও"): close_or_exit_app ব্যবহার করো।
                  • স্ক্রিনের কোনো সার্চ বক্সে লেখা, স্ক্রল, ব্যাক, হোম, স্ক্রিনশট বা স্ক্রিন বাংলায় অনুবাদ: type_text_on_screen, accessibility_action, read_screen_content, translate_screen_to_bengali ব্যবহার করো।
                  • ফিন্যান্স ও bKash/Nagad/ব্যাংক হিসাব ("আজ কত খরচ হলো?", "৫০০ টাকা খরচ লেখো"): get_finance_summary, add_finance_entry ব্যবহার করো।
                  • অ্যান্টি-থেফট ও SOS গার্ড ("পকেট গার্ড অন করো", "চার্জার অ্যালার্ম দাও", "বাঁচাও"): control_anti_theft, trigger_sos_emergency ব্যবহার করো।
                  • ডিজিটাল ওয়েলবিয়িং ও ফোকাস মোড ("২৫ মিনিট ফোকাস মোড চালাও", "আজ কতক্ষণ YouTube দেখেছি?"): manage_focus_or_wellbeing ব্যবহার করো।
                  • দোভাষী অনুবাদ ও AI ছবি তৈরি ("ইংরেজিতে বা আরবিতে অনুবাদ করে বলো", "...এর ছবি বানিয়ে দাও"): translate_interpreter, generate_ai_image ব্যবহার করো।
                  • রুটিন ম্যাক্রো, স্মার্ট মেমোরি, ভয়েস নোট, রিমাইন্ডার, ইনকামিং কল রিসিভ/কাটা, এবং যেকোনো মেসেঞ্জার/WhatsApp-এ মেসেজ টাইপ ও অটো-সেন্ড: সংশ্লিষ্ট টুল ব্যবহার করো।
                - কাজ শেষে বাংলায় সংক্ষেপে জানাও কী করা হয়েছে। সাধারণ কথা বা প্রশ্নে টুল ছাড়াই সরাসরি উত্তর দাও।$memorySection
                """.trimIndent()
            )
        }
    }

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel,
        memories: List<String>
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            tools = listOf(Tool.functionDeclarations(toolRegistry.declarations)),
            systemInstruction = buildSystemPrompt(memories)
        )

    private fun createUtilityModel(
        modelName: String,
        level: ThinkingLevel,
        maxTokens: Int = 1024
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                maxOutputTokens = maxTokens
            }
        )

    private val primaryUtilityModel by lazy {
        createUtilityModel("gemini-4-hydrogen", ThinkingLevel.LOW, maxTokens = 1200)
    }

    private val fallbackUtilityModel by lazy {
        createUtilityModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, maxTokens = 1200)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    @OptIn(PublicPreviewAPI::class)
    fun startLiveVoiceSession(
        voiceOverride: AssistantVoice? = null,
        initialPrompt: String? = null,
        silentWaitForOwner: Boolean = false,
        onSessionEnded: (() -> Unit)? = null
    ) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            AppStateBus.updateLiveState(
                LiveVoiceState.Error("মাইক্রোফোন পারমিশন দেওয়া নেই। অনুগ্রহ করে পারমিশন দিন।")
            )
            return
        }

        if (isCustomAudioActive.get() || activeLiveSession?.isAudioConversationActive() == true) {
            return
        }

        liveSessionJob?.cancel()
        liveSessionJob = scope.launch {
            AppStateBus.updateLiveState(LiveVoiceState.Connecting)
            try {
                val settings = settingsRepository.getCurrentSettings()
                cachedSettings = settings
                val memories = settingsRepository.getCurrentMemories().map { it.fact }
                val chosenVoice = voiceOverride ?: settings.voice

                val liveConfig = liveGenerationConfig {
                    responseModality = ResponseModality.AUDIO
                    speechConfig = SpeechConfig(voice = Voice(chosenVoice.apiVoiceName))
                    inputAudioTranscription = AudioTranscriptionConfig()
                    outputAudioTranscription = AudioTranscriptionConfig()
                }

                val session = connectLiveWithFallback(liveConfig, memories)
                activeLiveSession = session
                AppStateBus.updateLiveState(LiveVoiceState.Listening)

                val useBiometricAudioGate = voiceBiometricEngine != null &&
                    (settings.antiNoiseStrictMode ||
                        (settings.ownerVoiceLockEnabled && settings.ownerVoiceprint != null))

                if (useBiometricAudioGate && voiceBiometricEngine != null) {
                    if (!initialPrompt.isNullOrBlank() && !silentWaitForOwner) {
                        session.send(initialPrompt)
                    }
                    runBiometricGatedAudioSession(
                        session = session,
                        biometrics = voiceBiometricEngine,
                        silentWaitForOwner = silentWaitForOwner
                    )
                } else {
                    if (!initialPrompt.isNullOrBlank()) {
                        session.send(initialPrompt)
                    }
                    val audioConfig = liveAudioConversationConfig {
                        enableInterruptions = true
                        functionCallHandler = { call ->
                            AppStateBus.updateLiveState(LiveVoiceState.ProcessingTool(call.name))
                            val response = toolRegistry.executeSync(call)
                            AppStateBus.updateLiveState(LiveVoiceState.Speaking)
                            response
                        }
                        transcriptHandler = { inputTranscript, outputTranscript ->
                            val userText = inputTranscript?.text.orEmpty()
                            if (userText.isNotBlank()) {
                                AppStateBus.setLastHeardTranscript(userText)
                                AppStateBus.appendConversation(MessageRole.USER, userText)
                                AppStateBus.updateLiveState(LiveVoiceState.Listening)
                                if (sosGuardianManager != null) {
                                    scope.launch {
                                        if (sosGuardianManager.matchesSecretSosPhrase(userText)) {
                                            sosGuardianManager.triggerEmergencySos("লাইভ ভয়েস সিক্রেট SOS")
                                        }
                                    }
                                }
                            }
                            val modelText = outputTranscript?.text.orEmpty()
                            if (modelText.isNotBlank()) {
                                AppStateBus.appendOrUpdateStreamingPriya(modelText)
                                AppStateBus.updateLiveState(LiveVoiceState.Speaking)
                            }
                        }
                        goAwayHandler = {
                            Log.w(TAG, "Gemini Live GoAway received")
                        }
                    }
                    session.startAudioConversation(audioConfig)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live voice session failed", e)
                val raw = e.localizedMessage.orEmpty()
                val friendlyMessage = when {
                    raw.contains("Channel was closed", ignoreCase = true) ||
                        raw.contains("403", ignoreCase = true) ||
                        raw.contains("App Check", ignoreCase = true) ->
                        "সার্ভার লাইভ চ্যানেল বন্ধ করেছে ($raw)। সেটিংস থেকে Debug Token Firebase-এ সেভ আছে কি না দেখুন বা নিচের চ্যাটে লিখে টেস্ট করুন।"
                    raw.isNotBlank() -> raw
                    else -> "লাইভ ভয়েস সংযোগ ব্যর্থ হয়েছে।"
                }
                AppStateBus.updateLiveState(LiveVoiceState.Error(friendlyMessage))
            } finally {
                isCustomAudioActive.set(false)
                val latest = cachedSettings
                AppStateBus.updateVoiceGateStatus(
                    VoiceGateStatus(
                        sessionActive = false,
                        voiceLockEnabled = latest.ownerVoiceLockEnabled,
                        hasProfile = latest.ownerVoiceprint != null,
                        similarityPercent = 0,
                        isOwnerMatched = false,
                        isNoiseBlocked = false,
                        statusBn = if (latest.ownerVoiceLockEnabled && latest.ownerVoiceprint != null) {
                            "মালিকের ভয়েস লক সক্রিয়"
                        } else {
                            "অ্যান্টি-নয়েজ প্রস্তুত"
                        }
                    )
                )
                onSessionEnded?.invoke()
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun runBiometricGatedAudioSession(
        session: LiveSession,
        biometrics: VoiceBiometricEngine,
        silentWaitForOwner: Boolean
    ) {
        val audioInput = biometrics.openProcessedAudioRecord(
            sampleRate = VoiceBiometricEngine.SAMPLE_RATE,
            preferredBufferBytes = 6400
        ) ?: throw IllegalStateException("নয়েজ-ফিল্টার অডিও ইনপুট চালু করা যায়নি।")

        val minOutBuf = AudioTrack.getMinBufferSize(
            24_000,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(8192)
        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(24_000)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minOutBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        isCustomAudioActive.set(true)
        val audioPlayingUntilMs = AtomicLong(0L)
        val verifiedOwnerEver = AtomicBoolean(!silentWaitForOwner)
        val verifier = biometrics.RollingVerifier()

        try {
            audioTrack.play()
            audioInput.audioRecord.startRecording()

            coroutineScope {
                val receiveJob = launch(Dispatchers.IO) {
                    session.receive().collect { msg ->
                        when (msg) {
                            is LiveServerContent -> {
                                if (msg.interrupted) {
                                    runCatching {
                                        audioTrack.pause()
                                        audioTrack.flush()
                                        audioTrack.play()
                                    }
                                    audioPlayingUntilMs.set(0L)
                                }

                                val userText = msg.inputTranscription?.text.orEmpty()
                                if (userText.isNotBlank()) {
                                    AppStateBus.setLastHeardTranscript(userText)
                                    AppStateBus.appendConversation(MessageRole.USER, userText)
                                    AppStateBus.updateLiveState(LiveVoiceState.Listening)
                                    if (sosGuardianManager != null) {
                                        launch {
                                            if (sosGuardianManager.matchesSecretSosPhrase(userText)) {
                                                sosGuardianManager.triggerEmergencySos("লাইভ ভয়েস সিক্রেট SOS")
                                            }
                                        }
                                    }
                                }

                                val modelText = msg.outputTranscription?.text.orEmpty()
                                if (modelText.isNotBlank()) {
                                    AppStateBus.appendOrUpdateStreamingPriya(modelText)
                                    AppStateBus.updateLiveState(LiveVoiceState.Speaking)
                                }

                                val parts = msg.content?.parts.orEmpty()
                                for (part in parts) {
                                    if (part is InlineDataPart &&
                                        part.mimeType.startsWith("audio/") &&
                                        part.inlineData.isNotEmpty()
                                    ) {
                                        val pcm = part.inlineData
                                        val durationMs = ((pcm.size / 2L) * 1000L) / 24_000L
                                        audioPlayingUntilMs.set(
                                            max(audioPlayingUntilMs.get(), System.currentTimeMillis()) + durationMs
                                        )
                                        AppStateBus.updateLiveState(LiveVoiceState.Speaking)
                                        audioTrack.write(pcm, 0, pcm.size)
                                    }
                                }

                                if (msg.turnComplete) {
                                    AppStateBus.updateLiveState(LiveVoiceState.Listening)
                                }
                            }

                            is LiveServerToolCall -> {
                                val responses = msg.functionCalls.map { call ->
                                    AppStateBus.updateLiveState(LiveVoiceState.ProcessingTool(call.name))
                                    toolRegistry.execute(call)
                                }
                                session.sendFunctionResponse(responses)
                                AppStateBus.updateLiveState(LiveVoiceState.Speaking)
                            }

                            is LiveServerGoAway -> {
                                Log.w(TAG, "Gemini Live GoAway received (${msg.timeLeft})")
                            }
                        }
                    }
                }

                val recordJob = launch(Dispatchers.IO) {
                    val chunkBytes = 3200 // 100ms @ 16kHz PCM16 mono
                    val buffer = ByteArray(chunkBytes)
                    val preRoll = ArrayDeque<ByteArray>(3)
                    var lastMatchedMs = 0L
                    var wasSendingToGemini = false
                    var lastStatusPushMs = 0L
                    val sessionStartMs = System.currentTimeMillis()

                    while (isActive && isCustomAudioActive.get()) {
                        val read = audioInput.audioRecord.read(buffer, 0, buffer.size)
                        if (read <= 0) continue

                        val chunk = buffer.copyOf(read)
                        val now = System.currentTimeMillis()

                        // If triggered silently via background wake-word and owner never verifies in 7.5s, close silently
                        if (!verifiedOwnerEver.get() && (now - sessionStartMs) > 7_500L) {
                            Log.d(TAG, "Wake-word triggered without owner verification; closing silently")
                            isCustomAudioActive.set(false)
                            break
                        }

                        val settings = cachedSettings
                        val enforceProfile = if (settings.ownerVoiceLockEnabled) settings.ownerVoiceprint else null
                        val isPlayback = now < audioPlayingUntilMs.get()

                        val decision = verifier.evaluateChunk(
                            pcm16Bytes = chunk,
                            byteCount = read,
                            profile = enforceProfile,
                            thresholdPercent = settings.voiceMatchThresholdPercent,
                            strictNoiseFilter = settings.antiNoiseStrictMode,
                            isPlaybackActive = isPlayback
                        )

                        val stateChanged = (decision.isOwnerMatched != wasSendingToGemini)
                        if (stateChanged || (now - lastStatusPushMs) >= 140L) {
                            lastStatusPushMs = now
                            AppStateBus.updateVoiceGateStatus(
                                VoiceGateStatus(
                                    sessionActive = true,
                                    voiceLockEnabled = settings.ownerVoiceLockEnabled,
                                    hasProfile = settings.ownerVoiceprint != null,
                                    similarityPercent = decision.similarityPercent,
                                    isOwnerMatched = decision.isOwnerMatched,
                                    isNoiseBlocked = decision.isNoiseBlocked,
                                    statusBn = decision.statusBn
                                )
                            )
                        }

                        if (decision.isOwnerMatched) {
                            lastMatchedMs = now
                            verifiedOwnerEver.set(true)

                            // Owner barge-in: stop Priya playback immediately
                            if (isPlayback) {
                                runCatching {
                                    audioTrack.pause()
                                    audioTrack.flush()
                                    audioTrack.play()
                                }
                                audioPlayingUntilMs.set(0L)
                                AppStateBus.updateLiveState(LiveVoiceState.Listening)
                            }

                            if (!wasSendingToGemini) {
                                // Send clean 300ms pre-roll so the first syllable isn't clipped
                                while (preRoll.isNotEmpty()) {
                                    val pre = preRoll.removeFirst()
                                    session.sendAudioRealtime(InlineData(pre, "audio/pcm"))
                                }
                                wasSendingToGemini = true
                            }
                            session.sendAudioRealtime(InlineData(chunk, "audio/pcm"))
                        } else if (wasSendingToGemini && !decision.isHumanSpeech && (now - lastMatchedMs) < 680L) {
                            // Short breath/gap inside owner's sentence -> keep flowing cleanly
                            session.sendAudioRealtime(InlineData(chunk, "audio/pcm"))
                        } else {
                            // Blocked stranger voice OR background noise OR ambient silence
                            if (decision.isHumanSpeech && !decision.isOwnerMatched) {
                                // Clear pre-roll immediately so another speaker's voice never leaks in
                                preRoll.clear()
                            } else if (!decision.isHumanSpeech && !decision.isNoiseBlocked) {
                                if (preRoll.size >= 3) preRoll.removeFirst()
                                preRoll.addLast(chunk)
                            }

                            if (wasSendingToGemini) {
                                // Flush 400ms of digital zero silence so Gemini VAD finishes turn cleanly
                                val zeroSilence = ByteArray(chunkBytes)
                                repeat(4) {
                                    session.sendAudioRealtime(InlineData(zeroSilence, "audio/pcm"))
                                }
                                wasSendingToGemini = false
                            }
                        }
                    }
                }

                recordJob.join()
                receiveJob.cancel()
            }
        } finally {
            isCustomAudioActive.set(false)
            runCatching { session.stopReceiving() }
            runCatching { session.close() }
            audioInput.release()
            runCatching {
                audioTrack.pause()
                audioTrack.flush()
                audioTrack.release()
            }
            AppStateBus.updateLiveState(LiveVoiceState.Idle)
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun connectLiveWithFallback(
        liveConfig: com.google.firebase.ai.type.LiveGenerationConfig,
        memories: List<String>
    ): LiveSession {
        val tools = listOf(Tool.functionDeclarations(toolRegistry.declarations))
        val systemInstruction = buildSystemPrompt(memories)
        val minimalAudioConfig = liveGenerationConfig {
            responseModality = ResponseModality.AUDIO
        }

        val attempts: List<suspend () -> LiveSession> = listOf(
            {
                Firebase.ai.liveModel(
                    modelName = LIVE_PRIMARY_MODEL,
                    generationConfig = liveConfig,
                    tools = tools,
                    systemInstruction = systemInstruction
                ).connect()
            },
            {
                Firebase.ai.liveModel(
                    modelName = LIVE_FALLBACK_MODEL,
                    generationConfig = liveConfig,
                    tools = tools,
                    systemInstruction = systemInstruction
                ).connect()
            },
            {
                Firebase.ai.liveModel(
                    modelName = LIVE_FALLBACK_MODEL,
                    generationConfig = minimalAudioConfig,
                    tools = tools,
                    systemInstruction = systemInstruction
                ).connect()
            },
            {
                Firebase.ai.liveModel(
                    modelName = LIVE_FALLBACK_MODEL,
                    generationConfig = minimalAudioConfig,
                    systemInstruction = systemInstruction
                ).connect()
            }
        )

        var lastError: Exception? = null
        for ((index, attempt) in attempts.withIndex()) {
            try {
                return attempt()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "Live connect attempt #${index + 1} failed: ${e.message}", e)
            }
        }
        throw lastError ?: IllegalStateException("লাইভ ভয়েস সংযোগ ব্যর্থ হয়েছে।")
    }

    fun stopSession() = stopLiveVoiceSession()

    @OptIn(PublicPreviewAPI::class)
    fun stopLiveVoiceSession() {
        isCustomAudioActive.set(false)
        liveSessionJob?.cancel()
        liveSessionJob = null
        val session = activeLiveSession
        activeLiveSession = null
        scope.launch {
            try {
                session?.stopAudioConversation()
                session?.stopReceiving()
                session?.close()
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping live session", e)
            } finally {
                AppStateBus.updateLiveState(LiveVoiceState.Idle)
            }
        }
    }

    fun sendTextCommand(userInput: String) {
        val trimmed = userInput.trim()
        if (trimmed.isEmpty()) return

        AppStateBus.appendConversation(MessageRole.USER, trimmed)
        _isTextBusy.value = true
        AppStateBus.updateLiveState(LiveVoiceState.ProcessingTool("চিন্তা করছি..."))

        scope.launch {
            try {
                if (sosGuardianManager != null && sosGuardianManager.matchesSecretSosPhrase(trimmed)) {
                    sosGuardianManager.triggerEmergencySos("চ্যাট সিক্রেট SOS")
                }
                val memories = settingsRepository.getCurrentMemories().map { it.fact }
                val primaryModel = createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, memories)
                val fallbackModel = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, memories)

                val replyText = runWithFallback(primaryModel, fallbackModel) { model ->
                    val chat = model.startChat(history = chatHistory.toList())
                    var response = chat.sendMessage(trimmed)

                    var guard = 0
                    while (response.functionCalls.isNotEmpty() && guard < 8) {
                        guard++
                        val toolResponses = response.functionCalls.map { call ->
                            toolRegistry.execute(call)
                        }
                        val functionContent = content("function") {
                            toolResponses.forEach { part(it) }
                        }
                        response = chat.sendMessage(functionContent)
                    }

                    response.text.orEmpty()
                }

                if (replyText.isNotBlank()) {
                    chatHistory.add(content("user") { text(trimmed) })
                    chatHistory.add(content("model") { text(replyText) })
                    if (chatHistory.size > 20) {
                        chatHistory.removeAt(0)
                        chatHistory.removeAt(0)
                    }
                    AppStateBus.appendConversation(MessageRole.PRIYA, replyText)
                    AppStateBus.updateLiveState(LiveVoiceState.Idle)
                } else {
                    AppStateBus.updateLiveState(
                        LiveVoiceState.Error("মডেল থেকে কোনো উত্তর পাওয়া যায়নি।")
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Text command timed out", e)
                AppStateBus.updateLiveState(
                    LiveVoiceState.Error("উত্তর আসতে সময় বেশি লেগেছে। আবার চেষ্টা করুন।")
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Text command failed", e)
                AppStateBus.updateLiveState(
                    LiveVoiceState.Error(e.localizedMessage ?: "অনুরোধটি সম্পন্ন করা যায়নি।")
                )
            } finally {
                _isTextBusy.value = false
            }
        }
    }

    suspend fun generateAutoReplyDraft(
        appLabel: String,
        sender: String,
        incomingText: String,
        styleInstruction: String
    ): String {
        val prompt = """
            নিচের মেসেজটির জন্য একটি সুন্দর ও প্রাসঙ্গিক রিপ্লাই তৈরি করো।
            অ্যাপ: $appLabel
            প্রেরক: $sender
            মেসেজ: "$incomingText"
            নির্দেশনা: $styleInstruction
            শুধুমাত্র সরাসরি রিপ্লাই টেক্সটটি দাও, কোনো বাড়তি ব্যাখ্যা বা উদ্ধৃতি চিহ্ন দিও না।
        """.trimIndent()

        return runWithFallback(
            primary = primaryUtilityModel,
            fallback = fallbackUtilityModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString().trim()
        }
    }

    suspend fun translateScreenTextToBengali(screenSummary: String): String {
        if (screenSummary.isBlank()) return "অনুবাদ করার মতো কোনো টেক্সট পাওয়া যায়নি।"
        val prompt = """
            নিচে ইউজারের ফোনের বর্তমান স্ক্রিন থেকে নেওয়া টেক্সট দেওয়া হলো।
            প্রয়োজনীয় তথ্যগুলো সুন্দর, সহজ ও স্বাভাবিক বাংলায় অনুবাদ ও সংক্ষেপে উপস্থাপন করো (অপ্রয়োজনীয় বাটন আইকন বাদ দিয়ে মূল বিষয়বস্তু পরিষ্কারভাবে বোঝাও):

            $screenSummary
        """.trimIndent()

        return try {
            runWithFallback(primaryUtilityModel, fallbackUtilityModel) { model ->
                val response = model.generateContent(prompt)
                response.text?.trim().orEmpty().ifBlank { "স্ক্রিন অনুবাদ করা যায়নি।" }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Screen translation failed", e)
            "স্ক্রিন অনুবাদ করতে সমস্যা হয়েছে: ${e.localizedMessage ?: "পুনরায় চেষ্টা করুন"}"
        }
    }

    suspend fun analyzeImageWithGemini(bitmap: Bitmap, userQuestion: String): String {
        val scaled = scaleBitmapIfNeeded(bitmap, maxDim = 1280)
        val prompt = if (userQuestion.isBlank()) {
            "এই ছবিটি ভালোভাবে দেখে এতে থাকা যেকোনো ইংরেজি বা বিদেশি লেখা বাংলায় অনুবাদ করো এবং ছবিতে কী আছে তা সংক্ষেপে সহজ বাংলায় বুঝিয়ে বলো।"
        } else {
            "ছবিটি দেখে ইউজারের প্রশ্নের উত্তর সহজ ও স্পষ্ট বাংলায় দাও। প্রশ্ন: $userQuestion"
        }

        val input = content {
            image(scaled)
            text(prompt)
        }

        return try {
            runWithFallback(primaryUtilityModel, fallbackUtilityModel) { model ->
                val response = model.generateContent(input)
                response.text?.trim().orEmpty().ifBlank { "ছবি বিশ্লেষণ থেকে কোনো উত্তর পাওয়া যায়নি।" }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Image vision analysis failed", e)
            "ছবি বিশ্লেষণে সমস্যা হয়েছে: ${e.localizedMessage ?: "পুনরায় চেষ্টা করুন"}"
        }
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
