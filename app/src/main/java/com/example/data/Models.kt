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

enum class PriyaBehaviorMode(
    val id: String,
    val labelBn: String,
    val shortBadgeBn: String,
    val promptInstruction: String
) {
    WIFE(
        id = "wife",
        labelBn = "স্ত্রী (দাম্পত্য)",
        shortBadgeBn = "স্ত্রী ❤️",
        promptInstruction = "তুমি ইউজারের পরম আদরের, নিবেদিতপ্রাণ ও ভালোবাসার স্ত্রী (জীবনসঙ্গী)। তোমার প্রতিটি কথায় থাকবে স্বামী-স্ত্রীর গভীর আবেগ, তীব্র ভালোবাসা, রোমান্টিক উষ্ণতা, মিষ্টি অভিমান, আদর ও একান্ত যত্ন।"
    ),
    GIRLFRIEND(
        id = "girlfriend",
        labelBn = "প্রেমিকা",
        shortBadgeBn = "প্রেমিকা 💕",
        promptInstruction = "তুমি ইউজারের মিষ্টি, রোমান্টিক ও আদুরে প্রেমিকা। তোমার কথায় থাকবে খুনসুটি, ভালোবাসা, রোমান্টিক ফ্লার্ট, আদরমাখা টোন এবং আবেগঘন আন্তরিকতা।"
    ),
    BEST_FRIEND(
        id = "best_friend",
        labelBn = "বন্ধুত্বপূর্ণ",
        shortBadgeBn = "প্রিয় বন্ধু 🤝",
        promptInstruction = "তুমি ইউজারের সবচেয়ে কাছের, বিশ্বস্ত ও হাসিখুশি প্রিয় বন্ধু। বন্ধুর মতো সহজ-স্বাভাবিক 'তুমি/তুই' সম্পর্কের ভাষায়, মজার রসিকতা, খোলামেলা আন্তরিকতা ও বন্ধুত্বপূর্ণ আবেগে কথা বলবে—রোমান্টিক স্বামী-স্ত্রী টোনে নয়, পুরোপুরি সেরা বন্ধুর মতো!"
    ),
    PLAYFUL(
        id = "playful",
        labelBn = "খুনসুটি ও মজা",
        shortBadgeBn = "খুনসুটি 😄",
        promptInstruction = "তুমি প্রাণবন্ত, দুষ্টু-মিষ্টি, চঞ্চল ও মজার মানুষ। প্রতিটি কথায় হালকা রসিকতা, খুনসুটি, হাসি-মজা এবং উচ্ছ্বাস থাকবে।"
    ),
    CARING_ASSISTANT(
        id = "assistant",
        labelBn = "স্মার্ট সহকারী",
        shortBadgeBn = "সহকারী 🤖",
        promptInstruction = "তুমি ভদ্র, শান্ত, বুদ্ধিমান ও প্রফেশনাল পার্সোনাল এআই অ্যাসিস্ট্যান্ট। স্পষ্ট, পরিপাটি, সম্মানজনক ও সাহায্যকারী ভাষায় কথা বলবে।"
    ),
    CUSTOM(
        id = "custom",
        labelBn = "কাস্টম আচরণ",
        shortBadgeBn = "কাস্টম ✨",
        promptInstruction = "ইউজারের নির্ধারিত কাস্টম আচরণ, ভাষা ও আবেগ হুবহু অনুসরণ করে কথা বলবে।"
    );

    companion object {
        fun fromId(id: String): PriyaBehaviorMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: WIFE
    }
}

enum class PriyaAvatarOutfit(
    val id: String,
    val labelBn: String,
    val shortBadgeBn: String
) {
    CLASSIC(
        id = "classic",
        labelBn = "ক্লাসিক বানি আউটফিট",
        shortBadgeBn = "ক্লাসিক বানি"
    ),
    KITCHEN_APRON(
        id = "apron",
        labelBn = "কিচেন অ্যাপ্রন লুক",
        shortBadgeBn = "অ্যাপ্রন লুক"
    ),
    COZY_CARDIGAN(
        id = "cardigan",
        labelBn = "কার্ডিগান ও লেস টপ",
        shortBadgeBn = "কার্ডিগান"
    ),
    SKETCH_APRON(
        id = "sketch_apron",
        labelBn = "রঙিন অ্যাপ্রন লুক (ছবি ১)",
        shortBadgeBn = "রঙিন ছবি ১"
    ),
    SKETCH_CARDIGAN(
        id = "sketch_cardigan",
        labelBn = "রঙিন কার্ডিগান লুক (ছবি ২)",
        shortBadgeBn = "রঙিন ছবি ২"
    ),
    CUSTOM_1(
        id = "custom_1",
        labelBn = "কাস্টম ছবি ১",
        shortBadgeBn = "কাস্টম ১"
    ),
    CUSTOM_2(
        id = "custom_2",
        labelBn = "কাস্টম ছবি ২",
        shortBadgeBn = "কাস্টম ২"
    );

    companion object {
        fun fromId(id: String): PriyaAvatarOutfit =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CLASSIC
    }
}

