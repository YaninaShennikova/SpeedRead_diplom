package com.example.speedread2.reading

import com.example.speedread2.speech.TokenUnit
import com.example.speedread2.speech.PhraseUnit
import com.example.speedread2.speech.PhraseAlignmentState
import com.example.speedread2.speech.ReadingMode
import com.example.speedread2.speech.ReadingScore

data class ReadingUiState(
    val isReady: Boolean = false,
    val isListening: Boolean = false,
    val speechDetected: Boolean = false,
    val partialAsrText: String = "",
    val finalAsrText: String = "",
    val currentWordIndex: Int = 0,
    val currentPhraseIndex: Int = 0,
    val highlightedRange: IntRange = IntRange.EMPTY,
    val confidence: Float = 0f,
    val error: String? = null,
    val progress: PhraseAlignmentState? = null,
    val score: ReadingScore? = null,
    val tokens: List<TokenUnit> = emptyList(),
    val phrases: List<PhraseUnit> = emptyList(),
    val mode: ReadingMode = ReadingMode.STORY
)