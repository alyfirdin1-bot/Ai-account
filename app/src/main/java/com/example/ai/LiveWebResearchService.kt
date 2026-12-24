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
        sb.appendLine("[লাইভ ইন্টারনেট রিসার্চ ডেটা — আজকের প্রকৃত তারিখ ও সময়: $timestampLabel]")
        sb.appendLine("অনুসন্ধান: $query")
        sources.forEachIndexed { idx, src ->
            sb.appendLine("${idx + 1}. ${src.title} (${src.origin})")
            if (src.snippet.isNotBlank()) sb.appendLine("   যাচাইকৃত তথ্য: ${src.snippet}")
            if (src.url.isNotBlank()) sb.appendLine("   সূত্র URL: ${src.url}")
        }
        sb.appendLine("কঠোর সত্যতা নির্দেশনা: উপরের সাম্প্রতিক ও যাচাইকৃত লাইভ ইন্টারনেট তথ্য থেকেই সরাসরি ও নির্ভুল বাংলায় উত্তর দাও। কোনো তথ্য বা তারিখ উপরে না থাকলে কল্পনা বা পুরোনো অনুমান দিয়ে উত্তর বানাবে না; যতটুকু নিশ্চিত তথ্য পাওয়া গেছে ততটুকুই সূত্রসহ বলবে।")
        return sb.toString().trim()
    }

    fun toToolMessageBn(): String {
        if (sources.isEmpty()) {
            return "'$query' বিষয়ে এই মুহূর্তে লাইভ ইন্টারনেটে কোনো নিশ্চিত ফলাফল পাওয়া যায়নি। ইন্টারনেট সংযোগ যাচাই করে বা আরও নির্দিষ্ট কী-ওয়ার্ড দিয়ে চেষ্টা করুন।"
        }
        val sb = StringBuilder()
        sb.appendLine("'$query' বিষয়ে লাইভ ইন্টারনেট থেকে ${sources.size}টি যাচাইকৃত সূত্র পাওয়া গেছে ($timestampLabel):")
        sources.forEachIndexed { idx, src ->
            sb.append("${idx + 1}. ${src.title} (${src.origin})")
            if (src.snippet.isNotBlank()) sb.append(" — ${src.snippet}")
            if (src.url.isNotBlank()) sb.append(" [${src.url}]")
            sb.appendLine()
        }
        return sb.toString().trim()
    }

    fun toHumanReadableBengaliReport(notePrefix: String? = null): String {
        if (sources.isEmpty()) {
            return "'$query' বিষয়ে এই মুহূর্তে লাইভ ইন্টারনেটে কোনো ফলাফল পাওয়া যায়নি।"
        }
        return buildString {
            if (!notePrefix.isNullOrBlank()) {
                appendLine(notePrefix.trim())
                appendLine()
            }
            appendLine("🌐 '$query' — সরাসরি লাইভ ইন্টারনেট তথ্য ($timestampLabel):")
            sources.forEachIndexed { idx, src ->
                appendLine()
                append("${idx + 1}. ${src.title}")
                if (src.origin.isNotBlank()) append(" (${src.origin})")
                appendLine()
                if (src.snippet.isNotBlank() && !src.snippet.equals(src.title, ignoreCase = true)) {
                    appendLine("   ${src.snippet}")
                }
                if (src.url.isNotBlank()) {
                    appendLine("   🔗 ${src.url}")
                }
            }
        }.trim()
    }
}