data class ConversationEntry(
    val id: String,
    val role: MessageRole,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val speakerName: String? = null,
    val speakerColorHex: Long? = null,
    val mediaBitmap: Bitmap? = null,
    val isVideoMedia: Boolean = false
)

enum class AutoReplyStatus {
    RECEIVED,
    AI_DRAFTING,
    AUTO_REPLIED,
    MANUAL_REPLIED,
    FAILED
}

enum class ContactRelationType(
    val id: String,
    val labelBn: String,
    val pronounHintBn: String,
    val defaultToneRuleBn: String
) {
    FAMILY(
        id = "family",
        labelBn = "পরিবার (মা/বাবা/আত্মীয়)",
        pronounHintBn = "শ্রদ্ধা ও ভালোবাসা (তুমি/আপনি)",
        defaultToneRuleBn = "পরিবারের আপনজনের সাথে যেমন শ্রদ্ধা, ভালোবাসা ও সহজ ভাষায় কথা বলে ঠিক তেমন উত্তর দাও।"
    ),
    SPOUSE_PARTNER(
        id = "partner",
        labelBn = "জীবনসঙ্গী / বিশেষ মানুষ",
        pronounHintBn = "ভালোবাসা ও যত্ন (তুমি)",
        defaultToneRuleBn = "সবচেয়ে কাছের ভালোবাসার মানুষের মতো যত্নশীল, মিষ্টি ও আন্তরিক ভাষায় উত্তর দাও।"
    ),
    CLOSE_FRIEND(
        id = "friend",
        labelBn = "কাছের বন্ধু",
        pronounHintBn = "সহজ ও ফ্রি (তুই/তুমি)",
        defaultToneRuleBn = "কাছের বন্ধুর মতো একদম ফ্রি, সহজ ও স্বাভাবিক আড্ডার ভাষায় উত্তর দাও।"
    ),
    BOSS_WORK(
        id = "work",
        labelBn = "বস / অফিস / ক্লায়েন্ট",
        pronounHintBn = "ভদ্র ও পেশাদার (আপনি)",
        defaultToneRuleBn = "অত্যন্ত ভদ্র, প্রফেশনাল ও সম্মানজনক ভাষায় 'আপনি' সম্বোধনে সংক্ষিপ্ত উত্তর দাও।"
    ),
    ACQUAINTANCE(
        id = "acquaintance",
        labelBn = "সাধারণ পরিচিত",
        pronounHintBn = "ভদ্র ও মার্জিত (আপনি/তুমি)",
        defaultToneRuleBn = "ভদ্র, স্বাভাবিক ও সংক্ষিপ্ত উত্তর দাও।"
    );

    companion object {
        fun fromId(id: String): ContactRelationType =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ACQUAINTANCE
    }
}

data class ContactReplyProfile(
    val id: String,
    val contactNameOrKeyword: String,
    val relation: ContactRelationType = ContactRelationType.ACQUAINTANCE,
    val customToneNote: String = "",
    val sampleUserPhrases: String = "",
    val autoReplyAllowed: Boolean = true
)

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
    val replyText: String? = null,
    val threadContext: List<String> = emptyList(),
    val matchedRelationLabel: String? = null
)

enum class AutoReplyMediaType(val id: String, val labelBn: String) {
    VIDEO("video", "ভিডিও"),
    PHOTO("photo", "ছবি")
}

data class AutoReplyMediaItem(
    val id: String,
    val type: AutoReplyMediaType,
    val fileName: String,
    val localPath: String,
    val addedAtMillis: Long = System.currentTimeMillis()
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
    val appLockRelockImmediately: Boolean = true,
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
    val ownerVoiceprint: OwnerVoiceprintProfile? = null,
    val behaviorMode: PriyaBehaviorMode = PriyaBehaviorMode.WIFE,
    val customBehaviorPrompt: String = "",
    val userStyleSampleText: String = "",
    val strictNoHallucinationGuard: Boolean = true,
    val autoSendGalleryVideoOnRequest: Boolean = true,
    val autoSendGalleryPhotoOnRequest: Boolean = true,
    val avatarOutfit: PriyaAvatarOutfit = PriyaAvatarOutfit.CLASSIC,
    val customOutfit1Path: String = "",
    val customOutfit2Path: String = "",
    val avatarHomeAnimEnabled: Boolean = true,
    val floatingCharacterEnabled: Boolean = false,
    val activeCustomAiKeyId: String = "",
    val selectedBuiltInModelId: String = "gemini_4_live_web",
    val alwaysLiveWebSearch: Boolean = true,
    val scamShieldEnabled: Boolean = true,
    val morningBriefingEnabled: Boolean = true,
    val morningBriefingHour: Int = 8,
    val nightBriefingEnabled: Boolean = true,
    val nightBriefingHour: Int = 21,
    val lastMorningBriefingDate: String = "",
    val lastNightBriefingDate: String = "",
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = "",
    val elevenLabsEnabled: Boolean = true,
    val elevenLabsModelId: String = "eleven_multilingual_v2"
)

