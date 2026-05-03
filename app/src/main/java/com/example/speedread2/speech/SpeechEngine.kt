package com.example.speedread2.speech

import android.content.Context

interface SpeechEngine {
    data class Config @JvmOverloads constructor(
        val languageTag: String = "ru-RU",
        val sampleRateHz: Int = 16_000,
        val modelAssetPath: String = "vosk-model-small-ru-0.22",
        val grammar: String? = null,
        val useGrammar: Boolean = false
    )

    interface Callback {
        fun onReady()
        fun onPartialText(text: String)
        fun onFinalText(text: String)
        fun onError(error: String)
    }

    fun initialize(context: Context, callback: Callback, config: Config = Config())
    fun updateGrammar(grammar: String)
    fun startListening()
    fun stopListening()
    fun release()
}