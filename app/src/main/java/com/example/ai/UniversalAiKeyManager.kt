package com.example.ai

import com.example.data.AiKeyProvider
import com.example.data.ApiKeyStatus
import com.example.data.AssistantSettingsRepository
import com.example.data.KeyInspectionResult
import com.example.data.SavedAiApiKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class UniversalAiKeyManager(
    private val settingsRepository: AssistantSettingsRepository
) {
    private data class HttpResponsePayload(
        val code: Int,
        val body: String,
        val latencyMs: Long,
        val errorText: String? = null
    )

    fun detectProviderHint(rawKey: String, customBaseUrl: String = ""): AiKeyProvider {
        val cleanUrl = customBaseUrl.trim()
        if (cleanUrl.isNotEmpty()) return AiKeyProvider.CUSTOM_OPENAI
        val k = rawKey.trim()
        return when {
            k.startsWith("AIza") -> AiKeyProvider.GEMINI
            k.startsWith("sk-or-") -> AiKeyProvider.OPENROUTER
            k.startsWith("sk-ant-") -> AiKeyProvider.ANTHROPIC
            k.startsWith("gsk_") -> AiKeyProvider.GROQ
            k.startsWith("xai-") -> AiKeyProvider.XAI
            k.startsWith("hf_") -> AiKeyProvider.HUGGINGFACE
            k.startsWith("csk-") -> AiKeyProvider.CEREBRAS
            k.startsWith("pplx-") -> AiKeyProvider.PERPLEXITY
            k.startsWith("sk-proj-") || k.startsWith("sk-svcacct-") || k.startsWith("sk-live-") -> AiKeyProvider.OPENAI
            k.startsWith("sk-") -> AiKeyProvider.OPENAI
            else -> AiKeyProvider.UNKNOWN
        }
    }

    private fun buildCandidateSequence(
        rawKey: String,
        customBaseUrl: String,
        explicitProvider: AiKeyProvider?
    ): List<AiKeyProvider> {
        val cleanUrl = normalizeBaseUrl(customBaseUrl)
        if (cleanUrl.isNotBlank()) {
            return listOf(
                if (explicitProvider != null && explicitProvider != AiKeyProvider.UNKNOWN) {
                    explicitProvider
                } else {
                    AiKeyProvider.CUSTOM_OPENAI
                }
            )
        }
        val k = rawKey.trim()
        val hinted = detectProviderHint(k, cleanUrl)
        val list = mutableListOf<AiKeyProvider>()
        if (explicitProvider != null && explicitProvider != AiKeyProvider.UNKNOWN) {
            list.add(explicitProvider)
        }
        if (hinted != AiKeyProvider.UNKNOWN && hinted !in list) {
            list.add(hinted)
        }
        if (k.startsWith("sk-") && !k.startsWith("sk-proj-") && !k.startsWith("sk-ant-") && !k.startsWith("sk-or-")) {
            if (AiKeyProvider.OPENAI !in list) list.add(AiKeyProvider.OPENAI)
            if (AiKeyProvider.DEEPSEEK !in list) list.add(AiKeyProvider.DEEPSEEK)
            if (AiKeyProvider.OPENROUTER !in list) list.add(AiKeyProvider.OPENROUTER)
        }
        if (list.isEmpty()) {
            list.addAll(
                listOf(
                    AiKeyProvider.MISTRAL,
                    AiKeyProvider.OPENAI,
                    AiKeyProvider.GEMINI,
                    AiKeyProvider.GROQ
                )
            )
        }
        return list
    }

    suspend fun inspectAndAutoSaveKey(
        rawKey: String,
        customLabel: String = "",
        customBaseUrl: String = "",
        explicitProvider: AiKeyProvider? = null
    ): KeyInspectionResult = withContext(Dispatchers.IO) {
        val cleanKey = rawKey.trim()
        if (cleanKey.length < 10) {
            return@withContext KeyInspectionResult(
                detectedProvider = AiKeyProvider.UNKNOWN,
                status = ApiKeyStatus.REJECTED,
                statusMessageBn = "API Key খুবই ছোট বা অসম্পূর্ণ। সঠিক Key পেস্ট করুন।",
                httpCode = 0,
                latencyMs = 0L
            )
        }

        val normalizedUrl = normalizeBaseUrl(customBaseUrl)
        if (customBaseUrl.isNotBlank() && normalizedUrl.isBlank()) {
            return@withContext KeyInspectionResult(
                detectedProvider = AiKeyProvider.CUSTOM_OPENAI,
                status = ApiKeyStatus.REJECTED,
                statusMessageBn = "কাস্টম Base URL-টি অবশ্যই বৈধ HTTPS/HTTP ঠিকানা হতে হবে।",
                httpCode = 0,
                latencyMs = 0L
            )
        }

        val candidates = buildCandidateSequence(cleanKey, normalizedUrl, explicitProvider)
        var bestFailure: KeyInspectionResult? = null

        for (candidate in candidates) {
            val probe = probeProvider(
                provider = candidate,
                apiKey = cleanKey,
                customBaseUrl = normalizedUrl
            )
            if (probe.status == ApiKeyStatus.ACTIVE) {
                val chosenLabel = customLabel.trim().ifEmpty { candidate.displayNameBn }
                val existing = settingsRepository.getCurrentSavedAiKeys().firstOrNull {
                    it.apiKey == cleanKey && it.provider == candidate
                }
                val keyId = existing?.id ?: UUID.randomUUID().toString()
                val chosenModel = existing?.selectedModel?.takeIf { it.isNotBlank() }
                    ?: probe.recommendedModel.ifBlank { candidate.defaultModel }

                val savedItem = SavedAiApiKey(
                    id = keyId,
                    label = chosenLabel,
                    provider = candidate,
                    apiKey = cleanKey,
                    customBaseUrl = normalizedUrl,
                    selectedModel = chosenModel,
                    discoveredModels = probe.discoveredModels,
                    status = probe.status,
                    statusMessageBn = probe.statusMessageBn,
                    httpCode = probe.httpCode,
                    latencyMs = probe.latencyMs,
                    lastCheckedMillis = System.currentTimeMillis(),
                    addedAtMillis = existing?.addedAtMillis ?: System.currentTimeMillis()
                )
                settingsRepository.upsertSavedAiKey(savedItem)
                return@withContext probe.copy(
                    autoAdded = true,
                    savedKeyId = keyId
                )
            } else {
                if (bestFailure == null ||
                    (probe.status == ApiKeyStatus.QUOTA_EXHAUSTED && bestFailure.status != ApiKeyStatus.QUOTA_EXHAUSTED)
                ) {
                    bestFailure = probe
                }
            }
        }

        bestFailure ?: KeyInspectionResult(
            detectedProvider = detectProviderHint(cleanKey, normalizedUrl),
            status = ApiKeyStatus.REJECTED,
            statusMessageBn = "কোনো সক্রিয় এআই প্রোভাইডারের সাথে Key-টি মেলেনি।",
            httpCode = 401,
            latencyMs = 0L
        )
    }

    suspend fun reverifySavedKey(savedKey: SavedAiApiKey): KeyInspectionResult = withContext(Dispatchers.IO) {
        val probe = probeProvider(
            provider = savedKey.provider,
            apiKey = savedKey.apiKey,
            customBaseUrl = normalizeBaseUrl(savedKey.customBaseUrl)
        )
        val updated = savedKey.copy(
            status = probe.status,
            statusMessageBn = probe.statusMessageBn,
            httpCode = probe.httpCode,
            latencyMs = probe.latencyMs,
            discoveredModels = if (probe.discoveredModels.isNotEmpty()) probe.discoveredModels else savedKey.discoveredModels,
            selectedModel = savedKey.selectedModel.ifBlank { probe.recommendedModel },
            lastCheckedMillis = System.currentTimeMillis()
        )
        settingsRepository.upsertSavedAiKey(updated)
        probe.copy(autoAdded = false, savedKeyId = savedKey.id)
    }

    suspend fun testChatWithSavedKey(
        savedKey: SavedAiApiKey,
        prompt: String,
        systemInstruction: String = "তুমি প্রিয়া, বুদ্ধিমতী ও সাহায্যকারী বাংলা এআই অ্যাসিস্ট্যান্ট। সংক্ষিপ্ত ও স্পষ্ট উত্তর দাও।"
    ): Result<String> = withContext(Dispatchers.IO) {
        generateChatReply(
            savedKey = savedKey,
            userPrompt = prompt,
            systemInstruction = systemInstruction,
            historyPairs = emptyList()
        )
    }

    suspend fun generateChatReply(
        savedKey: SavedAiApiKey,
        userPrompt: String,
        systemInstruction: String,
        historyPairs: List<Pair<String, String>> = emptyList(),
        enableLiveResearch: Boolean = true,
        forceLiveResearch: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanPrompt = userPrompt.trim()
            if (cleanPrompt.isEmpty()) error("খালি প্রম্পট পাঠানো যায় না।")
            val model = savedKey.selectedModel.ifBlank { savedKey.provider.defaultModel }
            val baseUrl = normalizeBaseUrl(savedKey.customBaseUrl).ifBlank { savedKey.provider.defaultBaseUrl }

            // Real live internet research injection for ALL external API providers
            // (Perplexity Sonar already performs native live search on its backend.)
            val shouldFetchWeb = enableLiveResearch &&
                savedKey.provider != AiKeyProvider.PERPLEXITY &&
                (forceLiveResearch || LiveWebResearchService.shouldAutoResearch(cleanPrompt))
            val liveResearchBlock = if (shouldFetchWeb) {
                runCatching {
                    val report = LiveWebResearchService.research(cleanPrompt, maxSources = 5)
                    if (report.hasResults) report.toAiContextBlock() else ""
                }.getOrDefault("")
            } else ""

            val effectiveSystemInstruction = buildString {
                append(systemInstruction.trim())
                if (liveResearchBlock.isNotBlank()) {
                    if (isNotEmpty()) append("\n\n")
                    append(liveResearchBlock)
                }
            }

            when (savedKey.provider) {
                AiKeyProvider.GEMINI -> {
                    val endpoint = "$baseUrl/models/$model:generateContent?key=${savedKey.apiKey}"
                    val contentsArr = JSONArray()
                    historyPairs.takeLast(6).forEach { (role, text) ->
                        val geminiRole = if (role == "model" || role == "assistant") "model" else "user"
                        contentsArr.put(JSONObject().apply {
                            put("role", geminiRole)
                            put("parts", JSONArray().put(JSONObject().put("text", text)))
                        })
                    }
                    contentsArr.put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", cleanPrompt)))
                    })
                    val payloadWithSearch = JSONObject().apply {
                        if (effectiveSystemInstruction.isNotBlank()) {
                            put("systemInstruction", JSONObject().apply {
                                put("parts", JSONArray().put(JSONObject().put("text", effectiveSystemInstruction)))
                            })
                        }
                        if (enableLiveResearch) {
                            put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
                        }
                        put("contents", contentsArr)
                    }
                    var resp = executeHttp(endpoint, "POST", payloadWithSearch.toString(), emptyMap())
                    if (resp.code == 400 && enableLiveResearch) {
                        // Safe retry without native google_search tool (still grounded with liveResearchBlock!)
                        val fallbackPayload = JSONObject(payloadWithSearch.toString()).apply { remove("tools") }
                        resp = executeHttp(endpoint, "POST", fallbackPayload.toString(), emptyMap())
                    }
                    if (resp.code !in 200..299) {
                        error(extractApiErrorMessage(resp.body) ?: "HTTP ${resp.code}")
                    }
                    val root = JSONObject(resp.body)
                    val firstCandidate = root.optJSONArray("candidates")?.optJSONObject(0)
                    val text = firstCandidate
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                        ?.optJSONObject(0)
                        ?.optString("text", "")
                        .orEmpty()
                        .trim()
                    if (text.isBlank()) error("Gemini API থেকে কোনো উত্তর আসেনি।")
                    val chunks = firstCandidate
                        ?.optJSONObject("groundingMetadata")
                        ?.optJSONArray("groundingChunks")
                    val sourceLabels = mutableListOf<String>()
                    if (chunks != null) {
                        for (i in 0 until chunks.length()) {
                            val web = chunks.optJSONObject(i)?.optJSONObject("web") ?: continue
                            val label = web.optString("title").trim().ifBlank { web.optString("uri").trim() }
                            if (label.isNotBlank() && label !in sourceLabels) sourceLabels.add(label)
                        }
                    }
                    if (sourceLabels.isNotEmpty()) {
                        "$text\n\n🌐 লাইভ সূত্র: ${sourceLabels.take(4).joinToString(" • ")}"
                    } else {
                        text
                    }
                }

                AiKeyProvider.ANTHROPIC -> {
                    val endpoint = "$baseUrl/messages"
                    val messagesArr = JSONArray()
                    historyPairs.takeLast(6).forEach { (role, text) ->
                        val claudeRole = if (role == "model" || role == "assistant") "assistant" else "user"
                        messagesArr.put(JSONObject().apply {
                            put("role", claudeRole)
                            put("content", text)
                        })
                    }
                    messagesArr.put(JSONObject().apply {
                        put("role", "user")
                        put("content", cleanPrompt)
                    })
                    val payload = JSONObject().apply {
                        put("model", model)
                        put("max_tokens", 1024)
                        if (effectiveSystemInstruction.isNotBlank()) {
                            put("system", effectiveSystemInstruction)
                        }
                        put("messages", messagesArr)
                    }
                    val resp = executeHttp(
                        urlString = endpoint,
                        method = "POST",
                        body = payload.toString(),
                        headers = mapOf(
                            "x-api-key" to savedKey.apiKey,
                            "anthropic-version" to "2023-06-01"
                        )
                    )
                    if (resp.code !in 200..299) {
                        error(extractApiErrorMessage(resp.body) ?: "HTTP ${resp.code}")
                    }
                    val root = JSONObject(resp.body)
                    val text = root.optJSONArray("content")
                        ?.optJSONObject(0)
                        ?.optString("text", "")
                        .orEmpty()
                        .trim()
                    if (text.isBlank()) error("Claude API থেকে কোনো উত্তর আসেনি।")
                    text
                }

                else -> {
                    if (baseUrl.isBlank()) error("সঠিক API Base URL পাওয়া যায়নি।")
                    val endpoint = "${baseUrl.trimEnd('/')}/chat/completions"
                    val messagesArr = JSONArray()
                    if (effectiveSystemInstruction.isNotBlank()) {
                        messagesArr.put(JSONObject().apply {
                            put("role", "system")
                            put("content", effectiveSystemInstruction)
                        })
                    }
                    historyPairs.takeLast(6).forEach { (role, text) ->
                        val oaRole = if (role == "model" || role == "assistant") "assistant" else "user"
                        messagesArr.put(JSONObject().apply {
                            put("role", oaRole)
                            put("content", text)
                        })
                    }
                    messagesArr.put(JSONObject().apply {
                        put("role", "user")
                        put("content", cleanPrompt)
                    })
                    val payload = JSONObject().apply {
                        put("model", model)
                        put("messages", messagesArr)
                        put("temperature", 0.7)
                    }
                    val headers = mutableMapOf("Authorization" to "Bearer ${savedKey.apiKey}")
                    if (savedKey.provider == AiKeyProvider.OPENROUTER) {
                        headers["X-Title"] = "Priya AI Assistant"
                    }
                    val resp = executeHttp(endpoint, "POST", payload.toString(), headers)
                    if (resp.code !in 200..299) {
                        error(extractApiErrorMessage(resp.body) ?: "HTTP ${resp.code}")
                    }
                    val root = JSONObject(resp.body)
                    val text = root.optJSONArray("choices")
                        ?.optJSONObject(0)
                        ?.optJSONObject("message")
                        ?.optString("content", "")
                        .orEmpty()
                        .trim()
                    if (text.isBlank()) error("${savedKey.provider.displayNameBn} থেকে কোনো উত্তর আসেনি।")
                    text
                }
            }
        }
    }

    private fun probeProvider(
        provider: AiKeyProvider,
        apiKey: String,
        customBaseUrl: String
    ): KeyInspectionResult {
        val baseUrl = customBaseUrl.ifBlank { provider.defaultBaseUrl }
        if (baseUrl.isBlank()) {
            return KeyInspectionResult(
                detectedProvider = provider,
                status = ApiKeyStatus.REJECTED,
                statusMessageBn = "এই প্রোভাইডারের জন্য Base URL প্রয়োজন।",
                httpCode = 0,
                latencyMs = 0L
            )
        }

        val resp: HttpResponsePayload = when (provider) {
            AiKeyProvider.GEMINI -> {
                executeHttp(
                    urlString = "$baseUrl/models?key=$apiKey",
                    method = "GET",
                    body = null,
                    headers = emptyMap()
                )
            }

            AiKeyProvider.ANTHROPIC -> {
                executeHttp(
                    urlString = "$baseUrl/models",
                    method = "GET",
                    body = null,
                    headers = mapOf(
                        "x-api-key" to apiKey,
                        "anthropic-version" to "2023-06-01"
                    )
                )
            }

            AiKeyProvider.PERPLEXITY -> {
                val pingPayload = JSONObject().apply {
                    put("model", provider.defaultModel)
                    put("max_tokens", 4)
                    put(
                        "messages",
                        JSONArray().put(
                            JSONObject().apply {
                                put("role", "user")
                                put("content", "ping")
                            }
                        )
                    )
                }.toString()
                executeHttp(
                    urlString = "$baseUrl/chat/completions",
                    method = "POST",
                    body = pingPayload,
                    headers = mapOf("Authorization" to "Bearer $apiKey")
                )
            }

            else -> {
                val headers = mutableMapOf("Authorization" to "Bearer $apiKey")
                if (provider == AiKeyProvider.OPENROUTER) {
                    headers["X-Title"] = "Priya AI Assistant"
                }
                executeHttp(
                    urlString = "${baseUrl.trimEnd('/')}/models",
                    method = "GET",
                    body = null,
                    headers = headers
                )
            }
        }

        if (resp.errorText != null && resp.code == 0) {
            return KeyInspectionResult(
                detectedProvider = provider,
                status = ApiKeyStatus.NETWORK_ERROR,
                statusMessageBn = "সার্ভারের সাথে সংযোগ হয়নি (${resp.errorText})। ইন্টারনেট বা URL চেক করুন।",
                httpCode = 0,
                latencyMs = resp.latencyMs,
                resolvedBaseUrl = baseUrl
            )
        }

        if (resp.code in 200..299) {
            val models = parseDiscoveredModels(provider, resp.body)
            val recommended = pickRecommendedModel(provider, models)
            val modelCountText = if (models.isNotEmpty()) "${models.size}টি মডেল অ্যাভেলেবেল" else "API সচল"
            return KeyInspectionResult(
                detectedProvider = provider,
                status = ApiKeyStatus.ACTIVE,
                statusMessageBn = "অ্যাক্টিভ ও ব্যবহারযোগ্য ($modelCountText • ${resp.latencyMs}ms)",
                httpCode = resp.code,
                latencyMs = resp.latencyMs,
                discoveredModels = models,
                recommendedModel = recommended,
                resolvedBaseUrl = baseUrl
            )
        }

        val serverReason = extractApiErrorMessage(resp.body)
        val lowerReason = (serverReason ?: resp.body).lowercase()
        return when {
            resp.code == 429 && (
                lowerReason.contains("quota") ||
                    lowerReason.contains("billing") ||
                    lowerReason.contains("balance") ||
                    lowerReason.contains("credit") ||
                    lowerReason.contains("insufficient")
                ) -> {
                KeyInspectionResult(
                    detectedProvider = provider,
                    status = ApiKeyStatus.QUOTA_EXHAUSTED,
                    statusMessageBn = "কোটা বা বিলিং ব্যালেন্স শেষ (${serverReason ?: "HTTP 429"})।",
                    httpCode = resp.code,
                    latencyMs = resp.latencyMs,
                    resolvedBaseUrl = baseUrl
                )
            }

            resp.code == 429 -> {
                KeyInspectionResult(
                    detectedProvider = provider,
                    status = ApiKeyStatus.ACTIVE,
                    statusMessageBn = "Key সঠিক ও অ্যাক্টিভ, তবে মুহূর্তের রেট-লিমিট চলছে (HTTP 429)।",
                    httpCode = resp.code,
                    latencyMs = resp.latencyMs,
                    recommendedModel = provider.defaultModel,
                    resolvedBaseUrl = baseUrl
                )
            }

            resp.code == 402 -> {
                KeyInspectionResult(
                    detectedProvider = provider,
                    status = ApiKeyStatus.QUOTA_EXHAUSTED,
                    statusMessageBn = "অ্যাকাউন্টে পেমেন্ট/ক্রেডিট প্রয়োজন (HTTP 402)।",
                    httpCode = resp.code,
                    latencyMs = resp.latencyMs,
                    resolvedBaseUrl = baseUrl
                )
            }

            resp.code == 401 || resp.code == 403 -> {
                KeyInspectionResult(
                    detectedProvider = provider,
                    status = ApiKeyStatus.REJECTED,
                    statusMessageBn = "রিজেক্টেড / অবৈধ API Key (HTTP ${resp.code}${if (!serverReason.isNullOrBlank()) ": $serverReason" else ""})",
                    httpCode = resp.code,
                    latencyMs = resp.latencyMs,
                    resolvedBaseUrl = baseUrl
                )
            }

            else -> {
                KeyInspectionResult(
                    detectedProvider = provider,
                    status = ApiKeyStatus.REJECTED,
                    statusMessageBn = "নন-অ্যাক্টিভ বা সার্ভার রিজেকশন (HTTP ${resp.code}${if (!serverReason.isNullOrBlank()) ": $serverReason" else ""})",
                    httpCode = resp.code,
                    latencyMs = resp.latencyMs,
                    resolvedBaseUrl = baseUrl
                )
            }
        }
    }

    private fun parseDiscoveredModels(provider: AiKeyProvider, body: String): List<String> {
        if (body.isBlank()) return listOf(provider.defaultModel).filter { it.isNotBlank() }
        return runCatching {
            val root = JSONObject(body)
            val result = mutableListOf<String>()
            when (provider) {
                AiKeyProvider.GEMINI -> {
                    val models = root.optJSONArray("models")
                    if (models != null) {
                        for (i in 0 until models.length()) {
                            val name = models.optJSONObject(i)?.optString("name").orEmpty()
                                .removePrefix("models/")
                            if (name.isNotBlank() && !name.contains("embedding", ignoreCase = true)) {
                                result.add(name)
                            }
                        }
                    }
                }

                AiKeyProvider.PERPLEXITY -> {
                    result.addAll(listOf("sonar", "sonar-pro", "sonar-reasoning-pro"))
                }

                else -> {
                    val data = root.optJSONArray("data")
                    if (data != null) {
                        for (i in 0 until data.length()) {
                            val id = data.optJSONObject(i)?.optString("id").orEmpty()
                            if (id.isNotBlank()) result.add(id)
                        }
                    }
                }
            }
            val cleaned = result.distinct().sortedWith(
                compareBy<String>(
                    { !it.contains("6.3", true) && !it.contains("astra", true) },
                    { !it.contains("gpt-5", true) && !it.contains("gpt-4o", true) && !it.contains("claude", true) && !it.contains("gemini-4", true) && !it.contains("gemini-3.", true) && !it.contains("llama-3.3", true) && !it.contains("grok", true) && !it.contains("deepseek", true) },
                    { it.length }
                )
            ).take(25)
            cleaned.ifEmpty { listOf(provider.defaultModel).filter { it.isNotBlank() } }
        }.getOrDefault(listOf(provider.defaultModel).filter { it.isNotBlank() })
    }

    private fun pickRecommendedModel(provider: AiKeyProvider, discovered: List<String>): String {
        if (discovered.isEmpty()) return provider.defaultModel
        val preferredOrder = when (provider) {
            AiKeyProvider.OPENAI -> listOf("gpt-6.3-astra", "gpt-5", "gpt-4o", "gpt-4o-mini", "gpt-4.1-mini")
            AiKeyProvider.GEMINI -> listOf("gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.5-flash-lite")
            AiKeyProvider.ANTHROPIC -> listOf("claude-3-7-sonnet", "claude-3-5-sonnet", "claude-3-5-haiku")
            AiKeyProvider.GROQ -> listOf("llama-3.3-70b-versatile", "llama-3.1-8b-instant")
            AiKeyProvider.XAI -> listOf("grok-3", "grok-3-mini", "grok-2")
            AiKeyProvider.DEEPSEEK -> listOf("deepseek-chat", "deepseek-reasoner")
            else -> listOf(provider.defaultModel)
        }
        for (pref in preferredOrder) {
            val match = discovered.firstOrNull { it.contains(pref, ignoreCase = true) }
            if (match != null) return match
        }
        return discovered.firstOrNull() ?: provider.defaultModel
    }

    private fun extractApiErrorMessage(body: String): String? {
        if (body.isBlank()) return null
        return runCatching {
            val obj = JSONObject(body)
            val errObj = obj.optJSONObject("error")
            val msg = errObj?.optString("message")?.takeIf { it.isNotBlank() }
                ?: obj.optString("message").takeIf { it.isNotBlank() }
                ?: obj.optString("detail").takeIf { it.isNotBlank() }
            msg?.take(140)
        }.getOrNull()
    }

    private fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        val withScheme = if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            "https://$trimmed"
        } else {
            trimmed
        }
        return runCatching {
            val parsed = URL(withScheme)
            if (parsed.protocol != "https" && parsed.protocol != "http") "" else withScheme
        }.getOrDefault("")
    }

    private fun executeHttp(
        urlString: String,
        method: String,
        body: String?,
        headers: Map<String, String>
    ): HttpResponsePayload {
        val started = System.currentTimeMillis()
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 10_000
                readTimeout = 20_000
                setRequestProperty("Accept", "application/json")
                if (body != null) {
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    doOutput = true
                }
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            if (body != null) {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(body)
                    writer.flush()
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val respText = if (stream != null) {
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            } else {
                ""
            }
            HttpResponsePayload(
                code = code,
                body = respText,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
            )
        } catch (e: Exception) {
            HttpResponsePayload(
                code = 0,
                body = "",
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                errorText = e.localizedMessage ?: e.javaClass.simpleName
            )
        } finally {
            conn?.disconnect()
        }
    }
}