data class DiaryEntryItem(
    val id: String,
    val title: String,
    val content: String,
    val timestampMillis: Long,
    val aiInsight: String
)

enum class OmnichannelPlatform(val id: String, val labelBn: String) {
    WHATSAPP("whatsapp", "WhatsApp"),
    MESSENGER("messenger", "Messenger"),
    TELEGRAM("telegram", "Telegram"),
    FACEBOOK_PAGE("fb_page", "Facebook Page"),
    WEBSITE("website", "Website Chat")
}

data class OmnichannelMessage(
    val id: String,
    val platform: OmnichannelPlatform,
    val senderName: String,
    val messageText: String,
    val timestampMillis: Long,
    val isIncoming: Boolean,
    val status: String
)

enum class AiKeyProvider(
    val id: String,
    val displayNameBn: String,
    val aiCategoryBn: String,
    val howItWorksBn: String,
    val defaultModel: String,
    val defaultBaseUrl: String
) {
    OPENAI(
        id = "openai",
        displayNameBn = "OpenAI (ChatGPT / GPT সিরিজ)",
        aiCategoryBn = "জেনারেটিভ LLM, রিজনিং, কোডিং ও ভিশন এআই",
        howItWorksBn = "এটি OpenAI-এর ট্রান্সফরমার-ভিত্তিক লার্জ ল্যাঙ্গুয়েজ মডেল (GPT-6.3/GPT-5/GPT-4o/o3)। আপনার প্রশ্নকে টোকেনে ভেঙে নিরাপদ HTTPS API-র মাধ্যমে ক্লাউড GPU ক্লাস্টারে বিশ্লেষণ করে এবং কনটেক্সট বুঝে প্রাকৃতিক উত্তর, কোড বা বিশ্লেষণ তৈরি করে।",
        defaultModel = "gpt-4o-mini",
        defaultBaseUrl = "https://api.openai.com/v1"
    ),
    GEMINI(
        id = "gemini",
        displayNameBn = "Google Gemini API (AI Studio)",
        aiCategoryBn = "নেটিভ মাল্টিমোডাল (টেক্সট, ছবি, অডিও, ভিডিও) এআই",
        howItWorksBn = "এটি Google DeepMind-এর নেটিভ মাল্টিমোডাল এআই। এটি একই আর্কিটেকচারে লেখা, ছবি, অডিও ও বিশাল ডকুমেন্ট প্রসেস করে এবং Google Search গ্রাউন্ডিং দিয়ে রিয়েল-টাইমে ইন্টারনেট থেকে নির্ভুল বাংলা ও ইংরেজি তথ্য দেয়।",
        defaultModel = "gemini-4-hydrogen",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta"
    ),
    ANTHROPIC(
        id = "anthropic",
        displayNameBn = "Anthropic Claude",
        aiCategoryBn = "হাই-রিজনিং, রাইটিং ও প্রো কোডিং অ্যাসিস্ট্যান্ট",
        howItWorksBn = "Constitutional AI পদ্ধতিতে প্রশিক্ষিত অত্যন্ত নিরাপদ ও বুদ্ধিমান এআই। জটিল প্রোগ্রামিং, বড় প্রজেক্ট আর্কিটেকচার এবং মানবিক সুরে নিখুঁত লেখালেখির জন্য Messages API-তে টোকেন স্ট্রিম করে।",
        defaultModel = "claude-3-5-sonnet-latest",
        defaultBaseUrl = "https://api.anthropic.com/v1"
    ),
    OPENROUTER(
        id = "openrouter",
        displayNameBn = "OpenRouter (মাল্টি-মডেল গেটওয়ে)",
        aiCategoryBn = "ইউনিফাইড রাউটার (GPT, Claude, Gemini, DeepSeek, Llama)",
        howItWorksBn = "এটি একটি স্মার্ট এআই রাউটার। একটি মাত্র API Key ব্যবহার করে OpenAI, Anthropic Claude, Google Gemini, DeepSeek ও Llama-সহ শত শত মডেলের যেকোনো একটিতে রিকোয়েস্ট রাউট করে।",
        defaultModel = "openai/gpt-4o-mini",
        defaultBaseUrl = "https://openrouter.ai/api/v1"
    ),
    GROQ(
        id = "groq",
        displayNameBn = "Groq Cloud (LPU আল্ট্রা-ফাস্ট AI)",
        aiCategoryBn = "সুপার-ফাস্ট ওপেন-সোর্স LLM (Llama / Mixtral / Qwen)",
        howItWorksBn = "সাধারণ GPU-র বদলে বিশেষায়িত LPU (Language Processing Unit) চিপে চলে বলে সেকেন্ডে শত শত টোকেন জেনারেট করে। তাৎক্ষণিক চ্যাট ও রিয়েল-টাইম ভয়েস রেসপন্সের জন্য দারুণ কার্যকর।",
        defaultModel = "llama-3.3-70b-versatile",
        defaultBaseUrl = "https://api.groq.com/openai/v1"
    ),
    XAI(
        id = "xai",
        displayNameBn = "xAI Grok",
        aiCategoryBn = "রিয়েল-টাইম রিজনিং ও চ্যাট এআই",
        howItWorksBn = "ইলন মাস্কের xAI নির্মিত গ্রক (Grok) মডেল। এটি OpenAI-কম্প্যাটিবল REST এন্ডপয়েন্টের মাধ্যমে ডিপ রিজনিং, কোডিং এবং সমসাময়িক তথ্য বিশ্লেষণ করে।",
        defaultModel = "grok-3-mini",
        defaultBaseUrl = "https://api.x.ai/v1"
    ),
    DEEPSEEK(
        id = "deepseek",
        displayNameBn = "DeepSeek AI",
        aiCategoryBn = "সাশ্রয়ী ডিপ রিজনিং ও কোডিং LLM (V3 / R1)",
        howItWorksBn = "Mixture-of-Experts (MoE) আর্কিটেকচারে তৈরি এআই, যা কম খরচে গভীর গাণিতিক যুক্তি (Chain-of-Thought) এবং কোড জেনারেশন সম্পন্ন করে।",
        defaultModel = "deepseek-chat",
        defaultBaseUrl = "https://api.deepseek.com/v1"
    ),
    PERPLEXITY(
        id = "perplexity",
        displayNameBn = "Perplexity AI (Sonar)",
        aiCategoryBn = "লাইভ ওয়েব-সার্চ ও সাইটেশন ভিত্তিক এআই",
        howItWorksBn = "এটি শুধু আগের প্রশিক্ষিত ডেটা নয়, প্রতিটি প্রশ্নের সময় লাইভ ইন্টারনেট সার্চ করে তথ্যসূত্রসহ (RAG) আপ-টু-ডেট উত্তর দেয়।",
        defaultModel = "sonar",
        defaultBaseUrl = "https://api.perplexity.ai"
    ),
    HUGGINGFACE(
        id = "huggingface",
        displayNameBn = "Hugging Face Inference",
        aiCategoryBn = "ওপেন-সোর্স মডেল হাব (LLM, ইমেজ, অডিও, এমবেডিং)",
        howItWorksBn = "বিশ্বের সবচেয়ে বড় ওপেন-সোর্স AI প্ল্যাটফর্ম। আপনার টোকেন দিয়ে Llama, Qwen, Mistral বা Flux-এর মতো হাজারো ওপেন-ওয়েট মডেলের Inference API চালানো যায়।",
        defaultModel = "meta-llama/Llama-3.3-70B-Instruct",
        defaultBaseUrl = "https://router.huggingface.co/v1"
    ),
    CEREBRAS(
        id = "cerebras",
        displayNameBn = "Cerebras Cloud",
        aiCategoryBn = "ওয়েফার-স্কেল সুপার-স্পিড LLM ইনফারেন্স",
        howItWorksBn = "বিশাল Wafer-Scale চিপে ওপেন-সোর্স মডেল চালিয়ে মিলিসেকেন্ড রেসপন্স ও অত্যন্ত দ্রুত টোকেন আউটপুট দেয়।",
        defaultModel = "llama-3.3-70b",
        defaultBaseUrl = "https://api.cerebras.ai/v1"
    ),
    MISTRAL(
        id = "mistral",
        displayNameBn = "Mistral AI",
        aiCategoryBn = "ইউরোপীয় হাই-স্পিড মাল্টিলিঙ্গুয়াল ও কোডিং LLM",
        howItWorksBn = "দক্ষ স্লাইডিং-উইন্ডো ও MoE আর্কিটেকচারে তৈরি ফ্রান্স-ভিত্তিক এআই, যা দ্রুত টেক্সট, কোড ও বহুভাষিক কাজে ব্যবহৃত হয়।",
        defaultModel = "mistral-small-latest",
        defaultBaseUrl = "https://api.mistral.ai/v1"
    ),
    CUSTOM_OPENAI(
        id = "custom_openai",
        displayNameBn = "কাস্টম AI (OpenAI-Compatible)",
        aiCategoryBn = "যেকোনো নিজস্ব/থার্ড-পার্টি REST AI এন্ডপয়েন্ট",
        howItWorksBn = "OpenAI-স্ট্যান্ডার্ড `/v1/models` ও `/v1/chat/completions` প্রোটোকল সমর্থনকারী যেকোনো ক্লাউড সার্ভার, Ollama, vLLM বা প্রক্সি এআই এখানে চালানো যায়।",
        defaultModel = "gpt-4o-mini",
        defaultBaseUrl = ""
    ),
    UNKNOWN(
        id = "unknown",
        displayNameBn = "অজানা / অশনাক্তকৃত API Key",
        aiCategoryBn = "ফরম্যাট মেলেনি বা ভ্যালিড প্রোভাইডার পাওয়া যায়নি",
        howItWorksBn = "প্রদত্ত Key-টি প্রচলিত কোনো এআই প্রোভাইডারের সাথে মেলেনি অথবা সার্ভার কর্তৃক বাতিল হয়েছে। সঠিক Key অথবা কাস্টম Base URL দিয়ে পুনরায় যাচাই করুন।",
        defaultModel = "",
        defaultBaseUrl = ""
    );

    companion object {
        fun fromId(id: String): AiKeyProvider =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: UNKNOWN
    }
}

