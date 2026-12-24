package com.example.ai

import android.content.Context
import android.util.Log
import com.example.data.AiSquadAgent
import com.example.data.AiSquadTaskItem
import com.example.data.AssistantSettingsRepository
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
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
import java.util.UUID

private const val TAG = "AiSquadManager"
private const val PRIMARY_TIMEOUT_MS = 22_000L
private const val FALLBACK_TIMEOUT_MS = 30_000L

class AiSquadManager(
    private val context: Context,
    private val settingsRepository: AssistantSettingsRepository,
    private val universalAiKeyManager: UniversalAiKeyManager
) {
    suspend fun executeTask(
        agent: AiSquadAgent,
        taskPrompt: String
    ): Result<AiSquadTaskItem> = withContext(Dispatchers.IO) {
        val cleanPrompt = taskPrompt.trim()
        if (cleanPrompt.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("কাজের বিবরণ ফাঁকা রাখা যাবে না।"))
        }

        try {
            val resultText = runWithModelFallback(
                systemInstructionText = agent.systemPrompt,
                userPrompt = cleanPrompt
            )

            val taskItem = AiSquadTaskItem(
                id = UUID.randomUUID().toString(),
                agentId = agent.id,
                agentNameBn = agent.nameBn,
                promptTitle = cleanPrompt,
                outputContent = resultText,
                timestampMillis = System.currentTimeMillis(),
                isDelivered = true,
                category = agent.roleTitleBn
            )

            settingsRepository.addSquadTask(taskItem)
            Log.d(TAG, "Task successfully generated and stored by agent ${agent.nameBn}")
            Result.success(taskItem)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Agent ${agent.nameBn} task execution failed", e)
            val lower = e.message.orEmpty().lowercase()
            val friendlyMsg = when {
                e is QuotaExceededException ||
                    "quota" in lower ||
                    "429" in lower ||
                    "resource_exhausted" in lower ||
                    "rate limit" in lower ->
                    "ফ্রি Gemini AI-এর কোটা সাময়িকভাবে শেষ হয়ে গেছে। ১–২ মিনিট পর আবার চেষ্টা করুন, অথবা স্মার্ট হাব → AI API ভল্ট-এ একটি ফ্রি Groq/OpenRouter API Key অ্যাক্টিভ করুন।"
                "app check" in lower ->
                    "Firebase App Check টোকেন যাচাই করা যায়নি। অ্যাপটি রিস্টার্ট করে আবার চেষ্টা করুন।"
                e is TimeoutCancellationException || "timeout" in lower ->
                    "ইন্টারনেট স্লো থাকার কারণে সময় বেশি লেগেছে।"
                else -> e.localizedMessage ?: "কাজটি সম্পন্ন করা যায়নি।"
            }
            Result.failure(Exception(friendlyMsg))
        }
    }

    private suspend fun runWithModelFallback(
        systemInstructionText: String,
        userPrompt: String
    ): String {
        val researchReport = runCatching {
            LiveWebResearchService.research(userPrompt, maxSources = 5)
        }.getOrNull()
        val liveResearchContext = researchReport?.takeIf { it.hasResults }?.toAiContextBlock().orEmpty()

        val fullInstruction = buildString {
            append(systemInstructionText.trim())
            append("\nগুরুত্বপূর্ণ নির্দেশনা: সব সময় পরিষ্কার ও স্বাভাবিক বাংলায় কথা বলবে এবং ব্যাখ্যা দেবে। সাম্প্রতিক বা তথ্যামূলক যেকোনো বিষয়ে লাইভ ইন্টারনেট রিসার্চের তথ্য ব্যবহার করবে।")
            if (liveResearchContext.isNotBlank()) {
                append("\n\n").append(liveResearchContext)
            }
        }

        val activeCustomKey = runCatching { settingsRepository.getActiveCustomAiKey() }.getOrNull()
        if (activeCustomKey != null) {
            val customReply = universalAiKeyManager.generateChatReply(
                savedKey = activeCustomKey,
                userPrompt = userPrompt,
                systemInstruction = fullInstruction,
                historyPairs = emptyList(),
                // Already fetched above so we don't search twice
                enableLiveResearch = false
            )
            val text = customReply.getOrNull()?.trim().orEmpty()
            if (text.isNotBlank()) return text
        }

        val searchTools = listOf(com.google.firebase.ai.type.Tool.googleSearch())
        fun buildSquadModel(name: String, level: ThinkingLevel, maxTokens: Int, useSearch: Boolean) =
            Firebase.ai.generativeModel(
                modelName = name,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = level }
                    maxOutputTokens = maxTokens
                    temperature = 0.7f
                },
                tools = if (useSearch) searchTools else null,
                systemInstruction = content { text(fullInstruction) }
            )

        val userContent = content { text(userPrompt) }

        var searchQuotaBlocked = false
        suspend fun invokeWithSearchFallback(name: String, level: ThinkingLevel, maxTokens: Int, timeoutMs: Long): String {
            return withTimeout(timeoutMs) {
                val useSearchNow = !searchQuotaBlocked
                val resp = try {
                    buildSquadModel(name, level, maxTokens, useSearch = useSearchNow).generateContent(userContent)
                } catch (e: QuotaExceededException) {
                    if (useSearchNow) {
                        searchQuotaBlocked = true
                        Log.w(TAG, "Model $name hit Search Grounding quota; retrying with live research context only.")
                        buildSquadModel(name, level, maxTokens, useSearch = false).generateContent(userContent)
                    } else {
                        throw e
                    }
                } catch (e: ServerException) {
                    val msg = e.message.orEmpty().lowercase()
                    val isToolReject = "400" in msg || "google_search" in msg || "grounding" in msg || "tool" in msg
                    val isSearchQuota = useSearchNow && ("429" in msg || "quota" in msg || "resource_exhausted" in msg || "rate limit" in msg)
                    if (useSearchNow && (isToolReject || isSearchQuota)) {
                        if (isSearchQuota) searchQuotaBlocked = true
                        Log.w(TAG, "Model $name googleSearch failed ($msg); retrying with live research context only.")
                        buildSquadModel(name, level, maxTokens, useSearch = false).generateContent(userContent)
                    } else {
                        throw e
                    }
                }
                val out = resp.text.orEmpty().trim()
                if (out.isBlank()) throw IllegalStateException("খালি রেসপন্স এসেছে")
                out
            }
        }

        try {
            return invokeWithSearchFallback("gemini-4-hydrogen", ThinkingLevel.LOW, 3000, 18_000L)
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary squad model timed out; trying fallback lite model", e)
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary squad model hit transient error; trying fallback lite model: ${e.message}")
        }
        return try {
            invokeWithSearchFallback("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, 2500, 20_000L)
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            currentCoroutineContext().ensureActive()
            invokeWithSearchFallback("gemini-3.8-flash", ThinkingLevel.LOW, 2500, 20_000L)
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            invokeWithSearchFallback("gemini-3.8-flash", ThinkingLevel.LOW, 2500, 20_000L)
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                listOf("unavailable", "overloaded", "high demand", "resource exhausted", "quota", "rate limit", "deadline exceeded").any { it in msg }
        }
        return false
    }

    suspend fun findTaskByQuery(query: String): AiSquadTaskItem? {
        val tasks = settingsRepository.getCurrentSquadTasks()
        if (tasks.isEmpty()) return null

        val clean = query.trim().lowercase()
        // 1. Direct agent match
        val matchedAgent = AiSquadAgent.findByName(clean)
        if (matchedAgent != null) {
            val agentTask = tasks.firstOrNull { it.agentId.equals(matchedAgent.id, ignoreCase = true) }
            if (agentTask != null) return agentTask
        }

        // 2. Keyword match in prompt or output
        return tasks.firstOrNull { task ->
            task.promptTitle.lowercase().contains(clean) ||
                task.outputContent.lowercase().contains(clean) ||
                clean.contains(task.promptTitle.lowercase())
        } ?: tasks.firstOrNull()
    }
}
