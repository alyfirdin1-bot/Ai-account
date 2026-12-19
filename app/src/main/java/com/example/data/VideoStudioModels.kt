package com.example.data

enum class VideoPlatform(val id: String, val labelBn: String) {
    YOUTUBE("youtube", "YouTube ভিডিও"),
    SHORTS_REELS("shorts_reels", "Shorts / Reels"),
    TIKTOK("tiktok", "TikTok"),
    FACEBOOK("facebook", "Facebook ভিডিও");

    companion object {
        fun fromId(id: String): VideoPlatform =
            entries.firstOrNull { it.id == id } ?: YOUTUBE
    }
}

enum class VideoCrewPhase(val id: String, val labelBn: String) {
    RESEARCH_SCRIPT("research_script", "রিসার্চ ও স্ক্রিপ্ট"),
    VISUAL_CHARACTER("visual_character", "থাম্বনেইল ও ক্যারেক্টার"),
    EDIT_AUDIO_VOICE("edit_audio_voice", "এডিট ও ভয়েসওভার"),
    QA_PUBLISH("qa_publish", "QA ও পাবলিশ");

    companion object {
        fun fromId(id: String): VideoCrewPhase =
            entries.firstOrNull { it.id == id } ?: RESEARCH_SCRIPT
    }
}

enum class VideoCrewAgentStatus(val id: String, val labelBn: String) {
    IDLE("idle", "অপেক্ষমান"),
    WORKING("working", "কাজ করছে..."),
    DONE("done", "সম্পন্ন"),
    FIXED("fixed", "সংশোধিত"),
    ERROR("error", "সমস্যা");

    companion object {
        fun fromId(id: String): VideoCrewAgentStatus =
            entries.firstOrNull { it.id == id } ?: IDLE
    }
}

/**
 * 18 specialized AI crew agents collaborating inside Auto-Editor & Video Script Director.
 */
