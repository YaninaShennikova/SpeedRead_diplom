package com.example.speedread2.speech

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Production speech pipeline:
 * AudioCaptureManager -> VadManager -> SherpaRecognizerManager
 */
class SherpaSpeechEngine : SpeechEngine {

    private var appContext: Context? = null
    private var callback: SpeechEngine.Callback? = null
    private var config: SpeechEngine.Config = SpeechEngine.Config()

    private var assetFileManager: AssetFileManager? = null
    private var audioCaptureManager: AudioCaptureManager? = null
    private var vadManager: VadManager? = null
    private var recognizerManager: SherpaRecognizerManager? = null

    private val listening = AtomicBoolean(false)

    fun isReady(): Boolean = recognizerManager?.isReady() == true

    override fun initialize(context: Context, callback: SpeechEngine.Callback, config: SpeechEngine.Config) {
        this.appContext = context.applicationContext
        this.callback = callback
        this.config = config

        try {
            val assets = AssetFileManager(context.applicationContext)
            val paths = assets.prepareSherpaAssets(config.modelAssetPath, "sherpa/vad/silero_vad.onnx")

            val recognizer = SherpaRecognizerManager(config.sampleRateHz)
            recognizer.initialize(context.applicationContext, config.modelAssetPath)

            assetFileManager = assets
            audioCaptureManager = AudioCaptureManager(sampleRate = config.sampleRateHz)
            vadManager = VadManager(sampleRate = config.sampleRateHz)
            recognizerManager = recognizer

            if (!paths.vadModel.exists()) {
                throw IllegalStateException("VAD model is missing: ${paths.vadModel.absolutePath}")
            }
        } catch (t: Throwable) {
            callback.onError("Sherpa init failed: ${t.message.orEmpty()}")
        }
    }

    override fun startListening() {
        val context = appContext
        val cb = callback
        val recognizer = recognizerManager
        val vad = vadManager
        val audio = audioCaptureManager
        if (context == null || cb == null) {
            callback?.onError("SherpaSpeechEngine is not initialized")
            return
        }
        if (recognizer == null || vad == null || audio == null) {
            cb.onError("Sherpa recognizer is not ready")
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            cb.onError("RECORD_AUDIO permission is missing")
            return
        }
        if (listening.get()) return

        try {
            vad.reset()
            listening.set(true)
            audio.start { frame, size ->
                if (!listening.get()) return@start
                val vadState = vad.acceptPcm(frame, size)
                if (vadState.speechDetected) {
                    val partial = recognizer.acceptPcm(frame, size)
                    if (partial.isNotEmpty()) {
                        cb.onPartialText(partial)
                    }
                }
                if (vadState.endpoint) {
                    val finalText = recognizer.finalizeIfEndpoint()
                    if (finalText.isNotEmpty()) {
                        cb.onFinalText(finalText)
                    }
                }
            }
        } catch (t: Throwable) {
            listening.set(false)
            cb.onError("Sherpa start failed: ${t.message.orEmpty()}")
        }
    }

    override fun stopListening() {
        val recognizer = recognizerManager
        val audio = audioCaptureManager
        val cb = callback
        val wasListening = listening.getAndSet(false)
        if (!wasListening) return
        audio?.stop()
        if (recognizer == null || cb == null) {
            return
        }

        try {
            val finalText = recognizer.finalizeIfEndpoint()
            if (finalText.isNotEmpty()) {
                cb.onFinalText(finalText)
            }
        } catch (t: Throwable) {
            cb.onError("Sherpa stop/decode failed: ${t.message.orEmpty()}")
        }
    }

    override fun release() {
        stopListening()
        try {
            audioCaptureManager?.stop()
        } catch (_: Throwable) {
        }
        try {
            recognizerManager?.release()
        } catch (_: Throwable) {
        }
        recognizerManager = null
        audioCaptureManager = null
        vadManager = null
        assetFileManager = null
        callback = null
        appContext = null
        listening.set(false)
    }
}
