@file:OptIn(PublicPreviewAPI::class)

package com.example.ai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.AppStateBus
import com.example.data.AssistantSettings
import com.example.data.AssistantSettingsRepository
import com.example.data.AssistantVoice
import com.example.data.ApiKeyStatus
import com.example.data.BuiltInFreeAiModel
import com.example.data.ContactReplyProfile
import com.example.data.LiveVoiceState
import com.example.data.MessageRole
import com.example.data.PriyaBehaviorMode
import com.example.data.VoiceGateStatus
import com.example.security.SosGuardianManager
import com.example.security.VoiceBiometricEngine
import java.io.ByteArrayOutputStream
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ActivityDetectionConfig
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveGenerationConfig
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
import com.google.firebase.ai.type.activityDetectionConfig
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.liveAudioConversationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import com.google.firebase.ai.type.realtimeInputConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.sqrt

private const val TAG = "PriyaLiveVoice"
private const val PRIMARY_CHAT_TIMEOUT_MS = 18_000L
private const val PRIMARY_VISION_TIMEOUT_MS = 20_000L
private const val FALLBACK_TIMEOUT_MS = 22_000L
private const val LIVE_CONNECT_TIMEOUT_MS = 5_000L
private const val LIVE_PRIMARY_MODEL = "gemini-3.1-flash-live-preview"
private const val LIVE_SECONDARY_MODEL = "gemini-2.5-flash-native-audio-preview-12-2025"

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
    private val voiceBiometricEngine: VoiceBiometricEngine? = null,
    private val universalAiKeyManager: UniversalAiKeyManager? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var activeLiveSession: LiveSession? = null
    private var liveSessionJob: Job? = null
    private val isCustomAudioActive = AtomicBoolean(false)
    private val chatHistory = mutableListOf<Content>()

    @Volatile
    private var cachedSettings: AssistantSettings = AssistantSettings()

    @Volatile
    private var preferredLiveAttemptIndex: Int = 0

    private val _isTextBusy = MutableStateFlow(false)
    val isTextBusy: StateFlow<Boolean> = _isTextBusy.asStateFlow()

    private val isSendingLiveFrame = AtomicBoolean(false)
    private val lastLiveFrameSentAtMs = AtomicLong(0L)

    init {
        scope.launch {
            settingsRepository.settingsFlow.collect { latest ->
                cachedSettings = latest
            }
        }
    }

    private fun buildBehaviorPersonaDescription(settings: AssistantSettings): String {
        val mode = settings.behaviorMode
        val custom = settings.customBehaviorPrompt.trim()
        val customLine = if (custom.isNotBlank()) "\nবিশেষ নির্ধারিত আচরণ নির্দেশনা: $custom" else ""
        return """
            ⚠️ বর্তমান স্থায়ী আচরণ মোড (STICKY MODE): '${mode.labelBn}'।
            ${mode.promptInstruction}$customLine
            কঠোর নিয়ম: যতক্ষণ না ইউজার নিজে স্পষ্টভাবে অন্য কোনো আচরণ বা মোডে সুইচ করতে বলেন, ততক্ষণ সারাক্ষণ হুবহু এই '${mode.labelBn}' মোডের ভাষায়, টোনে ও আবেগেই কথা বলবে—মাঝপথে নিজে থেকে মোড বা ব্যক্তিত্ব বদলাবে না!
            ইউজার যদি যেকোনো নতুন আচরণে সুইচ করতে বলেন (যেমন: "বন্ধুর মতো আচরণ করো", "বন্ধুত্বপূর্ণ হও", "প্রেমিকা হও", "স্ত্রী হও", "অ্যাসিস্ট্যান্ট হও" বা অন্য যেকোনো আচরণ), তবে সাথে সাথে `switch_priya_behavior_mode` টুল কল করে মোড সেভ করো এবং সেই মুহূর্ত থেকেই সেই নতুন আচরণ ও আবেগে কথা বলো।
        """.trimIndent()
    }

    private fun buildSystemPrompt(
        memories: List<String>,
        settings: AssistantSettings = cachedSettings
    ): Content {
        val memorySection = if (memories.isEmpty()) {
            ""
        } else {
            "\nস্মার্ট মেমোরি: " + memories.take(10).joinToString(" | ")
        }
        val activeAgent = AppStateBus.activeSquadSpeaker.value
        val personaInstruction = if (activeAgent != null) {
            """
            ⚠️ বর্তমানে তুমি 'প্রিয়া' নন, বরং স্পেশালিস্ট এআই সদস্য '${activeAgent.nameBn}' (${activeAgent.roleTitleBn}) হিসেবে লাইভ কথা বলছ!
            ${activeAgent.systemPrompt}
            - ইউজারের যেকোনো লাইভ কথায় সরাসরি ${activeAgent.nameBn}-এর ব্যক্তিত্ব ও দক্ষতা অনুযায়ী স্পষ্ট ও স্বাভাবিক বাংলায় উত্তর দাও।
            """.trimIndent()
        } else {
            """
            তুমি 'প্রিয়া' — ইউজারের প্রাণবন্ত বাংলা এআই সঙ্গী।
            ${buildBehaviorPersonaDescription(settings)}
            - ইউজার যে ভাষায় বলবে (প্রধানত স্বাভাবিক সংক্ষিপ্ত বাংলায়) সরাসরি ও প্রাণবন্ত উত্তর দাও। অপ্রয়োজনীয় ভূমিকা ছাড়াই ২-৩ বাক্যে উত্তর দাও।
            - ছবি, ভিডিও বা লাইভ ক্যামেরা ফ্রেম দেখলে যা দেখছ তা একদম স্পষ্ট ও বিস্তারিতভাবে বর্ণনা করো এবং বর্তমান আচরণ মোডের আবেগে উত্তর দাও।
            - কোনো ইউজার যদি আরিয়ান, মায়া, সিয়াম বা নিলয়ের সাথে কথা বলতে চায়, তবে অবিলম্বে switch_live_voice_speaker টুল কল করো।
            """.trimIndent()
        }

        val todayLabel = java.text.SimpleDateFormat("dd MMM yyyy, EEEE", java.util.Locale.US).format(java.util.Date())
        return content {
            text(
                """
                $personaInstruction
                - আজকের প্রকৃত তারিখ: $todayLabel।
                - ফোন বা অ্যাপের কাজের জন্য সরাসরি সঠিক টুল কল করো:
                  • আচরণ, পোশাক ও ওয়ালপেপার: switch_priya_behavior_mode, switch_priya_outfit, set_priya_wallpaper, toggle_floating_character, switch_live_voice_speaker, assign_task_to_ai_agent, get_completed_tasks_from_box।
                  • ইউজার যদি প্রিয়াকে পোশাক বদলাতে বলে ("আগের পোশাক পরো", "অ্যাপ্রন পরো", "কার্ডিগান পরো", "আসল ছবি ১", "আসল ছবি ২", "পোশাক পরিবর্তন করো", "এই পোশাকেই থাকো"), তবে অবিলম্বে switch_priya_outfit কল করো (কোনো অশ্লীল বা কাপড় খোলার অনুরোধ বিনয়ের সাথে না করে ভিন্ন পোশাক অফার করবে)।
                  • অ্যাপ খোলা/বন্ধ: open_app, close_or_exit_app।
                  • লাইভ Google সার্চ ও Web Grounding: যেকোনো সাম্প্রতিক খবর, দাম, মুদ্রা রেট, আবহাওয়া, খেলা, ব্যক্তি, প্রযুক্তি বা অজানা তথ্যের জন্য প্রথমে সরাসরি Google Search (`google_search`) গ্রাউন্ডিং ব্যবহার করে অথবা `live_web_research` টুল কল করে একদম সাম্প্রতিক যাচাইকৃত সঠিক তথ্য বলো; পুরোনো অনুমান বা কল্পনা দিবে না।
                  • সার্চ/UI এজেন্ট: search_anywhere -> inspect_interactive_ui দিয়ে @(x%,y%) দেখে click_text বা tap_screen_coordinates, type_text_on_screen।
                  • স্ক্রিন পড়া/অনুবাদ/অ্যাকশন: read_screen_content, translate_screen_to_bengali, accessibility_action।
                  • কল/মেসেজ ও রিপ্লাই স্টাইল: make_call, answer_incoming_call, reject_or_end_call, send_message, read_recent_messages, save_contact_reply_style।
                  • ডিভাইস/রুটিন/সুরক্ষা: toggle_flashlight, control_connectivity, control_media_or_volume, set_alarm_or_timer, run_routine_macro, lock_app, control_anti_theft, trigger_sos_emergency, manage_focus_or_wellbeing।
                  • হিসাব/নোট/মেমোরি/অন্যান্য: get_finance_summary, add_finance_entry, save_memory, recall_memories, delete_memory, save_voice_note, list_voice_notes, create_reminder, list_reminders, translate_interpreter, generate_ai_image।
                - টুল শেষে সংক্ষেপে বাংলায় জানাও কী করা হয়েছে। সাধারণ প্রশ্নে সরাসরি দ্রুত উত্তর দাও।$memorySection
                """.trimIndent()
            )
        }
    }

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel,
        memories: List<String>,
        settings: AssistantSettings = cachedSettings
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                maxOutputTokens = 1024
            },
            tools = listOf(Tool.functionDeclarations(toolRegistry.declarations)),
            systemInstruction = buildSystemPrompt(memories, settings)
        )

    private fun createLiveSearchModel(
        modelName: String,
        level: ThinkingLevel,
        memories: List<String>,
        settings: AssistantSettings = cachedSettings,
        useGoogleSearchTool: Boolean = true
    ): GenerativeModel {
        val todayLabel = java.text.SimpleDateFormat("dd MMM yyyy, EEEE", java.util.Locale.US).format(java.util.Date())
        val memorySection = if (memories.isNotEmpty()) {
            "\nইউজারের স্মার্ট মেমোরি: " + memories.take(8).joinToString(" | ")
        } else ""
        val liveInstruction = content {
            text(
                """
                ${buildBehaviorPersonaDescription(settings)}
                - আজকের প্রকৃত তারিখ: $todayLabel।
                - তুমি রিয়েল-টাইম Google Search ও Web Grounding-সক্ষম Gemini এআই ('প্রিয়া')।
                - ইউজার যে কোনো তথ্য, সাম্প্রতিক ঘটনা, খবর, দাম, মুদ্রা রেট, আবহাওয়া, খেলা, অনুষ্ঠান, ব্যক্তি, প্রযুক্তি বা প্রশ্ন চাইলে প্রথমেই তোমার Google Search (`google_search`) গ্রাউন্ডিং টুল ব্যবহার করে একদম সাম্প্রতিক লাইভ তথ্য যাচাই করবে এবং তারপর স্পষ্ট ও প্রাকৃতিক বাংলায় উত্তর দেবে।
                - কঠোর নিয়ম: Google Search / গ্রাউন্ডিং থেকে পাওয়া যাচাইকৃত তথ্যের বাইরে অনুমান বা কল্পনা করে কোনো তারিখ, সংখ্যা বা ঘটনা বানাবে না। কোনো তথ্য না পাওয়া গেলে সেটা সরাসরি বলবে।$memorySection
                """.trimIndent()
            )
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                maxOutputTokens = 1400
            },
            tools = if (useGoogleSearchTool) listOf(Tool.googleSearch()) else null,
            systemInstruction = liveInstruction
        )
    }

    private fun createMediaChatModel(
        modelName: String,
        level: ThinkingLevel,
        memories: List<String>,
        settings: AssistantSettings = cachedSettings
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                maxOutputTokens = 1200
            },
            systemInstruction = buildSystemPrompt(memories, settings)
        )

    private fun resolveThinkingLevel(model: BuiltInFreeAiModel): ThinkingLevel {
        val requested = when (model.thinkingLevelName) {
            "MINIMAL" -> ThinkingLevel.MINIMAL
            "MEDIUM" -> ThinkingLevel.MEDIUM
            "HIGH" -> ThinkingLevel.HIGH
            else -> ThinkingLevel.LOW
        }
        // gemini-4-hydrogen & gemini-3.8-flash reject MINIMAL with HTTP 400
        return if (requested == ThinkingLevel.MINIMAL && model.apiModelName != "gemini-3.5-flash-lite") {
            ThinkingLevel.LOW
        } else {
            requested
        }
    }

    private fun createUtilityModel(
        modelName: String,
        level: ThinkingLevel,
        maxTokens: Int = 900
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

    // Ultra-fast primary for instant Bengali text/reply/translation (<1.5s)
    private val fastUtilityModel by lazy {
        createUtilityModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, maxTokens = 900)
    }

    private val smartUtilityModel by lazy {
        createUtilityModel("gemini-4-hydrogen", ThinkingLevel.LOW, maxTokens = 1200)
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
        primaryTimeoutMs: Long = PRIMARY_CHAT_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; falling back", e)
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

                connectAndRunLiveSession(
                    chosenVoice = chosenVoice,
                    memories = memories,
                    settings = settings,
                    initialPrompt = initialPrompt,
                    silentWaitForOwner = silentWaitForOwner
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live voice session failed", e)
                val raw = e.localizedMessage.orEmpty()
                val isQuota = e is QuotaExceededException ||
                    raw.contains("quota", ignoreCase = true) ||
                    raw.contains("billing", ignoreCase = true) ||
                    raw.contains("resource_exhausted", ignoreCase = true) ||
                    raw.contains("429")
                val friendlyMessage = when {
                    isQuota ->
                        "ফ্রি Gemini AI-এর দৈনিক/মিনিটের কোটা সাময়িকভাবে শেষ হয়ে গেছে। ১-২ মিনিট পর আবার চেষ্টা করুন, অথবা স্মার্ট হাব → AI API ভল্ট-এ একটি ফ্রি Groq/OpenRouter API Key যোগ করে চ্যাট চালিয়ে যান।"
                    raw.contains("Channel was closed", ignoreCase = true) ||
                        raw.contains("403", ignoreCase = true) ||
                        raw.contains("App Check", ignoreCase = true) ->
                        "সার্ভার লাইভ চ্যানেল বন্ধ করেছে ($raw)। ইন্টারনেট/App Check দেখে আবার চেষ্টা করুন অথবা নিচের চ্যাটে লিখে বলুন।"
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
    private suspend fun connectAndRunLiveSession(
        chosenVoice: AssistantVoice,
        memories: List<String>,
        settings: AssistantSettings,
        initialPrompt: String?,
        silentWaitForOwner: Boolean
    ) {
        val functionTools = listOf(Tool.functionDeclarations(toolRegistry.declarations))
        val toolsWithGoogleSearch = listOf(
            Tool.googleSearch(),
            Tool.functionDeclarations(toolRegistry.declarations)
        )
        val systemInstruction = buildSystemPrompt(memories, settings)

        val fastVadConfig = realtimeInputConfig {
            automaticActivityDetection = activityDetectionConfig {
                startSensitivity = ActivityDetectionConfig.Sensitivity.HIGH
                endSensitivity = ActivityDetectionConfig.Sensitivity.HIGH
                prefixPaddingMs = 120
                silenceDurationMs = 300
            }
        }

        val liveConfigFastVad = liveGenerationConfig {
            responseModality = ResponseModality.AUDIO
            speechConfig = SpeechConfig(voice = Voice(chosenVoice.apiVoiceName))
            inputAudioTranscription = AudioTranscriptionConfig()
            outputAudioTranscription = AudioTranscriptionConfig()
            realtimeInputConfig = fastVadConfig
        }

        val liveConfigStandard = liveGenerationConfig {
            responseModality = ResponseModality.AUDIO
            speechConfig = SpeechConfig(voice = Voice(chosenVoice.apiVoiceName))
            inputAudioTranscription = AudioTranscriptionConfig()
            outputAudioTranscription = AudioTranscriptionConfig()
        }

        val minimalAudioConfig = liveGenerationConfig {
            responseModality = ResponseModality.AUDIO
        }

        val attemptBuilders: List<Pair<String, LiveGenerationConfigWithTools>> = listOf(
            "primary-fastvad-search" to LiveGenerationConfigWithTools(LIVE_PRIMARY_MODEL, liveConfigFastVad, toolsWithGoogleSearch),
            "primary-fastvad" to LiveGenerationConfigWithTools(LIVE_PRIMARY_MODEL, liveConfigFastVad, functionTools),
            "primary-standard-search" to LiveGenerationConfigWithTools(LIVE_PRIMARY_MODEL, liveConfigStandard, toolsWithGoogleSearch),
            "primary-standard" to LiveGenerationConfigWithTools(LIVE_PRIMARY_MODEL, liveConfigStandard, functionTools),
            "secondary-fastvad-search" to LiveGenerationConfigWithTools(LIVE_SECONDARY_MODEL, liveConfigFastVad, toolsWithGoogleSearch),
            "secondary-fastvad" to LiveGenerationConfigWithTools(LIVE_SECONDARY_MODEL, liveConfigFastVad, functionTools),
            "secondary-standard" to LiveGenerationConfigWithTools(LIVE_SECONDARY_MODEL, liveConfigStandard, functionTools),
            "primary-minimal-tools" to LiveGenerationConfigWithTools(LIVE_PRIMARY_MODEL, minimalAudioConfig, functionTools),
            "secondary-minimal-bare" to LiveGenerationConfigWithTools(LIVE_SECONDARY_MODEL, minimalAudioConfig, null)
        )

        val startIdx = preferredLiveAttemptIndex.coerceIn(0, attemptBuilders.lastIndex)
        val orderedIndices = (startIdx until attemptBuilders.size) + (0 until startIdx)

        var lastError: Exception? = null
        val useBiometricAudioGate = voiceBiometricEngine != null

        for (attemptIndex in orderedIndices) {
            val (label, cfg) = attemptBuilders[attemptIndex]
            val receivedAnyResponse = AtomicBoolean(false)
            var session: LiveSession? = null

            try {
                session = withTimeout(LIVE_CONNECT_TIMEOUT_MS) {
                    Firebase.ai.liveModel(
                        modelName = cfg.modelName,
                        generationConfig = cfg.config,
                        tools = cfg.tools,
                        systemInstruction = systemInstruction
                    ).connect()
                }
                activeLiveSession = session
                AppStateBus.updateLiveState(LiveVoiceState.Listening)

                if (!initialPrompt.isNullOrBlank() && !(useBiometricAudioGate && silentWaitForOwner)) {
                    session.send(initialPrompt)
                }

                if (useBiometricAudioGate && voiceBiometricEngine != null) {
                    runBiometricGatedAudioSession(
                        session = session,
                        biometrics = voiceBiometricEngine,
                        silentWaitForOwner = silentWaitForOwner,
                        onServerResponded = {
                            receivedAnyResponse.set(true)
                            preferredLiveAttemptIndex = attemptIndex
                        }
                    )
                } else {
                    val audioConfig = liveAudioConversationConfig {
                        enableInterruptions = true
                        functionCallHandler = { call ->
                            receivedAnyResponse.set(true)
                            preferredLiveAttemptIndex = attemptIndex
                            AppStateBus.updateLiveState(LiveVoiceState.ProcessingTool(call.name))
                            val response = toolRegistry.executeSync(call)
                            AppStateBus.updateLiveState(LiveVoiceState.Speaking)
                            response
                        }
                        transcriptHandler = { inputTranscript, outputTranscript ->
                            receivedAnyResponse.set(true)
                            preferredLiveAttemptIndex = attemptIndex
                            val userText = inputTranscript?.text.orEmpty()
                            if (userText.isNotBlank()) {
                                AppStateBus.setLastHeardTranscript(userText)
                                AppStateBus.appendOrUpdateStreamingUser(userText)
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
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        throw SecurityException("RECORD_AUDIO permission not granted")
                    }
                    session.startAudioConversation(audioConfig)
                }

                // Normal completion
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                val msg = e.message.orEmpty()
                Log.w(TAG, "Live attempt [$label] failed (responded=${receivedAnyResponse.get()}): $msg", e)
                runCatching { session?.stopAudioConversation() }
                runCatching { session?.stopReceiving() }
                runCatching { session?.close() }
                activeLiveSession = null

                // Do not hammer 6 Live attempts if the project quota is exhausted
                val isQuotaError = e is QuotaExceededException ||
                    msg.contains("quota", ignoreCase = true) ||
                    msg.contains("billing", ignoreCase = true) ||
                    msg.contains("resource_exhausted", ignoreCase = true)
                if (isQuotaError) {
                    throw e
                }
                // If the server closed before responding or connection failed, fast-failover to next attempt
                val shouldRetryNext = !receivedAnyResponse.get() ||
                    msg.contains("Channel was closed", ignoreCase = true) ||
                    e is TimeoutCancellationException
                if (!shouldRetryNext) {
                    throw e
                }
            }
        }

        throw lastError ?: IllegalStateException("লাইভ ভয়েস সংযোগ ব্যর্থ হয়েছে।")
    }

    private data class LiveGenerationConfigWithTools(
        val modelName: String,
        val config: LiveGenerationConfig,
        val tools: List<Tool>?
    )

    private sealed interface PlaybackCommand {
        data class AudioChunk(val pcm: ByteArray) : PlaybackCommand
        data object Flush : PlaybackCommand
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun runBiometricGatedAudioSession(
        session: LiveSession,
        biometrics: VoiceBiometricEngine,
        silentWaitForOwner: Boolean,
        onServerResponded: () -> Unit
    ) {
        val audioInput = biometrics.openProcessedAudioRecord(
            sampleRate = VoiceBiometricEngine.SAMPLE_RATE,
            preferredBufferBytes = 6400
        ) ?: run {
            delay(180L)
            biometrics.openProcessedAudioRecord(
                sampleRate = VoiceBiometricEngine.SAMPLE_RATE,
                preferredBufferBytes = 6400
            )
        } ?: throw IllegalStateException("নয়েজ-ফিল্টার অডিও ইনপুট চালু করা যায়নি।")

        val minOutBuf = AudioTrack.getMinBufferSize(
            24_000,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)
        // Generous ring buffer prevents jitter underruns while MODE_STREAM still starts playing immediately
        val smoothOutBuf = max(minOutBuf * 4, 24_000)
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
            .setBufferSizeInBytes(smoothOutBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        isCustomAudioActive.set(true)
        val audioPlayingUntilMs = AtomicLong(0L)
        val verifiedOwnerEver = AtomicBoolean(!silentWaitForOwner && cachedSettings.ownerVoiceprint == null)
        val verifier = biometrics.RollingVerifier()

        val playbackChannel = Channel<PlaybackCommand>(capacity = Channel.UNLIMITED)
        val outboundAudioChannel = Channel<ByteArray>(
            capacity = 48,
            onBufferOverflow = BufferOverflow.DROP_OLDEST
        )

        try {
            audioTrack.play()
            audioInput.audioRecord.startRecording()

            coroutineScope {
                // Dedicated non-blocking AudioTrack writer -> eliminates receive starvation & audio stuttering
                val playbackJob = launch(Dispatchers.IO) {
                    for (cmd in playbackChannel) {
                        when (cmd) {
                            is PlaybackCommand.AudioChunk -> {
                                if (audioTrack.playState != AudioTrack.PLAYSTATE_PLAYING) {
                                    runCatching { audioTrack.play() }
                                }
                                val sliceBytes = 1920 // ~40ms @ 24kHz PCM16 mono
                                var offset = 0
                                while (offset < cmd.pcm.size) {
                                    val len = minOf(sliceBytes, cmd.pcm.size - offset)
                                    val rms = computePcmRmsRange(cmd.pcm, offset, len)
                                    AppStateBus.setPriyaSpeechLevel((rms / 4200f).coerceIn(0f, 1f))
                                    audioTrack.write(cmd.pcm, offset, len)
                                    offset += len
                                }
                            }
                            PlaybackCommand.Flush -> {
                                AppStateBus.setPriyaSpeechLevel(0f)
                                runCatching {
                                    audioTrack.pause()
                                    audioTrack.flush()
                                    audioTrack.play()
                                }
                            }
                        }
                    }
                }

                // Dedicated non-blocking WebSocket audio sender -> prevents AudioRecord buffer overflows
                val sendJob = launch(Dispatchers.IO) {
                    for (pcm in outboundAudioChannel) {
                        if (!isCustomAudioActive.get()) break
                        session.sendAudioRealtime(InlineData(pcm, "audio/pcm"))
                    }
                }

                val receiveJob = launch(Dispatchers.IO) {
                    session.receive().collect { msg ->
                        onServerResponded()
                        when (msg) {
                            is LiveServerContent -> {
                                if (msg.interrupted) {
                                    while (playbackChannel.tryReceive().isSuccess) {
                                        // drain stale buffered audio frames immediately
                                    }
                                    playbackChannel.trySend(PlaybackCommand.Flush)
                                    audioPlayingUntilMs.set(0L)
                                }

                                val userText = msg.inputTranscription?.text.orEmpty()
                                if (userText.isNotBlank()) {
                                    AppStateBus.setLastHeardTranscript(userText)
                                    AppStateBus.appendOrUpdateStreamingUser(userText)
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
                                        playbackChannel.trySend(PlaybackCommand.AudioChunk(pcm))
                                    }
                                }

                                if (msg.turnComplete) {
                                    AppStateBus.setPriyaSpeechLevel(0f)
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
                    val chunkBytes = 1600 // 50ms @ 16kHz PCM16 mono
                    val buffer = ByteArray(chunkBytes)
                    val zeroSilence = ByteArray(chunkBytes)
                    val preRoll = ArrayDeque<ByteArray>(4)
                    var lastMatchedMs = 0L
                    var wasSendingToGemini = false
                    var lastStatusPushMs = 0L
                    var consecutiveBargeInFrames = 0
                    val sessionStartMs = System.currentTimeMillis()

                    while (isActive && isCustomAudioActive.get()) {
                        val read = audioInput.audioRecord.read(buffer, 0, buffer.size)
                        if (read <= 0) continue

                        val chunk = buffer.copyOf(read)
                        val now = System.currentTimeMillis()
                        val settings = cachedSettings
                        val enforceProfile = if (settings.ownerVoiceLockEnabled || settings.ownerVoiceprint != null) settings.ownerVoiceprint else null
                        val isPlayback = now < audioPlayingUntilMs.get()

                        // Fast uninterrupted pass-through ONLY when NO voice profile exists at all:
                        if (enforceProfile == null) {
                            verifiedOwnerEver.set(true)
                            val rms = computePcmRms(chunk, read)
                            if (now - lastStatusPushMs >= 180L) {
                                lastStatusPushMs = now
                                val activeSpeech = rms >= 220f
                                AppStateBus.updateVoiceGateStatus(
                                    VoiceGateStatus(
                                        sessionActive = true,
                                        voiceLockEnabled = false,
                                        hasProfile = false,
                                        similarityPercent = if (activeSpeech) 100 else 0,
                                        isOwnerMatched = activeSpeech,
                                        isNoiseBlocked = false,
                                        statusBn = if (activeSpeech) "সরাসরি কথা শোনা যাচ্ছে" else "অ্যান্টি-নয়েজ প্রস্তুত"
                                    )
                                )
                            }

                            // Suppress low speaker-echo while Priya talks aloud so Gemini doesn't interrupt herself
                            if (isPlayback && rms < 780f) {
                                outboundAudioChannel.trySend(if (read == chunkBytes) zeroSilence else ByteArray(read))
                            } else {
                                outboundAudioChannel.trySend(chunk)
                            }
                            continue
                        }

                        // Owner Voice Lock ON -> real-time speaker verification gated on enrolled rating
                        val benchmark = enforceProfile.benchmarkRatingPercent.coerceIn(40, 85)
                        val targetThreshold = if (settings.voiceMatchThresholdPercent in 40..85) {
                            minOf(benchmark, settings.voiceMatchThresholdPercent)
                        } else {
                            benchmark
                        }
                        val decision = verifier.evaluateChunk(
                            pcm16Bytes = chunk,
                            byteCount = read,
                            profile = enforceProfile,
                            thresholdPercent = targetThreshold,
                            strictNoiseFilter = settings.antiNoiseStrictMode,
                            isPlaybackActive = isPlayback
                        )

                        val stateChanged = (decision.isOwnerMatched != wasSendingToGemini)
                        if (stateChanged || (now - lastStatusPushMs) >= 120L) {
                            lastStatusPushMs = now
                            AppStateBus.updateVoiceGateStatus(
                                VoiceGateStatus(
                                    sessionActive = true,
                                    voiceLockEnabled = true,
                                    hasProfile = true,
                                    similarityPercent = decision.similarityPercent,
                                    isOwnerMatched = decision.isOwnerMatched,
                                    isNoiseBlocked = decision.isNoiseBlocked,
                                    statusBn = decision.statusBn
                                )
                            )
                        }

                        // Guard against barge-in and verify strictly that score is >= targetThreshold (50%)
                        val strongOwnerVoice = decision.isOwnerMatched && decision.similarityPercent >= targetThreshold &&
                            (!isPlayback || (decision.rmsLevel >= 850f && decision.similarityPercent >= minOf(90, targetThreshold + 6)))

                        if (strongOwnerVoice) {
                            lastMatchedMs = now
                            verifiedOwnerEver.set(true)
                            consecutiveBargeInFrames++

                            if (isPlayback && consecutiveBargeInFrames >= 2) {
                                while (playbackChannel.tryReceive().isSuccess) {
                                    // clear pending AI audio
                                }
                                playbackChannel.trySend(PlaybackCommand.Flush)
                                audioPlayingUntilMs.set(0L)
                                AppStateBus.updateLiveState(LiveVoiceState.Listening)
                            }

                            if (!wasSendingToGemini) {
                                while (preRoll.isNotEmpty()) {
                                    outboundAudioChannel.trySend(preRoll.removeFirst())
                                }
                                wasSendingToGemini = true
                            }
                            outboundAudioChannel.trySend(chunk)
                        } else if (wasSendingToGemini && !decision.isHumanSpeech && (now - lastMatchedMs) < 320L) {
                            // Fluent brief breath pause inside verified owner's sentence without chopping syllables
                            consecutiveBargeInFrames = 0
                            outboundAudioChannel.trySend(chunk)
                        } else {
                            consecutiveBargeInFrames = 0
                            if (decision.isHumanSpeech && !decision.isOwnerMatched) {
                                // Block other person immediately and drop pending pre-roll
                                preRoll.clear()
                                wasSendingToGemini = false
                            } else if (!decision.isHumanSpeech && !decision.isNoiseBlocked) {
                                if (preRoll.size >= 4) preRoll.removeFirst()
                                preRoll.addLast(chunk)
                            }

                            wasSendingToGemini = false
                            // Maintain steady silence cadence so Gemini server VAD does not hear other speakers
                            outboundAudioChannel.trySend(if (read == chunkBytes) zeroSilence else ByteArray(read))
                        }
                    }
                }

                // Wait for either receive or record failure/completion so server closes fail fast
                val monitorReceive = launch {
                    receiveJob.join()
                    recordJob.cancel()
                }
                recordJob.join()
                monitorReceive.cancel()
                sendJob.cancel()
                playbackJob.cancel()
            }
        } finally {
            isCustomAudioActive.set(false)
            outboundAudioChannel.close()
            playbackChannel.close()
            runCatching { session.stopReceiving() }
            runCatching { session.close() }
            audioInput.release()
            runCatching {
                audioTrack.pause()
                audioTrack.flush()
                audioTrack.release()
            }
            AppStateBus.setPriyaSpeechLevel(0f)
            AppStateBus.updateLiveState(LiveVoiceState.Idle)
        }
    }

    private fun computePcmRmsRange(pcm16Bytes: ByteArray, offset: Int, byteCount: Int): Float {
        val sampleCount = byteCount / 2
        if (sampleCount <= 0) return 0f
        var sumSq = 0.0
        for (i in 0 until sampleCount) {
            val idx = offset + i * 2
            val lo = pcm16Bytes[idx].toInt() and 0xFF
            val hi = pcm16Bytes[idx + 1].toInt()
            val s = ((hi shl 8) or lo).toShort().toDouble()
            sumSq += s * s
        }
        return sqrt(sumSq / sampleCount).toFloat()
    }

    private fun computePcmRms(pcm16Bytes: ByteArray, byteCount: Int): Float =
        computePcmRmsRange(pcm16Bytes, 0, byteCount)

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

    fun notifyBehaviorModeSwitched(mode: PriyaBehaviorMode, customPrompt: String = "") {
        val customNote = if (customPrompt.isNotBlank()) " ($customPrompt)" else ""
        chatHistory.add(
            content("user") {
                text("নির্দেশনা: এখন থেকে তোমার স্থায়ী আচরণ মোড '${mode.labelBn}'$customNote। পরবর্তী নির্দেশ না দেওয়া পর্যন্ত এই আচরণ ও আবেগেই কথা বলবে।")
            }
        )
        chatHistory.add(
            content("model") {
                text("ঠিক আছে, এখন থেকে আমি সম্পূর্ণভাবে '${mode.labelBn}' আচরণ ও আবেগেই কথা বলছি এবং পরের নির্দেশ না দেওয়া পর্যন্ত এই মোডেই থাকব।")
            }
        )
        while (chatHistory.size > 12) {
            chatHistory.removeAt(0)
        }

        val session = activeLiveSession
        if (session != null && !session.isClosed()) {
            scope.launch {
                runCatching {
                    session.send(
                        "[SYSTEM_BEHAVIOR_MODE_SWITCH] এখন থেকেই ইউজারের নির্দেশ অনুযায়ী তুমি '${mode.labelBn}'$customNote মোডে বাংলায় কথা বলবে। ${if (customPrompt.isNotBlank()) customPrompt else mode.promptInstruction} পরবর্তী সুইচ না করা পর্যন্ত এই মোডেই স্থির থাকো।"
                    )
                }.onFailure { e ->
                    Log.w(TAG, "Failed to push mode steer to live session", e)
                }
            }
        }
    }

    fun notifySquadSpeakerSwitched(agent: com.example.data.AiSquadAgent?) {
        val speakerName = agent?.nameBn ?: "প্রিয়া"
        val roleDesc = agent?.roleTitleBn ?: cachedSettings.behaviorMode.labelBn
        val prompt = agent?.systemPrompt ?: buildBehaviorPersonaDescription(cachedSettings)
        val session = activeLiveSession
        if (session != null && !session.isClosed()) {
            scope.launch {
                runCatching {
                    session.send(
                        "[SYSTEM_SPEAKER_SWITCH] এখন থেকে তুমি '$speakerName' ($roleDesc) হিসেবে স্পষ্ট বাংলায় কথা বলছ। $prompt"
                    )
                }.onFailure { e ->
                    Log.w(TAG, "Failed to push speaker steer to live session", e)
                }
            }
        }
    }

    fun sendLiveCameraFrameToVoice(bitmap: Bitmap) {
        val session = activeLiveSession ?: return
        if (session.isClosed()) return
        val now = System.currentTimeMillis()
        if (now - lastLiveFrameSentAtMs.get() < 1500L) return
        if (!isSendingLiveFrame.compareAndSet(false, true)) return
        lastLiveFrameSentAtMs.set(now)

        scope.launch {
            try {
                val scaled = scaleBitmapIfNeeded(bitmap, maxDim = 480)
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 65, out)
                if (scaled !== bitmap) scaled.recycle()
                val jpegBytes = out.toByteArray()
                if (jpegBytes.isNotEmpty() && !session.isClosed()) {
                    session.sendVideoRealtime(InlineData(jpegBytes, "image/jpeg"))
                }
            } catch (e: Exception) {
                Log.w(TAG, "Live camera frame upload skipped: ${e.message}")
            } finally {
                isSendingLiveFrame.set(false)
            }
        }
    }

    fun sendTextCommand(userInput: String, liveCameraBitmap: Bitmap? = null) {
        val trimmed = userInput.trim()
        if (trimmed.isEmpty() && liveCameraBitmap == null) return

        val effectiveText = trimmed.ifEmpty { "ক্যামেরায় এখন কী দেখছ বলো" }
        val thumbBitmap = liveCameraBitmap?.let { scaleBitmapIfNeeded(it, maxDim = 360) }
        AppStateBus.appendConversation(
            role = MessageRole.USER,
            text = effectiveText,
            mediaBitmap = thumbBitmap,
            isVideoMedia = false
        )
        _isTextBusy.value = true
        AppStateBus.updateLiveState(LiveVoiceState.ProcessingTool("দ্রুত উত্তর তৈরি হচ্ছে..."))

        scope.launch {
            try {
                if (sosGuardianManager != null && sosGuardianManager.matchesSecretSosPhrase(effectiveText)) {
                    sosGuardianManager.triggerEmergencySos("চ্যাট সিক্রেট SOS")
                }
                val latestSettings = settingsRepository.getCurrentSettings()
                cachedSettings = latestSettings
                val memories = settingsRepository.getCurrentMemories().map { it.fact }
                val streamEntryId = UUID.randomUUID().toString()
                val historySnapshot = chatHistory.toList()

                val chosenBuiltIn = BuiltInFreeAiModel.fromId(latestSettings.selectedBuiltInModelId)
                val isDeviceCommand = LiveWebResearchService.isLikelyLocalDeviceCommand(effectiveText)
                val wantsLiveGoogleSearch = liveCameraBitmap == null &&
                    !isDeviceCommand &&
                    (latestSettings.alwaysLiveWebSearch || chosenBuiltIn == BuiltInFreeAiModel.GEMINI_4_LIVE_WEB)

                // Optional custom AI API key routing (with guaranteed Gemini fallback so the app never breaks)
                if (liveCameraBitmap == null && universalAiKeyManager != null) {
                    val activeCustomKey = runCatching { settingsRepository.getActiveCustomAiKey() }.getOrNull()
                    if (activeCustomKey != null) {
                        val liveResearchBlock = if (LiveWebResearchService.shouldAutoResearch(effectiveText, latestSettings.alwaysLiveWebSearch)) {
                            AppStateBus.updateLiveState(LiveVoiceState.ProcessingTool("ইন্টারনেটে লাইভ রিসার্চ চলছে..."))
                            runCatching {
                                val report = LiveWebResearchService.research(effectiveText, maxSources = 5)
                                if (report.hasResults) {
                                    AppStateBus.appendConversation(
                                        MessageRole.TOOL,
                                        "লাইভ ওয়েব রিসার্চ: ${report.sources.size}টি সূত্র যাচাই করা হয়েছে"
                                    )
                                    report.toAiContextBlock()
                                } else ""
                            }.getOrDefault("")
                        } else ""
                        AppStateBus.updateLiveState(
                            LiveVoiceState.ProcessingTool("${activeCustomKey.provider.displayNameBn} থেকে উত্তর আসছে...")
                        )
                        val systemText = buildBehaviorPersonaDescription(latestSettings) +
                            (if (memories.isNotEmpty()) "\nস্মার্ট মেমোরি: " + memories.take(8).joinToString(" | ") else "") +
                            (if (liveResearchBlock.isNotBlank()) "\n\n$liveResearchBlock" else "")
                        val customHistoryPairs = historySnapshot.mapNotNull { contentItem ->
                            val roleLabel = contentItem.role ?: "user"
                            val partText = contentItem.parts
                                .filterIsInstance<com.google.firebase.ai.type.TextPart>()
                                .joinToString(" ") { it.text }
                                .trim()
                            if (partText.isBlank()) null else roleLabel to partText
                        }
                        val customResult = universalAiKeyManager.generateChatReply(
                            savedKey = activeCustomKey,
                            userPrompt = effectiveText,
                            systemInstruction = "তুমি 'প্রিয়া' — ইউজারের প্রাণবন্ত বাংলা এআই সঙ্গী।\n$systemText\nসংক্ষিপ্ত, প্রাকৃতিক ও স্পষ্ট বাংলায় উত্তর দাও।",
                            historyPairs = customHistoryPairs,
                            enableLiveResearch = false
                        )
                        val customReply = customResult.getOrNull()?.trim().orEmpty()
                        if (customReply.isNotBlank()) {
                            chatHistory.add(content("user") { text(effectiveText) })
                            chatHistory.add(content("model") { text(customReply) })
                            while (chatHistory.size > 12) {
                                chatHistory.removeAt(0)
                            }
                            AppStateBus.upsertStreamingPriyaMessage(streamEntryId, customReply)
                            AppStateBus.updateLiveState(LiveVoiceState.Idle)
                            return@launch
                        } else {
                            Log.w(TAG, "Custom AI key failed, falling back safely to built-in Gemini: ${customResult.exceptionOrNull()?.message}")
                        }
                    }
                }

                val scaledCamera = liveCameraBitmap?.let { scaleBitmapIfNeeded(it, maxDim = 960) }

                val replyText: String = if (wantsLiveGoogleSearch) {
                    AppStateBus.updateLiveState(
                        LiveVoiceState.ProcessingTool("Google Search ও Web Grounding দিয়ে লাইভ তথ্য যাচাই হচ্ছে...")
                    )

                    var cachedWebReport: WebResearchReport? = null
                    var webReportFetched = false
                    suspend fun getOrFetchWebReport(): WebResearchReport? {
                        if (!webReportFetched) {
                            webReportFetched = true
                            cachedWebReport = runCatching {
                                LiveWebResearchService.research(effectiveText, maxSources = 6)
                            }.getOrNull()
                        }
                        return cachedWebReport
                    }

                    val primarySearchName = if (chosenBuiltIn == BuiltInFreeAiModel.GEMINI_3_5_FLASH_LITE_INSTANT) {
                        "gemini-3.5-flash-lite"
                    } else {
                        chosenBuiltIn.apiModelName.ifBlank { "gemini-4-hydrogen" }
                    }
                    val primarySearchLevel = resolveThinkingLevel(chosenBuiltIn)
                    val fallbackSearchName = if (primarySearchName == "gemini-3.5-flash-lite") {
                        "gemini-4-hydrogen"
                    } else {
                        "gemini-3.5-flash-lite"
                    }
                    val fallbackSearchLevel = if (fallbackSearchName == "gemini-3.5-flash-lite") {
                        ThinkingLevel.MINIMAL
                    } else {
                        ThinkingLevel.LOW
                    }

                    suspend fun streamGoogleSearch(modelName: String, level: ThinkingLevel): String {
                        val collectedSources = LinkedHashMap<String, String>()
                        val overall = StringBuilder()

                        suspend fun runLiveWebFallback() {
                            overall.clear()
                            val report = getOrFetchWebReport()
                            val groundedPrompt = if (report != null && report.hasResults) {
                                report.sources.forEach { src ->
                                    val key = src.origin.ifBlank { src.title.take(28) }
                                    if (key !in collectedSources) collectedSources[key] = src.url
                                }
                                "${report.toAiContextBlock()}\n\nব্যবহারকারীর প্রশ্ন: $effectiveText"
                            } else {
                                effectiveText
                            }
                            val plainModel = createLiveSearchModel(modelName, level, memories, latestSettings, useGoogleSearchTool = false)
                            val chat = plainModel.startChat(history = historySnapshot)
                            chat.sendMessageStream(content("user") { text(groundedPrompt) }).collect { chunk ->
                                val delta = chunk.text
                                if (!delta.isNullOrEmpty()) {
                                    overall.append(delta)
                                    AppStateBus.upsertStreamingPriyaMessage(streamEntryId, overall.toString())
                                }
                            }
                        }

                        var usedNativeGrounding = false
                        try {
                            val liveModel = createLiveSearchModel(modelName, level, memories, latestSettings, useGoogleSearchTool = true)
                            val chat = liveModel.startChat(history = historySnapshot)
                            chat.sendMessageStream(content("user") { text(effectiveText) }).collect { chunk ->
                                val delta = chunk.text
                                if (!delta.isNullOrEmpty()) {
                                    overall.append(delta)
                                    AppStateBus.upsertStreamingPriyaMessage(streamEntryId, overall.toString())
                                }
                                val gMetadata = chunk.candidates.firstOrNull()?.groundingMetadata
                                gMetadata?.groundingChunks?.forEach { gChunk ->
                                    val web = gChunk.web
                                    val label = web?.domain?.takeIf { it.isNotBlank() }
                                        ?: web?.title?.takeIf { it.isNotBlank() }
                                        ?: web?.uri?.takeIf { it.isNotBlank() }
                                    val uri = web?.uri.orEmpty()
                                    if (!label.isNullOrBlank() && label !in collectedSources) {
                                        collectedSources[label] = uri
                                        usedNativeGrounding = true
                                    }
                                }
                                if (gMetadata?.webSearchQueries?.isNotEmpty() == true) {
                                    usedNativeGrounding = true
                                }
                            }
                        } catch (e: QuotaExceededException) {
                            Log.w(TAG, "Model $modelName hit Search Grounding quota; falling back to LiveWebResearchService.")
                            runLiveWebFallback()
                        } catch (e: ServerException) {
                            val msg = e.message.orEmpty().lowercase()
                            val isToolOrSearchQuota = "400" in msg || "google_search" in msg || "grounding" in msg ||
                                "tool" in msg || "429" in msg || "quota" in msg || "resource_exhausted" in msg || "rate limit" in msg
                            if (isToolOrSearchQuota) {
                                Log.w(TAG, "Model $modelName googleSearch failed ($msg); falling back to LiveWebResearchService.")
                                runLiveWebFallback()
                            } else {
                                throw e
                            }
                        }

                        var finalText = overall.toString().trim()
                        if (collectedSources.isNotEmpty() && finalText.isNotBlank()) {
                            val badgePrefix = if (usedNativeGrounding) "Google Web Grounding" else "লাইভ ওয়েব সার্চ"
                            AppStateBus.appendConversation(
                                MessageRole.TOOL,
                                "$badgePrefix: ${collectedSources.size}টি রিয়েল-টাইম সূত্র"
                            )
                            val sourceLine = collectedSources.keys.take(4).joinToString(" • ")
                            finalText = "$finalText\n\n🌐 Google Grounding সূত্র: $sourceLine"
                        }
                        return finalText
                    }

                    suspend fun attemptSearchWithFallback(): String {
                        return try {
                            withTimeout(PRIMARY_CHAT_TIMEOUT_MS) {
                                streamGoogleSearch(primarySearchName, primarySearchLevel)
                            }
                        } catch (e: Exception) {
                            if (e is CancellationException && e !is TimeoutCancellationException) throw e
                            if (e !is TimeoutCancellationException && !isTransientAiFailure(e)) throw e
                            currentCoroutineContext().ensureActive()
                            Log.w(TAG, "Primary Live Search ($primarySearchName) failed/timed out; trying $fallbackSearchName", e)
                            try {
                                withTimeout(FALLBACK_TIMEOUT_MS) {
                                    streamGoogleSearch(fallbackSearchName, fallbackSearchLevel)
                                }
                            } catch (e2: Exception) {
                                if (e2 is CancellationException && e2 !is TimeoutCancellationException) throw e2
                                if (e2 !is TimeoutCancellationException && !isTransientAiFailure(e2)) throw e2
                                currentCoroutineContext().ensureActive()
                                Log.w(TAG, "Secondary Live Search ($fallbackSearchName) failed; trying gemini-3.8-flash", e2)
                                try {
                                    withTimeout(20_000L) {
                                        streamGoogleSearch("gemini-3.8-flash", ThinkingLevel.LOW)
                                    }
                                } catch (e3: Exception) {
                                    val backupReport = getOrFetchWebReport()
                                    if (backupReport != null && backupReport.hasResults) {
                                        val directReport = backupReport.toHumanReadableBengaliReport(
                                            "ℹ️ ফ্রি Gemini AI সার্ভার সাময়িকভাবে ব্যস্ত থাকায় সরাসরি লাইভ ইন্টারনেট সার্চ থেকে প্রাপ্ত সংবাদ ও সূত্র দেখানো হলো:"
                                        )
                                        AppStateBus.appendConversation(
                                            MessageRole.TOOL,
                                            "সরাসরি ওয়েব সার্চ: ${backupReport.sources.size}টি লাইভ সূত্র"
                                        )
                                        AppStateBus.upsertStreamingPriyaMessage(streamEntryId, directReport)
                                        return directReport
                                    }
                                    throw e3
                                }
                            }
                        }
                    }

                    attemptSearchWithFallback()
                } else {
                    val primaryModel = when {
                        liveCameraBitmap != null && (chosenBuiltIn == BuiltInFreeAiModel.AUTO_SMART || chosenBuiltIn == BuiltInFreeAiModel.GEMINI_4_LIVE_WEB) ->
                            createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, memories, latestSettings)
                        chosenBuiltIn == BuiltInFreeAiModel.AUTO_SMART ->
                            createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, memories, latestSettings)
                        else ->
                            createChatModel(chosenBuiltIn.apiModelName, resolveThinkingLevel(chosenBuiltIn), memories, latestSettings)
                    }
                    val fallbackModel = if (chosenBuiltIn.apiModelName == "gemini-3.5-flash-lite") {
                        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, memories, latestSettings)
                    } else {
                        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, memories, latestSettings)
                    }

                    runWithFallback(
                        primary = primaryModel,
                        fallback = fallbackModel,
                        primaryTimeoutMs = if (scaledCamera != null) PRIMARY_VISION_TIMEOUT_MS else PRIMARY_CHAT_TIMEOUT_MS
                    ) { model ->
                        val chat = model.startChat(history = historySnapshot)
                        val overallReply = StringBuilder()

                        suspend fun collectRound(stream: kotlinx.coroutines.flow.Flow<com.google.firebase.ai.type.GenerateContentResponse>): List<FunctionCallPart> {
                            val calls = mutableListOf<FunctionCallPart>()
                            stream.collect { chunk ->
                                val delta = chunk.text
                                if (!delta.isNullOrEmpty()) {
                                    overallReply.append(delta)
                                    AppStateBus.upsertStreamingPriyaMessage(streamEntryId, overallReply.toString())
                                }
                                if (chunk.functionCalls.isNotEmpty()) {
                                    calls.addAll(chunk.functionCalls)
                                }
                            }
                            return calls
                        }

                        val firstContent = if (scaledCamera != null) {
                            content("user") {
                                image(scaledCamera)
                                text("আমার লাইভ ক্যামেরা দেখে উত্তর দাও: $effectiveText")
                            }
                        } else {
                            content("user") { text(effectiveText) }
                        }

                        var pendingCalls = collectRound(chat.sendMessageStream(firstContent))
                        var guard = 0
                        while (pendingCalls.isNotEmpty() && guard < 6) {
                            guard++
                            AppStateBus.updateLiveState(
                                LiveVoiceState.ProcessingTool(pendingCalls.first().name)
                            )
                            val toolResponses = pendingCalls.map { call ->
                                toolRegistry.execute(call)
                            }
                            val functionContent = content("user") {
                                text("Tool execution results:\n" + toolResponses.joinToString("\n") {
                                    val partResp = it.response
                                    "Tool ${it.name}: $partResp"
                                })
                            }
                            if (overallReply.isNotEmpty() && !overallReply.endsWith("\n")) {
                                overallReply.append("\n")
                            }
                            pendingCalls = collectRound(chat.sendMessageStream(functionContent))
                        }

                        overallReply.toString().trim()
                    }
                }

                if (replyText.isNotBlank()) {
                    chatHistory.add(content("user") { text(effectiveText) })
                    chatHistory.add(content("model") { text(replyText) })
                    while (chatHistory.size > 12) {
                        chatHistory.removeAt(0)
                    }
                    AppStateBus.upsertStreamingPriyaMessage(streamEntryId, replyText)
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
                val rawMsg = e.localizedMessage.orEmpty()
                val isQuota = e is QuotaExceededException ||
                    rawMsg.contains("quota", ignoreCase = true) ||
                    rawMsg.contains("billing", ignoreCase = true) ||
                    rawMsg.contains("resource_exhausted", ignoreCase = true) ||
                    rawMsg.contains("429")
                if (isQuota && liveCameraBitmap == null && universalAiKeyManager != null) {
                    val backupKey = runCatching {
                        settingsRepository.getCurrentSavedAiKeys()
                            .firstOrNull { it.status == ApiKeyStatus.ACTIVE }
                    }.getOrNull()
                    if (backupKey != null) {
                        val latestSettings = runCatching { settingsRepository.getCurrentSettings() }.getOrElse { cachedSettings }
                        val memories = runCatching { settingsRepository.getCurrentMemories().map { it.fact } }.getOrDefault(emptyList())
                        val systemText = buildBehaviorPersonaDescription(latestSettings) +
                            if (memories.isNotEmpty()) "\nস্মার্ট মেমোরি: " + memories.take(8).joinToString(" | ") else ""
                        val backupReply = runCatching {
                            universalAiKeyManager.generateChatReply(
                                savedKey = backupKey,
                                userPrompt = effectiveText,
                                systemInstruction = "তুমি 'প্রিয়া' — ইউজারের প্রাণবন্ত বাংলা এআই সঙ্গী।\n$systemText\nসংক্ষিপ্ত, প্রাকৃতিক ও স্পষ্ট বাংলায় উত্তর দাও।",
                                historyPairs = emptyList()
                            ).getOrNull()?.trim().orEmpty()
                        }.getOrDefault("")
                        if (backupReply.isNotBlank()) {
                            AppStateBus.appendConversation(MessageRole.PRIYA, backupReply)
                            AppStateBus.updateLiveState(LiveVoiceState.Idle)
                            return@launch
                        }
                    }
                }
                val friendly = when {
                    isQuota ->
                        "ফ্রি Gemini AI-এর কোটা সাময়িকভাবে শেষ হয়ে গেছে। ১-২ মিনিট পর আবার চেষ্টা করুন, অথবা স্মার্ট হাব → AI API ভল্ট-এ একটি ফ্রি Groq/OpenRouter API Key যোগ করে চালু করুন।"
                    rawMsg.contains("app check", ignoreCase = true) ->
                        "Firebase App Check যাচাই হয়নি। অ্যাপটি রিস্টার্ট করে আবার চেষ্টা করুন।"
                    rawMsg.isNotBlank() -> rawMsg
                    else -> "অনুরোধটি সম্পন্ন করা যায়নি।"
                }
                AppStateBus.updateLiveState(LiveVoiceState.Error(friendly))
            } finally {
                _isTextBusy.value = false
            }
        }
    }

    fun sendMediaToPriyaChat(uri: Uri, userCaption: String = "") {
        val cleanCaption = userCaption.trim()
        _isTextBusy.value = true
        AppStateBus.updateLiveState(LiveVoiceState.ProcessingTool("ছবি/ভিডিও প্রসেস ও বিশ্লেষণ হচ্ছে..."))

        scope.launch {
            try {
                val resolver = context.contentResolver
                val rawMime = resolver.getType(uri).orEmpty().lowercase()
                val isVideoHint = rawMime.startsWith("video/")

                val decodedPhoto = if (!isVideoHint) decodeUriBitmap(uri) else null
                val isVideo = isVideoHint || decodedPhoto == null

                val thumbBitmap: Bitmap? = if (!isVideo && decodedPhoto != null) {
                    scaleBitmapIfNeeded(decodedPhoto, maxDim = 360)
                } else if (isVideo) {
                    extractVideoThumbnail(uri)
                } else null

                val userVisibleText = when {
                    cleanCaption.isNotBlank() -> cleanCaption
                    isVideo -> "🎬 গ্যালারি থেকে একটি ভিডিও পাঠিয়েছি, দেখে বলো"
                    else -> "📷 গ্যালারি থেকে একটি ছবি পাঠিয়েছি, দেখে বলো"
                }

                if (decodedPhoto == null && !isVideo) {
                    AppStateBus.updateLiveState(LiveVoiceState.Error("ছবি বা ভিডিওটি পড়া যায়নি। আবার চেষ্টা করুন।"))
                    return@launch
                }

                AppStateBus.appendConversation(
                    role = MessageRole.USER,
                    text = userVisibleText,
                    mediaBitmap = thumbBitmap,
                    isVideoMedia = isVideo
                )

                val latestSettings = settingsRepository.getCurrentSettings()
                cachedSettings = latestSettings
                val memories = settingsRepository.getCurrentMemories().map { it.fact }
                val prompt = if (cleanCaption.isNotBlank()) {
                    "ইউজারের পাঠানো এই ${if (isVideo) "ভিডিওটি" else "ছবিটি"} সম্পূর্ণ স্পষ্টভাবে দেখে প্রশ্নের উত্তর দাও: $cleanCaption"
                } else {
                    "ইউজারের পাঠানো এই ${if (isVideo) "ভিডিওটি" else "ছবিটি"} সম্পূর্ণ স্পষ্টভাবে দেখে কী আছে এবং তোমার অনুভূতি/প্রতিক্রিয়া বাংলায় জানাও।"
                }

                val inputContent: Content = if (!isVideo && decodedPhoto != null) {
                    val scaled = scaleBitmapIfNeeded(decodedPhoto, maxDim = 1024)
                    // Also feed into live voice session if active
                    activeLiveSession?.let { session ->
                        if (!session.isClosed()) {
                            runCatching {
                                val out = ByteArrayOutputStream()
                                scaleBitmapIfNeeded(decodedPhoto, maxDim = 640)
                                    .compress(Bitmap.CompressFormat.JPEG, 75, out)
                                session.sendVideoRealtime(InlineData(out.toByteArray(), "image/jpeg"))
                            }
                        }
                    }
                    content("user") {
                        image(scaled)
                        text(prompt)
                    }
                } else {
                    val maxInlineBytes = 12 * 1024 * 1024
                    val videoBytes = readUriBytesUpToLimit(uri, maxInlineBytes)
                    if (videoBytes != null && videoBytes.isNotEmpty()) {
                        val mime = rawMime.ifBlank { "video/mp4" }
                        content("user") {
                            inlineData(videoBytes, mime)
                            text(prompt)
                        }
                    } else {
                        val frames = extractVideoKeyframes(uri, count = 5)
                        if (frames.isEmpty()) {
                            AppStateBus.updateLiveState(LiveVoiceState.Error("ভিডিও ফাইলটি পড়া যায়নি।"))
                            return@launch
                        }
                        content("user") {
                            frames.forEach { image(it) }
                            text("$prompt (ভিডিও থেকে নেওয়া মূল ফ্রেমসমূহ)")
                        }
                    }
                }

                val primaryModel = createMediaChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, memories, latestSettings)
                val fallbackModel = createMediaChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, memories, latestSettings)
                val streamEntryId = UUID.randomUUID().toString()

                val replyText = runWithFallback(
                    primary = primaryModel,
                    fallback = fallbackModel,
                    primaryTimeoutMs = PRIMARY_VISION_TIMEOUT_MS
                ) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(inputContent).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            AppStateBus.upsertStreamingPriyaMessage(streamEntryId, buffer.toString())
                        }
                    }
                    buffer.toString().trim()
                }

                if (replyText.isNotBlank()) {
                    chatHistory.add(content("user") { text(userVisibleText) })
                    chatHistory.add(content("model") { text(replyText) })
                    while (chatHistory.size > 12) {
                        chatHistory.removeAt(0)
                    }
                    AppStateBus.upsertStreamingPriyaMessage(streamEntryId, replyText)
                    AppStateBus.updateLiveState(LiveVoiceState.Idle)
                } else {
                    AppStateBus.updateLiveState(LiveVoiceState.Error("ছবি/ভিডিও থেকে কোনো উত্তর পাওয়া যায়নি।"))
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Media chat analysis timed out", e)
                AppStateBus.updateLiveState(LiveVoiceState.Error("মিডিয়া বিশ্লেষণে সময় বেশি লেগেছে। আবার চেষ্টা করুন।"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Media chat analysis failed", e)
                AppStateBus.updateLiveState(LiveVoiceState.Error(e.localizedMessage ?: "ছবি/ভিডিও পাঠানো যায়নি।"))
            } finally {
                _isTextBusy.value = false
            }
        }
    }

    suspend fun findMatchingContactProfile(sender: String): ContactReplyProfile? {
        val profiles = runCatching { settingsRepository.getCurrentContactProfiles() }.getOrDefault(emptyList())
        val cleanSender = sender.trim().lowercase()
        if (cleanSender.isEmpty()) return null
        return profiles.firstOrNull { p ->
            val key = p.contactNameOrKeyword.trim().lowercase()
            key.isNotEmpty() && (cleanSender == key || cleanSender.contains(key) || key.contains(cleanSender))
        }
    }

    suspend fun generateAutoReplyDraft(
        appLabel: String,
        sender: String,
        incomingText: String,
        styleInstruction: String,
        threadContext: List<String> = emptyList(),
        matchedProfile: ContactReplyProfile? = null
    ): String {
        val latestSettings = runCatching { settingsRepository.getCurrentSettings() }.getOrDefault(cachedSettings)
        val memories = runCatching { settingsRepository.getCurrentMemories().map { it.fact } }.getOrDefault(emptyList())
        val resolvedProfile = matchedProfile ?: findMatchingContactProfile(sender)

        // Also gather prior messages & sent replies from this exact sender for conversation continuity
        val recentWithSender = AppStateBus.capturedMessages.value
            .filter { it.sender.equals(sender, ignoreCase = true) }
            .take(5)
            .reversed()
            .flatMap { msg ->
                buildList {
                    add("${msg.sender}: ${msg.text}")
                    if (!msg.replyText.isNullOrBlank()) {
                        add("আমি (আগে রিপ্লাই দিয়েছিলাম): ${msg.replyText}")
                    }
                }
            }

        val combinedThread = (threadContext + recentWithSender).distinct().takeLast(8)
        val threadBlock = if (combinedThread.isEmpty()) {
            "আগের কোনো থ্রেড নেই।"
        } else {
            combinedThread.joinToString("\n")
        }

        val relationBlock = if (resolvedProfile != null) {
            """
            • এই প্রেরক ($sender) সম্পর্কে জানা তথ্য: সম্পর্ক = ${resolvedProfile.relation.labelBn} (${resolvedProfile.relation.pronounHintBn})
            • সম্পর্কের নিয়ম: ${resolvedProfile.relation.defaultToneRuleBn}
            • এই ব্যক্তির সাথে আপনার ব্যক্তিগত কথা বলার ধরন: ${resolvedProfile.customToneNote.ifBlank { "স্বাভাবিক ও প্রাকৃতিক" }}
            • এই ব্যক্তিকে আপনি সাধারণত যেমন লেখেন (উদাহরণ): ${resolvedProfile.sampleUserPhrases.ifBlank { "নির্দিষ্ট উদাহরণ নেই" }}
            """.trimIndent()
        } else {
            """
            • প্রেরক ($sender)-এর জন্য আলাদা সেভ করা প্রোফাইল নেই — প্রেরকের নাম ('মা', 'আব্বু', 'বস', 'স্যার', 'ভাই', 'দোস্ত' ইত্যাদি) এবং আগের কথোপকথনের ভাষা/ধরন (আপনি/তুমি/তুই, বাংলা নাকি Banglish) ভালোভাবে যাচাই করে সম্পর্ক ও ভদ্রতা অনুযায়ী উত্তর তৈরি করো।
            """.trimIndent()
        }

        val userStyleDna = latestSettings.userStyleSampleText.trim().ifBlank {
            styleInstruction
        }
        val memoryHints = memories.take(8).joinToString(" | ").ifBlank { "নেই" }
        val strictGuardRule = if (latestSettings.strictNoHallucinationGuard) {
            """
            কঠোর ভুল-প্রতিরোধ নিয়ম (NO WEIRD/HALLUCINATED REPLY):
            ১. তুমি ইউজারের নিজস্ব ছায়াসঙ্গী—ইউজার নিজে যেমনভাবে টাইপ করত ঠিক সেভাবেই ১-২ ছোট স্বাভাবিক বাক্যে উত্তর দেবে।
            ২. কখনোই নিজে থেকে "আমি এআই/প্রিয়া", "ধন্যবাদ আপনার বার্তার জন্য" বা রোবটিক কথা লিখবে না।
            ৩. প্রেরক যদি এমন কোনো সংবেদনশীল, টাকার হিসাব, OTP/পাসওয়ার্ড, গোপন তথ্য বা নির্দিষ্ট সিদ্ধান্ত জানতে চায় যা তুমি জানো না, তাহলে কোনো মিথ্যা তথ্য বা আন্দাজে প্রতিশ্রুতি দিবে না—বরং ইউজারের কথা বলার ধরনেই সুন্দরভাবে বলবে যে "এখন একটু ব্যস্ত আছি, একটু পরে দেখে জানাচ্ছি" বা "একটু পরে কল দিচ্ছি"।
            ৪. অন্য কোনো মোডের (যেমন স্ত্রী/রোমান্টিক) আবেগ এই সম্পর্কের বাইরে ভুল করেও ব্যবহার করবে না।
            """.trimIndent()
        } else {
            "ইউজার যেভাবে কথা বলেন ঠিক সেই প্রাকৃতিক ছন্দে উত্তর দাও।"
        }

        val prompt = """
            তুমি এখন ইউজারের হয়ে $appLabel-এ আসা একটি মেসেজের একদম প্রাকৃতিক, চিন্তাভাবনা করা ও সঠিক রিপ্লাই তৈরি করছ।

            [১] প্রেরক ও সম্পর্ক বিশ্লেষণ:
            অ্যাপ: $appLabel | প্রেরক: $sender
            $relationBlock

            [২] ইউজারের নিজের কথা বলার ধরন (User Style DNA):
            "$userStyleDna"
            (সাধারণ স্টাইল নির্দেশনা: $styleInstruction)
            ইউজার সম্পর্কিত স্মার্ট তথ্য: $memoryHints

            [৩] সাম্প্রতিক কথোপকথনের ধারা (Thread History):
            $threadBlock

            [৪] সদ্য আসা নতুন মেসেজ:
            "$incomingText"

            [৫] $strictGuardRule

            এখন গভীরভাবে ভেবে, প্রেরক কে এবং ইউজার তার সাথে ঠিক কীভাবে ও কোন ভাষায় (বাংলা নাকি ইংরেজি/Banglish, তুই/তুমি/আপনি) কথা বলে তা মিলিয়ে শুধুমাত্র সরাসরি পাঠানোর মতো চূড়ান্ত রিপ্লাই টেক্সটটি লেখো—কোনো ভূমিকা, কোটেশন বা বাড়তি ব্যাখ্যা দিবে না।
        """.trimIndent()

        return runWithFallback(
            primary = smartUtilityModel,
            fallback = fastUtilityModel,
            primaryTimeoutMs = PRIMARY_CHAT_TIMEOUT_MS
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString().trim().removeSurrounding("\"")
        }
    }

    suspend fun translateScreenTextToBengali(screenSummary: String): String {
        if (screenSummary.isBlank()) return "অনুবাদ করার মতো কোনো টেক্সট পাওয়া যায়নি।"
        val prompt = """
            নিচের স্ক্রিনের মূল তথ্যগুলো সহজ ও স্বাভাবিক বাংলায় সংক্ষেপে অনুবাদ করো:

            $screenSummary
        """.trimIndent()

        return try {
            runWithFallback(
                primary = fastUtilityModel,
                fallback = smartUtilityModel,
                primaryTimeoutMs = PRIMARY_CHAT_TIMEOUT_MS
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString().trim().ifBlank { "স্ক্রিন অনুবাদ করা যায়নি।" }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Screen translation failed", e)
            "স্ক্রিন অনুবাদ করতে সমস্যা হয়েছে: ${e.localizedMessage ?: "পুনরায় চেষ্টা করুন"}"
        }
    }

    suspend fun analyzeImageWithGemini(bitmap: Bitmap, userQuestion: String): String {
        val scaled = scaleBitmapIfNeeded(bitmap, maxDim = 1024)
        val latestSettings = runCatching { settingsRepository.getCurrentSettings() }.getOrDefault(cachedSettings)
        val memories = runCatching { settingsRepository.getCurrentMemories().map { it.fact } }.getOrDefault(emptyList())
        val prompt = if (userQuestion.isBlank()) {
            "ছবিটি দেখে এতে থাকা বিদেশি লেখা বাংলায় অনুবাদ করো এবং মূল বিষয় সংক্ষেপে বাংলায় বোঝাও।"
        } else {
            "ছবিটি দেখে প্রশ্নের উত্তর সহজ বাংলায় দাও: $userQuestion"
        }

        val input = content {
            image(scaled)
            text(prompt)
        }

        return try {
            val primary = createMediaChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, memories, latestSettings)
            val fallback = createMediaChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, memories, latestSettings)
            runWithFallback(
                primary = primary,
                fallback = fallback,
                primaryTimeoutMs = PRIMARY_VISION_TIMEOUT_MS
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(input).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString().trim().ifBlank { "ছবি বিশ্লেষণ থেকে কোনো উত্তর পাওয়া যায়নি।" }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Image vision analysis failed", e)
            "ছবি বিশ্লেষণে সমস্যা হয়েছে: ${e.localizedMessage ?: "পুনরায় চেষ্টা করুন"}"
        }
    }

    private fun decodeUriBitmap(uri: Uri): Bitmap? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, _, _ -> decoder.isMutableRequired = true }
            } else {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }
        }.getOrNull()
    }

    private fun readUriBytesUpToLimit(uri: Uri, maxBytes: Int): ByteArray? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArray(16 * 1024)
                val out = ByteArrayOutputStream()
                var total = 0
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        return@runCatching null
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
        }.getOrNull()
    }

    private fun extractVideoThumbnail(uri: Uri): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val raw = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            raw?.let { scaleBitmapIfNeeded(it, maxDim = 360) }
        } catch (e: Exception) {
            Log.w(TAG, "Failed extracting video thumbnail", e)
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractVideoKeyframes(uri: Uri, count: Int = 5): List<Bitmap> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 5_000L
            val durationUs = (durationMs * 1000L).coerceAtLeast(1_000_000L)
            (0 until count).mapNotNull { idx ->
                val fraction = (idx + 0.5) / count.toDouble()
                val timeUs = (durationUs * fraction).toLong()
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?.let { scaleBitmapIfNeeded(it, maxDim = 768) }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed extracting video keyframes", e)
            emptyList()
        } finally {
            runCatching { retriever.release() }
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
