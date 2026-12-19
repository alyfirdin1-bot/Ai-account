package com.example.ai

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WebResearchSource(
    val title: String,
    val url: String,
    val snippet: String,
    val origin: String
)

data class WebResearchReport(
    val query: String,
    val timestampLabel: String,
    val sources: List<WebResearchSource>
) {
    val hasResults: Boolean get() = sources.isNotEmpty()

    fun toAiContextBlock(): String {
        if (sources.isEmpty()) return ""
        val sb = StringBuilder()
        sb.appendLine("[লাইভ ইন্টারনেট রিসার্চ ডেটা — সময়: $timestampLabel]")
        sb.appendLine("অনুসন্ধান: $query")
        sources.forEachIndexed { idx, src ->
            sb.appendLine("${idx + 1}. ${src.title} (${src.origin})")
            if (src.snippet.isNotBlank()) sb.appendLine("   তথ্য: ${src.snippet}")
            if (src.url.isNotBlank()) sb.appendLine("   সূত্র: ${src.url}")
        }
        sb.appendLine("নির্দেশনা: উপরের সাম্প্রতিক লাইভ ইন্টারনেট তথ্য ব্যবহার করে সঠিক, নির্ভুল ও স্বাভাবিক বাংলায় উত্তর দাও। প্রয়োজনে সংক্ষেপে সূত্রের নাম উল্লেখ করো। পুরোনো অনুমান দিবে না।")
        return sb.toString().trim()
    }

    fun toToolMessageBn(): String {
        if (sources.isEmpty()) {
            return "'$query' বিষয়ে এই মুহূর্তে লাইভ ইন্টারনেটে কোনো স্পষ্ট ফলাফল পাওয়া যায়নি। ইন্টারনেট সংযোগ যাচাই করে আবার চেষ্টা করা যেতে পারে।"
        }
        val sb = StringBuilder()
        sb.appendLine("'$query' বিষয়ে লাইভ ইন্টারনেট থেকে ${sources.size}টি সূত্র পাওয়া গেছে ($timestampLabel):")
        sources.forEachIndexed { idx, src ->
            sb.append("${idx + 1}. ${src.title}")
            if (src.snippet.isNotBlank()) sb.append(" — ${src.snippet}")
            if (src.url.isNotBlank()) sb.append(" [${src.url}]")
            sb.appendLine()
        }
        return sb.toString().trim()
    }
}

object LiveWebResearchService {
    private const val TAG = "LiveWebResearch"
    private const val CONNECT_TIMEOUT_MS = 4_500
    private const val READ_TIMEOUT_MS = 6_500
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val pureDeviceCommandPhrases = listOf(
        "টর্চ জ্বালাও", "টর্চ বন্ধ", "লাইট অন", "লাইট অফ", "ফ্ল্যাশলাইট",
        "ওয়াইফাই অন", "ওয়াইফাই অফ", "wifi on", "wifi off",
        "ব্লুটুথ অন", "ব্লুটুথ অফ", "bluetooth on", "bluetooth off",
        "ভলিউম বাড়াও", "ভলিউম কমাও", "সাউন্ড কমাও", "সাউন্ড বাড়াও", "মিউট করো",
        "কল ধরো", "কল কাটো", "ফোন কাটো", "হোম স্ক্রিন", "ব্যাক যাও",
        "অ্যালার্ম দাও", "টাইমার দাও", "পোশাক বদলাও", "আগের পোশাক",
        "অ্যাপ্রন পরো", "কার্ডিগান পরো", "হ্যালো", "হাই", "কেমন আছো", "কেমন আছেন",
        "তুমি কে", "ধন্যবাদ", "থ্যাংক ইউ", "গুড মর্নিং", "গুড নাইট", "শুভ রাত্রি",
        "শুভ সকাল", "ভালো আছি", "hello", "hi", "hey", "thanks", "thank you", "bye"
    )

    private val researchSignalTokens = listOf(
        "আজ", "এখন", "সর্বশেষ", "নতুন", "লাইভ", "খবর", "নিউজ", "আবহাওয়া", "বৃষ্টি",
        "দাম", "রেট", "ডলার", "স্বর্ণ", "সোনা", "শেয়ার", "ক্রিকেট", "ফুটবল", "স্কোর",
        "ম্যাচ", "রিভিউ", "তুলনা", "রিসার্চ", "সার্চ", "খুঁজে", "ইন্টারনেট", "গুগল",
        "ওয়েব", "উইকিপিডিয়া", "কত", "কখন", "কোথায়", "কেন", "কী", "কি", "কে", "কোন",
        "তারিখ", "সাল", "ইতিহাস", "তথ্য", "বিস্তারিত", "জানাও", "বলো", "দেখো", "লিস্ট",
        "তালিকা", "কোম্পানি", "মডেল", "রিলিজ", "আপডেট", "ভিসা", "টিকেট", "রেজাল্ট",
        "today", "now", "latest", "recent", "live", "news", "weather", "price", "rate",
        "usd", "bdt", "gold", "stock", "score", "match", "review", "compare", "research",
        "search", "web", "internet", "google", "wiki", "who", "what", "when", "where",
        "why", "how", "release", "update", "version", "best", "top", "fact", "explain",
        "history", "result", "current", "2025", "2026", "2027"
    )