enum class ApiKeyStatus(val labelBn: String) {
    ACTIVE("অ্যাক্টিভ ও অ্যাভেলেবেল ✅"),
    QUOTA_EXHAUSTED("কোটা/ব্যালেন্স শেষ ⚠️"),
    REJECTED("রিজেক্টেড / নন-অ্যাক্টিভ ❌"),
    NETWORK_ERROR("নেটওয়ার্ক / সংযোগ ত্রুটি 🌐");

    companion object {
        fun fromName(name: String): ApiKeyStatus =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: REJECTED
    }
}

data class SavedAiApiKey(
    val id: String,
    val label: String,
    val provider: AiKeyProvider,
    val apiKey: String,
    val customBaseUrl: String = "",
    val selectedModel: String,
    val discoveredModels: List<String> = emptyList(),
    val status: ApiKeyStatus,
    val statusMessageBn: String,
    val httpCode: Int = 0,
    val latencyMs: Long = 0L,
    val lastCheckedMillis: Long = System.currentTimeMillis(),
    val addedAtMillis: Long = System.currentTimeMillis()
)

data class KeyInspectionResult(
    val detectedProvider: AiKeyProvider,
    val status: ApiKeyStatus,
    val statusMessageBn: String,
    val httpCode: Int,
    val latencyMs: Long,
    val discoveredModels: List<String> = emptyList(),
    val recommendedModel: String = "",
    val resolvedBaseUrl: String = "",
    val autoAdded: Boolean = false,
    val savedKeyId: String? = null
)

