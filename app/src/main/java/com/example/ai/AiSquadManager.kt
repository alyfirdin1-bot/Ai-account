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
    private val settingsRepository: AssistantSettingsRepository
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
            val friendlyMsg = when {
                e.message?.contains("quota", ignoreCase = true) == true -> "এআই কোটা শেষ। একটু পরে আবার চেষ্টা করুন।"
                e.message?.contains("timeout", ignoreCase = true) == true -> "ইন্টারনেট স্লো থাকার কারণে সময় বেশি লেগেছে।"
                else -> e.localizedMessage ?: "কাজটি সম্পন্ন করা যায়নি।"
            }
            Result.failure(Exception(friendlyMsg))
        }
    }

    private suspend fun runWithModelFallback(
        systemInstructionText: String,
        userPrompt: String
    ): String {
        val fullInstruction = "$systemInstructionText\nগুরুত্বপূর্ণ নির্দেশনা: সব সময় পরিষ্কার ও স্বাভাবিক বাংলায় কথা বলবে এবং ব্যাখ্যা দেবে।"
        val primaryModel = Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
                maxOutputTokens = 3000
                temperature = 0.7f
            },
            systemInstruction = content { text(fullInstruction) }
        )

        val fallbackModel = Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
                maxOutputTokens = 2500
                temperature = 0.7f
            },
            systemInstruction = content { text(fullInstruction) }
        )

        val userContent = content { text(userPrompt) }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                val resp = primaryModel.generateContent(userContent)
                val out = resp.text.orEmpty().trim()
                if (out.isBlank()) throw IllegalStateException("খালি রেসপন্স এসেছে")
                out
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary squad model timed out; trying fallback lite model", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary squad model hit transient error; trying fallback lite model: ${e.message}")
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            val resp = fallbackModel.generateContent(userContent)
            val out = resp.text.orEmpty().trim()
            if (out.isBlank()) throw IllegalStateException("ফ্রি এআই রেসপন্স খালি এসেছে")
            out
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
