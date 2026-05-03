package com.example.speedread2.speech

data class TokenUnit(
    val raw: String,
    val normalized: String,
    val tokenIndex: Int,
    val lineIndex: Int
)

data class PhraseUnit(
    val tokens: List<TokenUnit>,
    val phraseIndex: Int
)

data class PhraseAlignmentState(
    val currentPhraseIndex: Int,
    val matchedTokenIndices: Set<Int>,
    val isCompleted: Boolean,
    val currentPhraseCoverage: Float,
    val coveragePercent: Int,
    val lastMatchedIndexInPhrase: Int,
    val lastMatchedGlobalIndex: Int,
    val isLastTokenMatched: Boolean,
    val totalMatchedWords: Int
)

enum class ReadingMode {
    STORY, POEM, FABLE, TONGUE_TWISTER  // Добавьте эту строку
}

data class ReadingScore(
    val coveragePercent: Int = 0,
    val accuracyPercent: Int = 0,
    val fluencyScore: Int = 0,
    val completionScore: Int = 0,
    val readingScore: Int = 0,
    val wpm: Int = 0
)