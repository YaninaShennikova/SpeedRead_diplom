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
    private var startTime: Long = 0
    private var lastProcessedText = ""
    private var isPaused = false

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
            startTime = System.currentTimeMillis()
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
        }
    }

    private fun processRecognizedText(text: String) {
        if (!started || isPaused) return

        scope.launch(Dispatchers.Default) {
            val currentAligner = aligner ?: return@launch
            val progress = currentAligner.onRecognizedChunk(text)
            val totalTokens = _state.value.tokens.size
            val score = computeScore(progress, totalTokens)

            withContext(Dispatchers.Main) {
                _state.update {
                    it.copy(
                        progress = progress,
                        score = score,
                        currentWordIndex = progress.lastMatchedGlobalIndex + 1,
                        speechDetected = true,
                        isListening = true
                    )
                }
            }
        }
    }

    private fun computeScore(progress: PhraseAlignmentState, totalTokens: Int): ReadingScore {
        val matchedCount = progress.totalMatchedWords
        val coveragePercent = if (totalTokens > 0) (matchedCount * 100 / totalTokens) else 0

        val elapsedTime = System.currentTimeMillis() - startTime
        val minutes = (elapsedTime / 60000.0).coerceAtLeast(0.1)
        val wpm = if (matchedCount >= 5) (matchedCount / minutes).toInt() else 0

        return ReadingScore(
            coveragePercent = coveragePercent,
            accuracyPercent = coveragePercent,
            fluencyScore = 100,
            completionScore = if (progress.isCompleted) 100 else coveragePercent,
            readingScore = coveragePercent,
            wpm = wpm
        )
    }
}