package com.example.speedread2.reading

data class ReadingUiState(
    val isListening: Boolean = false,
    val speechDetected: Boolean = false,
    val partialAsrText: String = "",
    val finalAsrText: String = "",
    val currentWordIndex: Int = 0,
    val highlightedRange: IntRange = IntRange.EMPTY,
    val confidence: Float = 0f,
    val matchedPreview: String = "",
    val error: String? = null,
    val progress: TextAligner.AlignmentState? = null,
    val tokens: List<TokenUnit> = emptyList(),
    val mode: ReadingMode = ReadingMode.STORY
)