object LiveWebResearchService {
    private const val TAG = "LiveWebResearch"
    private const val CONNECT_TIMEOUT_MS = 5_000
    private const val READ_TIMEOUT_MS = 7_000
    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    private const val API_USER_AGENT =
        "PriyaAssistantAndroid/1.0 (https://priya-assistant.app; contact@priya-assistant.app)"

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
        "আজ", "এখন", "সর্বশেষ", "নতুন", "লাইভ", "খবর", "নিউজ", "আবহাওয়া", "আবহাওয়া", "বৃষ্টি",
        "দাম", "রেট", "ডলার", "স্বর্ণ", "সোনা", "শেয়ার", "ক্রিকেট", "ফুটবল", "স্কোর",
        "ম্যাচ", "রিভিউ", "তুলনা", "রিসার্চ", "সার্চ", "খুঁজে", "ইন্টারনেট", "গুগল",
        "ওয়েব", "উইকিপিডিয়া", "কত", "কখন", "কোথায়", "কোথায়", "কেন", "কী", "কি", "কে", "কোন",
        "তারিখ", "সাল", "ইতিহাস", "তথ্য", "বিস্তারিত", "জানাও", "বলো", "দেখো", "লিস্ট",
        "তালিকা", "কোম্পানি", "মডেল", "রিলিজ", "আপডেট", "ভিসা", "টিকেট", "রেজাল্ট",
        "today", "now", "latest", "recent", "live", "news", "weather", "price", "rate",
        "usd", "bdt", "gold", "stock", "score", "match", "review", "compare", "research",
        "search", "web", "internet", "google", "wiki", "who", "what", "when", "where",
        "why", "how", "release", "update", "version", "best", "top", "fact", "explain",
        "history", "result", "current", "2025", "2026", "2027"
    )

    private val currencyTokens = listOf(
        "ডলার", "টাকা", "রিয়াল", "রিয়াল", "ইউরো", "পাউন্ড", "রুপি", "দিরহাম", "রিঙ্গিত",
        "dollar", "usd", "bdt", "sar", "eur", "gbp", "inr", "aed", "myr", "currency", "exchange", "rate"
    )

    private val weatherTokens = listOf(
        "আবহাওয়া", "আবহাওয়া", "তাপমাত্রা", "বৃষ্টি", "গরম", "ঠান্ডা", "শীত", "weather", "temperature", "forecast", "rain"
    )

    private val bnCityToEn = mapOf(
        "ঢাকা" to "Dhaka",
        "বগুড়া" to "Bogura",
        "বগুড়া" to "Bogura",
        "চট্টগ্রাম" to "Chattogram",
        "সিলেট" to "Sylhet",
        "রাজশাহী" to "Rajshahi",
        "খুলনা" to "Khulna",
        "বরিশাল" to "Barishal",
        "রংপুর" to "Rangpur",
        "ময়মনসিংহ" to "Mymensingh",
        "ময়মনসিংহ" to "Mymensingh",
        "কক্সবাজার" to "Cox's Bazar",
        "কুমিল্লা" to "Cumilla",
        "গাজীপুর" to "Gazipur",
        "নারায়ণগঞ্জ" to "Narayanganj",
        "নারায়ণগঞ্জ" to "Narayanganj",
        "যশোর" to "Jashore",
        "দিনাজপুর" to "Dinajpur",
        "পাবনা" to "Pabna",
        "টাঙ্গাইল" to "Tangail",
        "কলকাতা" to "Kolkata",
        "দিল্লি" to "Delhi",
        "লন্ডন" to "London",
        "নিউইয়র্ক" to "New York",
        "দুবাই" to "Dubai",
        "রিয়াদ" to "Riyadh",
        "রিয়াদ" to "Riyadh",
        "মক্কা" to "Mecca",
        "মদিনা" to "Medina",
        "কুয়ালালামপুর" to "Kuala Lumpur"
    )

    private val bengaliRegex = Regex("[\u0980-\u09FF]")
    private val latinWordRegex = Regex("[A-Za-z0-9]{2,}")
    private val ddgResultRowRegex = Regex(
        """<a[^>]*class=['"]result-link['"][^>]*href=['"]([^'"]+)['"][^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val ddgSnippetRegex = Regex(
        """<td[^>]*class=['"]result-snippet['"][^>]*>(.*?)</td>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val rssItemRegex = Regex(
        """<item>(.*?)</item>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val htmlTagRegex = Regex("<[^>]+>")
    private val scriptStyleRegex = Regex(
        "<(script|style|noscript|svg|header|footer|nav)[^>]*>.*?</\\1>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val whitespaceRegex = Regex("\\s+")

    private val queryStopWords = setOf(
        "কি", "কী", "কে", "কোন", "কখন", "কোথায়", "কোথায়", "কেন", "কীভাবে", "কিভাবে",
        "হয়েছে", "হয়েছে", "হয়", "হয়", "হবে", "করো", "করে", "বলো", "জানাও", "দেখাও",
        "বুঝিয়ে", "বুঝিয়ে", "দাও", "আছে", "ছিল", "তারিখ", "তারিখে", "সম্পর্কে", "নিয়ে",
        "নিয়ে", "বিস্তারিত", "সার্চ", "ইন্টারনেট", "থেকে", "এবং", "ও", "বা", "এর", "এই",
        "what", "when", "where", "who", "why", "how", "which", "is", "are", "was", "were",
        "the", "in", "on", "at", "of", "for", "to", "a", "an", "tell", "me", "about", "search"
    )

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

    fun isLikelyLocalDeviceCommand(rawPrompt: String): Boolean {
        val clean = rawPrompt.trim().lowercase()
        if (clean.isBlank()) return false
        if (clean.length <= 26 && pureDeviceCommandPhrases.any { clean == it || clean.startsWith("$it ") }) {
            return true
        }
        return localActionCommandTokens.any { token -> clean.contains(token) }
    }

    fun shouldAutoResearch(rawPrompt: String, alwaysSearch: Boolean = false): Boolean {
        val clean = rawPrompt.trim().lowercase()
        if (clean.length < 3) return false
        if (isLikelyLocalDeviceCommand(clean)) return false
        if (alwaysSearch) return true
        if (clean.contains("http://") || clean.contains("https://") || clean.contains("?")) return true
        if (researchSignalTokens.any { token -> clean.contains(token) }) return true
        return clean.length >= 28
    }

    suspend fun research(
        query: String,
        maxSources: Int = 6
    ): WebResearchReport = withContext(Dispatchers.IO) {
        val cleanQuery = whitespaceRegex.replace(query.trim(), " ").take(240)
        val timestamp = SimpleDateFormat("dd MMM yyyy, EEEE, hh:mm a", Locale.US).format(Date())
        if (cleanQuery.isBlank()) {
            return@withContext WebResearchReport(cleanQuery, timestamp, emptyList())
        }

        val keywordQuery = extractSearchKeywords(cleanQuery)
        val hasBengali = bengaliRegex.containsMatchIn(cleanQuery)
        val hasLatin = latinWordRegex.containsMatchIn(cleanQuery)
        val lower = cleanQuery.lowercase()
        val wantsWeather = weatherTokens.any { it in lower }
        val wantsCurrency = currencyTokens.any { it in lower }

        val results = coroutineScope {
            val weatherDeferred = if (wantsWeather) {
                async { fetchLiveWeatherIfRelevant(cleanQuery, keywordQuery) }
            } else null

            val currencyDeferred = if (wantsCurrency) {
                async { fetchLiveCurrencyRates() }
            } else null

            val gNewsBnDeferred = if (hasBengali) {
                async {
                    val primary = fetchGoogleNewsRss(cleanQuery, hl = "bn", gl = "BD", ceid = "BD:bn", maxResults = maxSources)
                    if (primary.isNotEmpty() || keywordQuery == cleanQuery) primary
                    else fetchGoogleNewsRss(keywordQuery, hl = "bn", gl = "BD", ceid = "BD:bn", maxResults = maxSources)
                }
            } else null

            val gNewsEnDeferred = if (!hasBengali || hasLatin) {
                async {
                    fetchGoogleNewsRss(keywordQuery, hl = "en", gl = "BD", ceid = "BD:en", maxResults = 4)
                }
            } else null

            val bingNewsDeferred = async {
                fetchBingNewsRss(keywordQuery, maxResults = maxSources)
            }

            val ddgLiteDeferred = async {
                val primary = fetchDuckDuckGoLite(cleanQuery, maxSources)
                if (primary.isNotEmpty() || keywordQuery == cleanQuery) primary
                else fetchDuckDuckGoLite(keywordQuery, maxSources)
            }

            val ddgInstantDeferred = async {
                fetchDuckDuckGoInstant(keywordQuery)
            }

            val wikiBnDeferred = if (hasBengali) {
                async { fetchWikipediaSummary("bn", keywordQuery) }
            } else null

            val wikiEnDeferred = async {
                fetchWikipediaSummary("en", keywordQuery)
            }

            val combined = mutableListOf<WebResearchSource>()
            weatherDeferred?.await()?.let { combined.add(it) }
            currencyDeferred?.await()?.let { combined.add(it) }
            ddgInstantDeferred.await()?.let { combined.add(it) }
            wikiBnDeferred?.await()?.let { combined.add(it) }
            gNewsBnDeferred?.await()?.let { combined.addAll(it) }
            ddgLiteDeferred.await().let { combined.addAll(it) }
            bingNewsDeferred.await().let { combined.addAll(it) }
            gNewsEnDeferred?.await()?.let { combined.addAll(it) }
            wikiEnDeferred.await()?.let { combined.add(it) }
            combined
        }

        val deduped = results
            .filter { it.title.isNotBlank() }
            .distinctBy { src -> src.url.ifBlank { src.title.lowercase().take(48) } }
            .distinctBy { it.title.lowercase().take(52) }
            .take(maxSources)

        // Read actual body excerpts from top 2 direct URLs so Gemini verifies real webpage details
        val enriched = enrichWithDirectPageExcerpts(deduped, maxFetchCount = 2)

        Log.d(TAG, "Live research for '$cleanQuery' (keywords='$keywordQuery') returned ${enriched.size} sources.")
        WebResearchReport(cleanQuery, timestamp, enriched)
    }

    private suspend fun enrichWithDirectPageExcerpts(
        sources: List<WebResearchSource>,
        maxFetchCount: Int
    ): List<WebResearchSource> = coroutineScope {
        val eligibleIndices = sources.mapIndexedNotNull { idx, src ->
            val u = src.url.lowercase()
            val isDirectHtml = (u.startsWith("http://") || u.startsWith("https://")) &&
                !u.contains("news.google.com/rss/") &&
                !u.contains("wikipedia.org/") &&
                !u.contains("open-meteo.com") &&
                !u.contains("open.er-api.com") &&
                !u.endsWith(".pdf") &&
                src.snippet.length < 240
            if (isDirectHtml) idx else null
        }.take(maxFetchCount)

        if (eligibleIndices.isEmpty()) return@coroutineScope sources

        val fetchedMap = eligibleIndices.map { idx ->
            idx to async {
                runCatching { fetchPageExcerpt(sources[idx].url) }.getOrDefault("")
            }
        }.associate { (idx, def) -> idx to def.await() }

        sources.mapIndexed { idx, src ->
            val extra = fetchedMap[idx].orEmpty()
            if (extra.length > 80) {
                val merged = if (src.snippet.isBlank()) {
                    extra.take(650)
                } else {
                    "${src.snippet} | মূল পেজ অংশ: ${extra.take(550)}"
                }
                src.copy(snippet = merged.take(750))
            } else {
                src
            }
        }
    }

    private fun fetchPageExcerpt(urlStr: String): String {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4_000
                readTimeout = 5_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", BROWSER_USER_AGENT)
                setRequestProperty("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8")
            }
            if (conn.responseCode !in 200..299) return ""
            val ct = conn.contentType.orEmpty().lowercase()
            if (ct.isNotBlank() && !ct.contains("text/html") && !ct.contains("text/plain") && !ct.contains("xhtml")) {
                return ""
            }
            val html = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                val buf = CharArray(24_000)
                val read = reader.read(buf)
                if (read > 0) String(buf, 0, read) else ""
            }
            if (html.isBlank()) return ""
            val noScripts = scriptStyleRegex.replace(html, " ")
            val plain = whitespaceRegex.replace(htmlTagRegex.replace(noScripts, " "), " ")
            decodeHtmlEntities(plain).trim().take(700)
        } catch (_: Exception) {
            ""
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchLiveWeatherIfRelevant(rawQuery: String, keywordQuery: String): WebResearchSource? {
        return try {
            val cityFromMap = bnCityToEn.entries.firstOrNull { (bn, _) -> rawQuery.contains(bn) }?.value
            val cityCandidate = cityFromMap ?: run {
                val stripped = keywordQuery
                    .replace(Regex("(আবহাওয়া|আবহাওয়া|তাপমাত্রা|বৃষ্টি|weather|temperature|forecast|rain|আজ|এখন|today|now)", RegexOption.IGNORE_CASE), " ")
                    .trim()
                val firstWord = whitespaceRegex.split(stripped).firstOrNull { it.length >= 2 }
                firstWord ?: "Dhaka"
            }

            val encodedCity = URLEncoder.encode(cityCandidate, "UTF-8")
            val geoJson = httpGet(
                "https://geocoding-api.open-meteo.com/v1/search?name=$encodedCity&count=1&language=en&format=json",
                API_USER_AGENT
            )
            val firstLoc = JSONObject(geoJson).optJSONArray("results")?.optJSONObject(0) ?: return null
            val lat = firstLoc.optDouble("latitude")
            val lon = firstLoc.optDouble("longitude")
            val placeName = listOfNotNull(
                firstLoc.optString("name").takeIf { it.isNotBlank() },
                firstLoc.optString("country").takeIf { it.isNotBlank() }
            ).joinToString(", ")

            val forecastJson = httpGet(
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,apparent_temperature,wind_speed_10m,weather_code&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1",
                API_USER_AGENT
            )
            val root = JSONObject(forecastJson)
            val current = root.optJSONObject("current") ?: return null
            val daily = root.optJSONObject("daily")
            val temp = current.optDouble("temperature_2m")
            val feels = current.optDouble("apparent_temperature")
            val humidity = current.optInt("relative_humidity_2m")
            val wind = current.optDouble("wind_speed_10m")
            val wmo = current.optInt("weather_code")
            val maxT = daily?.optJSONArray("temperature_2m_max")?.optDouble(0)
            val minT = daily?.optJSONArray("temperature_2m_min")?.optDouble(0)
            val condBn = weatherCodeToBn(wmo)
            val rangePart = if (maxT != null && minT != null && !maxT.isNaN() && !minT.isNaN()) {
                ", আজকের সর্বনিম্ন ${minT}°C ও সর্বোচ্চ ${maxT}°C"
            } else ""

            WebResearchSource(
                title = "$placeName-এর লাইভ আবহাওয়া: ${temp}°C ($condBn)",
                url = "https://open-meteo.com/",
                snippet = "বর্তমান তাপমাত্রা ${temp}°C (অনুভূত ${feels}°C), অবস্থা: $condBn, আর্দ্রতা ${humidity}%, বাতাস ${wind} km/h$rangePart।",
                origin = "Open-Meteo লাইভ"
            )
        } catch (e: Exception) {
            Log.w(TAG, "Live weather lookup failed: ${e.message}")
            null
        }
    }

    private fun weatherCodeToBn(code: Int): String = when (code) {
        0 -> "পরিষ্কার আকাশ"
        1, 2, 3 -> "আংশিক মেঘলা"
        45, 48 -> "কুয়াশাচ্ছন্ন"
        51, 53, 55, 61, 63, 65, 80, 81, 82 -> "বৃষ্টিপাত"
        71, 73, 75, 85, 86 -> "তুষারপাত"
        95, 96, 99 -> "বজ্রসহ বৃষ্টি"
        else -> "স্বাভাবিক আবহাওয়া"
    }

    private fun fetchLiveCurrencyRates(): WebResearchSource? {
        return try {
            val json = httpGet("https://open.er-api.com/v6/latest/USD", API_USER_AGENT)
            if (json.isBlank()) return null
            val root = JSONObject(json)
            val rates = root.optJSONObject("rates") ?: return null
            val bdt = rates.optDouble("BDT")
            val sar = rates.optDouble("SAR")
            val eur = rates.optDouble("EUR")
            val gbp = rates.optDouble("GBP")
            val inr = rates.optDouble("INR")
            val aed = rates.optDouble("AED")
            val updated = root.optString("time_last_update_utc").take(26)
            if (bdt.isNaN() || bdt <= 0.0) return null

            val sarToBdt = if (sar > 0) String.format(Locale.US, "%.2f", bdt / sar) else "-"
            val eurToBdt = if (eur > 0) String.format(Locale.US, "%.2f", bdt / eur) else "-"
            val gbpToBdt = if (gbp > 0) String.format(Locale.US, "%.2f", bdt / gbp) else "-"
            val aedToBdt = if (aed > 0) String.format(Locale.US, "%.2f", bdt / aed) else "-"
            val inrToBdt = if (inr > 0) String.format(Locale.US, "%.2f", bdt / inr) else "-"
            val usdStr = String.format(Locale.US, "%.2f", bdt)

            WebResearchSource(
                title = "লাইভ মুদ্রা বিনিময় হার (১ USD = $usdStr টাকা)",
                url = "https://www.exchangerate-api.com/",
                snippet = "১ USD = $usdStr BDT | ১ EUR = $eurToBdt BDT | ১ GBP = $gbpToBdt BDT | ১ SAR (রিয়াল) = $sarToBdt BDT | ১ AED = $aedToBdt BDT | ১ INR = $inrToBdt BDT (আপডেট: $updated)",
                origin = "ExchangeRate লাইভ"
            )
        } catch (e: Exception) {
            Log.w(TAG, "Live currency lookup failed: ${e.message}")
            null
        }
    }

    private fun extractSearchKeywords(query: String): String {
        val cleaned = query
            .replace(Regex("[?!।,;:\"'()\\[\\]{}]"), " ")
            .trim()
        val tokens = whitespaceRegex.split(cleaned)
            .map { it.trim() }
            .filter { it.length >= 2 && it.lowercase() !in queryStopWords }
        if (tokens.isEmpty()) return query.take(80)
        return tokens.take(6).joinToString(" ")
    }

    private fun fetchGoogleNewsRss(
        query: String,
        hl: String,
        gl: String,
        ceid: String,
        maxResults: Int
    ): List<WebResearchSource> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val xml = httpGet(
                urlString = "https://news.google.com/rss/search?q=$encoded&hl=$hl&gl=$gl&ceid=$ceid",
                userAgent = BROWSER_USER_AGENT
            )
            if (xml.isBlank()) return emptyList()
            parseRssItems(xml, maxResults, defaultOrigin = "Google News")
        } catch (e: Exception) {
            Log.w(TAG, "Google News RSS ($hl) failed: ${e.message}")
            emptyList()
        }
    }

    private fun fetchBingNewsRss(query: String, maxResults: Int): List<WebResearchSource> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val xml = httpGet(
                urlString = "https://www.bing.com/news/search?q=$encoded&format=rss",
                userAgent = BROWSER_USER_AGENT
            )
            if (xml.isBlank()) return emptyList()
            parseRssItems(xml, maxResults, defaultOrigin = "Bing News")
        } catch (e: Exception) {
            Log.w(TAG, "Bing News RSS failed: ${e.message}")
            emptyList()
        }
    }

    private fun parseRssItems(
        xml: String,
        maxResults: Int,
        defaultOrigin: String
    ): List<WebResearchSource> {
        val list = mutableListOf<WebResearchSource>()
        for (match in rssItemRegex.findAll(xml)) {
            if (list.size >= maxResults) break
            val itemXml = match.groupValues.getOrNull(1).orEmpty()
            val rawTitle = extractXmlTag(itemXml, "title")
            val link = extractXmlTag(itemXml, "link")
            val sourceTag = extractXmlTag(itemXml, "source")
                .ifBlank { extractXmlTag(itemXml, "news:Source") }
            val pubDate = extractXmlTag(itemXml, "pubDate")
            val desc = cleanHtmlText(extractXmlTag(itemXml, "description"))

            val cleanTitle = cleanHtmlText(rawTitle)
            if (cleanTitle.isBlank()) continue

            val origin = sourceTag.ifBlank { extractDomain(link).ifBlank { defaultOrigin } }
            val snippet = buildString {
                if (desc.isNotBlank() && !desc.equals(cleanTitle, ignoreCase = true)) {
                    append(desc.take(240))
                }
                if (pubDate.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(pubDate.substringBeforeLast(" GMT").substringBeforeLast(" +").take(24))
                }
            }.trim().ifBlank { origin }

            list.add(
                WebResearchSource(
                    title = cleanTitle.take(150),
                    url = link.trim(),
                    snippet = snippet.take(280),
                    origin = origin.take(48)
                )
            )
        }
        return list
    }

    private fun extractXmlTag(xml: String, tag: String): String {
        val regex = Regex(
            """<$tag(?:\s[^>]*)?>(.*?)</$tag>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val raw = regex.find(xml)?.groupValues?.getOrNull(1).orEmpty().trim()
        return raw
            .removePrefix("<![CDATA[")
            .removeSuffix("]]>")
            .trim()
    }

    private fun fetchDuckDuckGoLite(query: String, maxResults: Int): List<WebResearchSource> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val html = httpGet("https://lite.duckduckgo.com/lite/?q=$encoded", BROWSER_USER_AGENT)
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
                    .take(300)

                if (title.isNotBlank() && (snippet.isNotBlank() || resolvedUrl.startsWith("http"))) {
                    list.add(
                        WebResearchSource(
                            title = title.take(130),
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

    private fun fetchDuckDuckGoInstant(query: String): WebResearchSource? {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val json = httpGet(
                "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1",
                API_USER_AGENT
            )
            if (json.isBlank()) return null
            val root = JSONObject(json)
            val heading = root.optString("Heading").trim()
            val abstractText = root.optString("AbstractText").trim()
            val abstractUrl = root.optString("AbstractURL").trim()
            val abstractSource = root.optString("AbstractSource").trim()
            if (abstractText.isBlank()) return null

            WebResearchSource(
                title = heading.ifBlank { query }.take(120),
                url = abstractUrl,
                snippet = abstractText.take(400),
                origin = abstractSource.ifBlank { "DuckDuckGo" }
            )
        } catch (e: Exception) {
            Log.w(TAG, "DuckDuckGo Instant Answer failed: ${e.message}")
            null
        }
    }

    private fun fetchWikipediaSummary(lang: String, query: String): WebResearchSource? {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val searchUrl =
                "https://$lang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&utf8=1&format=json&srlimit=1"
            val searchJson = httpGet(searchUrl, API_USER_AGENT)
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
                httpGet("https://$lang.wikipedia.org/api/rest_v1/page/summary/$encodedTitle", API_USER_AGENT)
            }.getOrDefault("")

            val extract = if (summaryJson.isNotBlank()) {
                runCatching {
                    JSONObject(summaryJson).optString("extract").trim()
                }.getOrDefault("")
            } else ""

            val pageUrl = "https://$lang.wikipedia.org/wiki/$encodedTitle"
            val finalSnippet = (extract.ifBlank { snippetFallback }).take(600)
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
        val withoutTags = htmlTagRegex.replace(decodeHtmlEntities(raw), " ")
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

    private fun httpGet(urlString: String, userAgent: String): String {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "application/rss+xml,application/xml,text/xml,application/json,text/html;q=0.9,*/*;q=0.8")
                setRequestProperty("Accept-Language", "bn-BD,bn;q=0.9,en-US;q=0.8,en;q=0.7")
            }
            if (conn.responseCode !in 200..299) return ""
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        } finally {
            conn?.disconnect()
        }
    }
}
