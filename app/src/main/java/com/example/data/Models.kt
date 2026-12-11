package com.example.data

import android.graphics.Bitmap

enum class AssistantVoice(
    val id: String,
    val apiVoiceName: String,
    val displayNameBn: String,
    val subtitleBn: String
) {
    AOEDE(
        id = "AOEDE",
        apiVoiceName = "Aoede",
        displayNameBn = "Aoede (আওয়েডে)",
        subtitleBn = "স্বাভাবিক, উষ্ণ ও মিষ্টি নারী কণ্ঠ"
    ),
    KORE(
        id = "KORE",
        apiVoiceName = "Kore",
        displayNameBn = "Kore (কোরে)",
        subtitleBn = "স্পষ্ট, প্রাণবন্ত ও আত্মবিশ্বাসী কণ্ঠ"
    );

    companion object {
        fun fromId(id: String): AssistantVoice =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: AOEDE
    }
}

sealed interface LiveVoiceState {
    data object Idle : LiveVoiceState
    data object Connecting : LiveVoiceState
    data object Listening : LiveVoiceState
    data object Speaking : LiveVoiceState
    data class ProcessingTool(val toolLabelBn: String) : LiveVoiceState
    data class Error(val message: String) : LiveVoiceState
}

enum class MessageRole {
    USER,
    PRIYA,
    TOOL
}

data class ConversationEntry(
    val id: String,
    val role: MessageRole,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val speakerName: String? = null,
    val speakerColorHex: Long? = null
)

enum class AutoReplyStatus {
    RECEIVED,
    AI_DRAFTING,
    AUTO_REPLIED,
    MANUAL_REPLIED,
    FAILED
}

data class CapturedMessage(
    val id: String,
    val notificationKey: String,
    val packageName: String,
    val appLabel: String,
    val sender: String,
    val text: String,
    val timestampMillis: Long,
    val hasReplyAction: Boolean,
    val status: AutoReplyStatus = AutoReplyStatus.RECEIVED,
    val replyText: String? = null
)

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val isMessaging: Boolean = false
)

data class MemoryItem(
    val id: String,
    val fact: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class VoiceNote(
    val id: String,
    val title: String,
    val content: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class SmartReminder(
    val id: String,
    val title: String,
    val triggerAtMillis: Long,
    val isCompleted: Boolean = false
)

data class RoutineMacro(
    val id: String,
    val nameBn: String,
    val key: String,
    val descriptionBn: String
)

enum class FinanceType {
    INCOME,
    EXPENSE
}

data class FinanceTransaction(
    val id: String,
    val type: FinanceType,
    val amountBdt: Double,
    val provider: String,
    val title: String,
    val note: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class IntruderLogEntry(
    val id: String,
    val packageName: String,
    val appLabel: String,
    val imagePath: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class SmartRule(
    val id: String,
    val nameBn: String,
    val triggerType: String, // "WIFI" or "LOCATION"
    val wifiSsid: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radiusMeters: Int = 150,
    val routineKey: String,
    val enabled: Boolean = true
)

data class AppUsageLimit(
    val packageName: String,
    val appName: String,
    val dailyLimitMinutes: Int
)

data class AppUsageStat(
    val packageName: String,
    val appName: String,
    val usedMinutesToday: Int,
    val limitMinutes: Int? = null
)

data class DocumentScanResult(
    val docType: String,
    val title: String,
    val summaryBn: String,
    val totalAmountBdt: Double? = null,
    val suggestedReminderTitle: String? = null,
    val suggestedReminderMinutes: Int? = null
)

data class MeetingSummaryResult(
    val title: String,
    val transcriptSnippet: String,
    val summaryBn: String,
    val actionItems: List<String>
)

data class InterpreterTurn(
    val id: String,
    val sourceLangLabel: String,
    val targetLangLabel: String,
    val originalText: String,
    val translatedText: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

enum class InterpreterLanguage(
    val code: String,
    val bcp47: String,
    val labelBn: String
) {
    BENGALI("bn", "bn-BD", "বাংলা"),
    ENGLISH("en", "en-US", "English"),
    ARABIC("ar", "ar-SA", "العربية (আরবি)"),
    HINDI("hi", "hi-IN", "हिन्दी (হিন্দি)"),
    MALAY("ms", "ms-MY", "Bahasa Melayu")
}

sealed interface ImageGenUiState {
    data object Idle : ImageGenUiState
    data object Loading : ImageGenUiState
    data class Success(val bitmap: Bitmap, val prompt: String, val captionBn: String) : ImageGenUiState
    data class Error(val message: String) : ImageGenUiState
}

data class AntiTheftState(
    val pocketArmed: Boolean = false,
    val chargerArmed: Boolean = false,
    val motionArmed: Boolean = false,
    val alarmRinging: Boolean = false,
    val triggerReasonBn: String? = null
)

data class OwnerVoiceprintProfile(
    val featureVector: List<Float>,
    val baselinePitchHz: Float,
    val sampleCount: Int,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val benchmarkRatingPercent: Int = 50
)

data class VoiceGateStatus(
    val sessionActive: Boolean = false,
    val voiceLockEnabled: Boolean = false,
    val hasProfile: Boolean = false,
    val similarityPercent: Int = 0,
    val isOwnerMatched: Boolean = false,
    val isNoiseBlocked: Boolean = false,
    val statusBn: String = "ভয়েস লক প্রস্তুত"
)

data class AssistantSettings(
    val voice: AssistantVoice = AssistantVoice.AOEDE,
    val wakeWordEnabled: Boolean = true,
    val wakeWordPhrase: String = "হ্যালো প্রিয়া",
    val autoReplyWhatsApp: Boolean = true,
    val autoReplyMessenger: Boolean = true,
    val autoSpeakIncomingMessages: Boolean = true,
    val autoReplyInstruction: String = "ভদ্র, স্বাভাবিক ও সংক্ষিপ্ত বাংলায় উত্তর দাও",
    val appLockEnabled: Boolean = true,
    val appLockPin: String = "1234",
    val lockedPackages: Set<String> = emptySet(),
    val floatingOrbEnabled: Boolean = false,
    val callerIdAnnounceEnabled: Boolean = true,
    val autoAnswerCallsEnabled: Boolean = true,
    val autoAnswerDelaySeconds: Int = 3,
    val autoAnswerSpeakerOn: Boolean = false,
    val intruderSelfieEnabled: Boolean = true,
    val sosEnabled: Boolean = true,
    val sosSecretPhrase: String = "বাঁচাও প্রিয়া",
    val sosContactName: String = "",
    val sosContactPhone: String = "",
    val focusModeEnabled: Boolean = false,
    val focusEndTimeMillis: Long = 0L,
    val focusBlockedPackages: Set<String> = emptySet(),
    val financeAutoTrackEnabled: Boolean = true,
    val ownerVoiceLockEnabled: Boolean = true,
    val voiceMatchThresholdPercent: Int = 50,
    val antiNoiseStrictMode: Boolean = true,
    val ownerVoiceprint: OwnerVoiceprintProfile? = null
)
