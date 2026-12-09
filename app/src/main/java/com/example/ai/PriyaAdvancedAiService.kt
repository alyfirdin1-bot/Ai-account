package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.speech.tts.TextToSpeech
import android.util.Log
import com.example.data.DocumentScanResult
import com.example.data.InterpreterLanguage
import com.example.data.MeetingSummaryResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.util.Locale

private const val TAG = "PriyaAdvancedAi"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

class PriyaAdvancedAiService(private val context: Context) {

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
        "unavailable", "overloaded", "high demand", "resource exhausted",
        "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
    )

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val documentSchema = Schema.obj(
        properties = mapOf(
            "docType" to Schema.string(description = "Type in Bengali, e.g. 'প্রেসক্রিপশন', 'বিল/রসিদ', or 'ডকুমেন্ট'"),
            "title" to Schema.string(description = "Short Bengali title"),
            "summaryBn" to Schema.string(description = "Clear easy-to-read Bengali summary and key instructions"),
            "totalAmountBdt" to Schema.double(description = "Total bill amount in BDT if present, else 0.0", nullable = true),
            "suggestedReminderTitle" to Schema.string(description = "Suggested reminder title if medicine schedule or bill due date exists", nullable = true),
            "suggestedReminderMinutes" to Schema.integer(description = "Suggested reminder delay in minutes if relevant", nullable = true)
        ),
        optionalProperties = listOf("totalAmountBdt", "suggestedReminderTitle", "suggestedReminderMinutes")
    )

    private val meetingSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Concise Bengali meeting/lecture title"),
            "transcriptSnippet" to Schema.string(description = "Key spoken lines cleaned up"),
            "summaryBn" to Schema.string(description = "Clear Bengali summary in 3-5 sentences"),
            "actionItems" to Schema.array(
                items = Schema.string(),
                description = "List of concise Bengali action items / to-dos"
            )
        )
    )

    private fun structuredConfig(schema: Schema, level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryDocModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(documentSchema, ThinkingLevel.LOW)
        )
    }

    private val fallbackDocModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(documentSchema, ThinkingLevel.MINIMAL)
        )
    }

    private val primaryMeetingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(meetingSchema, ThinkingLevel.LOW)
        )
    }

    private val fallbackMeetingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(meetingSchema, ThinkingLevel.MINIMAL)
        )
    }

    private val primaryTranslateModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                maxOutputTokens = 600
            }
        )
    }

    private val fallbackTranslateModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                maxOutputTokens = 600
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun scanDocumentBitmap(bitmap: Bitmap): DocumentScanResult {
        val scaled = scaleBitmap(bitmap, 1280)
        val input = content {
            image(scaled)
            text(
                """
                এই ছবিটি কোনো ডাক্তারের প্রেসক্রিপশন, দোকান/বিদ্যুৎ/হাসপাতালের বিল, রসিদ বা গুরুত্বপূর্ণ ডকুমেন্ট হতে পারে।
                ১. যদি প্রেসক্রিপশন হয়: ওষুধের নাম ও কখন খেতে হবে তা সহজ বাংলায় summaryBn-এ লিখো এবং ওষুধ খাওয়ার একটি রিমাইন্ডার suggestedReminderTitle-এ দাও।
                ২. যদি বিল/রসিদ হয়: মোট টাকার পরিমাণ totalAmountBdt-তে সংখ্যায় দাও এবং সহজ বাংলায় summaryBn লিখো।
                ৩. যদি সাধারণ ডকুমেন্ট বা চিঠি হয়: মূল বক্তব্য সহজ বাংলায় summaryBn-এ লিখো।
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback(primaryDocModel, fallbackDocModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("ডকুমেন্ট বিশ্লেষণ থেকে কোনো উত্তর পাওয়া যায়নি।")
        }

        val obj = JSONObject(jsonText)
        val amt = obj.optDouble("totalAmountBdt", 0.0).takeIf { !it.isNaN() && it > 0.0 }
        val remTitle = obj.optString("suggestedReminderTitle").takeIf { it.isNotBlank() && it != "null" }
        val remMins = if (obj.has("suggestedReminderMinutes") && !obj.isNull("suggestedReminderMinutes")) {
            obj.optInt("suggestedReminderMinutes", 60).coerceAtLeast(1)
        } else null

        return DocumentScanResult(
            docType = obj.optString("docType", "ডকুমেন্ট"),
            title = obj.optString("title", "স্ক্যানকৃত ডকুমেন্ট"),
            summaryBn = obj.optString("summaryBn", "সারাংশ পাওয়া যায়নি।"),
            totalAmountBdt = amt,
            suggestedReminderTitle = remTitle,
            suggestedReminderMinutes = remMins
        )
    }

    suspend fun summarizeMeetingAudio(audioFile: File): MeetingSummaryResult {
        val bytes = audioFile.readBytes()
        if (bytes.size > 18 * 1024 * 1024) {
            throw IllegalArgumentException("অডিও ফাইল ১৮ মেগাবাইটের বেশি হওয়ায় বিশ্লেষণ করা যাচ্ছে না।")
        }

        val input = content {
            inlineData(bytes, "audio/mp4")
            text(
                """
                এই অডিও রেকর্ডিংটি মনোযোগ দিয়ে শুনে নিচের JSON ফরম্যাটে উত্তর দাও:
                - title: আলোচনার সংক্ষিপ্ত শিরোনাম (বাংলায়)
                - transcriptSnippet: শোনা মূল কথার সংক্ষিপ্ত লিখিত রূপ
                - summaryBn: পুরো মিটিং বা লেকচারের সহজ বাংলা সারমর্ম (৩-৫ বাক্যে)
                - actionItems: করণীয় কাজের তালিকা (বাংলায়)
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback(primaryMeetingModel, fallbackMeetingModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("অডিও থেকে কোনো সারমর্ম পাওয়া যায়নি।")
        }

        val obj = JSONObject(jsonText)
        val arr = obj.optJSONArray("actionItems")
        val actions = if (arr != null) {
            (0 until arr.length()).mapNotNull { idx ->
                arr.optString(idx).takeIf { it.isNotBlank() }
            }
        } else emptyList()

        return MeetingSummaryResult(
            title = obj.optString("title", "মিটিং সামারি"),
            transcriptSnippet = obj.optString("transcriptSnippet", ""),
            summaryBn = obj.optString("summaryBn", "সারমর্ম তৈরি করা যায়নি।"),
            actionItems = actions
        )
    }

    suspend fun translateForInterpreter(
        text: String,
        sourceLang: InterpreterLanguage,
        targetLang: InterpreterLanguage
    ): String {
        val prompt = """
            Translate the following ${sourceLang.labelBn} text naturally and accurately into ${targetLang.labelBn}.
            Return ONLY the translated sentence ready to be spoken aloud, with no explanations or quotes.
            Text: "$text"
        """.trimIndent()

        val translated = runWithFallback(primaryTranslateModel, fallbackTranslateModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString().trim()
        }

        if (translated.isBlank()) {
            throw IllegalStateException("অনুবাদ তৈরি করা যায়নি।")
        }
        speakInLanguage(translated, targetLang)
        return translated
    }

    fun speakInLanguage(text: String, language: InterpreterLanguage) {
        val locale = Locale.forLanguageTag(language.bcp47)
        if (tts == null) {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    tts?.language = locale
                    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "interp_${System.currentTimeMillis()}")
                }
            }
        } else if (ttsReady) {
            tts?.language = locale
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "interp_${System.currentTimeMillis()}")
        }
    }

    private fun scaleBitmap(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}
