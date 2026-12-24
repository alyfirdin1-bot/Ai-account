package com.example.data

import java.util.UUID

enum class Monitor2DDiagramType(val id: String, val labelBn: String) {
    PROCESS_FLOW("PROCESS_FLOW", "ধাপে ধাপে ফ্লো"),
    TIMELINE("TIMELINE", "টাইমলাইন ও ঘটনা"),
    CAUSE_EFFECT("CAUSE_EFFECT", "কারণ ও ফলাফল"),
    CONCEPT_CHARACTER("CONCEPT_CHARACTER", "চরিত্র ও মূল ধারণা"),
    INTERNET_SEARCH("INTERNET_SEARCH", "লাইভ ওয়েব প্রমাণ");

    companion object {
        fun fromId(id: String): Monitor2DDiagramType =
            entries.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) } ?: PROCESS_FLOW
    }
}

enum class Monitor2DCharacterMood(val id: String, val labelBn: String) {
    EXPLAIN("EXPLAIN", "বোঝাচ্ছে"),
    EXCITED("EXCITED", "উচ্ছ্বসিত"),
    THINKING("THINKING", "বিশ্লেষণ"),
    POINTING("POINTING", "ইশারা করছে"),
    CELEBRATE("CELEBRATE", "সফল");

    companion object {
        fun fromId(id: String): Monitor2DCharacterMood =
            entries.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) } ?: EXPLAIN
    }
}

data class Monitor2DScene(
    val stepNumber: Int,
    val titleBn: String,
    val narrationBn: String,
    val diagramType: Monitor2DDiagramType = Monitor2DDiagramType.PROCESS_FLOW,
    val characterMood: Monitor2DCharacterMood = Monitor2DCharacterMood.EXPLAIN,
    val nodeLabels: List<String> = emptyList(),
    val visualCueBn: String = "",
    val accentHex: Long = 0xFF2DD4BFL,
    val audioPath: String = "",
    val audioDurationMs: Long = 0L,
    val voiceSourceLabel: String = ""
)

data class Monitor2DExplainerProject(
    val id: String = UUID.randomUUID().toString(),
    val question: String,
    val sourceUrl: String = "",
    val screenSummarySnippet: String = "",
    val webAnswerSummaryBn: String = "",
    val webSources: List<String> = emptyList(),
    val scenes: List<Monitor2DScene> = emptyList(),
    val exportedVideoPath: String = "",
    val usedVoiceLabelBn: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)
