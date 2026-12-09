@file:OptIn(PublicPreviewAPI::class)

package com.example.ai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.AppStateBus
import com.example.data.AssistantSettingsRepository
import com.example.data.AssistantVoice
import com.example.data.LiveVoiceState
import com.example.data.MessageRole
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.Content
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
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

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
    val toolRegistry: AssistantToolRegistry
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var activeLiveSession: LiveSession? = null
    private val chatHistory = mutableListOf<Content>()

    private val _isTextBusy = MutableStateFlow(false)
    val isTextBusy: StateFlow<Boolean> = _isTextBusy.asStateFlow()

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
                  • অ্যাপ বন্ধ করা বা বের হওয়া ("অ্যাপ ক্লোজ করো", "বের হও", "হোমে যাও"): close_or_exit_app ব্যবহার করো।
                  • ইউটিউব, গুগল, প্লে স্টোর, ম্যাপ বা বর্তমান খোলা অ্যাপের ভেতর কিছু সার্চ করা: search_anywhere ব্যবহার করো।
                  • স্ক্রিনের কোনো সার্চ বক্স বা ইনপুট ফিল্ডে লেখা: type_text_on_screen ব্যবহার করো।
                  • স্ক্রিনে এখন কী আছে দেখা: read_screen_content ব্যবহার করো।
                  • স্ক্রিনের লেখা বাংলায় অনুবাদ করা ("স্ক্রিন অনুবাদ করো", "এটা বাংলায় বলো"): translate_screen_to_bengali ব্যবহার করো।
                  • স্ক্রল, সোয়াইপ, বাটনে ক্লিক, ব্যাক, হোম, স্ক্রিনশট, স্ক্রিন লক: accessibility_action ব্যবহার করো।
                  • ভলিউম বাড়ানো/কমানো/মিউট বা গান প্লে/পজ: control_media_or_volume ব্যবহার করো।
                  • অ্যালার্ম বা টাইমার সেট: set_alarm_or_timer ব্যবহার করো।
                  • রুটিন মোড চালু ("অফিস মোড অন করো", "নাইট মোড", "ড্রাইভিং মোড", "মিটিং মোড"): run_routine_macro ব্যবহার করো।
                  • স্মার্ট মেমোরি ("মনে রেখো...", "আমার কী কী মনে রেখেছো?", "ভুলে যাও"): save_memory, recall_memories, delete_memory ব্যবহার করো।
                  • ভয়েস নোটস ও রিমাইন্ডার ("নোট লেখো", "বাজারের তালিকা", "১০ মিনিট পর মনে করিয়ে দিও"): save_voice_note, list_voice_notes, create_reminder, list_reminders ব্যবহার করো।
                  • ইনকামিং কল রিসিভ বা কাটা ("কল ধরো", "রিসিভ করো", "কল কেটে দাও"): answer_incoming_call বা reject_or_end_call ব্যবহার করো।
                  • WhatsApp/Messenger মেসেজ পড়া বা পাঠানো, কল করা, ফ্ল্যাশলাইট, ওয়াইফাই/ব্লুটুথ, বা অ্যাপ লক/আনলক করা: সংশ্লিষ্ট টুল ব্যবহার করো।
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

        if (activeLiveSession?.isAudioConversationActive() == true) {
            return
        }

        scope.launch {
            AppStateBus.updateLiveState(LiveVoiceState.Connecting)
            try {
                val settings = settingsRepository.getCurrentSettings()
                val memories = settingsRepository.getCurrentMemories().map { it.fact }
                val chosenVoice = voiceOverride ?: settings.voice

                val liveConfig = liveGenerationConfig {
                    responseModality = ResponseModality.AUDIO
                    speechConfig = SpeechConfig(voice = Voice(chosenVoice.id))
                    inputAudioTranscription = AudioTranscriptionConfig()
                    outputAudioTranscription = AudioTranscriptionConfig()
                }

                val session = connectLiveWithFallback(liveConfig, memories)
                activeLiveSession = session
                AppStateBus.updateLiveState(LiveVoiceState.Listening)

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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live voice session failed", e)
                AppStateBus.updateLiveState(
                    LiveVoiceState.Error(
                        e.localizedMessage ?: "লাইভ ভয়েস সংযোগ ব্যর্থ হয়েছে।"
                    )
                )
            } finally {
                onSessionEnded?.invoke()
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun connectLiveWithFallback(
        liveConfig: com.google.firebase.ai.type.LiveGenerationConfig,
        memories: List<String>
    ): LiveSession {
        val tools = listOf(Tool.functionDeclarations(toolRegistry.declarations))
        val systemInstruction = buildSystemPrompt(memories)
        return try {
            val primary = Firebase.ai.liveModel(
                modelName = LIVE_PRIMARY_MODEL,
                generationConfig = liveConfig,
                tools = tools,
                systemInstruction = systemInstruction
            )
            primary.connect()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Primary live model connect failed; trying fallback", e)
            val fallback = Firebase.ai.liveModel(
                modelName = LIVE_FALLBACK_MODEL,
                generationConfig = liveConfig,
                tools = tools,
                systemInstruction = systemInstruction
            )
            fallback.connect()
        }
    }

    fun stopSession() = stopLiveVoiceSession()

    @OptIn(PublicPreviewAPI::class)
    fun stopLiveVoiceSession() {
        val session = activeLiveSession
        activeLiveSession = null
        scope.launch {
            try {
                session?.stopAudioConversation()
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
                val memories = settingsRepository.getCurrentMemories().map { it.fact }
                val primaryModel = createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, memories)
                val fallbackModel = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, memories)

                val replyText = runWithFallback(primaryModel, fallbackModel) { model ->
                    val chat = model.startChat(history = chatHistory.toList())
                    var response = chat.sendMessage(trimmed)

                    var guard = 0
                    while (response.functionCalls.isNotEmpty() && guard < 4) {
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
