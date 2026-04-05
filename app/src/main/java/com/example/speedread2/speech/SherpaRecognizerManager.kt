package com.example.speedread2.speech

import android.content.Context
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig

class SherpaRecognizerManager(
    private val sampleRate: Int = 16_000
) {
    private var recognizer: OnlineRecognizer? = null
    private var stream: com.k2fsa.sherpa.onnx.OnlineStream? = null
    private var lastPartial = ""

    fun initialize(context: Context, asrAssetDir: String = "sherpa/asr") {
        release()
        val modelConfig = OnlineModelConfig().apply {
            tokens = "$asrAssetDir/tokens.txt"
            transducer = OnlineTransducerModelConfig().apply {
                encoder = "$asrAssetDir/encoder.int8.onnx"
                decoder = "$asrAssetDir/decoder.onnx"
                joiner = "$asrAssetDir/joiner.int8.onnx"
            }
            numThreads = 2
            provider = "cpu"
            debug = false
        }
        val config = OnlineRecognizerConfig().apply {
            featConfig = FeatureConfig().apply {
                this.sampleRate = this@SherpaRecognizerManager.sampleRate
                featureDim = 80
                dither = 0.0f
            }
            this.modelConfig = modelConfig
            enableEndpoint = true
            decodingMethod = "greedy_search"
            maxActivePaths = 4
        }
        recognizer = OnlineRecognizer(context.assets, config)
        stream = recognizer?.createStream("")
        lastPartial = ""
    }

    fun isReady(): Boolean = recognizer != null && stream != null

    fun acceptPcm(frame: ShortArray, size: Int): String {
        val localRecognizer = recognizer ?: return ""
        val localStream = stream ?: return ""
        if (size <= 0) return ""

        val floatSamples = FloatArray(size) { i -> frame[i] / 32768.0f }
        localStream.acceptWaveform(floatSamples, sampleRate)

        while (localRecognizer.isReady(localStream)) {
            localRecognizer.decode(localStream)
        }

        val partial = localRecognizer.getResult(localStream).text?.trim().orEmpty()
        if (partial.isNotEmpty() && partial != lastPartial) {
            lastPartial = partial
            return partial
        }
        return ""
    }

    fun finalizeIfEndpoint(): String {
        val localRecognizer = recognizer ?: return ""
        val localStream = stream ?: return ""
        localStream.inputFinished()
        while (localRecognizer.isReady(localStream)) {
            localRecognizer.decode(localStream)
        }
        val finalText = localRecognizer.getResult(localStream).text?.trim().orEmpty()
        localRecognizer.reset(localStream)
        lastPartial = ""
        return finalText
    }

    fun release() {
        try {
            stream?.release()
        } catch (_: Throwable) {
        }
        stream = null
        try {
            recognizer?.release()
        } catch (_: Throwable) {
        }
        recognizer = null
        lastPartial = ""
    }
}