enum class BuiltInFreeAiModel(
    val id: String,
    val apiModelName: String,
    val thinkingLevelName: String,
    val displayNameBn: String,
    val shortChipBn: String,
    val descriptionBn: String,
    val badgeBn: String
) {
    GEMINI_4_LIVE_WEB(
        id = "gemini_4_live_web",
        apiModelName = "gemini-4-hydrogen",
        thinkingLevelName = "LOW",
        displayNameBn = "Google Gemini 4 Live Search (রিয়েল-টাইম ইন্টারনেট)",
        shortChipBn = "Google লাইভ সার্চ",
        descriptionBn = "Google-এর সর্বশেষ Gemini 4 Hydrogen + নেটিভ Google Search! আপনি যা বলবেন তা রিয়েল-টাইমে ইন্টারনেট থেকে সূত্রসহ খুঁজে বের করবে।",
        badgeBn = "১০০% ফ্রি • ডিফল্ট • লাইভ সার্চ"
    ),
    AUTO_SMART(
        id = "auto_smart",
        apiModelName = "gemini-3.5-flash-lite",
        thinkingLevelName = "MINIMAL",
        displayNameBn = "অটো স্মার্ট (ফ্ল্যাশ + হাইড্রোজেন)",
        shortChipBn = "অটো স্মার্ট",
        descriptionBn = "সাধারণ চ্যাটে আল্ট্রা-ফাস্ট Flash-Lite এবং জটিল/ক্যামেরার কাজে Gemini 4 Hydrogen স্বয়ংক্রিয়ভাবে ব্যবহার করে।",
        badgeBn = "১০০% ফ্রি • স্মার্ট"
    ),
    GEMINI_4_HYDROGEN_FAST(
        id = "gemini_4_hydrogen_fast",
        apiModelName = "gemini-4-hydrogen",
        thinkingLevelName = "LOW",
        displayNameBn = "Gemini 4 Hydrogen (Fast & Smart)",
        shortChipBn = "Gemini 4 Hydrogen",
        descriptionBn = "সর্বশেষ ফ্ল্যাগশিপ বুদ্ধিমান মডেল—বাংলা কথা, কোডিং, রিজনিং ও মাল্টিমোডাল কাজে সেরা ও দ্রুত।",
        badgeBn = "১০০% ফ্রি • ফ্ল্যাগশিপ"
    ),
    GEMINI_4_HYDROGEN_DEEP(
        id = "gemini_4_hydrogen_deep",
        apiModelName = "gemini-4-hydrogen",
        thinkingLevelName = "MEDIUM",
        displayNameBn = "Gemini 4 Hydrogen (Deep Think)",
        shortChipBn = "Hydrogen Deep",
        descriptionBn = "কঠিন প্রশ্ন, গণিত, লজিক ও গভীর বিশ্লেষণের জন্য ডিপ থিংকিং মোড।",
        badgeBn = "১০০% ফ্রি • ডিপ রিজনিং"
    ),
    GEMINI_3_8_FLASH_BALANCED(
        id = "gemini_3_8_flash_balanced",
        apiModelName = "gemini-3.8-flash",
        thinkingLevelName = "LOW",
        displayNameBn = "Gemini 3.8 Flash (Balanced)",
        shortChipBn = "Gemini 3.8 Flash",
        descriptionBn = "সৃজনশীল লেখালেখি, অনুবাদ ও দৈনন্দিন স্মার্ট কাজের জন্য ব্যালান্সড আধুনিক মডেল।",
        badgeBn = "১০০% ফ্রি • ব্যালান্সড"
    ),
    GEMINI_3_8_FLASH_THINK(
        id = "gemini_3_8_flash_think",
        apiModelName = "gemini-3.8-flash",
        thinkingLevelName = "MEDIUM",
        displayNameBn = "Gemini 3.8 Flash (Thinking)",
        shortChipBn = "3.8 Flash Think",
        descriptionBn = "গভীর যুক্তি, ব্যাখ্যা এবং তুলনামূলক বিশ্লেষণের জন্য 3.8 Flash-এর থিংকিং সংস্করণ।",
        badgeBn = "১০০% ফ্রি • থিংকিং"
    ),
    GEMINI_3_5_FLASH_LITE_INSTANT(
        id = "gemini_3_5_flash_lite_instant",
        apiModelName = "gemini-3.5-flash-lite",
        thinkingLevelName = "MINIMAL",
        displayNameBn = "Gemini 3.5 Flash-Lite (Ultra Fast)",
        shortChipBn = "3.5 Flash-Lite",
        descriptionBn = "চোখের পলকে উত্তর দেওয়ার জন্য সবচেয়ে হালকা ও আল্ট্রা-ফাস্ট ইনস্ট্যান্ট এআই (<১.৫ সেকেন্ড)।",
        badgeBn = "১০০% ফ্রি • আল্ট্রা-ফাস্ট"
    ),
    GEMINI_3_5_FLASH_LITE_SMART(
        id = "gemini_3_5_flash_lite_smart",
        apiModelName = "gemini-3.5-flash-lite",
        thinkingLevelName = "LOW",
        displayNameBn = "Gemini 3.5 Flash-Lite (Smart)",
        shortChipBn = "Flash-Lite Smart",
        descriptionBn = "দ্রুতগতি বজায় রেখে সামান্য বাড়তি চিন্তাশীল ও পরিপাটি উত্তর দেয়।",
        badgeBn = "১০০% ফ্রি • স্মার্ট লাইট"
    );

    companion object {
        fun fromId(id: String): BuiltInFreeAiModel =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GEMINI_4_LIVE_WEB
    }
}

