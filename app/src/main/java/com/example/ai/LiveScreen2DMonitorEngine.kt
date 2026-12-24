package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.AssistantSettingsRepository
import com.example.data.Monitor2DCharacterMood
import com.example.data.Monitor2DDiagramType
import com.example.data.Monitor2DExplainerProject
import com.example.data.Monitor2DScene
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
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
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.math.max

private const val TAG = "LiveScreen2DEngine"

/**
 * Multimodal + Real-Time Internet AI Engine for the Live Screen Monitor & 2D Explainer Studio.
 *
 * Uses a clean 2-step pipeline:
 * 1) Real-time Grounding & Multimodal Inspection (`Tool.googleSearch()` + optional screen Bitmap + Accessibility text + URL fetch + `LiveWebResearchService`).
 * 2) Structured 2D Animation Storyboard Generation (`Schema.obj(...)` via `generateContentStream()`)
 *    without mixing `Tool.googleSearch()` and `responseSchema` in the same request.
 */
class LiveScreen2DMonitorEngine(
    private val context: Context,
    private val settingsRepository: AssistantSettingsRepository,
    private val universalAiKeyManager: UniversalAiKeyManager
) {
    private val accentPalette = listOf(
        0xFF2DD4BFL,
        0xFF38BDF8L,
        0xFFFBBF24L,
        0xFF34D399L,
        0xFFA78BFAL,
        0xFFFB7185L
    )

    private val transientHttpRegex = Regex("\\b(?:429|503|504)\\b")
    private val nonTransientHttpRegex = Regex("\\b(?:400|401|403)\\b")
    private val transientPhrases = listOf(
        "unavailable", "overloaded", "high demand", "resource exhausted",
        "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
    )
    private val htmlTagRegex = Regex("<[^>]+>")
    private val scriptStyleRegex = Regex("<(script|style|noscript)[^>]*>.*?</\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val whitespaceRegex = Regex("\\s+")

    private val storyboardSchema = Schema.obj(
        properties = mapOf(
            "summaryBn" to Schema.string("Clear 2-3 sentence overall Bengali answer summary."),
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "stepNumber" to Schema.integer("Sequential 1-based step index."),
                        "titleBn" to Schema.string("Short crisp Bengali scene title (3-6 words)."),
                        "narrationBn" to Schema.string("Natural spoken Bengali narration explaining how/why this step happened (1-2 clear sentences)."),
                        "diagramType" to Schema.string("Must be one of: PROCESS_FLOW, TIMELINE, CAUSE_EFFECT, CONCEPT_CHARACTER, INTERNET_SEARCH"),
                        "characterMood" to Schema.string("Must be one of: EXPLAIN, EXCITED, THINKING, POINTING, CELEBRATE"),
                        "nodeLabels" to Schema.array(
                            items = Schema.string("Very short 2-4 word Bengali box label for the 2D animation diagram."),
                            description = "2 to 4 sequential node labels for the animated 2D diagram."
                        ),
                        "visualCueBn" to Schema.string("Short Bengali description of what animation is shown.")
                    )
                ),
                description = "4 to 6 sequential 2D explainer scenes in logical order."
            )
        )
    )

    suspend fun generateExplainer(
        question: String,
        webUrl: String = "",
        screenSummary: String = "",
        screenBitmap: Bitmap? = null,
        voiceLabelBn: String = "",
        onPhaseUpdate: (String) -> Unit = {}
    ): Result<Monitor2DExplainerProject> = withContext(Dispatchers.IO) {
        val cleanQuestion = question.trim()
        val cleanUrl = webUrl.trim()
        val cleanScreen = screenSummary.trim()
        if (cleanQuestion.isBlank() && cleanUrl.isBlank() && cleanScreen.isBlank() && screenBitmap == null) {
            return@withContext Result.failure(
                IllegalArgumentException("জিজ্ঞাসা করার জন্য প্রশ্ন লিখুন, ওয়েব লিংক দিন অথবা স্ক্রিন রিড করুন।")
            )
        }

        val effectiveQuestion = cleanQuestion.ifBlank {
            when {
                cleanUrl.isNotBlank() -> "এই ওয়েবপেজ/লিংকটি বিস্তারিত ব্যাখ্যা করো এবং কীভাবে কাজ করে 2D অ্যানিমেশনে দেখাও"
                cleanScreen.isNotBlank() || screenBitmap != null -> "আমার ফোনের বর্তমান স্ক্রিনে যা দেখা যাচ্ছে তা ভালোভাবে বুঝিয়ে দাও"
                else -> "বিষয়টি সহজ করে 2D অ্যানিমেশনে বুঝিয়ে দাও"
            }
        }

        try {
            onPhaseUpdate("ইন্টারনেট ও স্ক্রিন থেকে তথ্য সংগ্রহ করা হচ্ছে...")

            val urlSnippet = if (cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
                fetchUrlSnippet(cleanUrl)
            } else ""

            val researchQuery = buildString {
                append(effectiveQuestion)
                if (cleanUrl.isNotBlank()) append(" ").append(cleanUrl)
                if (cleanScreen.isNotBlank() && effectiveQuestion.length < 40) {
                    append(" ").append(cleanScreen.lineSequence().firstOrNull().orEmpty().take(80))
                }
            }.trim()

            // Call 1: Live Internet Grounding + Multimodal Screen Inspection
            onPhaseUpdate("Google লাইভ সার্চ দিয়ে যাচাই চলছে...")
            val researchOutcome = runLiveResearchAndVision(
                question = effectiveQuestion,
                webUrl = cleanUrl,
                urlSnippet = urlSnippet,
                screenSummary = cleanScreen,
                screenBitmap = screenBitmap,
                researchQuery = researchQuery
            )

            // Call 2: Structured 2D Animation Storyboard Director (skip redundant LLM call if AI quota paused & web report already built)
            val (finalSummary, scenes) = if (researchOutcome.usedDirectWebReport && researchOutcome.webReport != null) {
                buildScenesFromLiveWebReport(effectiveQuestion, researchOutcome.webReport)
            } else {
                onPhaseUpdate("2D অ্যানিমেশন দৃশ্য ও ডায়াগ্রাম সাজানো হচ্ছে...")
                generateStructured2DScenes(
                    question = effectiveQuestion,
                    groundedAnswer = researchOutcome.answerText,
                    webSources = researchOutcome.sources,
                    feedbackNote = null,
                    existingScenes = emptyList()
                )
            }

            val project = Monitor2DExplainerProject(
                id = UUID.randomUUID().toString(),
                question = effectiveQuestion,
                sourceUrl = cleanUrl,
                screenSummarySnippet = cleanScreen.take(900),
                webAnswerSummaryBn = finalSummary.ifBlank { researchOutcome.answerText.take(1600) },
                webSources = researchOutcome.sources,
                scenes = scenes,
                usedVoiceLabelBn = voiceLabelBn
            )
            Result.success(project)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "generateExplainer failed", e)
            Result.failure(Exception(formatFriendlyErrorBn(e)))
        }
    }

    suspend fun refineExplainer(
        project: Monitor2DExplainerProject,
        feedbackNote: String,
        onPhaseUpdate: (String) -> Unit = {}
    ): Result<Monitor2DExplainerProject> = withContext(Dispatchers.IO) {
        val cleanFeedback = feedbackNote.trim()
        if (cleanFeedback.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("কী পরিবর্তন বা আরও গভীর ব্যাখ্যা চান তা লিখুন।"))
        }
        try {
            onPhaseUpdate("AI ডিরেক্টর নতুন 2D দৃশ্য আপডেট করছে...")
            val (updatedSummary, updatedScenes) = generateStructured2DScenes(
                question = project.question,
                groundedAnswer = project.webAnswerSummaryBn,
                webSources = project.webSources,
                feedbackNote = cleanFeedback,
                existingScenes = project.scenes
            )
            Result.success(
                project.copy(
                    webAnswerSummaryBn = updatedSummary.ifBlank { project.webAnswerSummaryBn },
                    scenes = updatedScenes,
                    exportedVideoPath = "", // invalidate stale MP4 so user re-exports updated 2D scenes
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "refineExplainer failed", e)
            Result.failure(Exception(formatFriendlyErrorBn(e)))
        }
    }

    private data class LiveResearchOutcome(
        val answerText: String,
        val sources: List<String>,
        val usedDirectWebReport: Boolean = false,
        val webReport: WebResearchReport? = null
    )

    private suspend fun runLiveResearchAndVision(
        question: String,
        webUrl: String,
        urlSnippet: String,
        screenSummary: String,
        screenBitmap: Bitmap?,
        researchQuery: String
    ): LiveResearchOutcome {
        val collectedSources = LinkedHashMap<String, String>()
        val scaledBitmap = screenBitmap?.let { scaleBitmapIfNeeded(it, maxDim = 960) }

        var cachedWebReport: WebResearchReport? = null
        var webReportFetched = false
        suspend fun getOrFetchWebReport(): WebResearchReport? {
            if (!webReportFetched) {
                webReportFetched = true
                cachedWebReport = runCatching {
                    LiveWebResearchService.research(researchQuery, maxSources = 6)
                }.getOrNull()
            }
            return cachedWebReport
        }

        val todayLabel = java.text.SimpleDateFormat("dd MMM yyyy, EEEE", java.util.Locale.US).format(java.util.Date())
        fun buildPrompt(extraWebContext: String = ""): String = buildString {
            appendLine("তুমি 'প্রিয়া' — একজন রিয়েল-টাইম Google Search ও Web Grounding-সক্ষম ইন্টারনেট রিসার্চার এবং লাইভ স্ক্রিন মনিটর বিশ্লেষক।")
            appendLine("আজকের প্রকৃত তারিখ: $todayLabel।")
            appendLine("ইউজারের প্রশ্ন / নির্দেশনা: $question")
            if (webUrl.isNotBlank()) {
                appendLine("প্রদত্ত ওয়েব লিংক: $webUrl")
            }
            if (urlSnippet.isNotBlank()) {
                appendLine("\n[লিংক থেকে প্রাপ্ত সরাসরি পেজ তথ্য]\n$urlSnippet")
            }
            if (screenSummary.isNotBlank()) {
                appendLine("\n[ফোনের লাইভ স্ক্রিন থেকে পড়া টেক্সট]\n${screenSummary.take(1100)}")
            }
            if (scaledBitmap != null) {
                appendLine("\nসংযুক্ত স্ক্রিনশট/লাইভ স্ক্রিন ছবিটি মনোযোগ দিয়ে দেখে স্ক্রিনের বিষয়বস্তু প্রশ্নের সাথে মিলিয়ে নাও।")
            }
            if (extraWebContext.isNotBlank()) {
                appendLine("\n$extraWebContext")
            }
            appendLine("\nনির্দেশনা: সবসময় Google Search (`google_search`) Web Grounding ব্যবহার করে সাম্প্রতিক রিয়েল-টাইম যাচাইকৃত তথ্য খুঁজে বের করো এবং স্পষ্ট, নির্ভুল ও গোছানো বাংলায় ৪–৬টি পয়েন্টে ব্যাখ্যা করো। কোনো তথ্য বা তারিখ সার্চে না পাওয়া গেলে আন্দাজে বানোয়াট তথ্য যোগ করবে না।")
        }

        val basePrompt = buildPrompt()

        val activeCustomKey = runCatching { settingsRepository.getActiveCustomAiKey() }.getOrNull()
        if (activeCustomKey != null && (scaledBitmap == null || !isAppCheckReadyForAutoAi())) {
            val backupReport = getOrFetchWebReport()
            backupReport?.sources?.forEach { src ->
                val label = src.origin.ifBlank { src.title.take(28) }
                if (label.isNotBlank() && label !in collectedSources) {
                    collectedSources[label] = src.url
                }
            }
            val res = universalAiKeyManager.generateChatReply(
                savedKey = activeCustomKey,
                userPrompt = buildPrompt(backupReport?.takeIf { it.hasResults }?.toAiContextBlock().orEmpty()),
                systemInstruction = "তুমি লাইভ ইন্টারনেট ও স্ক্রিন বিশ্লেষক। নির্ভুল বাংলায় উত্তর দাও।",
                historyPairs = emptyList(),
                enableLiveResearch = true
            )
            val txt = res.getOrNull()?.trim().orEmpty()
            if (txt.isNotBlank()) {
                return LiveResearchOutcome(txt, collectedSources.keys.take(5).toList())
            }
        }

        suspend fun invokeModel(
            modelName: String,
            level: ThinkingLevel,
            withSearch: Boolean,
            promptText: String
        ): String {
            val model = Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = level }
                    maxOutputTokens = 2000
                    temperature = 0.45f
                },
                tools = if (withSearch) listOf(Tool.googleSearch()) else null
            )
            val input = content("user") {
                if (scaledBitmap != null) image(scaledBitmap)
                text(promptText)
            }
            val resp = model.generateContent(input)
            resp.candidates.firstOrNull()?.groundingMetadata?.groundingChunks?.forEach { gChunk ->
                val web = gChunk.web
                val label = web?.domain?.takeIf { it.isNotBlank() }
                    ?: web?.title?.takeIf { it.isNotBlank() }
                    ?: web?.uri?.takeIf { it.isNotBlank() }
                if (!label.isNullOrBlank() && label !in collectedSources) {
                    collectedSources[label] = web?.uri.orEmpty()
                }
            }
            return resp.text.orEmpty().trim().ifBlank { error("AI থেকে খালি তথ্য এসেছে।") }
        }

        suspend fun runWithLazyWebContext(modelName: String, level: ThinkingLevel): String {
            val report = getOrFetchWebReport()
            report?.sources?.forEach { src ->
                val label = src.origin.ifBlank { src.title.take(28) }
                if (label.isNotBlank() && label !in collectedSources) {
                    collectedSources[label] = src.url
                }
            }
            val fallbackPrompt = buildPrompt(report?.takeIf { it.hasResults }?.toAiContextBlock().orEmpty())
            return invokeModel(modelName, level, withSearch = false, promptText = fallbackPrompt)
        }

        var searchGroundingBlockedByQuota = false

        suspend fun attempt(modelName: String, level: ThinkingLevel, timeoutMs: Long): String {
            return withTimeout(timeoutMs) {
                val useSearchNow = !searchGroundingBlockedByQuota
                try {
                    if (useSearchNow) {
                        invokeModel(modelName, level, withSearch = true, promptText = basePrompt)
                    } else {
                        runWithLazyWebContext(modelName, level)
                    }
                } catch (e: QuotaExceededException) {
                    if (useSearchNow) {
                        searchGroundingBlockedByQuota = true
                        Log.w(TAG, "$modelName hit quota with googleSearch; retrying with LiveWebResearchService context only.")
                        runWithLazyWebContext(modelName, level)
                    } else {
                        throw e
                    }
                } catch (e: ServerException) {
                    val msg = e.message.orEmpty().lowercase()
                    val isToolRejection = "400" in msg || "google_search" in msg || "grounding" in msg || "tool" in msg
                    val isSearchQuota = useSearchNow && ("429" in msg || "quota" in msg || "resource_exhausted" in msg || "rate limit" in msg)
                    if (useSearchNow && (isToolRejection || isSearchQuota)) {
                        if (isSearchQuota) searchGroundingBlockedByQuota = true
                        Log.w(TAG, "$modelName failed with googleSearch ($msg); retrying with web context only.")
                        runWithLazyWebContext(modelName, level)
                    } else {
                        throw e
                    }
                }
            }
        }

        val answerText = try {
            attempt("gemini-4-hydrogen", ThinkingLevel.LOW, 18_000L)
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary gemini-4-hydrogen timed out; failing over to gemini-3.5-flash-lite")
            try {
                attempt("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, 20_000L)
            } catch (e2: Exception) {
                if (e2 is CancellationException && e2 !is TimeoutCancellationException) throw e2
                if (e2 !is TimeoutCancellationException && !isTransientAiFailure(e2)) throw e2
                currentCoroutineContext().ensureActive()
                try {
                    attempt("gemini-3.8-flash", ThinkingLevel.LOW, 20_000L)
                } catch (e3: Exception) {
                    val webFallbackReport = getOrFetchWebReport()
                    if (webFallbackReport != null && webFallbackReport.hasResults) {
                        webFallbackReport.sources.forEach { src ->
                            val label = src.origin.ifBlank { src.title.take(28) }
                            if (label.isNotBlank() && label !in collectedSources) {
                                collectedSources[label] = src.url
                            }
                        }
                        return LiveResearchOutcome(
                            answerText = webFallbackReport.toHumanReadableBengaliReport(
                                "ℹ️ Google ফ্রি AI সাময়িকভাবে ব্যস্ত থাকায় সরাসরি লাইভ ইন্টারনেট সার্চ ফলাফল দেখানো হলো:"
                            ),
                            sources = collectedSources.keys.take(5).toList(),
                            usedDirectWebReport = true,
                            webReport = webFallbackReport
                        )
                    }
                    throw e3
                }
            }
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary gemini-4-hydrogen hit transient failure; failing over to gemini-3.5-flash-lite: ${e.message}")
            try {
                attempt("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, 20_000L)
            } catch (e2: Exception) {
                if (e2 is CancellationException && e2 !is TimeoutCancellationException) throw e2
                if (e2 !is TimeoutCancellationException && !isTransientAiFailure(e2)) throw e2
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "gemini-3.5-flash-lite hit transient failure; failing over to gemini-3.8-flash: ${e2.message}")
                try {
                    attempt("gemini-3.8-flash", ThinkingLevel.LOW, 20_000L)
                } catch (e3: Exception) {
                    val webFallbackReport = getOrFetchWebReport()
                    webFallbackReport?.sources?.forEach { src ->
                        val label = src.origin.ifBlank { src.title.take(28) }
                        if (label.isNotBlank() && label !in collectedSources) {
                            collectedSources[label] = src.url
                        }
                    }
                    if (activeCustomKey != null) {
                        val customFallback = universalAiKeyManager.generateChatReply(
                            savedKey = activeCustomKey,
                            userPrompt = buildPrompt(webFallbackReport?.takeIf { it.hasResults }?.toAiContextBlock().orEmpty()),
                            systemInstruction = "তুমি লাইভ ইন্টারনেট ও স্ক্রিন বিশ্লেষক। নির্ভুল বাংলায় উত্তর দাও।",
                            historyPairs = emptyList(),
                            enableLiveResearch = true
                        ).getOrNull()?.trim().orEmpty()
                        if (customFallback.isNotBlank()) {
                            return LiveResearchOutcome(customFallback, collectedSources.keys.take(5).toList())
                        }
                    }
                    if (webFallbackReport != null && webFallbackReport.hasResults) {
                        return LiveResearchOutcome(
                            answerText = webFallbackReport.toHumanReadableBengaliReport(
                                "ℹ️ Google ফ্রি AI কোটা সাময়িকভাবে পূর্ণ থাকায় সরাসরি লাইভ ইন্টারনেট থেকে প্রাপ্ত তথ্য ও সূত্র দেখানো হলো:"
                            ),
                            sources = collectedSources.keys.take(5).toList(),
                            usedDirectWebReport = true,
                            webReport = webFallbackReport
                        )
                    }
                    throw e3
                }
            }
        }

        return LiveResearchOutcome(answerText, collectedSources.keys.take(5).toList())
    }

    private fun buildScenesFromLiveWebReport(
        question: String,
        report: WebResearchReport
    ): Pair<String, List<Monitor2DScene>> {
        val summary = report.toHumanReadableBengaliReport(
            "🌐 লাইভ ইন্টারনেট সার্চ ফলাফল (Google/Bing News ও Web সূত্র থেকে সরাসরি সংগৃহীত):"
        )
        val scenes = report.sources.take(5).mapIndexed { idx, src ->
            val snippetText = src.snippet.takeIf { it.isNotBlank() && !it.equals(src.title, ignoreCase = true) }
                ?: "সূত্র: ${src.origin}"
            Monitor2DScene(
                stepNumber = idx + 1,
                titleBn = src.title.take(75),
                narrationBn = "${src.origin} থেকে প্রাপ্ত তথ্য: ${src.title}. $snippetText".take(360),
                diagramType = if (idx == 0) Monitor2DDiagramType.INTERNET_SEARCH else Monitor2DDiagramType.TIMELINE,
                characterMood = if (idx == report.sources.take(5).lastIndex) {
                    Monitor2DCharacterMood.POINTING
                } else {
                    Monitor2DCharacterMood.EXPLAIN
                },
                nodeLabels = listOf(
                    src.origin.take(22).ifBlank { "ইন্টারনেট সূত্র" },
                    question.take(22).ifBlank { "লাইভ সার্চ" },
                    "তথ্য ${idx + 1}"
                ),
                visualCueBn = "${src.origin} থেকে লাইভ ওয়েব ফলাফল",
                accentHex = accentPalette[idx % accentPalette.size]
            )
        }
        return summary to scenes
    }

    private suspend fun generateStructured2DScenes(
        question: String,
        groundedAnswer: String,
        webSources: List<String>,
        feedbackNote: String?,
        existingScenes: List<Monitor2DScene>
    ): Pair<String, List<Monitor2DScene>> {
        val storyboardPrompt = buildString {
            appendLine("তুমি একজন অভিজ্ঞ 2D এডুকেশনাল অ্যানিমেশন ডিরেক্টর। নিচের রিয়েল-টাইম রিসার্চ উত্তরটিকে এমন ৪ থেকে ৬টি ধারাবাহিক 2D অ্যানিমেশন সিন (Storyboard) আকারে সাজাও যেন একজন সাধারণ মানুষ অ্যানিমেটেড চরিত্র, বক্স ডায়াগ্রাম ও বাংলা ভয়েসওভার দেখে ও শুনে সহজেই বুঝতে পারে 'কীভাবে এবং কেন এটি হয়েছে'।")
            appendLine()
            appendLine("মূল প্রশ্ন: $question")
            if (webSources.isNotEmpty()) {
                appendLine("ইন্টারনেট সূত্র: ${webSources.joinToString(", ")}")
            }
            appendLine("\n[যাচাইকৃত মূল তথ্য]\n${groundedAnswer.take(2600)}")

            if (!feedbackNote.isNullOrBlank() && existingScenes.isNotEmpty()) {
                appendLine("\n[পূর্ববর্তী 2D সিনসমূহ]")
                existingScenes.forEach { sc ->
                    appendLine("${sc.stepNumber}. ${sc.titleBn} (${sc.diagramType.id}): ${sc.narrationBn}")
                }
                appendLine("\n[ইউজারের নতুন নির্দেশনা / সংশোধন]")
                appendLine(feedbackNote)
                appendLine("অনুগ্রহ করে ইউজারের নির্দেশনা অনুযায়ী সবগুলো 2D সিন আপডেট ও আরও স্পষ্ট করে দাও।")
            }

            appendLine()
            appendLine("প্রতিটি সিনে:")
            appendLine("- `titleBn`: ৩-৬ শব্দের স্পষ্ট বাংলা শিরোনাম")
            appendLine("- `narrationBn`: ভয়েসওভারের জন্য ১-২ বাক্যের প্রাঞ্জল ও তথ্যসমৃদ্ধ বাংলা ব্যাখ্যা")
            appendLine("- `diagramType`: ঠিক একটি বেছে নাও -> PROCESS_FLOW, TIMELINE, CAUSE_EFFECT, CONCEPT_CHARACTER, INTERNET_SEARCH")
            appendLine("- `characterMood`: ঠিক একটি বেছে নাও -> EXPLAIN, EXCITED, THINKING, POINTING, CELEBRATE")
            appendLine("- `nodeLabels`: ডায়াগ্রামে দেখানোর জন্য ২ থেকে ৪টি ছোট বাংলা লেবেল (প্রতিটি ২-৪ শব্দ)")
            appendLine("- `visualCueBn`: স্ক্রিনে কী অ্যানিমেশন দেখানো হবে তার ছোট বাংলা নোট")
        }

        val rawJson = callJsonStoryboardAi(storyboardPrompt, groundedAnswer)
        val parsed = parseStoryboardJson(rawJson, question, groundedAnswer)
        if (parsed.second.isNotEmpty()) {
            return parsed
        }
        // Fallback structured extraction from plain text if model didn't honor JSON strictly
        return buildFallbackScenesFromText(question, groundedAnswer)
    }

    private suspend fun callJsonStoryboardAi(prompt: String, fallbackContext: String): String {
        val activeCustomKey = runCatching { settingsRepository.getActiveCustomAiKey() }.getOrNull()
        if (activeCustomKey != null && !isAppCheckReadyForAutoAi()) {
            val res = universalAiKeyManager.generateChatReply(
                savedKey = activeCustomKey,
                userPrompt = "$prompt\n\nশুধুমাত্র বৈধ JSON আকারে উত্তর দাও: {\"summaryBn\":\"...\", \"scenes\":[{\"stepNumber\":1,\"titleBn\":\"...\",\"narrationBn\":\"...\",\"diagramType\":\"PROCESS_FLOW\",\"characterMood\":\"EXPLAIN\",\"nodeLabels\":[\"...\",\"...\"],\"visualCueBn\":\"...\"}]}",
                systemInstruction = "তুমি একজন 2D অ্যানিমেশন স্টোরিবোর্ড ডিরেক্টর। শুধু বিশুদ্ধ JSON আউটপুট দাও।",
                historyPairs = emptyList(),
                enableLiveResearch = false
            )
            val txt = res.getOrNull()?.trim().orEmpty()
            if (txt.isNotBlank()) return txt
        }

        suspend fun streamSchema(modelName: String, level: ThinkingLevel, timeoutMs: Long): String {
            return withTimeout(timeoutMs) {
                val model = Firebase.ai.generativeModel(
                    modelName = modelName,
                    generationConfig = generationConfig {
                        thinkingConfig = thinkingConfig { thinkingLevel = level }
                        responseMimeType = "application/json"
                        responseSchema = storyboardSchema
                        maxOutputTokens = 4096
                        temperature = 0.45f
                    }
                )
                val sb = StringBuilder()
                model.generateContentStream(content("user") { text(prompt) }).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString().trim().ifBlank { error("খালি 2D স্টোরিবোর্ড এসেছে।") }
            }
        }

        return try {
            streamSchema("gemini-4-hydrogen", ThinkingLevel.LOW, 18_000L)
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            currentCoroutineContext().ensureActive()
            runCatching {
                streamSchema("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, 20_000L)
            }.getOrElse {
                runCatching {
                    streamSchema("gemini-3.8-flash", ThinkingLevel.LOW, 20_000L)
                }.getOrDefault(fallbackContext)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Primary 2D storyboard failed, trying lite fallback: ${e.message}")
            runCatching {
                streamSchema("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, 20_000L)
            }.recoverCatching {
                streamSchema("gemini-3.8-flash", ThinkingLevel.LOW, 20_000L)
            }.getOrElse {
                // Let upper layer convert groundedAnswer into clean 2D scenes instead of crashing
                Log.w(TAG, "All 2D storyboard models hit transient error; using grounded text fallback.")
                fallbackContext
            }
        }
    }

    private fun parseStoryboardJson(
        raw: String,
        question: String,
        groundedAnswer: String
    ): Pair<String, List<Monitor2DScene>> {
        val cleaned = extractJsonObjectString(raw) ?: return "" to emptyList()
        return runCatching {
            val root = JSONObject(cleaned)
            val summaryBn = root.optString("summaryBn", "").trim()
            val arr = root.optJSONArray("scenes") ?: JSONArray()
            val scenes = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("titleBn", "ধাপ ${i + 1}").trim()
                    val narration = obj.optString("narrationBn", "").trim()
                    if (narration.isBlank()) continue
                    val diagramType = Monitor2DDiagramType.fromId(obj.optString("diagramType", "PROCESS_FLOW"))
                    val mood = Monitor2DCharacterMood.fromId(obj.optString("characterMood", "EXPLAIN"))
                    val nodesArr = obj.optJSONArray("nodeLabels")
                    val nodes = buildList {
                        if (nodesArr != null) {
                            for (j in 0 until nodesArr.length()) {
                                val n = nodesArr.optString(j, "").trim()
                                if (n.isNotBlank()) add(n.take(36))
                            }
                        }
                    }.ifEmpty { listOf(title.take(24), "পরবর্তী ধাপ") }.take(4)

                    add(
                        Monitor2DScene(
                            stepNumber = obj.optInt("stepNumber", i + 1).coerceAtLeast(1),
                            titleBn = title.take(80),
                            narrationBn = narration.take(420),
                            diagramType = diagramType,
                            characterMood = mood,
                            nodeLabels = nodes,
                            visualCueBn = obj.optString("visualCueBn", diagramType.labelBn).trim(),
                            accentHex = accentPalette[i % accentPalette.size]
                        )
                    )
                }
            }
            val finalSummary = summaryBn.ifBlank { groundedAnswer.take(1200) }
            finalSummary to scenes
        }.getOrDefault("" to emptyList())
    }

    private fun extractJsonObjectString(raw: String): String? {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return trimmed.substring(start, end + 1)
    }

    private fun buildFallbackScenesFromText(question: String, answer: String): Pair<String, List<Monitor2DScene>> {
        val lines = answer.lineSequence()
            .map { it.trim().replace("**", "").removePrefix("-").removePrefix("*").removePrefix("•").trim() }
            .filter { it.length >= 16 }
            .take(5)
            .toList()
        val types = Monitor2DDiagramType.entries
        val moods = Monitor2DCharacterMood.entries
        val scenes = if (lines.isNotEmpty()) {
            lines.mapIndexed { idx, line ->
                Monitor2DScene(
                    stepNumber = idx + 1,
                    titleBn = "ধাপ ${idx + 1}: মূল ব্যাখ্যা",
                    narrationBn = line.take(320),
                    diagramType = types[idx % types.size],
                    characterMood = moods[idx % moods.size],
                    nodeLabels = listOf(
                        question.take(20).ifBlank { "মূল প্রশ্ন" },
                        "তথ্য বিশ্লেষণ ${idx + 1}",
                        "ফলাফল"
                    ),
                    visualCueBn = "2D ফ্লো অ্যানিমেশন",
                    accentHex = accentPalette[idx % accentPalette.size]
                )
            }
        } else {
            listOf(
                Monitor2DScene(
                    stepNumber = 1,
                    titleBn = "লাইভ রিসার্চ ও ব্যাখ্যা",
                    narrationBn = answer.ifBlank { question }.take(340),
                    diagramType = Monitor2DDiagramType.INTERNET_SEARCH,
                    characterMood = Monitor2DCharacterMood.EXPLAIN,
                    nodeLabels = listOf("প্রশ্ন", "ইন্টারনেট সার্চ", "সহজ উত্তর"),
                    visualCueBn = "লাইভ সার্চ ডায়াগ্রাম",
                    accentHex = accentPalette[0]
                )
            )
        }
        return answer.take(1200) to scenes
    }

    private fun fetchUrlSnippet(urlStr: String): String {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                )
            }
            if (conn.responseCode !in 200..299) return ""
            val html = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                val buf = CharArray(16_384)
                val read = reader.read(buf)
                if (read > 0) String(buf, 0, read) else ""
            }
            if (html.isBlank()) return ""
            val noScripts = scriptStyleRegex.replace(html, " ")
            val plain = whitespaceRegex.replace(htmlTagRegex.replace(noScripts, " "), " ").trim()
            plain.take(1100)
        } catch (e: Exception) {
            Log.w(TAG, "fetchUrlSnippet skipped: ${e.message}")
            ""
        } finally {
            conn?.disconnect()
        }
    }

    private fun scaleBitmapIfNeeded(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        val longest = max(w, h)
        if (longest <= maxDim || w <= 0 || h <= 0) return src
        val ratio = maxDim.toFloat() / longest.toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, newW, newH, true)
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
                "Google ফ্রি AI-এর এই মুহূর্তের স্পিড/দৈনিক লিমিট (RPM/RPD) পূর্ণ হয়েছে। ১–২ মিনিট পর আবার চেষ্টা করুন অথবা সেটিংস/স্মার্ট হাব → API ভল্টে আপনার নিজস্ব ফ্রি Gemini/Groq কী যোগ করুন।"
            "app check" in msg ->
                "Firebase App Check সক্রিয় হয়নি। Settings-এ Debug Token বা API ভল্টে API কী যোগ করুন।"
            e is TimeoutCancellationException || "timeout" in msg ->
                "ইন্টারনেট ধীর থাকায় সময় বেশি লেগেছে। আবার চেষ্টা করুন।"
            else -> e.localizedMessage ?: "লাইভ মনিটর ও 2D অ্যানিমেশন তৈরি করা যায়নি।"
        }
    }
}