    private val bengaliRegex = Regex("[\u0980-\u09FF]")
    private val ddgResultRowRegex = Regex(
        """<a[^>]*class=['"]result-link['"][^>]*href=['"]([^'"]+)['"][^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val ddgSnippetRegex = Regex(
        """<td[^>]*class=['"]result-snippet['"][^>]*>(.*?)</td>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val htmlTagRegex = Regex("<[^>]+>")
    private val whitespaceRegex = Regex("\\s+")

    private val localActionCommandTokens = listOf(
        "টর্চ", "ফ্ল্যাশলাইট", "লাইট অন", "লাইট অফ",
        "ওয়াইফাই", "wifi", "ব্লুটুথ", "bluetooth",
        "ভলিউম", "সাউন্ড", "মিউট", "কল ধর", "কল কাট", "ফোন কাট", "কল কর",
        "অ্যালার্ম", "টাইমার", "রিমাইন্ডার", "হোম স্ক্রিন", "ব্যাক যাও",
        "পোশাক", "অ্যাপ্রন", "কার্ডিগান", "ওয়ালপেপার",
        "অ্যাপ খোল", "অ্যাপ বন্ধ", "মেমোরি", "নোট সেভ", "নোট লেখ",
        "হিসাব", "খরচ যোগ", "আয় যোগ", "ছবি বানাও", "ছবি আঁক",
        "ফোকাস মোড", "স্ক্রিন পড়", "স্ক্রিন অনুবাদ", "মেসেজ পাঠা", "এসএমএস পাঠা",
        "open app", "close app", "flashlight", "torch", "set alarm", "set timer",
        "volume up", "volume down", "mute", "call ", "make call", "sos"
    )

    /**
     * Returns true when a prompt is a local phone/device/app-control command
     * that must be handled by Android function-calling tools instead of web search.
     */
    fun isLikelyLocalDeviceCommand(rawPrompt: String): Boolean {
        val clean = rawPrompt.trim().lowercase()
        if (clean.isBlank()) return false
        if (clean.length <= 26 && pureDeviceCommandPhrases.any { clean == it || clean.startsWith("$it ") }) {
            return true
        }
        return localActionCommandTokens.any { token -> clean.contains(token) }
    }

    /**
     * Returns true when a prompt should trigger automatic live internet research.
     * When [alwaysSearch] is enabled, every non-device-control prompt searches the live web.
     */
    fun shouldAutoResearch(rawPrompt: String, alwaysSearch: Boolean = false): Boolean {
        val clean = rawPrompt.trim().lowercase()
        if (clean.length < 3) return false
        if (isLikelyLocalDeviceCommand(clean)) return false
        if (alwaysSearch) return true
        if (clean.contains("http://") || clean.contains("https://") || clean.contains("?")) return true
        if (researchSignalTokens.any { token -> clean.contains(token) }) return true
        // Longer natural-language questions generally benefit from live context
        return clean.length >= 28
    }

    suspend fun research(
        query: String,
        maxSources: Int = 5
    ): WebResearchReport = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim().take(240)
        val timestamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
        if (cleanQuery.isBlank()) {
            return@withContext WebResearchReport(cleanQuery, timestamp, emptyList())
        }

        val hasBengali = bengaliRegex.containsMatchIn(cleanQuery)
        val results = coroutineScope {
            val ddgDeferred = async { fetchDuckDuckGoLite(cleanQuery, maxSources) }
            val wikiBnDeferred = if (hasBengali) {
                async { fetchWikipediaSummary("bn", cleanQuery) }
            } else null
            val wikiEnDeferred = async { fetchWikipediaSummary("en", cleanQuery) }

            val combined = mutableListOf<WebResearchSource>()
            combined.addAll(ddgDeferred.await())
            wikiBnDeferred?.await()?.let { combined.add(it) }
            wikiEnDeferred.await()?.let { combined.add(it) }
            combined
        }

        val deduped = results
            .distinctBy { it.url.ifBlank { it.title.lowercase() } }
            .take(maxSources)

        Log.d(TAG, "Live research for '$cleanQuery' returned ${deduped.size} sources.")
        WebResearchReport(cleanQuery, timestamp, deduped)
    }

    private fun fetchDuckDuckGoLite(query: String, maxResults: Int): List<WebResearchSource> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val html = httpGet("https://lite.duckduckgo.com/lite/?q=$encoded")
            if (html.isBlank()) return emptyList()

            val linkMatches = ddgResultRowRegex.findAll(html).toList()
            val snippetMatches = ddgSnippetRegex.findAll(html).toList()
            val list = mutableListOf<WebResearchSource>()

            for (i in linkMatches.indices) {
                if (list.size >= maxResults) break
                val rawHref = linkMatches[i].groupValues.getOrNull(1).orEmpty()
                val title = cleanHtmlText(linkMatches[i].groupValues.getOrNull(2).orEmpty())
                val resolvedUrl = resolveDuckDuckGoUrl(rawHref)
                val snippet = cleanHtmlText(snippetMatches.getOrNull(i)?.groupValues?.getOrNull(1).orEmpty())
                    .take(280)

                if (title.isNotBlank() && (snippet.isNotBlank() || resolvedUrl.startsWith("http"))) {
                    list.add(
                        WebResearchSource(
                            title = title.take(120),
                            url = resolvedUrl,
                            snippet = snippet,
                            origin = extractDomain(resolvedUrl).ifBlank { "Web" }
                        )
                    )
                }
            }
            list
        } catch (e: Exception) {
            Log.w(TAG, "DuckDuckGo live search failed: ${e.message}")
            emptyList()
        }
    }

    private fun fetchWikipediaSummary(lang: String, query: String): WebResearchSource? {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val searchUrl =
                "https://$lang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&utf8=1&format=json&srlimit=1"
            val searchJson = httpGet(searchUrl)
            if (searchJson.isBlank()) return null

            val firstHit = JSONObject(searchJson)
                .optJSONObject("query")
                ?.optJSONArray("search")
                ?.optJSONObject(0) ?: return null

            val title = firstHit.optString("title").trim()
            val snippetFallback = cleanHtmlText(firstHit.optString("snippet"))
            if (title.isBlank()) return null

            val encodedTitle = URLEncoder.encode(title.replace(' ', '_'), "UTF-8")
            val summaryJson = runCatching {
                httpGet("https://$lang.wikipedia.org/api/rest_v1/page/summary/$encodedTitle")
            }.getOrDefault("")

            val extract = if (summaryJson.isNotBlank()) {
                runCatching {
                    JSONObject(summaryJson).optString("extract").trim()
                }.getOrDefault("")
            } else ""

            val pageUrl = "https://$lang.wikipedia.org/wiki/$encodedTitle"
            val finalSnippet = (extract.ifBlank { snippetFallback }).take(320)
            if (finalSnippet.isBlank()) return null

            WebResearchSource(
                title = title,
                url = pageUrl,
                snippet = finalSnippet,
                origin = if (lang == "bn") "বাংলা উইকিপিডিয়া" else "Wikipedia"
            )
        } catch (e: Exception) {
            Log.w(TAG, "Wikipedia ($lang) lookup failed: ${e.message}")
            null
        }
    }

    private fun resolveDuckDuckGoUrl(rawHref: String): String {
        val decodedHref = decodeHtmlEntities(rawHref).trim()
        val marker = "uddg="
        val idx = decodedHref.indexOf(marker)
        if (idx >= 0) {
            val tail = decodedHref.substring(idx + marker.length).substringBefore('&')
            return runCatching { URLDecoder.decode(tail, "UTF-8") }.getOrDefault(decodedHref)
        }
        return when {
            decodedHref.startsWith("//") -> "https:$decodedHref"
            decodedHref.startsWith("http://") || decodedHref.startsWith("https://") -> decodedHref
            else -> ""
        }
    }

    private fun extractDomain(urlStr: String): String {
        if (urlStr.isBlank()) return ""
        return runCatching {
            URL(urlStr).host.removePrefix("www.")
        }.getOrDefault("")
    }

    private fun cleanHtmlText(raw: String): String {
        if (raw.isBlank()) return ""
        val withoutTags = htmlTagRegex.replace(raw, " ")
        return whitespaceRegex.replace(decodeHtmlEntities(withoutTags), " ").trim()
    }

    private fun decodeHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace("&#x27;", "'")
            .replace("&#x2F;", "/")
    }

    private fun httpGet(urlString: String): String {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "text/html,application/json;q=0.9,*/*;q=0.8")
                setRequestProperty("Accept-Language", "bn-BD,bn;q=0.9,en-US;q=0.8,en;q=0.7")
            }
            if (conn.responseCode !in 200..299) return ""
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        } finally {
            conn?.disconnect()
        }
    }
}
