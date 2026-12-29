package com.example.data

import androidx.compose.runtime.Immutable

enum class QuestionType(val jsonKey: String) {
    MCQ("mcq"),
    MATCH("match"),
    TRANSLATE("translate"),
    FILL("fill"),
    LISTEN("listen"),
    SPEAK("speak");

    companion object {
        fun fromJson(raw: String): QuestionType =
            entries.firstOrNull { it.jsonKey.equals(raw, ignoreCase = true) } ?: MCQ
    }
}

@Immutable
data class MatchPair(
    val hi: String,
    val en: String,
)

@Immutable
data class Question(
    val id: String,
    val lessonId: String,
    val type: QuestionType,
    val promptHi: String,
    val sentenceTemplate: String? = null,
    val speechText: String? = null,
    val options: List<String> = emptyList(),
    val answer: String = "",
    val acceptedAnswers: List<String> = emptyList(),
    val pairs: List<MatchPair> = emptyList(),
    val hintHi: String? = null,
)

@Immutable
data class Lesson(
    val id: String,
    val order: Int,
    val titleHi: String,
    val titleEn: String,
    val descriptionHi: String,
    val iconKey: String,
    val xpReward: Int,
    val questions: List<Question>,
)

@Immutable
data class AvatarOption(
    val id: String,
    val labelHi: String,
)

val AvailableAvatars = listOf(
    AvatarOption("parrot", "तोता मित्र"),
    AvatarOption("tiger", "छोटा शेर"),
    AvatarOption("lotus", "कमल"),
    AvatarOption("kite", "पतंग"),
    AvatarOption("star", "तारा"),
    AvatarOption("elephant", "हाथी"),
)

enum class SyncStatus {
    OFFLINE,
    SYNCING,
    SYNCED,
    ERROR,
}

object AnswerMatcher {
    fun normalize(input: String): String =
        input.lowercase()
            .replace(Regex("[^a-z0-9\\s']"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun isCorrectText(question: Question, userInput: String): Boolean {
        val cleaned = normalize(userInput)
        if (cleaned.isEmpty()) return false
        val targets = buildSet {
            if (question.answer.isNotBlank()) add(normalize(question.answer))
            question.acceptedAnswers.forEach { add(normalize(it)) }
        }
        return cleaned in targets
    }

    /**
     * Friendly word-overlap check for SpeechRecognizer transcripts so slight
     * recognition quirks (like "10" vs "ten") still encourage kids fairly.
     */
    fun isCorrectSpeech(question: Question, spokenCandidates: List<String>): Boolean {
        if (spokenCandidates.isEmpty()) return false
        if (spokenCandidates.any { isCorrectText(question, it) }) return true

        val expectedWords = normalize(question.answer)
            .split(" ")
            .filter { it.isNotBlank() }
        if (expectedWords.isEmpty()) return false

        return spokenCandidates.any { candidate ->
            val spokenWords = normalize(candidate).split(" ").filter { it.isNotBlank() }.toSet()
            val matches = expectedWords.count { it in spokenWords }
            val ratio = matches.toDouble() / expectedWords.size.toDouble()
            ratio >= 0.7
        }
    }
}
