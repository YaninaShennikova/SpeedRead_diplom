package com.example.speedread2.reading

import android.content.Context
import com.example.speedread2.speech.SpeechEngine
import com.example.speedread2.speech.TokenUnit
import com.example.speedread2.speech.PhraseUnit
import com.example.speedread2.speech.PhraseAlignmentState
import com.example.speedread2.speech.ReadingScore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class ReadingSessionController @JvmOverloads constructor(
    private val speechEngine: SpeechEngine
) {

    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var aligner: PhraseAligner? = null
    private var started = false
    private var totalSpeakingTimeMs: Long = 0
    private var lastSpeechStartTime: Long = 0
    private var lastProcessedText = ""
    private var isPaused = false
    private var isTongueTwisterMode = false

    // Временные метки для расчета скорости
    private var firstWordTimestamp: Long = 0
    private var lastWordTimestamp: Long = 0

    private val _state = MutableStateFlow(ReadingUiState())
    val state: StateFlow<ReadingUiState> = _state.asStateFlow()

    fun loadExerciseText(rawText: String) {
        val allTokens = mutableListOf<TokenUnit>()
        val phrases = mutableListOf<PhraseUnit>()
        var tokenGlobalIndex = 0

        val words = rawText.split(Regex("\\s+")).filter { it.isNotBlank() }

        words.forEachIndexed { index, word ->
            allTokens.add(
                TokenUnit(
                    raw = word,
                    normalized = word.lowercase(),
                    tokenIndex = index,
                    lineIndex = index / 7
                )
            )
        }

        words.chunked(7).forEachIndexed { phraseIndex, phraseWords ->
            val phraseTokens = phraseWords.mapIndexed { _, word ->
                TokenUnit(
                    raw = word,
                    normalized = word.lowercase(),
                    tokenIndex = tokenGlobalIndex++,
                    lineIndex = phraseIndex
                )
            }
            phrases.add(PhraseUnit(phraseTokens, phraseIndex))
        }

        aligner = PhraseAligner(phrases)
        _state.update {
            it.copy(
                tokens = allTokens,
                phrases = phrases,
                progress = aligner?.buildState(),
                isReady = it.isReady
            )
        }
    }

    fun initialize(context: Context, baseConfig: SpeechEngine.Config = SpeechEngine.Config()) {
        speechEngine.initialize(
            context = context,
            callback = object : SpeechEngine.Callback {
                override fun onReady() {
                    _state.update { it.copy(isReady = true, error = null) }
                }

                override fun onPartialText(text: String) {
                    if (started && !isPaused && text.isNotBlank() && text != lastProcessedText) {
                        lastProcessedText = text
                        _state.update { it.copy(partialAsrText = text, speechDetected = true) }
                        processRecognizedText(text)
                    }
                }

                override fun onFinalText(text: String) {
                    if (started && !isPaused && text.isNotBlank() && text != lastProcessedText) {
                        lastProcessedText = text
                        _state.update { it.copy(finalAsrText = text, speechDetected = true) }
                        processRecognizedText(text)
                    }
                }

                override fun onError(error: String) {
                    _state.update { it.copy(isListening = false, error = error) }
                }
            },
            config = baseConfig
        )
    }

    fun start() {
        if (started) return
        if (!_state.value.isReady) return

        if (!isPaused) {
            aligner?.resetStream()
            totalSpeakingTimeMs = 0
            lastSpeechStartTime = 0
            firstWordTimestamp = 0
            lastWordTimestamp = 0
        }

        started = true
        isPaused = false
        lastProcessedText = ""

        speechEngine.startListening()
        _state.update {
            it.copy(isListening = true, error = null, speechDetected = false)
        }
    }

    fun stop() {
        if (!started) return

        if (lastSpeechStartTime > 0) {
            totalSpeakingTimeMs += System.currentTimeMillis() - lastSpeechStartTime
            lastSpeechStartTime = 0
        }

        started = false
        isPaused = true
        speechEngine.stopListening()
        _state.update { it.copy(isListening = false) }
    }

    fun release() {
        started = false
        speechEngine.release()
        scope.coroutineContext[Job]?.cancel()
    }

    fun skipCurrentWord() {
        val currentState = _state.value
        val progress = currentState.progress
        if (progress != null && progress.totalMatchedWords < currentState.tokens.size) {
            val currentWordIndex = progress.totalMatchedWords
            val newMatchedIndices = progress.matchedTokenIndices.toMutableSet()
            newMatchedIndices.add(currentWordIndex)

            val newProgress = progress.copy(
                matchedTokenIndices = newMatchedIndices,
                totalMatchedWords = progress.totalMatchedWords + 1,
                coveragePercent = ((progress.totalMatchedWords + 1) * 100 / currentState.tokens.size)
            )

            _state.update {
                it.copy(progress = newProgress, currentWordIndex = newProgress.lastMatchedGlobalIndex + 1)
            }

            // При пропуске слова тоже обновляем временные метки
            updateWordTimestamps(newProgress.totalMatchedWords)
        }
    }

    fun setTongueTwisterMode(enabled: Boolean) {
        isTongueTwisterMode = enabled
    }

    private fun processRecognizedText(text: String) {
        if (!started || isPaused) return

        scope.launch(Dispatchers.Default) {
            val currentAligner = aligner ?: return@launch
            val progress = currentAligner.onRecognizedChunk(text)
            val totalTokens = _state.value.tokens.size
            val score = computeScore(progress, totalTokens)

            withContext(Dispatchers.Main) {
                val previousMatched = _state.value.progress?.totalMatchedWords ?: 0

                _state.update {
                    it.copy(
                        progress = progress,
                        score = score,
                        currentWordIndex = progress.lastMatchedGlobalIndex + 1,
                        speechDetected = true,
                        isListening = true
                    )
                }

                // Если появились новые слова - обновляем временные метки
                if (progress.totalMatchedWords > previousMatched) {
                    for (i in previousMatched until progress.totalMatchedWords) {
                        onWordMatched(i)
                    }
                }
            }
        }
    }

    // 🔥 НОВЫЙ МЕТОД - вызывается при сопоставлении нового слова
    fun onWordMatched(wordIndex: Int) {
        if (started && !isPaused) {
            val now = System.currentTimeMillis()
            if (firstWordTimestamp == 0L) {
                firstWordTimestamp = now
            }
            lastWordTimestamp = now
        }
    }

    private fun updateWordTimestamps(matchedCount: Int) {
        val now = System.currentTimeMillis()
        if (firstWordTimestamp == 0L && matchedCount > 0) {
            firstWordTimestamp = now
        }
        if (matchedCount > 0) {
            lastWordTimestamp = now
        }
    }

    private fun computeScore(progress: PhraseAlignmentState, totalTokens: Int): ReadingScore {
        val matchedCount = progress.totalMatchedWords
        val coveragePercent = if (totalTokens > 0) (matchedCount * 100 / totalTokens) else 0

        var wpm = 0

        if (matchedCount >= 2 && firstWordTimestamp > 0 && lastWordTimestamp > firstWordTimestamp) {
            val readingDurationMs = lastWordTimestamp - firstWordTimestamp
            val readingDurationMinutes = readingDurationMs / 60000.0
            wpm = if (readingDurationMinutes > 0) {
                (matchedCount / readingDurationMinutes).toInt()
            } else {
                matchedCount * 60
            }
        } else if (matchedCount == 1 && firstWordTimestamp > 0) {
            wpm = 10
        }

        if (wpm > 0) {
            wpm = wpm.coerceIn(10, 300)
        }

        return ReadingScore(
            coveragePercent = coveragePercent,
            accuracyPercent = coveragePercent,
            fluencyScore = 100,
            completionScore = if (progress.isCompleted) 100 else coveragePercent,
            readingScore = coveragePercent,
            wpm = wpm
        )
    }

    fun onSpeechStarted() {
        if (started && !isPaused && lastSpeechStartTime == 0L) {
            lastSpeechStartTime = System.currentTimeMillis()
        }
    }

    fun onSpeechEnded() {
        if (started && !isPaused && lastSpeechStartTime > 0) {
            totalSpeakingTimeMs += System.currentTimeMillis() - lastSpeechStartTime
            lastSpeechStartTime = 0
        }
    }
}