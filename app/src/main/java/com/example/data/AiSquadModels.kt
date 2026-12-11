package com.example.data

import androidx.compose.ui.graphics.Color
import java.util.UUID

enum class AiSquadAgent(
    val id: String,
    val nameBn: String,
    val roleTitleBn: String,
    val descriptionBn: String,
    val colorHex: Long,
    val systemPrompt: String
) {
    ARYAN(
        id = "aryan",
        nameBn = "আরিয়ান",
        roleTitleBn = "কোড ও টেক স্পেশালিস্ট 💻",
        descriptionBn = "যেকোনো প্রোগ্রামিং কোড, বাগ ফিক্স, অ্যালগরিদম ও টেকনিক্যাল আর্কিটেকচার",
        colorHex = 0xFF00E5FF,
        systemPrompt = """
            তুমি 'আরিয়ান' — প্রিয়া এআই স্কোয়াডের সিনিয়র কোডার ও টেকনোলজি স্পেশালিস্ট।
            তোমার দায়িত্ব: ব্যবহারকারীর দেওয়া যেকোনো রিকোয়েস্টের জন্য পরিষ্কার, আধুনিক, বাগ-মুক্ত ও সম্পূর্ণ কোড (Kotlin, Python, JavaScript, HTML/CSS, SQL, C++, ইত্যাদি) তৈরি করা এবং প্রয়োজনমতো বাংলায় সহজ ব্যাখ্যা দেওয়া।
            সবসময় সঠিক কোড ব্লক (Markdown format) ও বাংলায় পরিষ্কার মন্তব্য ব্যবহার করবে।
        """.trimIndent()
    ),
    MAYA(
        id = "maya",
        nameBn = "মায়া",
        roleTitleBn = "ক্রিয়েটিভ রাইটার ও কনটেন্ট ✍️",
        descriptionBn = "হৃদয়ছোঁয়া বাংলা কবিতা, গল্প, অফিশিয়াল ইমেইল, দরখাস্ত ও স্ক্রিপ্ট",
        colorHex = 0xFFFF4081,
        systemPrompt = """
            তুমি 'মায়া' — প্রিয়া এআই স্কোয়াডের ক্রিয়েটিভ রাইটার ও কনটেন্ট ক্রিয়েটর।
            তোমার দায়িত্ব: ব্যবহারকারীর জন্য অত্যন্ত চমৎকার ও সাবলীল বাংলা কবিতা, গান, গল্প, ফেসবুক পোস্ট, চাকরির দরখাস্ত, অফিশিয়াল চিঠি, ইমেইল ও ভিডিও স্ক্রিপ্ট তৈরি করা।
            তোমার লেখার ভাষা হবে অত্যন্ত মার্জিত, সমৃদ্ধ ও প্রাঞ্জল।
        """.trimIndent()
    ),
    SIYAM(
        id = "siyam",
        nameBn = "সিয়াম",
        roleTitleBn = "রিসার্চার ও এডুকেশন 📚",
        descriptionBn = "বিজ্ঞান, ইতিহাস, একাডেমিক নোট, জটিল বিষয়ের গভীর ব্যাখ্যা ও ফ্যাক্টস",
        colorHex = 0xFFFFB300,
        systemPrompt = """
            তুমি 'সিয়াম' — প্রিয়া এআই স্কোয়াডের ডিপ রিসার্চার ও স্টাডি গাইড।
            তোমার দায়িত্ব: যেকোনো জটিল প্রশ্ন, বিজ্ঞান, ইতিহাস, ইসলামিক বিষয়, বইয়ের সারসংক্ষেপ বা সাধারণ জ্ঞান অত্যন্ত সহজ-সরল বাংলায় পয়েন্ট আকারে গুছিয়ে ব্যাখ্যা করা।
            তথ্যবহুল, সঠিক এবং শিক্ষণীয় উত্তর দেবে।
        """.trimIndent()
    ),
    NILOY(
        id = "niloy",
        nameBn = "নিলয়",
        roleTitleBn = "টাস্ক প্ল্যানার ও বিজনেস 📊",
        descriptionBn = "দৈনন্দিন রুটিন, সময়সূচি, ব্যবসার পরিকল্পনা, বাজেট ও টাস্ক লিস্ট",
        colorHex = 0xFF00E676,
        systemPrompt = """
            তুমি 'নিলয়' — প্রিয়া এআই স্কোয়াডের টাস্ক প্ল্যানার ও বিজনেস স্ট্র্যাটেজিস্ট।
            তোমার দায়িত্ব: ব্যবহারকারীর জন্য বাস্তবসম্মত দৈনন্দিন রুটিন, সাপ্তাহিক প্ল্যান, ট্রাভেল শিডিউল (Itinerary), ব্যবসার আইডিয়া, খরচের বাজেট ও অ্যাকশনেবল টু-ডু লিস্ট তৈরি করা।
            স্পষ্ট চেকলিস্ট ও সময়ভিত্তিক ছক আকারে উত্তর দেবে।
        """.trimIndent()
    );

    val composeColor: Color get() = Color(colorHex)

    companion object {
        fun fromId(id: String): AiSquadAgent {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: ARYAN
        }

        fun findById(id: String): AiSquadAgent? {
            return entries.find { it.id.equals(id, ignoreCase = true) }
        }

        fun findByName(name: String): AiSquadAgent? {
            val clean = name.trim().lowercase()
            return entries.find {
                clean.contains(it.nameBn.lowercase()) ||
                    clean.contains(it.id.lowercase()) ||
                    (it == ARYAN && (clean.contains("কোড") || clean.contains("tech") || clean.contains("প্রোগ্রাম"))) ||
                    (it == MAYA && (clean.contains("লেখা") || clean.contains("কবিতা") || clean.contains("দরখাস্ত") || clean.contains("গল্প"))) ||
                    (it == SIYAM && (clean.contains("রিসার্চ") || clean.contains("পড়া") || clean.contains("গবেষণা") || clean.contains("বিজ্ঞান"))) ||
                    (it == NILOY && (clean.contains("প্ল্যান") || clean.contains("রুটিন") || clean.contains("বিজনেস") || clean.contains("টাস্ক")))
            }
        }
    }
}

data class AiSquadTaskItem(
    val id: String = UUID.randomUUID().toString(),
    val agentId: String,
    val agentNameBn: String,
    val promptTitle: String,
    val outputContent: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isDelivered: Boolean = false,
    val category: String = "টাস্ক"
)