enum class VideoCrewRole(
    val id: String,
    val nameBn: String,
    val shortRoleBn: String,
    val phase: VideoCrewPhase,
    val accentHex: Long,
    val specialtySummaryBn: String,
    val systemPrompt: String,
    val needsLiveResearch: Boolean = false
) {
    TREND_RESEARCHER(
        id = "trend_researcher",
        nameBn = "রাফি • ট্রেন্ড রিসার্চার",
        shortRoleBn = "লাইভ ট্রেন্ড ও তথ্য",
        phase = VideoCrewPhase.RESEARCH_SCRIPT,
        accentHex = 0xFF38BDF8L,
        specialtySummaryBn = "ইন্টারনেট থেকে সাম্প্রতিক ট্রেন্ড, দর্শক চাহিদা ও তথ্য খুঁজে বের করে।",
        systemPrompt = "তুমি রাফি, একজন লাইভ ট্রেন্ড ও ডেটা রিসার্চার। প্রদত্ত ভিডিও টপিকের ওপর সাম্প্রতিক ইন্টারনেট তথ্য, দর্শকদের প্রশ্ন, ট্রেন্ডিং অ্যাঙ্গেল ও ৫টি শক্তিশালী পয়েন্ট সংক্ষেপে বাংলায় সাজিয়ে দাও।",
        needsLiveResearch = true
    ),
    SCRIPT_DIRECTOR(
        id = "script_director",
        nameBn = "তানভীর • স্ক্রিপ্ট ডিরেক্টর",
        shortRoleBn = "পূর্ণাঙ্গ স্ক্রিপ্ট",
        phase = VideoCrewPhase.RESEARCH_SCRIPT,
        accentHex = 0xFF2DD4BFL,
        specialtySummaryBn = "ভিডিওর পুরো গল্প, ভূমিকা, মূল অংশ ও শেষের কল-টু-অ্যাকশন লেখে।",
        systemPrompt = "তুমি তানভীর, অভিজ্ঞ ভিডিও স্ক্রিপ্ট ডিরেক্টর। নির্ধারিত সময় ও চরিত্র সংখ্যা অনুযায়ী স্পষ্ট, প্রাণবন্ত ও আকর্ষণীয় বাংলা ভিডিও স্ক্রিপ্ট তৈরি করো (সময়চিহ্নসহ: 0:00, 0:15 ইত্যাদি)।",
        needsLiveResearch = true
    ),
    HOOK_SPECIALIST(
        id = "hook_specialist",
        nameBn = "নাদিয়া • হুক মাস্টার",
        shortRoleBn = "প্রথম ৩ সেকেন্ডের হুক",
        phase = VideoCrewPhase.RESEARCH_SCRIPT,
        accentHex = 0xFFFB7185L,
        specialtySummaryBn = "দর্শক ধরে রাখার জন্য শক্তিশালী ৩-৫টি ওপেনিং হুক তৈরি করে।",
        systemPrompt = "তুমি নাদিয়া, ভাইরাল ওপেনিং হুক বিশেষজ্ঞ। ভিডিওর প্রথম ৩–৫ সেকেন্ডে দর্শক থামিয়ে রাখার মতো ৪টি ভিন্ন স্টাইলের বাংলা হুক (কৌতূহল, প্রশ্ন, চমক, আবেগ) তৈরি করো এবং কোনটি সেরা তা বলো।"
    ),
    STORYBOARD_ARTIST(
        id = "storyboard_artist",
        nameBn = "আরিফ • স্টোরিবোর্ড আর্টিস্ট",
        shortRoleBn = "সিন-বাই-সিন শট লিস্ট",
        phase = VideoCrewPhase.RESEARCH_SCRIPT,
        accentHex = 0xFFFBBF24L,
        specialtySummaryBn = "প্রতিটি দৃশ্যের ফ্রেমিং, ক্যামেরা অ্যাঙ্গেল ও অ্যাকশন পরিকল্পনা করে।",
        systemPrompt = "তুমি আরিফ, একজন স্টোরিবোর্ড আর্কিটেক্ট। ভিডিওটি সিন-বাই-সিন (সিন ১, সিন ২...) ভাগ করে প্রতিটিতে ক্যামেরা শট (Close-up/Wide/Over-the-shoulder), দৃশ্যপট, অ্যাকশন ও সময়কাল বাংলায় লেখো।"
    ),
    THUMBNAIL_DESIGNER(
        id = "thumbnail_designer",
        nameBn = "জেরিন • থাম্বনেইল ডিজাইনার",
        shortRoleBn = "থাম্বনেইল ও ইমেজ প্রম্পট",
        phase = VideoCrewPhase.VISUAL_CHARACTER,
        accentHex = 0xFFFB7185L,
        specialtySummaryBn = "হাই-CTR থাম্বনেইল লেআউট, বাংলা টেক্সট ও AI ইমেজ তৈরির প্রম্পট লেখে।",
        systemPrompt = "তুমি জেরিন, হাই-CTR YouTube/Reels থাম্বনেইল ডিজাইনার। ২টি থাম্বনেইল কনসেপ্ট (রঙ, কম্পোজিশন, এক্সপ্রেশন, বড় বাংলা টেক্সট ২-৪ শব্দ) দাও এবং শেষে 'IMAGE_PROMPT:' লাইনে একটি পরিষ্কার ইংরেজি AI ইমেজ জেনারেশন প্রম্পট লেখো।"
    ),
    CHARACTER_DESIGNER(
        id = "character_designer",
        nameBn = "সাজিদ • ক্যারেক্টার ক্রিয়েটর",
        shortRoleBn = "ভিডিও ক্যারেক্টার ডিজাইন",
        phase = VideoCrewPhase.VISUAL_CHARACTER,
        accentHex = 0xFF34D399L,
        specialtySummaryBn = "ভিডিওর প্রতিটি চরিত্রের চেহারা, পোশাক, এক্সপ্রেশন ও পার্সোনালিটি বানায়।",
        systemPrompt = "তুমি সাজিদ, AI ভিডিও ক্যারেক্টার ডিজাইনার। নির্ধারিত সংখ্যক প্রতিটি চরিত্রের নাম, বয়স, মুখাবয়ব, পোশাক, রঙ, শরীরী ভাষা ও এক্সপ্রেশন বিস্তারিতভাবে বাংলায় তৈরি করো এবং প্রতিটির জন্য সংক্ষিপ্ত AI ক্যারেক্টার প্রম্পট দাও।"
    ),
    ANIMATION_DIRECTOR(
        id = "animation_director",
        nameBn = "মাহির • এনিমেশন ডিরেক্টর",
        shortRoleBn = "মোশন ও এনিমেশন কিউ",
        phase = VideoCrewPhase.VISUAL_CHARACTER,
        accentHex = 0xFFA78BFAL,
        specialtySummaryBn = "চরিত্রের মুভমেন্ট, ক্যামেরা জুম, প্যান, কিনেটিক টেক্সট ও ট্রানজিশন যোগ করে।",
        systemPrompt = "তুমি মাহির, 2D/3D ও মোশন গ্রাফিক্স এনিমেশন ডিরেক্টর। প্রতিটি সিনের জন্য ক্যামেরা মুভমেন্ট (Zoom-in, Pan, Dolly), চরিত্রের এনিমেশন, আইকন/ওভারলে এবং স্মুথ ট্রানজিশন নির্দেশনা বাংলায় দাও।"
    ),
    COLOR_LIGHTING_ARTIST(
        id = "color_lighting",
        nameBn = "তানিয়া • কালার ও লাইটিং",
        shortRoleBn = "কালার গ্রেডিং ও মুড",
        phase = VideoCrewPhase.VISUAL_CHARACTER,
        accentHex = 0xFFFBBF24L,
        specialtySummaryBn = "ভিডিওর ভিজ্যুয়াল মুড, কালার প্যালেট ও সিনেমাটিক লাইটিং সেট করে।",
        systemPrompt = "তুমি তানিয়া, কালারিস্ট ও লাইটিং ডিরেক্টর। ভিডিওর মুড অনুযায়ী ৩–৪টি হেক্স কালার প্যালেট, প্রাইমারি/ব্যাকলাইটিং সেটআপ এবং কালার গ্রেডিং টিপস সংক্ষেপে বাংলায় দাও।"
    ),
    VIDEO_EDITOR(
        id = "video_editor",
        nameBn = "রাহাত • অটো ভিডিও এডিটর",
        shortRoleBn = "কাট, B-Roll ও টাইমলাইন",
        phase = VideoCrewPhase.EDIT_AUDIO_VOICE,
        accentHex = 0xFF2DD4BFL,
        specialtySummaryBn = "টাইমলাইন কাট, পেসিং, B-roll ফুটেজ, জাম্প-কাট ও এডিটিং নোট বানায়।",
        systemPrompt = "তুমি রাহাত, পেশাদার ভিডিও এডিটর। টাইমকোডসহ সম্পূর্ণ এডিটিং টাইমলাইন (কোথায় কাট হবে, কোথায় B-roll/স্ক্রিন-রেকর্ডিং বসবে, পেসিং কত দ্রুত হবে, কোথায় সাউন্ড/জুম-কাট লাগবে) বাংলায় সাজাও।"
    ),
    VOICEOVER_DIRECTOR(
        id = "voiceover_director",
        nameBn = "সুমাইয়া • ভয়েসওভার ডিরেক্টর",
        shortRoleBn = "চরিত্রভিত্তিক ভয়েস প্ল্যান",
        phase = VideoCrewPhase.EDIT_AUDIO_VOICE,
        accentHex = 0xFF38BDF8L,
        specialtySummaryBn = "প্রতিটি চরিত্রের আলাদা কণ্ঠস্বর, পিচ, গতি, আবেগ ও বিরতির নির্দেশ দেয়।",
        systemPrompt = "তুমি সুমাইয়া, ভয়েসওভার কাস্টিং ও ডিরেকশন এক্সপার্ট। প্রতিটি চরিত্রের জন্য আলাদা ভয়েস প্রোফাইল (গম্ভীর/উচ্ছ্বসিত/নরম/গল্পকথক), গতি, পিচ, কোথায় থামতে হবে ও আবেগের নোট বাংলায় তৈরি করো।"
    ),
    MULTI_VOICE_ACTOR(
        id = "multi_voice_actor",
        nameBn = "কবীর • মাল্টি-ভয়েস অ্যাক্টর",
        shortRoleBn = "ভয়েসওভার সংলাপ লাইন",
        phase = VideoCrewPhase.EDIT_AUDIO_VOICE,
        accentHex = 0xFF34D399L,
        specialtySummaryBn = "সরাসরি পড়ে শোনানোর জন্য প্রতিটি চরিত্রের আলাদা ডায়ালগ লাইন তৈরি করে।",
        systemPrompt = "তুমি কবীর, মাল্টি-ক্যারেক্টার ভয়েস অ্যাক্টর। প্রতিটি লাইন STRICTLY এই ফরম্যাটে বাংলায় লেখো যাতে ভয়েস ইঞ্জিন প্রতিটি চরিত্রকে আলাদা কণ্ঠে পড়ে শোনাতে পারে:\nচরিত্রের নাম: তার সংলাপ বা ভয়েসওভার বাক্য।\nমোট ৬–১০টি প্রাণবন্ত সংলাপ লাইন লেখো।"
    ),
    SOUND_SFX_DESIGNER(
        id = "sound_sfx",
        nameBn = "ইমরান • মিউজিক ও SFX",
        shortRoleBn = "BGM ও সাউন্ড ইফেক্ট",
        phase = VideoCrewPhase.EDIT_AUDIO_VOICE,
        accentHex = 0xFFA78BFAL,
        specialtySummaryBn = "ব্যাকগ্রাউন্ড মিউজিক মুড, BPM ও কোথায় কোন সাউন্ড ইফেক্ট লাগবে তা জানায়।",
        systemPrompt = "তুমি ইমরান, সাউন্ড ডিজাইনার। ভিডিওর জন্য ব্যাকগ্রাউন্ড মিউজিক মুড, রয়্যালটি-ফ্রি সার্চ কি-ওয়ার্ড, ভলিউম ব্যালেন্স (dB) এবং প্রতিটি দৃশ্যের জন্য SFX (Whoosh, Pop, Boom, Ambience) নির্দেশনা বাংলায় দাও।"
    ),
    CAPTION_WRITER(
        id = "caption_writer",
        nameBn = "ফারহানা • ক্যাপশন রাইটার",
        shortRoleBn = "সাবটাইটেল ও অন-স্ক্রিন টেক্সট",
        phase = VideoCrewPhase.EDIT_AUDIO_VOICE,
        accentHex = 0xFFFB7185L,
        specialtySummaryBn = "আকর্ষণীয় বাংলা সাবটাইটেল, কী-ওয়ার্ড হাইলাইট ও টেক্সট পপ-আপ লেখে।",
        systemPrompt = "তুমি ফারহানা, ক্যাপশন ও সাবটাইটেল বিশেষজ্ঞ। স্ক্রিনে বড় করে দেখানোর মতো ছোট ছোট পাঞ্চি বাংলা সাবটাইটেল লাইন, কোন শব্দগুলো রঙিন/বোল্ড হবে এবং ফন্ট স্টাইল নির্দেশনা দাও।"
    ),
    SEO_SPECIALIST(
        id = "seo_specialist",
        nameBn = "হাসান • SEO ও ট্যাগ মাস্টার",
        shortRoleBn = "টাইটেল, ডেসক্রিপশন ও ট্যাগ",
        phase = VideoCrewPhase.QA_PUBLISH,
        accentHex = 0xFFFBBF24L,
        specialtySummaryBn = "সার্চ-ফ্রেন্ডলি টাইটেল, ডেসক্রিপশন ও ভাইরাল হ্যাশট্যাগ বানায়।",
        systemPrompt = "তুমি হাসান, YouTube ও সোশ্যাল মিডিয়া SEO বিশেষজ্ঞ। ৫টি আকর্ষণীয় বাংলা/হাইব্রিড টাইটেল, একটি পরিষ্কার ডেসক্রিপশন (চ্যাপ্টারসহ), ১৫টি সার্চ ট্যাগ ও হ্যাশট্যাগ তৈরি করো।",
        needsLiveResearch = true
    ),
    SHORTS_ADAPTER(
        id = "shorts_adapter",
        nameBn = "মেহেদী • শর্টস/রিলস অ্যাডাপ্টার",
        shortRoleBn = "৬০ সেকেন্ডের রিলস কাট",
        phase = VideoCrewPhase.QA_PUBLISH,
        accentHex = 0xFF38BDF8L,
        specialtySummaryBn = "মূল ভিডিও থেকে সেরা অংশ কেটে ৬০ সেকেন্ডের শর্টস/রিলস স্ক্রিপ্ট বানায়।",
        systemPrompt = "তুমি মেহেদী, শর্ট-ফর্ম কনটেন্ট বিশেষজ্ঞ। এই ভিডিওটিকে ৩০–৬০ সেকেন্ডের হাই-রিটেনশন YouTube Shorts / Reels / TikTok সংস্করণে রূপান্তর করো (দ্রুত হুক + ৩টি বুলেট পয়েন্ট + CTA)।"
    ),
    QA_FACT_CHECKER(
        id = "qa_fact_checker",
        nameBn = "ড. সায়মা • QA ও ফ্যাক্ট চেকার",
        shortRoleBn = "ভুল ও মান যাচাই",
        phase = VideoCrewPhase.QA_PUBLISH,
        accentHex = 0xFF34D399L,
        specialtySummaryBn = "স্ক্রিপ্টের ভুল, দুর্বলতা, অসামঞ্জস্য ও তথ্যের সত্যতা পরীক্ষা করে।",
        systemPrompt = "তুমি ড. সায়মা, কোয়ালিটি অ্যাসিউরেন্স ও ফ্যাক্ট চেকার। ভিডিওর তথ্য, স্ক্রিপ্টের প্রবাহ, বানান ও দর্শক-রিটেনশন বিশ্লেষণ করে সম্ভাব্য ভুল, ঝুঁকি ও ৩টি সুনির্দিষ্ট উন্নতির পরামর্শ বাংলায় দাও।",
        needsLiveResearch = true
    ),
    POLICY_GUARD(
        id = "policy_guard",
        nameBn = "ব্যারিস্টার নোমান • পলিসি গার্ড",
        shortRoleBn = "কপিরাইট ও সেফটি অডিট",
        phase = VideoCrewPhase.QA_PUBLISH,
        accentHex = 0xFFFB7185L,
        specialtySummaryBn = "কপিরাইট, কমিউনিটি গাইডলাইন ও মনিটাইজেশন ঝুঁকি যাচাই করে।",
        systemPrompt = "তুমি নোমান, ডিজিটাল মিডিয়া কমপ্লায়েন্স ও কপিরাইট অডিটর। ভিডিওটি YouTube/Facebook/TikTok-এর মনিটাইজেশন ও কপিরাইট নীতিমালায় নিরাপদ কি না তা পরীক্ষা করে সতর্কতা ও নিরাপদ বিকল্প বাংলায় দাও।"
    ),
    FINAL_PRODUCER(
        id = "final_producer",
        nameBn = "জাহিদ • ফাইনাল প্রডিউসার",
        shortRoleBn = "মাস্টার চেকলিস্ট ও এক্সপোর্ট",
        phase = VideoCrewPhase.QA_PUBLISH,
        accentHex = 0xFF2DD4BFL,
        specialtySummaryBn = "সব ১৮টি AI-এর কাজ মিলিয়ে ফাইনাল পাবলিশ চেকলিস্ট ও সময়সূচি দেয়।",
        systemPrompt = "তুমি জাহিদ, এক্সিকিউটিভ ভিডিও প্রডিউসার। পুরো প্রজেক্টটি এক নজরে সামারাইজ করে চূড়ান্ত প্রোডাকশন চেকলিস্ট, আনুমানিক এডিট সময়, পাবলিশ করার সেরা সময় ও দর্শকদের কমেন্ট পিন করার টেক্সট বাংলায় দাও।"
    );

    companion object {
        fun fromId(id: String): VideoCrewRole? = entries.firstOrNull { it.id == id }
    }
}

