package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.AssistantSettingsRepository
import com.example.data.ImageGenUiState
import com.example.data.VideoCrewAgentStatus
import com.example.data.VideoCrewDeliverable
import com.example.data.VideoCrewRole
import com.example.data.VideoStudioCharacterVoice
import com.example.data.VideoStudioProject
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileOutputStream

private const val TAG = "VideoStudioEngine"
private const val PRIMARY_TIMEOUT_MS = 22_000L
private const val FALLBACK_TIMEOUT_MS = 30_000L

class VideoStudioEngine(
    private val context: Context,
    private val settingsRepository: AssistantSettingsRepository,
    private val universalAiKeyManager: UniversalAiKeyManager,
    private val imageGenerator: PriyaImageGenerator
) {
    private val transientHttpRegex = Regex("\\b(?:429|503|504)\\b")
    private val nonTransientHttpRegex = Regex("\\b(?:400|401|403)\\b")
    private val transientPhrases = listOf(
        "unavailable", "overloaded", "high demand", "resource exhausted",
        "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
    )

    private val voiceTonePresets = listOf(
        Triple(0.86f, 0.96f, "গম্ভীর কণ্ঠ"),
        Triple(1.14f, 1.04f, "উজ্জ্বল কণ্ঠ"),
        Triple(1.00f, 1.00f, "ন্যাচারাল ন্যারেটর"),
        Triple(1.24f, 1.10f, "উচ্ছ্বসিত তরুণ কণ্ঠ"),
        Triple(0.78f, 0.92f, "গভীর নাটকীয় কণ্ঠ"),
        Triple(1.08f, 1.08f, "দ্রুত এনার্জেটিক কণ্ঠ")
    )

    suspend fun runAgent(
        project: VideoStudioProject,
        role: VideoCrewRole,
        correctionNote: String? = null,
        sharedResearchContext: String = ""
    ): Result<VideoCrewDeliverable> = withContext(Dispatchers.IO) {
        try {
            val existing = project.deliverableFor(role)
            val researchBlock = if (sharedResearchContext.isNotBlank()) {
                sharedResearchContext
            } else if (role.needsLiveResearch) {
                runCatching {
                    val report = LiveWebResearchService.research("${project.topic} ${project.platform.labelBn}", maxSources = 4)
                    if (report.hasResults) report.toAiContextBlock() else ""
                }.getOrDefault("")
            } else ""

            val scriptSnippet = project.deliverableFor(VideoCrewRole.SCRIPT_DIRECTOR)
                .outputText.take(1200)
            val characterSnippet = project.deliverableFor(VideoCrewRole.CHARACTER_DESIGNER)
                .outputText.take(700)
            val trendSnippet = project.deliverableFor(VideoCrewRole.TREND_RESEARCHER)
                .outputText.take(700)

            val systemInstruction = buildString {
                append(role.systemPrompt)
                append("\nসব সময় স্পষ্ট, গোছানো ও প্রাকৃতিক বাংলায় উত্তর দেবে। অপ্রয়োজনীয় ভূমিকা এড়িয়ে সরাসরি প্রোডাকশন-রেডি আউটপুট দাও।")
                if (researchBlock.isNotBlank()) {
                    append("\n\n").append(researchBlock)
                }
            }

            val userPrompt = buildString {
                appendLine("প্রজেক্ট শিরোনাম: ${project.title}")
                appendLine("ভিডিও টপিক / আইডিয়া: ${project.topic}")
                appendLine("প্ল্যাটফর্ম: ${project.platform.labelBn}")
                appendLine("নির্ধারিত দৈর্ঘ্য: ${project.durationSeconds} সেকেন্ড")
                appendLine("ভিডিওর মুড/স্টাইল: ${project.styleMoodBn}")
                appendLine("চরিত্র সংখ্যা: ${project.characterCount} জন")

                if (project.referenceBlueprintBn.isNotBlank()) {
                    appendLine("\n=== রেফারেন্স ভিডিও ব্লুপ্রিন্ট (এই স্টাইলটি অনুসরণ করো) ===")
                    if (project.referenceVideoUrl.isNotBlank()) {
                        appendLine("রেফারেন্স লিংক: ${project.referenceVideoUrl}")
                    }
                    appendLine(project.referenceBlueprintBn.take(1100))
                    val myBrief = project.referenceBriefFor(role)
                    if (myBrief.isNotBlank()) {
                        appendLine("\n>>> তোমার (${role.nameBn}) জন্য বিশেষ দায়িত্ব:")
                        appendLine(myBrief)
                    }
                }

                if (role != VideoCrewRole.TREND_RESEARCHER && trendSnippet.isNotBlank()) {
                    appendLine("\n[রিসার্চারের তথ্য]\n$trendSnippet")
                }
                if (role != VideoCrewRole.SCRIPT_DIRECTOR && scriptSnippet.isNotBlank()) {
                    appendLine("\n[স্ক্রিপ্ট ডিরেক্টরের মূল স্ক্রিপ্ট]\n$scriptSnippet")
                }
                if (role != VideoCrewRole.CHARACTER_DESIGNER && characterSnippet.isNotBlank() &&
                    (role == VideoCrewRole.ANIMATION_DIRECTOR || role == VideoCrewRole.VOICEOVER_DIRECTOR || role == VideoCrewRole.MULTI_VOICE_ACTOR || role == VideoCrewRole.THUMBNAIL_DESIGNER)
                ) {
                    appendLine("\n[ক্যারেক্টার ডিজাইন]\n$characterSnippet")
                }

                if (!correctionNote.isNullOrBlank()) {
                    appendLine("\n=== ডিরেক্টর (ইউজারের) ভুল সংশোধনের নির্দেশনা ===")
                    appendLine("আগের আউটপুট:")
                    appendLine(existing.outputText.ifBlank { "(আগে কিছু তৈরি হয়নি)" })
                    appendLine()
                    appendLine("ইউজারের নির্দেশিত ভুল / পরিবর্তন:")
                    appendLine(correctionNote.trim())
                    appendLine("অনুগ্রহ করে এই ভুলটি সম্পূর্ণভাবে ঠিক করে নতুন ও উন্নত চূড়ান্ত সংস্করণ দাও।")
                }
            }

            val outputText = runAiText(
                systemInstruction = systemInstruction,
                userPrompt = userPrompt,
                useSearchGrounding = role.needsLiveResearch
            )

            val isFix = !correctionNote.isNullOrBlank()
            Result.success(
                VideoCrewDeliverable(
                    roleId = role.id,
                    status = if (isFix) VideoCrewAgentStatus.FIXED else VideoCrewAgentStatus.DONE,
                    outputText = outputText,
                    errorText = "",
                    revisionCount = if (isFix) existing.revisionCount + 1 else existing.revisionCount,
                    lastFeedbackNote = correctionNote?.trim().orEmpty(),
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Video crew agent ${role.id} failed", e)
            Result.failure(Exception(formatFriendlyErrorBn(e)))
        }
    }

    /**
     * Routes a general director mistake/feedback note to the exact responsible AI crew agent(s).
     */
    fun detectTargetRolesForCorrection(feedback: String): List<VideoCrewRole> {
        val lower = feedback.lowercase()
        val matched = mutableListOf<VideoCrewRole>()

        if (listOf("থাম্বনেইল", "থাম নে", "থামনেল", "thumbnail", "পোস্টার", "কভার", "রঙ", "টেক্সট").any { it in lower }) {
            matched.add(VideoCrewRole.THUMBNAIL_DESIGNER)
        }
        if (listOf("ক্যারেক্টার", "চরিত্র", "পোশাক", "চেহারা", "character", "look", "face").any { it in lower }) {
            matched.add(VideoCrewRole.CHARACTER_DESIGNER)
        }
        if (listOf("এনিমেশন", "মোশন", "জুম", "ট্রানজিশন", "animation", "motion", "zoom").any { it in lower }) {
            matched.add(VideoCrewRole.ANIMATION_DIRECTOR)
        }
        if (listOf("ভয়েস", "কণ্ঠ", "সংলাপ", "ডায়ালগ", "আবেগ", "voice", "pitch", "dialogue").any { it in lower }) {
            matched.add(VideoCrewRole.VOICEOVER_DIRECTOR)
            matched.add(VideoCrewRole.MULTI_VOICE_ACTOR)
        }
        if (listOf("হুক", "শুরু", "ওপেনিং", "hook", "intro", "first").any { it in lower }) {
            matched.add(VideoCrewRole.HOOK_SPECIALIST)
        }
        if (listOf("স্ক্রিপ্ট", "গল্প", "কথা", "লাইন", "script", "story").any { it in lower }) {
            matched.add(VideoCrewRole.SCRIPT_DIRECTOR)
        }
        if (listOf("এডিট", "কাট", "টাইমলাইন", "b-roll", "edit", "cut", "pacing").any { it in lower }) {
            matched.add(VideoCrewRole.VIDEO_EDITOR)
        }
        if (listOf("স্টোরিবোর্ড", "সিন", "শট", "ক্যামেরা", "scene", "shot", "storyboard").any { it in lower }) {
            matched.add(VideoCrewRole.STORYBOARD_ARTIST)
        }
        if (listOf("মিউজিক", "সাউন্ড", "sfx", "bgm", "গান", "music", "sound").any { it in lower }) {
            matched.add(VideoCrewRole.SOUND_SFX_DESIGNER)
        }
        if (listOf("সাবটাইটেল", "ক্যাপশন", "subtitle", "caption").any { it in lower }) {
            matched.add(VideoCrewRole.CAPTION_WRITER)
        }
        if (listOf("কালার", "লাইট", "উজ্জ্বল", "অন্ধকার", "color", "light").any { it in lower }) {
            matched.add(VideoCrewRole.COLOR_LIGHTING_ARTIST)
        }
        if (listOf("টাইটেল", "seo", "ট্যাগ", "হ্যাশট্যাগ", "ডেসক্রিপশন", "title", "tag").any { it in lower }) {
            matched.add(VideoCrewRole.SEO_SPECIALIST)
        }
        if (listOf("ফ্যাক্ট", "তথ্য", "ভুল", "যাচাই", "fact", "qa", "mistake").any { it in lower }) {
            matched.add(VideoCrewRole.QA_FACT_CHECKER)
        }
        if (listOf("কপিরাইট", "পলিসি", "copyright", "policy", "strike").any { it in lower }) {
            matched.add(VideoCrewRole.POLICY_GUARD)
        }
        if (listOf("শর্টস", "রিলস", "টিকটক", "shorts", "reels", "tiktok").any { it in lower }) {
            matched.add(VideoCrewRole.SHORTS_ADAPTER)
        }

        if (matched.isEmpty()) {
            // Default to Script Director + QA Fact Checker for broad mistakes
            matched.add(VideoCrewRole.SCRIPT_DIRECTOR)
            matched.add(VideoCrewRole.QA_FACT_CHECKER)
        }
        return matched.distinct().take(3)
    }

    suspend fun generateThumbnailForProject(project: VideoStudioProject): Result<String> =
        withContext(Dispatchers.IO) {
            val thumbText = project.deliverableFor(VideoCrewRole.THUMBNAIL_DESIGNER).outputText
            val promptLine = thumbText.lineSequence()
                .firstOrNull { it.contains("IMAGE_PROMPT", ignoreCase = true) }
                ?.substringAfter(":", "")
                ?.trim()
                ?.takeIf { it.length >= 12 }

            val finalPrompt = promptLine ?: buildString {
                append("Eye-catching high-CTR YouTube thumbnail art, bold dramatic cinematic lighting, crisp composition, vibrant contrast, no gibberish text, topic: ")
                append(project.topic)
                append(", mood: ")
                append(project.styleMoodBn)
                val refThumbBrief = project.referenceBriefFor(VideoCrewRole.THUMBNAIL_DESIGNER)
                if (refThumbBrief.isNotBlank()) {
                    append(", visual style guidance: ")
                    append(refThumbBrief.take(200))
                }
            }

            val aspect = if (project.platform == com.example.data.VideoPlatform.SHORTS_REELS ||
                project.platform == com.example.data.VideoPlatform.TIKTOK
            ) {
                ImageAspectOption.PORTRAIT
            } else {
                ImageAspectOption.LANDSCAPE
            }

            when (val res = imageGenerator.generateImage(finalPrompt, aspect)) {
                is ImageGenUiState.Success -> {
                    val dir = File(context.filesDir, "video_studio_thumbs").apply { mkdirs() }
                    val file = File(dir, "thumb_${project.id}.jpg")
                    FileOutputStream(file).use { out ->
                        res.bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    }
                    Result.success(file.absolutePath)
                }

                is ImageGenUiState.Error -> Result.failure(Exception(res.message))
                else -> Result.failure(Exception("থাম্বনেইল তৈরি করা যায়নি।"))
            }
        }

    fun extractCharacterVoices(project: VideoStudioProject): List<VideoStudioCharacterVoice> {
        val raw = project.deliverableFor(VideoCrewRole.MULTI_VOICE_ACTOR).outputText.ifBlank {
            project.deliverableFor(VideoCrewRole.SCRIPT_DIRECTOR).outputText
        }
        if (raw.isBlank()) return emptyList()

        val speakerStyleMap = linkedMapOf<String, Triple<Float, Float, String>>()
        val parsed = mutableListOf<VideoStudioCharacterVoice>()
        val lineRegex = Regex("""^[\-\*\d\.\s]*([^:：]{2,26})[:：]\s*(.{4,})$""")

        for (line in raw.lineSequence()) {
            val clean = line.trim()
            if (clean.isBlank() || clean.startsWith("#") || clean.startsWith("IMAGE_PROMPT")) continue
            val m = lineRegex.find(clean) ?: continue
            val speaker = m.groupValues[1].trim().replace("**", "")
            val dialogue = m.groupValues[2].trim().replace("**", "")
            // Skip timestamp markers like "0:00"
            if (speaker.all { it.isDigit() || it == ':' || it == ' ' }) continue
            if (speaker.length < 2 || dialogue.length < 3) continue

            val style = speakerStyleMap.getOrPut(speaker) {
                voiceTonePresets[speakerStyleMap.size % voiceTonePresets.size]
            }
            parsed.add(
                VideoStudioCharacterVoice(
                    characterName = speaker,
                    dialogueText = dialogue,
                    pitch = style.first,
                    speechRate = style.second,
                    toneLabelBn = style.third
                )
            )
            if (parsed.size >= 14) break
        }
        return parsed
    }

    private suspend fun runAiText(
        systemInstruction: String,
        userPrompt: String,
        useSearchGrounding: Boolean
    ): String {
        val activeCustomKey = runCatching { settingsRepository.getActiveCustomAiKey() }.getOrNull()
        if (activeCustomKey != null) {
            val customReply = universalAiKeyManager.generateChatReply(
                savedKey = activeCustomKey,
                userPrompt = userPrompt,
                systemInstruction = systemInstruction,
                historyPairs = emptyList(),
                // Already fetched when needed
                enableLiveResearch = false
            )
            val text = customReply.getOrNull()?.trim().orEmpty()
            if (text.isNotBlank()) return text
            val customError = customReply.exceptionOrNull()
            if (!isAppCheckReadyForAutoAi() && customError != null) {
                throw customError
            }
        }

        val searchTools = if (useSearchGrounding) listOf(Tool.googleSearch()) else null
        fun buildModel(modelName: String, level: ThinkingLevel, withSearch: Boolean) =
            Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = level }
                    maxOutputTokens = 2200
                    temperature = 0.65f
                },
                tools = if (withSearch) searchTools else null,
                systemInstruction = content { text(systemInstruction) }
            )

        val userContent = content { text(userPrompt) }
        var searchQuotaBlocked = false
        suspend fun invoke(modelName: String, level: ThinkingLevel, timeoutMs: Long): String {
            return withTimeout(timeoutMs) {
                val useSearchNow = useSearchGrounding && !searchQuotaBlocked
                val resp = try {
                    buildModel(modelName, level, useSearchNow).generateContent(userContent)
                } catch (e: QuotaExceededException) {
                    if (useSearchNow) {
                        searchQuotaBlocked = true
                        Log.w(TAG, "Model $modelName hit Search Grounding quota; retrying without googleSearch tool.")
                        buildModel(modelName, level, withSearch = false).generateContent(userContent)
                    } else {
                        throw e
                    }
                } catch (e: ServerException) {
                    val msg = e.message.orEmpty().lowercase()
                    val isToolReject = "400" in msg || "google_search" in msg || "grounding" in msg || "tool" in msg
                    val isSearchQuota = useSearchNow && ("429" in msg || "quota" in msg || "resource_exhausted" in msg || "rate limit" in msg)
                    if (useSearchNow && (isToolReject || isSearchQuota)) {
                        if (isSearchQuota) searchQuotaBlocked = true
                        Log.w(TAG, "Model $modelName failed with googleSearch ($msg); retrying without tool.")
                        buildModel(modelName, level, withSearch = false).generateContent(userContent)
                    } else {
                        throw e
                    }
                }
                val out = resp.text.orEmpty().trim()
                if (out.isBlank()) throw IllegalStateException("AI থেকে খালি উত্তর এসেছে।")
                out
            }
        }

        try {
            return invoke("gemini-4-hydrogen", ThinkingLevel.LOW, 18_000L)
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "VideoStudio primary model timed out; trying fallback lite model", e)
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "VideoStudio primary model transient failure; trying fallback: ${e.message}")
        }
        return try {
            invoke("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, 20_000L)
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            currentCoroutineContext().ensureActive()
            invoke("gemini-3.8-flash", ThinkingLevel.LOW, 20_000L)
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            invoke("gemini-3.8-flash", ThinkingLevel.LOW, 20_000L)
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || nonTransientHttpRegex.containsMatchIn(msg)) return false
            return transientHttpRegex.containsMatchIn(msg) || transientPhrases.any { it in msg }
        }
        return false
    }

    private fun formatFriendlyErrorBn(e: Exception): String {
        val msg = e.message.orEmpty().lowercase()
        return when {
            e is QuotaExceededException || "quota" in msg || "429" in msg || "resource_exhausted" in msg || "rate limit" in msg ->
                "ফ্রি Gemini AI-এর কোটা সাময়িকভাবে শেষ হয়ে গেছে। ১–২ মিনিট পর আবার চেষ্টা করুন, অথবা AI API ভল্ট-এ একটি ফ্রি Groq/OpenRouter API Key অ্যাক্টিভ করুন।"
            "app check" in msg ->
                "Firebase App Check টোকেন যাচাই হয়নি। Settings → Debug Token যোগ করুন অথবা AI API ভল্ট-এ ফ্রি API Key চালু করুন।"
            e is TimeoutCancellationException || "timeout" in msg ->
                "ইন্টারনেট ধীর থাকায় সময় বেশি লেগেছে। আবার চেষ্টা করুন।"
            else -> e.localizedMessage ?: "এই AI এজেন্টের কাজ সম্পন্ন করা যায়নি।"
        }
    }
}
