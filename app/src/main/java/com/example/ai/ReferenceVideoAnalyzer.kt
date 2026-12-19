package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.data.VideoCrewRole
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import com.example.data.AssistantSettingsRepository

private const val TAG = "RefVideoAnalyzer"

data class ReferenceVideoAnalysisResult(
    val url: String,
    val title: String,
    val authorOrPlatform: String,
    val localThumbPath: String,
    val summaryBlueprintBn: String,
    val roleBriefs: Map<String, String>,
    val suggestedTopicBn: String
)

/**
 * Fetches real metadata & thumbnail imagery from YouTube / Facebook / TikTok / web video links
 * and uses multimodal Gemini AI (or active Vault API key) to inspect the video style, visuals,
 * character appearance, editing pace, and assign exact tailored tasks to all 18 AI crew agents.
 */
class ReferenceVideoAnalyzer(
    private val context: Context,
    private val settingsRepository: AssistantSettingsRepository,
    private val universalAiKeyManager: UniversalAiKeyManager
) {
    private val youtubeIdRegex = Regex(
        """(?:youtube\.com/(?:watch\?v=|shorts/|embed/|live/)|youtu\.be/)([a-zA-Z0-9_-]{11})"""
    )
    private val ogTitleRegex = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val ogDescRegex = Regex("""<meta[^>]+property=["']og:description["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val ogImageRegex = Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val ogSiteRegex = Regex("""<meta[^>]+property=["']og:site_name["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val htmlTitleRegex = Regex("""<title[^>]*>([^<]+)</title>""", RegexOption.IGNORE_CASE)

    suspend fun analyzeReferenceLink(
        rawUrl: String,
        extraUserNotes: String = ""
    ): Result<ReferenceVideoAnalysisResult> = withContext(Dispatchers.IO) {
        val cleanUrl = rawUrl.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            return@withContext Result.failure(
                IllegalArgumentException("সঠিক YouTube বা Facebook ভিডিও লিংক দিন (https:// দিয়ে শুরু)।")
            )
        }

        try {
            // 1. Fetch real video metadata + thumbnail URL
            val meta = fetchMetadata(cleanUrl)

            // 2. Download thumbnail bitmap so multimodal AI can visually inspect characters & style
            val thumbPair = downloadThumbnail(meta.thumbnailUrl, cleanUrl)
            val thumbBitmap = thumbPair?.first
            val localThumbPath = thumbPair?.second.orEmpty()

            // 3. Optional live web research fallback if page blocked direct metadata
            val researchSnippet = if (meta.title.isBlank() && meta.description.isBlank()) {
                runCatching {
                    val q = listOf(meta.platformLabel, cleanUrl.substringAfterLast("/").take(30), extraUserNotes)
                        .filter { it.isNotBlank() }.joinToString(" ")
                    val report = LiveWebResearchService.research(q.ifBlank { cleanUrl }, maxSources = 3)
                    if (report.hasResults) report.toAiContextBlock() else ""
                }.getOrDefault("")
            } else ""

            // 4. Ask Multimodal AI to analyze video type, visuals, characters, and assign exact tasks to all 18 AIs
            val roleListSpec = VideoCrewRole.entries.joinToString("\n") { role ->
                "${role.id}: ${role.nameBn} (${role.shortRoleBn})"
            }

            val prompt = buildString {
                appendLine("তুমি একজন এক্সিকিউটিভ AI ভিডিও ডিরেক্টর ও স্টাইল বিশ্লেষক। ইউজার নিচের একটি রেফারেন্স ভিডিও (YouTube/Facebook/TikTok/Web) লিংক দিয়েছেন এবং ঠিক এরকম স্টাইলের একটি নতুন ভিডিও বানাতে চান।")
                appendLine()
                appendLine("রেফারেন্স ভিডিও লিংক: $cleanUrl")
                appendLine("প্ল্যাটফর্ম: ${meta.platformLabel}")
                if (meta.title.isNotBlank()) appendLine("ভিডিও টাইটেল: ${meta.title}")
                if (meta.author.isNotBlank()) appendLine("চ্যানেল/পেজ: ${meta.author}")
                if (meta.description.isNotBlank()) appendLine("বিবরণ: ${meta.description.take(800)}")
                if (extraUserNotes.isNotBlank()) appendLine("ইউজারের অতিরিক্ত নোট: ${extraUserNotes.trim()}")
                if (researchSnippet.isNotBlank()) appendLine("\n$researchSnippet")
                if (thumbBitmap != null) {
                    appendLine("\nসংযুক্ত ছবিটি এই রেফারেন্স ভিডিওর আসল থাম্বনেইল/ফ্রেম। ছবিটি গভীরভাবে দেখে এর রঙ, লাইটিং, ক্যারেক্টারের চেহারা, পোশাক, এক্সপ্রেশন, ফন্ট স্টাইল ও কম্পোজিশন নির্ভুলভাবে বিশ্লেষণ করো।")
                } else {
                    appendLine("\nলক্ষ্য: এই লিংকটির প্ল্যাটফর্ম সরাসরি থাম্বনেইল দেয়নি (যেমন প্রাইভেট বা লগইন-ওয়াল্ড Facebook পোস্ট)। টাইটেল/বিবরণ/ইউজারের নোটের ভিত্তিতে সবচেয়ে বাস্তবসম্মত নির্দেশনা দাও এবং কোথায় অতিরিক্ত বিবরণ দরকার তা স্পষ্টভাবে উল্লেখ করো।")
                }
                appendLine()
                appendLine("তোমার উত্তর STRICTLY এই ৩টি সেকশনে বাংলায় দাও:")
                appendLine("SUGGESTED_TOPIC: (এই রেফারেন্স ভিডিওর স্টাইলে বানানো যায় এমন ১টি পরিষ্কার বাংলা ভিডিও টপিক)")
                appendLine()
                appendLine("BLUEPRINT:")
                appendLine("• ভিডিওর ধরন ও প্ল্যাটফর্ম স্টাইল: ...")
                appendLine("• ভিজ্যুয়াল লুক, কালার ও লাইটিং: ...")
                appendLine("• ক্যারেক্টারের চেহারা, পোশাক ও এক্সপ্রেশন: ...")
                appendLine("• এডিটিং পেসিং, জুম-কাট ও এনিমেশন: ...")
                appendLine("• ভয়েসওভার ও সাউন্ড/মিউজিক মুড: ...")
                appendLine()
                appendLine("CREW_BRIEFS:")
                appendLine("নিচের ১৮ জন AI-এর প্রত্যেককে ঠিক ১ লাইনে পরিষ্কার বাংলা নির্দেশনা দাও (এই ফরম্যাটে `role_id: তার সুনির্দিষ্ট কাজ`):")
                appendLine(roleListSpec)
            }

            val rawResponse = runMultimodalOrTextAi(prompt, thumbBitmap)
            val parsed = parseAnalysisResponse(rawResponse, meta, cleanUrl, localThumbPath)
            thumbBitmap?.recycle()
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "analyzeReferenceLink failed", e)
            Result.failure(Exception(e.localizedMessage ?: "রেফারেন্স ভিডিও লিংকটি বিশ্লেষণ করা যায়নি।"))
        }
    }

    private data class LinkMeta(
        val platformLabel: String,
        val title: String,
        val author: String,
        val description: String,
        val thumbnailUrl: String
    )

    private fun fetchMetadata(url: String): LinkMeta {
        val lower = url.lowercase()
        val ytMatch = youtubeIdRegex.find(url)
        if (ytMatch != null) {
            val videoId = ytMatch.groupValues[1]
            val oembedTitle: String
            val oembedAuthor: String
            val oembedThumb: String
            val oembed = fetchYouTubeOEmbed("https://www.youtube.com/watch?v=$videoId")
            oembedTitle = oembed?.optString("title", "").orEmpty()
            oembedAuthor = oembed?.optString("author_name", "").orEmpty()
            oembedThumb = oembed?.optString("thumbnail_url", "").orEmpty()
                .ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }

            return LinkMeta(
                platformLabel = if ("shorts" in lower) "YouTube Shorts" else "YouTube",
                title = oembedTitle,
                author = oembedAuthor,
                description = "",
                thumbnailUrl = oembedThumb
            )
        }

        val platform = when {
            "facebook.com" in lower || "fb.watch" in lower || "fb.com" in lower -> "Facebook ভিডিও/রিলস"
            "instagram.com" in lower -> "Instagram Reels"
            "tiktok.com" in lower -> "TikTok"
            else -> "ওয়েব ভিডিও লিংক"
        }

        val html = fetchHtmlHead(url)
        val title = decodeHtmlEntities(ogTitleRegex.find(html)?.groupValues?.get(1)
            ?: htmlTitleRegex.find(html)?.groupValues?.get(1).orEmpty()).trim()
        val desc = decodeHtmlEntities(ogDescRegex.find(html)?.groupValues?.get(1).orEmpty()).trim()
        val img = decodeHtmlEntities(ogImageRegex.find(html)?.groupValues?.get(1).orEmpty()).trim()
        val site = decodeHtmlEntities(ogSiteRegex.find(html)?.groupValues?.get(1).orEmpty()).trim()

        return LinkMeta(
            platformLabel = site.ifBlank { platform },
            title = title,
            author = site,
            description = desc,
            thumbnailUrl = img
        )
    }

    private fun fetchYouTubeOEmbed(watchUrl: String): JSONObject? {
        var conn: HttpURLConnection? = null
        return try {
            val encoded = URLEncoder.encode(watchUrl, "UTF-8")
            val endpoint = "https://www.youtube.com/oembed?url=$encoded&format=json"
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode in 200..299) {
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                JSONObject(body)
            } else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchHtmlHead(url: String): String {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
                )
                setRequestProperty("Accept", "text/html")
            }
            if (conn.responseCode in 200..299) {
                val bytes = ByteArray(120_000)
                val read = conn.inputStream.use { stream ->
                    var total = 0
                    while (total < bytes.size) {
                        val n = stream.read(bytes, total, bytes.size - total)
                        if (n <= 0) break
                        total += n
                    }
                    total
                }
                String(bytes, 0, read.coerceAtLeast(0), Charsets.UTF_8)
            } else ""
        } catch (_: Exception) {
            ""
        } finally {
            conn?.disconnect()
        }
    }

    private fun downloadThumbnail(thumbUrl: String, sourceUrl: String): Pair<Bitmap, String>? {
        if (!thumbUrl.startsWith("http://") && !thumbUrl.startsWith("https://")) return null
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(thumbUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 15_000
            }
            if (conn.responseCode !in 200..299) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.size < 512) return null
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val dir = File(context.filesDir, "video_studio_refs").apply { mkdirs() }
            val hash = sha256(sourceUrl).take(16)
            val file = File(dir, "ref_$hash.jpg")
            FileOutputStream(file).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            bmp to file.absolutePath
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private suspend fun runMultimodalOrTextAi(prompt: String, thumbBitmap: Bitmap?): String {
        val activeCustomKey = runCatching { settingsRepository.getActiveCustomAiKey() }.getOrNull()
        // When custom key is active and either no thumbnail or App Check isn't ready, use custom Vault key
        if (activeCustomKey != null && (thumbBitmap == null || !isAppCheckReadyForAutoAi())) {
            val res = universalAiKeyManager.generateChatReply(
                savedKey = activeCustomKey,
                userPrompt = prompt,
                systemInstruction = "তুমি একজন প্রো-লেভেল ভিডিও ডিরেক্টর। নির্দেশিত ফরম্যাটে পরিষ্কার বাংলায় উত্তর দাও।",
                historyPairs = emptyList(),
                enableLiveResearch = false
            )
            val text = res.getOrNull()?.trim().orEmpty()
            if (text.isNotBlank()) return text
        }

        val inputContent = content {
            if (thumbBitmap != null) {
                image(thumbBitmap)
            }
            text(prompt)
        }

        suspend fun invoke(modelName: String, level: ThinkingLevel, timeoutMs: Long): String {
            return withTimeout(timeoutMs) {
                val model = Firebase.ai.generativeModel(
                    modelName = modelName,
                    generationConfig = generationConfig {
                        thinkingConfig = thinkingConfig { thinkingLevel = level }
                        maxOutputTokens = 2600
                        temperature = 0.55f
                    }
                )
                val resp = model.generateContent(inputContent)
                resp.text.orEmpty().trim().ifBlank { error("AI থেকে খালি বিশ্লেষণ এসেছে।") }
            }
        }

        return try {
            invoke("gemini-4-hydrogen", ThinkingLevel.LOW, 28_000L)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Primary multimodal analysis failed, trying lite fallback: ${e.message}")
            invoke("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, 32_000L)
        }
    }

    private fun parseAnalysisResponse(
        raw: String,
        meta: LinkMeta,
        url: String,
        localThumbPath: String
    ): ReferenceVideoAnalysisResult {
        val suggestedTopic = raw.lineSequence()
            .firstOrNull { it.trim().startsWith("SUGGESTED_TOPIC", ignoreCase = true) }
            ?.substringAfter(":", "")
            ?.trim()
            ?.replace("**", "")
            ?.take(90)
            .orEmpty()
            .ifBlank { meta.title.ifBlank { "${meta.platformLabel} স্টাইলের নতুন ভিডিও" } }

        val blueprintStart = raw.indexOf("BLUEPRINT", ignoreCase = true)
        val briefsStart = raw.indexOf("CREW_BRIEFS", ignoreCase = true)

        val blueprintText = when {
            blueprintStart >= 0 && briefsStart > blueprintStart ->
                raw.substring(blueprintStart, briefsStart).substringAfter(":", "").trim()
            blueprintStart >= 0 ->
                raw.substring(blueprintStart).substringAfter(":", "").trim()
            else -> raw.take(1200).trim()
        }.replace("**", "").trim()

        val briefsBlock = if (briefsStart >= 0) raw.substring(briefsStart) else ""
        val roleBriefs = mutableMapOf<String, String>()
        val validIds = VideoCrewRole.entries.associateBy { it.id }

        for (line in briefsBlock.lineSequence()) {
            val clean = line.trim().removePrefix("-").removePrefix("*").removePrefix("•").trim()
            val colonIdx = clean.indexOf(':')
            if (colonIdx <= 1) continue
            val key = clean.substring(0, colonIdx).trim().replace("`", "").replace("**", "").lowercase()
            val value = clean.substring(colonIdx + 1).trim().replace("**", "")
            if (key in validIds && value.length >= 6) {
                roleBriefs[key] = value.take(260)
            }
        }

        // Fill any missing roles gracefully using the blueprint summary so all 18 AIs receive a brief
        if (blueprintText.isNotBlank()) {
            VideoCrewRole.entries.forEach { role ->
                if (role.id !in roleBriefs) {
                    roleBriefs[role.id] = "রেফারেন্স ভিডিওর স্টাইল ও মুড বজায় রেখে ${role.shortRoleBn} সম্পন্ন করো।"
                }
            }
        }

        return ReferenceVideoAnalysisResult(
            url = url,
            title = meta.title.ifBlank { suggestedTopic },
            authorOrPlatform = listOf(meta.platformLabel, meta.author).filter { it.isNotBlank() }.distinct().joinToString(" • "),
            localThumbPath = localThumbPath,
            summaryBlueprintBn = blueprintText,
            roleBriefs = roleBriefs,
            suggestedTopicBn = suggestedTopic
        )
    }

    private fun decodeHtmlEntities(input: String): String =
        input.replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&#x27;", "'")

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
