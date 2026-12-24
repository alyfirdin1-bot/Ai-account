package com.example.ai

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AgentWorkflowPipeline
import com.example.data.AiSquadTaskItem
import com.example.data.AppStateBus
import com.example.data.AssistantSettingsRepository
import com.example.data.BriefingPeriod
import com.example.data.CustomAiBot
import com.example.data.DailyBriefingItem
import com.example.data.FinanceType
import com.example.data.OmnichannelMessage
import com.example.data.OmnichannelPlatform
import com.example.data.ScamAlertEntry
import com.example.data.ThreatRiskLevel
import com.example.data.WorkflowActionType
import com.example.data.WorkflowTriggerType
import com.example.device.PriyaSpeechAnnouncer
import com.example.device.ReminderScheduler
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
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "AdvancedSystemsEngine"
private const val AI_PRIMARY_TIMEOUT_MS = 22_000L
private const val AI_FALLBACK_TIMEOUT_MS = 28_000L
private const val SCAM_CHANNEL_ID = "priya_scam_shield_channel"
private const val BRIEFING_CHANNEL_ID = "priya_daily_briefing_channel"

class AdvancedSystemsEngine(
    private val context: Context,
    private val settingsRepository: AssistantSettingsRepository,
    private val reminderScheduler: ReminderScheduler,
    private val speechAnnouncer: PriyaSpeechAnnouncer,
    private val universalAiKeyManager: UniversalAiKeyManager
) {
    private val urlRegex = Regex(
        pattern = """(https?://[^\s]+|www\.[^\s]+|[a-zA-Z0-9-]+\.(xyz|top|click|tk|ml|ga|cf|gq|info|vip|club|shop|win|bid)(/[^\s]*)?)""",
        option = RegexOption.IGNORE_CASE
    )

    private val scamTriggerTokens = listOf(
        "otp", "pin", "cvv", "verification code", "verify", "kyc", "suspended", "blocked",
        "lottery", "prize", "won", "congratulations", "claim", "reward", "urgent",
        "bit.ly", "tinyurl", "shorturl", "t.me/",
        "ওটিপি", "পিন", "লটারি", "পুরস্কার", "জিতেছেন", "বন্ধ হয়ে যাবে", "ভেরিফাই",
        "লিংকে ক্লিক", "অ্যাকাউন্ট ব্লক", "বিকাশ এজেন্ট", "নগদ এজেন্ট", "রকেট", "ক্লিক করুন"
    )

    // ==================== 1. Visual AI Agent Workflow Engine ====================

    suspend fun runWorkflowPipeline(
        pipeline: AgentWorkflowPipeline,
        inputText: String,
        senderLabel: String = "ম্যানুয়াল"
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanInput = inputText.trim()
        if (cleanInput.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("ওয়ার্কফ্লো চালানোর জন্য ইনপুট টেক্সট দিন।"))
        }

        try {
            val stepInstruction = buildString {
                append(pipeline.aiStepType.defaultPromptBn)
                if (pipeline.customAiInstruction.isNotBlank()) {
                    append("\nঅতিরিক্ত নির্দেশনা: ").append(pipeline.customAiInstruction.trim())
                }
                append("\nসব সময় স্পষ্ট, সংক্ষিপ্ত ও স্বাভাবিক বাংলায় উত্তর দেবে।")
            }

            val userPrompt = "উৎস/প্রেরক: $senderLabel\nতথ্য:\n$cleanInput"
            val aiOutput = runAiWithFallback(
                systemInstruction = stepInstruction,
                userPrompt = userPrompt,
                preferLiteFirst = false,
                enableLiveResearch = LiveWebResearchService.shouldAutoResearch(cleanInput)
            )

            when (pipeline.actionType) {
                WorkflowActionType.SAVE_VOICE_NOTE -> {
                    settingsRepository.addVoiceNote(
                        title = "ওয়ার্কফ্লো: ${pipeline.nameBn}",
                        content = aiOutput
                    )
                }

                WorkflowActionType.CREATE_REMINDER -> {
                    val title = aiOutput.lineSequence().firstOrNull { it.isNotBlank() }
                        ?.take(90) ?: pipeline.nameBn
                    val reminder = settingsRepository.addReminder(
                        title = title,
                        triggerAtMillis = System.currentTimeMillis() + 30 * 60_000L
                    )
                    reminderScheduler.schedule(reminder)
                }

                WorkflowActionType.SPEAK_ALOUD -> {
                    speechAnnouncer.speak(aiOutput.take(260), flushCurrent = false)
                }

                WorkflowActionType.SAVE_OMNICHANNEL_DRAFT -> {
                    settingsRepository.addOmnichannelMessage(
                        OmnichannelMessage(
                            id = UUID.randomUUID().toString(),
                            platform = OmnichannelPlatform.WHATSAPP,
                            senderName = "$senderLabel (${pipeline.nameBn})",
                            messageText = aiOutput,
                            timestampMillis = System.currentTimeMillis(),
                            isIncoming = false,
                            status = "ওয়ার্কফ্লো অটো-ড্রাফট"
                        )
                    )
                }
            }

            settingsRepository.recordWorkflowExecution(pipeline.id, aiOutput)
            Result.success(aiOutput)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Workflow ${pipeline.nameBn} failed", e)
            Result.failure(Exception(formatFriendlyErrorBn(e, "ওয়ার্কফ্লো চালানো যায়নি।")))
        }
    }

    suspend fun evaluateMatchingWorkflows(
        triggerType: WorkflowTriggerType,
        inputText: String,
        senderLabel: String
    ) {
        val pipelines = settingsRepository.getCurrentWorkflowPipelines()
            .filter { it.enabled && it.triggerType == triggerType }
        if (pipelines.isEmpty()) return

        val lowerText = inputText.lowercase()
        for (pipeline in pipelines.take(3)) {
            val filter = pipeline.triggerKeywordFilter.trim().lowercase()
            if (filter.isEmpty() || lowerText.contains(filter) || senderLabel.lowercase().contains(filter)) {
                runWorkflowPipeline(pipeline, inputText, senderLabel)
            }
        }
    }

    // ==================== 2. Custom AI Bot Studio Engine ====================

    suspend fun executeCustomBotTask(
        bot: CustomAiBot,
        taskPrompt: String
    ): Result<AiSquadTaskItem> = withContext(Dispatchers.IO) {
        val cleanPrompt = taskPrompt.trim()
        if (cleanPrompt.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("কাজের বিবরণ বা প্রশ্ন লিখুন।"))
        }

        try {
            val systemPrompt = buildString {
                append("তুমি '${bot.nameBn}', একজন বিশেষজ্ঞ '${bot.roleTitleBn}' (${bot.specialtyTag})। ")
                if (bot.systemPrompt.isNotBlank()) {
                    append(bot.systemPrompt.trim()).append(" ")
                }
                append("সব সময় পরিষ্কার, কার্যকর ও পেশাদার বাংলায় উত্তর দেবে।")
            }

            val output = runAiWithFallback(
                systemInstruction = systemPrompt,
                userPrompt = cleanPrompt,
                preferLiteFirst = false,
                enableLiveResearch = true
            )

            val taskItem = AiSquadTaskItem(
                id = UUID.randomUUID().toString(),
                agentId = "custom_${bot.id}",
                agentNameBn = bot.nameBn,
                promptTitle = cleanPrompt,
                outputContent = output,
                timestampMillis = System.currentTimeMillis(),
                isDelivered = true,
                category = bot.roleTitleBn
            )
            settingsRepository.addSquadTask(taskItem)
            Result.success(taskItem)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Custom bot ${bot.nameBn} execution failed", e)
            Result.failure(Exception(formatFriendlyErrorBn(e, "কাস্টম বটের কাজ সম্পন্ন করা যায়নি।")))
        }
    }

    // ==================== 3. Real-Time Scam & Phishing Shield ====================

    fun hasSuspiciousScamSignals(text: String): Boolean {
        val clean = text.trim()
        if (clean.length < 6) return false
        if (urlRegex.containsMatchIn(clean)) return true
        val lower = clean.lowercase()
        val hitCount = scamTriggerTokens.count { lower.contains(it) }
        return hitCount >= 2 ||
            (lower.contains("http") || lower.contains("www.")) ||
            ((lower.contains("otp") || lower.contains("pin") || lower.contains("ওটিপি") || lower.contains("পিন")) &&
                (lower.contains("share") || lower.contains("send") || lower.contains("দিন") || lower.contains("বলুন") || lower.contains("বিকাশ") || lower.contains("নগদ")))
    }

    suspend fun analyzeForScamAndPhishing(
        sourceApp: String,
        sender: String,
        text: String,
        saveEvenIfSafe: Boolean = false,
        alertUserIfRisky: Boolean = true
    ): Result<ScamAlertEntry> = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("বিশ্লেষণের জন্য মেসেজ বা লিংক লিখুন।"))
        }

        val urls = urlRegex.findAll(cleanText).map { it.value }.distinct().toList()
        val lower = cleanText.lowercase()
        val heuristicScore = computeHeuristicScore(lower, urls)

        val hasCustomKey = runCatching { settingsRepository.getActiveCustomAiKey() != null }.getOrDefault(false)
        val canRunAi = saveEvenIfSafe || hasCustomKey || isAppCheckReadyForAutoAi()
        val aiVerdict = if (!canRunAi) {
            null
        } else {
            runCatching {
                val system = """
                    You are a Bangladeshi cybersecurity & anti-phishing analyst.
                    Analyze SMS, chat messages, or URLs for OTP theft, bKash/Nagad/Rocket/Bank agent fraud, fake lottery scams, or phishing links.
                    Respond STRICTLY with valid JSON only (no markdown):
                    {"risk":"SAFE|SUSPICIOUS|HIGH_RISK","categoryBn":"শর্ট বাংলা ক্যাটাগরি","explanationBn":"২ লাইনে পরিষ্কার বাংলা সতর্কতা ও করণীয়"}
                """.trimIndent()
                val prompt = "Source: $sourceApp\nSender: $sender\nMessage: $cleanText\nExtracted URLs: ${urls.joinToString(", ")}"
                val rawJson = runAiWithFallback(
                    systemInstruction = system,
                    userPrompt = prompt,
                    preferLiteFirst = true,
                    enableLiveResearch = false
                )
                parseScamVerdictJson(rawJson)
            }.getOrNull()
        }

        val riskLevel = when {
            aiVerdict != null -> aiVerdict.first
            heuristicScore >= 60 -> ThreatRiskLevel.HIGH_RISK
            heuristicScore >= 30 -> ThreatRiskLevel.SUSPICIOUS
            else -> ThreatRiskLevel.SAFE
        }

        val categoryBn = aiVerdict?.second?.ifBlank { null } ?: when (riskLevel) {
            ThreatRiskLevel.HIGH_RISK -> "ফিশিং / OTP বা MFS প্রতারণার ঝুঁকি"
            ThreatRiskLevel.SUSPICIOUS -> "সন্দেহজনক লিংক বা বার্তা"
            ThreatRiskLevel.SAFE -> "নিরাপদ বার্তা"
        }

        val explanationBn = aiVerdict?.third?.ifBlank { null } ?: when (riskLevel) {
            ThreatRiskLevel.HIGH_RISK -> "এই বার্তায় প্রতারণা বা ফিশিংয়ের প্রবল লক্ষণ রয়েছে। কোনো অজানা লিংকে ক্লিক করবেন না এবং কাউকে OTP বা পিন দেবেন না।"
            ThreatRiskLevel.SUSPICIOUS -> "বার্তাটি পুরোপুরি যাচাই না করে কোনো লিংক ওপেন বা তথ্য শেয়ার করা থেকে বিরত থাকুন।"
            ThreatRiskLevel.SAFE -> "এই বার্তায় তাৎক্ষণিক কোনো স্ক্যাম বা ফিশিং ঝুঁকি পাওয়া যায়নি।"
        }

        val entry = ScamAlertEntry(
            id = UUID.randomUUID().toString(),
            sourceApp = sourceApp.ifBlank { "Manual Scan" },
            senderLabel = sender.ifBlank { "অজানা প্রেরক" },
            originalText = cleanText,
            riskLevel = riskLevel,
            scamCategoryBn = categoryBn,
            explanationBn = explanationBn,
            detectedUrls = urls,
            timestampMillis = System.currentTimeMillis()
        )

        if (saveEvenIfSafe || riskLevel != ThreatRiskLevel.SAFE) {
            settingsRepository.addScamAlert(entry)
        }

        if (alertUserIfRisky && riskLevel != ThreatRiskLevel.SAFE) {
            postScamWarningNotification(entry)
            if (riskLevel == ThreatRiskLevel.HIGH_RISK) {
                speechAnnouncer.speak(
                    "সতর্কতা! ${entry.sourceApp}-এ বিপজ্জনক স্ক্যাম বা ফিশিং মেসেজ ধরা পড়েছে। কোনো লিংকে ক্লিক বা ওটিপি শেয়ার করবেন না।",
                    flushCurrent = false
                )
            }
            evaluateMatchingWorkflows(
                triggerType = WorkflowTriggerType.SCAM_DETECTED,
                inputText = "${entry.scamCategoryBn}: ${entry.originalText}",
                senderLabel = entry.senderLabel
            )
        }

        Result.success(entry)
    }

    private fun computeHeuristicScore(lower: String, urls: List<String>): Int {
        var score = 0
        if (urls.isNotEmpty()) score += 25
        if (urls.any { u ->
                listOf(".xyz", ".top", ".click", ".tk", ".ml", ".ga", "bit.ly", "tinyurl").any {
                    u.lowercase().contains(it)
                }
            }
        ) {
            score += 35
        }
        val hasOtp = lower.contains("otp") || lower.contains("pin") || lower.contains("ওটিপি") || lower.contains("পিন")
        val hasMfs = lower.contains("bkash") || lower.contains("nagad") || lower.contains("rocket") ||
            lower.contains("বিকাশ") || lower.contains("নগদ") || lower.contains("রকেট")
        val hasBait = lower.contains("lottery") || lower.contains("won") || lower.contains("prize") ||
            lower.contains("suspended") || lower.contains("verify") || lower.contains("লটারি") ||
            lower.contains("পুরস্কার") || lower.contains("জিতেছেন") || lower.contains("বন্ধ")
        if (hasOtp && hasMfs) score += 45
        if (hasBait) score += 30
        return score.coerceIn(0, 100)
    }

    private fun parseScamVerdictJson(raw: String): Triple<ThreatRiskLevel, String, String>? {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val obj = JSONObject(cleaned.substring(start, end + 1))
        val riskStr = obj.optString("risk", "SUSPICIOUS").uppercase()
        val level = when {
            riskStr.contains("HIGH") -> ThreatRiskLevel.HIGH_RISK
            riskStr.contains("SAFE") -> ThreatRiskLevel.SAFE
            else -> ThreatRiskLevel.SUSPICIOUS
        }
        return Triple(
            level,
            obj.optString("categoryBn", "").trim(),
            obj.optString("explanationBn", "").trim()
        )
    }

    private fun postScamWarningNotification(entry: ScamAlertEntry) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                SCAM_CHANNEL_ID,
                "রিয়েল-টাইম স্ক্যাম শিল্ড সতর্কতা",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "সন্দেহজনক OTP, ফিশিং লিংক ও প্রতারণা শনাক্ত হলে তাৎক্ষণিক সতর্ক করে"
                enableVibration(true)
            }
            nm.createNotificationChannel(channel)
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            entry.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, SCAM_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("⚠️ ${entry.riskLevel.labelBn}: ${entry.scamCategoryBn}")
            .setContentText(entry.explanationBn)
            .setStyle(NotificationCompat.BigTextStyle().bigText(entry.explanationBn))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        nm.notify((entry.id.hashCode() and 0x7FFFFFFF).coerceAtLeast(11_000), notification)
    }

    // ==================== 4. Proactive Daily Smart Briefing ====================

    suspend fun generateDailyBriefing(
        period: BriefingPeriod,
        speakAloud: Boolean = false,
        postNotification: Boolean = false,
        isAutomaticBackground: Boolean = false
    ): Result<DailyBriefingItem> = withContext(Dispatchers.IO) {
        try {
            val reminders = settingsRepository.getCurrentReminders().filter { !it.isCompleted }
            val finance = settingsRepository.getCurrentFinance()
            val scamAlerts = settingsRepository.getCurrentScamAlerts()
                .filter { it.riskLevel != ThreatRiskLevel.SAFE }
            val memories = settingsRepository.getCurrentMemories().take(5)
            val omnichannel = settingsRepository.getCurrentOmnichannelMessages().take(5)
            val captured = AppStateBus.capturedMessages.value.take(5)

            val calStart = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val todayExpense = finance
                .filter { it.timestampMillis >= calStart && it.type == FinanceType.EXPENSE }
                .sumOf { it.amountBdt }
            val todayIncome = finance
                .filter { it.timestampMillis >= calStart && it.type == FinanceType.INCOME }
                .sumOf { it.amountBdt }

            val contextSnapshot = buildString {
                appendLine("সময়কাল: ${period.labelBn}")
                appendLine("বাকি রিমাইন্ডার (${reminders.size}টি): ${reminders.take(5).joinToString("; ") { it.title }.ifBlank { "কোনোটি নেই" }}")
                appendLine("আজকের খরচ: ৳${todayExpense.toInt()}, আজকের আয়: ৳${todayIncome.toInt()}")
                appendLine("স্ক্যাম/নিরাপত্তা সতর্কতা (${scamAlerts.size}টি): ${scamAlerts.take(2).joinToString("; ") { it.scamCategoryBn }.ifBlank { "সব নিরাপদ" }}")
                appendLine("সাম্প্রতিক মেসেজ: ${(captured.map { "${it.sender}: ${it.text}" } + omnichannel.map { "${it.senderName}: ${it.messageText}" }).take(4).joinToString(" | ").ifBlank { "কোনো নতুন মেসেজ নেই" }}")
                appendLine("প্রয়োজনীয় মেমোরি: ${memories.joinToString("; ") { it.fact }.ifBlank { "নেই" }}")
            }

            val systemPrompt = """
                তুমি প্রিয়া, ব্যবহারকারীর আন্তরিক ও প্রোঅ্যাক্টিভ বাংলা AI পার্সোনাল অ্যাসিস্ট্যান্ট।
                নিচের লাইভ ডেটা থেকে ব্যবহারকারীর জন্য একটি উষ্ণ, গোছানো এবং কার্যকর ডেইলি ব্রিফিং তৈরি করো।
                প্রথম লাইনে ছোট একটা হেডলাইন দাও (সর্বোচ্চ ৬-৮ শব্দ), তারপর পয়েন্ট আকারে রিমাইন্ডার, টাকা হিসাব, জরুরি মেসেজ ও নিরাপত্তা পরামর্শ দাও।
                সবকিছু পরিষ্কার বাংলায় সংক্ষিপ্ত (৪-৬ লাইনের মধ্যে) লেখো।
            """.trimIndent()

            val generatedText = runAiWithFallback(
                systemInstruction = systemPrompt,
                userPrompt = contextSnapshot,
                preferLiteFirst = false,
                enableLiveResearch = true,
                liveResearchQueryOverride = "Bangladesh latest news weather today"
            )

            val lines = generatedText.lines().map { it.trim() }.filter { it.isNotBlank() }
            val headline = lines.firstOrNull()?.removePrefix("#")?.trim()?.take(80)
                ?: period.labelBn
            val body = if (lines.size > 1) lines.drop(1).joinToString("\n") else generatedText

            val item = DailyBriefingItem(
                id = UUID.randomUUID().toString(),
                period = period,
                headlineBn = headline,
                summaryBodyBn = body,
                pendingRemindersCount = reminders.size,
                todayExpenseBdt = todayExpense,
                alertsCount = scamAlerts.size,
                createdAtMillis = System.currentTimeMillis()
            )
            settingsRepository.addDailyBriefing(item)

            val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            if (period != BriefingPeriod.ON_DEMAND) {
                settingsRepository.markBriefingDateDelivered(period, todayKey)
            }

            if (speakAloud) {
                speechAnnouncer.speak("$headline। $body".take(360), flushCurrent = false)
            }
            if (postNotification) {
                postBriefingNotification(item)
            }

            Result.success(item)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val isAppCheckErr = e.message.orEmpty().contains("app check", ignoreCase = true)
            if (isAutomaticBackground && isAppCheckErr) {
                Log.w(TAG, "Skipping proactive daily briefing because App Check token is unavailable/invalid.")
            } else if (isAutomaticBackground) {
                Log.w(TAG, "Proactive daily briefing skipped: ${e.message}")
            } else {
                Log.e(TAG, "Daily briefing generation failed", e)
            }
            Result.failure(Exception(formatFriendlyErrorBn(e, "স্মার্ট ব্রিফিং তৈরি করা যায়নি।")))
        }
    }

    suspend fun checkProactiveScheduledBriefing(): DailyBriefingItem? {
        val hasCustomKey = runCatching { settingsRepository.getActiveCustomAiKey() != null }.getOrDefault(false)
        if (!hasCustomKey && !isAppCheckReadyForAutoAi()) return null

        val s = settingsRepository.getCurrentSettings()
        val nowHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        return when {
            s.morningBriefingEnabled &&
                nowHour in s.morningBriefingHour..12 &&
                s.lastMorningBriefingDate != todayKey -> {
                generateDailyBriefing(
                    period = BriefingPeriod.MORNING,
                    speakAloud = false,
                    postNotification = true,
                    isAutomaticBackground = true
                ).getOrNull()
            }

            s.nightBriefingEnabled &&
                nowHour >= s.nightBriefingHour &&
                s.lastNightBriefingDate != todayKey -> {
                generateDailyBriefing(
                    period = BriefingPeriod.NIGHT,
                    speakAloud = false,
                    postNotification = true,
                    isAutomaticBackground = true
                ).getOrNull()
            }

            else -> null
        }
    }

    private fun postBriefingNotification(item: DailyBriefingItem) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                BRIEFING_CHANNEL_ID,
                "প্রোঅ্যাক্টিভ ডেইলি স্মার্ট ব্রিফিং",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "সকাল ও রাতের স্বয়ংক্রিয় ব্রিফিং সারসংক্ষেপ"
            }
            nm.createNotificationChannel(channel)
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            item.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, BRIEFING_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("✨ ${item.period.labelBn}: ${item.headlineBn}")
            .setContentText(item.summaryBodyBn)
            .setStyle(NotificationCompat.BigTextStyle().bigText(item.summaryBodyBn))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        nm.notify((item.id.hashCode() and 0x7FFFFFFF).coerceAtLeast(12_000), notification)
    }

    // ==================== Shared Firebase AI Helper ====================

    private val transientHttpStatusRegex = Regex("\\b(?:429|503|504)\\b")
    private val nonTransientHttpStatusRegex = Regex("\\b(?:400|401|403)\\b")
    private val transientServerPhrases = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded"
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || nonTransientHttpStatusRegex.containsMatchIn(message)) {
                return false
            }
            return transientHttpStatusRegex.containsMatchIn(message) ||
                transientServerPhrases.any { it in message }
        }
        return false
    }

    private fun formatFriendlyErrorBn(e: Exception, fallbackBn: String): String {
        val msg = e.message.orEmpty().lowercase()
        return when {
            e is QuotaExceededException ||
                "quota" in msg ||
                "429" in msg ||
                "resource_exhausted" in msg ||
                "resource exhausted" in msg ||
                "rate limit" in msg ||
                "too many requests" in msg ->
                "ফ্রি Gemini AI-এর মিনিট বা দৈনিক কোটা সাময়িকভাবে শেষ হয়ে গেছে। ১–২ মিনিট পর আবার চেষ্টা করুন, অথবা স্মার্ট হাব → AI API ভল্ট-এ একটি ফ্রি Groq/OpenRouter API Key অ্যাক্টিভ করুন।"
            "app check" in msg ->
                "Firebase App Check টোকেন যাচাই করা যায়নি। Debug বিল্ডে Settings → Debug Token কপি করে Firebase Console-এ যোগ করুন, অথবা স্মার্ট হাব → AI API ভল্ট-এ একটি ফ্রি Groq/OpenRouter API Key অ্যাক্টিভ করুন।"
            e is TimeoutCancellationException || "timeout" in msg ->
                "ইন্টারনেট ধীর থাকায় সময় বেশি লেগেছে। একটু পর আবার চেষ্টা করুন।"
            else -> e.localizedMessage ?: fallbackBn
        }
    }

    private suspend fun runAiWithFallback(
        systemInstruction: String,
        userPrompt: String,
        preferLiteFirst: Boolean,
        enableLiveResearch: Boolean = false,
        liveResearchQueryOverride: String? = null
    ): String {
        val liveResearchBlock = if (enableLiveResearch) {
            runCatching {
                val query = liveResearchQueryOverride?.takeIf { it.isNotBlank() } ?: userPrompt
                val report = LiveWebResearchService.research(query, maxSources = 4)
                if (report.hasResults) report.toAiContextBlock() else ""
            }.getOrDefault("")
        } else ""

        val enrichedSystemInstruction = buildString {
            append(systemInstruction.trim())
            if (liveResearchBlock.isNotBlank()) {
                append("\n\n").append(liveResearchBlock)
            }
        }

        // If user activated a free/custom API key in AI API Vault, use it directly
        val activeCustomKey = runCatching { settingsRepository.getActiveCustomAiKey() }.getOrNull()
        if (activeCustomKey != null) {
            val customReply = universalAiKeyManager.generateChatReply(
                savedKey = activeCustomKey,
                userPrompt = userPrompt,
                systemInstruction = enrichedSystemInstruction,
                historyPairs = emptyList(),
                // Already fetched above when enableLiveResearch == true
                enableLiveResearch = false
            )
            val text = customReply.getOrNull()?.trim().orEmpty()
            if (text.isNotBlank()) return text
            val customError = customReply.exceptionOrNull()
            if (!isAppCheckReadyForAutoAi() && customError != null) {
                throw customError
            }
        }

        val primaryName = if (preferLiteFirst) "gemini-3.5-flash-lite" else "gemini-4-hydrogen"
        val primaryThinking = if (preferLiteFirst) ThinkingLevel.MINIMAL else ThinkingLevel.LOW
        val fallbackName = if (preferLiteFirst) "gemini-4-hydrogen" else "gemini-3.5-flash-lite"
        val fallbackThinking = if (preferLiteFirst) ThinkingLevel.LOW else ThinkingLevel.MINIMAL

        val searchTools = if (enableLiveResearch) listOf(com.google.firebase.ai.type.Tool.googleSearch()) else null
        fun buildModel(name: String, level: ThinkingLevel, useSearch: Boolean) =
            Firebase.ai.generativeModel(
                modelName = name,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = level }
                    maxOutputTokens = 2000
                    temperature = 0.55f
                },
                tools = if (useSearch) searchTools else null,
                systemInstruction = content { text(enrichedSystemInstruction) }
            )

        val userContent = content { text(userPrompt) }
        var searchQuotaBlocked = false
        suspend fun invokeModel(name: String, level: ThinkingLevel, timeoutMs: Long): String {
            return withTimeout(timeoutMs) {
                val useSearchNow = enableLiveResearch && !searchQuotaBlocked
                val resp = try {
                    buildModel(name, level, useSearch = useSearchNow).generateContent(userContent)
                } catch (e: QuotaExceededException) {
                    if (useSearchNow) {
                        searchQuotaBlocked = true
                        Log.w(TAG, "Model $name hit Search Grounding quota; retrying with live research context only.")
                        buildModel(name, level, useSearch = false).generateContent(userContent)
                    } else {
                        throw e
                    }
                } catch (e: ServerException) {
                    val msg = e.message.orEmpty().lowercase()
                    val isToolReject = "400" in msg || "google_search" in msg || "grounding" in msg || "tool" in msg
                    val isSearchQuota = useSearchNow && ("429" in msg || "quota" in msg || "resource_exhausted" in msg || "rate limit" in msg)
                    if (useSearchNow && (isToolReject || isSearchQuota)) {
                        if (isSearchQuota) searchQuotaBlocked = true
                        Log.w(TAG, "Model $name failed with googleSearch ($msg); retrying with live research context only.")
                        buildModel(name, level, useSearch = false).generateContent(userContent)
                    } else {
                        throw e
                    }
                }
                val text = resp.text.orEmpty().trim()
                if (text.isBlank()) throw IllegalStateException("ফ্রি AI রেসপন্স খালি এসেছে")
                text
            }
        }

        try {
            return invokeModel(primaryName, primaryThinking, 18_000L)
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ($primaryName) timed out; trying fallback ($fallbackName)", e)
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model ($primaryName) hit transient error; trying fallback ($fallbackName): ${e.message}")
        }
        return try {
            invokeModel(fallbackName, fallbackThinking, 20_000L)
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            currentCoroutineContext().ensureActive()
            invokeModel("gemini-3.8-flash", ThinkingLevel.LOW, 20_000L)
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            invokeModel("gemini-3.8-flash", ThinkingLevel.LOW, 20_000L)
        }
    }
}