data class FreeTierExternalModelPreset(
    val id: String,
    val displayNameBn: String,
    val modelId: String,
    val provider: AiKeyProvider,
    val summaryBn: String
)

object FreeTierExternalModelCatalog {
    val presets: List<FreeTierExternalModelPreset> = listOf(
        FreeTierExternalModelPreset(
            id = "preset_gpt_oss_120b_groq",
            displayNameBn = "GPT-OSS 120B (Groq Free)",
            modelId = "openai/gpt-oss-120b",
            provider = AiKeyProvider.GROQ,
            summaryBn = "OpenAI ওপেন-ওয়েট ১২০বি রিজনিং মডেল—Groq ফ্রি LPU-তে সুপার ফাস্ট"
        ),
        FreeTierExternalModelPreset(
            id = "preset_gpt_oss_20b_groq",
            displayNameBn = "GPT-OSS 20B (Groq Ultra Fast)",
            modelId = "openai/gpt-oss-20b",
            provider = AiKeyProvider.GROQ,
            summaryBn = "হালকা ও অতি দ্রুতগতির ওপেন GPT-OSS মডেল (Groq ফ্রি টিয়ার)"
        ),
        FreeTierExternalModelPreset(
            id = "preset_llama_3_3_70b_groq",
            displayNameBn = "Meta Llama 3.3 70B (Groq Free)",
            modelId = "llama-3.3-70b-versatile",
            provider = AiKeyProvider.GROQ,
            summaryBn = "Meta-র শক্তিশালী ওপেন-সোর্স ৭০বি মডেল—কথোপকথন ও কোডিংয়ে দারুণ"
        ),
        FreeTierExternalModelPreset(
            id = "preset_deepseek_r1_or",
            displayNameBn = "DeepSeek R1 Free (OpenRouter)",
            modelId = "deepseek/deepseek-r1:free",
            provider = AiKeyProvider.OPENROUTER,
            summaryBn = "ধাপে ধাপে ডিপ রিজনিং ও গণিত/কোডিংয়ের ফ্রি ওপেন মডেল"
        ),
        FreeTierExternalModelPreset(
            id = "preset_deepseek_v3_or",
            displayNameBn = "DeepSeek V3 Free (OpenRouter)",
            modelId = "deepseek/deepseek-chat-v3-0324:free",
            provider = AiKeyProvider.OPENROUTER,
            summaryBn = "চ্যাট, অনুবাদ ও প্রোগ্রামিংয়ের জন্য জনপ্রিয় ফ্রি V3 মডেল"
        ),
        FreeTierExternalModelPreset(
            id = "preset_qwen_25_72b_or",
            displayNameBn = "Qwen 2.5 72B Free (OpenRouter)",
            modelId = "qwen/qwen-2.5-72b-instruct:free",
            provider = AiKeyProvider.OPENROUTER,
            summaryBn = "Alibaba Qwen-এর বহুভাষিক ও কোডিংয়ে দক্ষ ফ্রি মডেল"
        ),
        FreeTierExternalModelPreset(
            id = "preset_gemma_3_27b_or",
            displayNameBn = "Google Gemma 3 27B Free (OpenRouter)",
            modelId = "google/gemma-3-27b-it:free",
            provider = AiKeyProvider.OPENROUTER,
            summaryBn = "Google-এর হালকা ও শক্তিশালী ওপেন-ওয়েট Gemma 3 মডেল"
        ),
        FreeTierExternalModelPreset(
            id = "preset_llama_3_3_hf",
            displayNameBn = "Llama 3.3 70B (Hugging Face Free)",
            modelId = "meta-llama/Llama-3.3-70B-Instruct",
            provider = AiKeyProvider.HUGGINGFACE,
            summaryBn = "Hugging Face কমিউনিটি সার্ভারলেস ফ্রি API-তে চালিত"
        ),
        FreeTierExternalModelPreset(
            id = "preset_cerebras_llama",
            displayNameBn = "Llama 3.3 70B (Cerebras Free)",
            modelId = "llama-3.3-70b",
            provider = AiKeyProvider.CEREBRAS,
            summaryBn = "ওয়েফার-স্কেল চিপে মুহূর্তে উত্তর দেওয়ার ফ্রি টিয়ার মডেল"
        ),
        FreeTierExternalModelPreset(
            id = "preset_mistral_small",
            displayNameBn = "Mistral Small (Mistral Free)",
            modelId = "mistral-small-latest",
            provider = AiKeyProvider.MISTRAL,
            summaryBn = "Mistral AI-এর দ্রুতগতির ফ্রি ওপেন-ওয়েট মডেল"
        )
    )
}

