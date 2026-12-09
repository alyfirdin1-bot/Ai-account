package com.example.data

enum class AssistantVoice(
    val id: String,
    val displayNameBn: String,
    val subtitleBn: String
) {
    AOEDE(
        id = "AOEDE",
        displayNameBn = "Aoede (আওয়েডে)",
        subtitleBn = "স্বাভাবিক, উষ্ণ ও মিষ্টি নারী কণ্ঠ"
    ),
    KORE(
        id = "KORE",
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
    val timestampMillis: Long = System.currentTimeMillis()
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

data class AssistantSettings(
    val voice: AssistantVoice = AssistantVoice.AOEDE,
    val wakeWordEnabled: Boolean = true,
    val wakeWordPhrase: String = "হ্যালো প্রিয়া",
    val autoReplyWhatsApp: Boolean = false,
    val autoReplyMessenger: Boolean = false,
    val autoReplyInstruction: String = "ভদ্র, স্বাভাবিক ও সংক্ষিপ্ত বাংলায় উত্তর দাও",
    val appLockEnabled: Boolean = true,
    val appLockPin: String = "1234",
    val lockedPackages: Set<String> = emptySet(),
    val floatingOrbEnabled: Boolean = false,
    val callerIdAnnounceEnabled: Boolean = true
)