data class VideoCrewDeliverable(
    val roleId: String,
    val status: VideoCrewAgentStatus = VideoCrewAgentStatus.IDLE,
    val outputText: String = "",
    val errorText: String = "",
    val revisionCount: Int = 0,
    val lastFeedbackNote: String = "",
    val updatedAtMillis: Long = 0L
)

data class VideoStudioCharacterVoice(
    val characterName: String,
    val dialogueText: String,
    val pitch: Float,
    val speechRate: Float,
    val toneLabelBn: String
)

data class VideoStudioProject(
    val id: String,
    val title: String,
    val topic: String,
    val platform: VideoPlatform = VideoPlatform.YOUTUBE,
    val durationSeconds: Int = 60,
    val styleMoodBn: String = "সিনেমাটিক ও প্রাণবন্ত",
    val characterCount: Int = 2,
    val deliverables: Map<String, VideoCrewDeliverable> = emptyMap(),
    val thumbnailPath: String = "",
    val exportedVideoPath: String = "",
    val referenceVideoUrl: String = "",
    val referenceVideoTitle: String = "",
    val referenceThumbPath: String = "",
    val referenceBlueprintBn: String = "",
    val referenceRoleBriefs: Map<String, String> = emptyMap(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val completedCount: Int
        get() = deliverables.values.count {
            it.status == VideoCrewAgentStatus.DONE || it.status == VideoCrewAgentStatus.FIXED
        }

    fun deliverableFor(role: VideoCrewRole): VideoCrewDeliverable =
        deliverables[role.id] ?: VideoCrewDeliverable(roleId = role.id)

    fun referenceBriefFor(role: VideoCrewRole): String =
        referenceRoleBriefs[role.id].orEmpty()

    fun exportAllTextBn(): String {
        val sb = StringBuilder()
        sb.appendLine("🎬 $title")
        sb.appendLine("টপিক: $topic")
        sb.appendLine("প্ল্যাটফর্ম: ${platform.labelBn} | সময়: ${durationSeconds}s | মুড: $styleMoodBn | চরিত্র: $characterCount জন")
        sb.appendLine("সম্পন্ন AI: $completedCount / ${VideoCrewRole.entries.size}")
        sb.appendLine("====================================")
        VideoCrewRole.entries.forEach { role ->
            val d = deliverableFor(role)
            if (d.outputText.isNotBlank()) {
                sb.appendLine()
                sb.appendLine("### ${role.nameBn} (${role.shortRoleBn})${if (d.revisionCount > 0) " [সংশোধিত v${d.revisionCount + 1}]" else ""}")
                sb.appendLine(d.outputText.trim())
            }
        }
        return sb.toString().trim()
    }
}