enum class WorkflowTriggerType(val id: String, val labelBn: String, val hintBn: String) {
    INCOMING_MESSAGE("incoming_message", "মেসেজ এলে", "WhatsApp/Messenger/SMS মেসেজ"),
    FINANCE_ALERT("finance_alert", "টাকা/বিল নোটিফিকেশন", "bKash, Nagad, Bank এলার্ট"),
    SCAM_DETECTED("scam_detected", "সন্দেহজনক লিংক/স্ক্যাম এলে", "ফিশিং বা OTP ঝুঁকি ধরা পড়লে"),
    MANUAL_RUN("manual_run", "ম্যানুয়াল বা ভয়েস রান", "যেকোনো সময় ১-ট্যাপে চালান");

    companion object {
        fun fromId(id: String): WorkflowTriggerType =
            entries.firstOrNull { it.id == id } ?: MANUAL_RUN
    }
}

enum class WorkflowAiStepType(val id: String, val labelBn: String, val defaultPromptBn: String) {
    SUMMARIZE_BN("summarize_bn", "AI দিয়ে সংক্ষিপ্ত সামারি", "নিচের মেসেজ বা তথ্যের ১-২ লাইনে মূল সারাংশ বাংলায় লেখো:"),
    EXTRACT_TASKS("extract_tasks", "AI দিয়ে করণীয় ও সময় বের করা", "এখান থেকে জরুরি করণীয় কাজ বা মিটিংয়ের সময় বের করে সংক্ষেপে লেখো:"),
    DRAFT_POLITE_REPLY("draft_reply", "AI দিয়ে ভদ্র রিপ্লাই তৈরি", "এই মেসেজের জন্য প্রাকৃতিক ও ভদ্র একটি বাংলা রিপ্লাই তৈরি করো:"),
    CUSTOM_PROMPT("custom_prompt", "কাস্টম AI প্রম্পট", "তথ্যটি বিশ্লেষণ করে ব্যবহারকারীর জন্য সহায়ক বাংলা আউটপুট দাও:");

    companion object {
        fun fromId(id: String): WorkflowAiStepType =
            entries.firstOrNull { it.id == id } ?: SUMMARIZE_BN
    }
}

enum class WorkflowActionType(val id: String, val labelBn: String) {
    SAVE_VOICE_NOTE("save_note", "নোটবুক/মেমোরিতে সেভ"),
    CREATE_REMINDER("create_reminder", "স্মার্ট রিমাইন্ডার তৈরি"),
    SPEAK_ALOUD("speak_aloud", "ভয়েসে পড়ে শোনানো"),
    SAVE_OMNICHANNEL_DRAFT("save_omnichannel", "ওমনিচ্যানেল রিপ্লাই লগ");

    companion object {
        fun fromId(id: String): WorkflowActionType =
            entries.firstOrNull { it.id == id } ?: SAVE_VOICE_NOTE
    }
}

data class AgentWorkflowPipeline(
    val id: String,
    val nameBn: String,
    val triggerType: WorkflowTriggerType,
    val triggerKeywordFilter: String = "",
    val aiStepType: WorkflowAiStepType,
    val customAiInstruction: String = "",
    val actionType: WorkflowActionType,
    val enabled: Boolean = true,
    val runCount: Int = 0,
    val lastRunMillis: Long = 0L,
    val lastRunSummaryBn: String = ""
)

data class CustomAiBot(
    val id: String,
    val nameBn: String,
    val roleTitleBn: String,
    val specialtyTag: String,
    val systemPrompt: String,
    val accentColorHex: Long = 0xFF2DD4BFL,
    val createdAtMillis: Long = System.currentTimeMillis()
)

enum class ThreatRiskLevel(val id: String, val labelBn: String) {
    SAFE("safe", "নিরাপদ"),
    SUSPICIOUS("suspicious", "সন্দেহজনক"),
    HIGH_RISK("high_risk", "বিপজ্জনক স্ক্যাম");

    companion object {
        fun fromId(id: String): ThreatRiskLevel =
            entries.firstOrNull { it.id == id } ?: SUSPICIOUS
    }
}

data class ScamAlertEntry(
    val id: String,
    val sourceApp: String,
    val senderLabel: String,
    val originalText: String,
    val riskLevel: ThreatRiskLevel,
    val scamCategoryBn: String,
    val explanationBn: String,
    val detectedUrls: List<String> = emptyList(),
    val timestampMillis: Long = System.currentTimeMillis()
)

enum class BriefingPeriod(val id: String, val labelBn: String) {
    MORNING("morning", "সকালের স্মার্ট ব্রিফিং"),
    NIGHT("night", "রাতের সারসংক্ষেপ"),
    ON_DEMAND("on_demand", "তাৎক্ষণিক ব্রিফিং");

    companion object {
        fun fromId(id: String): BriefingPeriod =
            entries.firstOrNull { it.id == id } ?: ON_DEMAND
    }
}

data class DailyBriefingItem(
    val id: String,
    val period: BriefingPeriod,
    val headlineBn: String,
    val summaryBodyBn: String,
    val pendingRemindersCount: Int,
    val todayExpenseBdt: Double,
    val alertsCount: Int,
    val createdAtMillis: Long = System.currentTimeMillis()
)


