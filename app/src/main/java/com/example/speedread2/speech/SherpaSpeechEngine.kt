package com.example.speedread2.speech

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineParaformerModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import com.k2fsa.sherpa.onnx.OnlineZipformer2CtcModelConfig
import java.util.concurrent.atomic.AtomicReference

/**
 * Streaming Sherpa-ONNX speech engine.
 *
 * Supported model layouts under assets/<modelAssetPath>:
 * 1) Paraformer: encoder.int8.onnx + decoder.int8.onnx + tokens.txt
 * 2) Transducer: encoder.int8.onnx + decoder.int8.onnx + joiner.int8.onnx + tokens.txt
 * 3) Zipformer2-CTC: model.int8.onnx + tokens.txt
 */
class SherpaSpeechEngine : SpeechEngine {

    private var appContext: Context? = null
    private var callback: SpeechEngine.Callback? = null
    private var config: SpeechEngine.Config = SpeechEngine.Config()

    private var recognizer: OnlineRecognizer? = null
    private var stream: com.k2fsa.sherpa.onnx.OnlineStream? = null
    private var audioRecord: AudioRecord? = null
    private var readerThread: Thread? = null
    private val lastPartial = AtomicReference("")

    @Volatile
    private var listening = false

    fun isReady(): Boolean = recognizer != null

    override fun initialize(context: Context, callback: SpeechEngine.Callback, config: SpeechEngine.Config) {
        this.appContext = context.applicationContext
        this.callback = callback
        this.config = config

        try {
            recognizer?.release()
            recognizer = OnlineRecognizer(context.assets, buildRecognizerConfig(context, config))
        } catch (t: Throwable) {
            callback.onError("Sherpa init failed: ${t.message.orEmpty()}")
        }
    }

    @SuppressLint("MissingPermission")
    override fun startListening() {
        val context = appContext
        val cb = callback
        val localRecognizer = recognizer
        if (context == null || cb == null) {
            callback?.onError("SherpaSpeechEngine is not initialized")
            return
        }
        if (localRecognizer == null) {
            cb.onError("Sherpa recognizer is not ready")
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            cb.onError("RECORD_AUDIO permission is missing")
            return
        }
        if (listening) return

        val minBufferSize = AudioRecord.getMinBufferSize(
            config.sampleRateHz,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufferSize <= 0) {
            cb.onError("Invalid AudioRecord minBufferSize: $minBufferSize")
            return
        }

        try {
            val localAudioRecord = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                config.sampleRateHz,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBufferSize * 2
            )
            if (localAudioRecord.state != AudioRecord.STATE_INITIALIZED) {
                cb.onError("AudioRecord init failed")
                localAudioRecord.release()
                return
            }

            val localStream = localRecognizer.createStream("")
            stream = localStream
            lastPartial.set("")

            audioRecord = localAudioRecord
            listening = true
            localAudioRecord.startRecording()

            readerThread = Thread {
                val buffer = ShortArray(minBufferSize / 2)
                while (listening) {
                    val read = localAudioRecord.read(buffer, 0, buffer.size)
                    if (read <= 0) continue

                    val floatSamples = FloatArray(read) { i -> buffer[i] / 32768.0f }
                    localStream.acceptWaveform(floatSamples, config.sampleRateHz)

                    decodeAvailable(localRecognizer, localStream, cb)
                }
            }.apply {
                name = "SherpaStreamReader"
                start()
            }
        } catch (t: Throwable) {
            listening = false
            cb.onError("Sherpa start failed: ${t.message.orEmpty()}")
        }
    }

    override fun stopListening() {
        val localRecognizer = recognizer
        val localStream = stream
        val cb = callback
        val wasListening = listening
        listening = false

        try {
            audioRecord?.stop()
        } catch (_: Throwable) {
        }
        try {
            audioRecord?.release()
        } catch (_: Throwable) {
        }
        audioRecord = null

        try {
            readerThread?.join(500)
        } catch (_: InterruptedException) {
        }
        readerThread = null

        if (!wasListening || localRecognizer == null || localStream == null || cb == null) {
            safeReleaseStream()
            return
        }

        try {
            localStream.inputFinished()
            decodeAvailable(localRecognizer, localStream, cb)
            val finalText = localRecognizer.getResult(localStream).text?.trim().orEmpty()
            if (finalText.isNotEmpty()) {
                cb.onFinalText(finalText)
            }
            localRecognizer.reset(localStream)
        } catch (t: Throwable) {
            cb.onError("Sherpa stop/decode failed: ${t.message.orEmpty()}")
        } finally {
            safeReleaseStream()
        }
    }

    override fun release() {
        stopListening()
        try {
            recognizer?.release()
        } catch (_: Throwable) {
        }
        recognizer = null
        callback = null
        appContext = null
    }

    private fun decodeAvailable(
        recognizer: OnlineRecognizer,
        stream: com.k2fsa.sherpa.onnx.OnlineStream,
        callback: SpeechEngine.Callback
    ) {
        while (recognizer.isReady(stream)) {
            recognizer.decode(stream)
        }
        val partial = recognizer.getResult(stream).text?.trim().orEmpty()
        if (partial.isNotEmpty() && partial != lastPartial.get()) {
            lastPartial.set(partial)
            callback.onPartialText(partial)
        }
    }

    private fun buildRecognizerConfig(context: Context, config: SpeechEngine.Config): OnlineRecognizerConfig {
        val modelDir = config.modelAssetPath.trim('/').ifBlank { "sherpa-ru" }
        val assets = context.assets
        val entries = assets.list(modelDir)?.toSet().orEmpty()

        val modelConfig = OnlineModelConfig().apply {
            tokens = "$modelDir/tokens.txt"
            numThreads = 2
            provider = "cpu"
            debug = false

            when {
                "encoder.int8.onnx" in entries && "decoder.int8.onnx" in entries && "joiner.int8.onnx" in entries -> {
                    transducer = OnlineTransducerModelConfig().apply {
                        encoder = "$modelDir/encoder.int8.onnx"
                        decoder = "$modelDir/decoder.int8.onnx"
                        joiner = "$modelDir/joiner.int8.onnx"
                    }
                }

                "encoder.int8.onnx" in entries && "decoder.int8.onnx" in entries -> {
                    paraformer = OnlineParaformerModelConfig().apply {
                        encoder = "$modelDir/encoder.int8.onnx"
                        decoder = "$modelDir/decoder.int8.onnx"
                    }
                }

                "model.int8.onnx" in entries -> {
                    zipformer2Ctc = OnlineZipformer2CtcModelConfig().apply {
                        model = "$modelDir/model.int8.onnx"
                    }
                }

                else -> {
                    throw IllegalStateException(
                        "No supported Sherpa model found in assets/$modelDir. " +
                            "Expected encoder/decoder(+joiner) or model.int8.onnx"
                    )
                }
            }
        }

        return OnlineRecognizerConfig().apply {
            featConfig = FeatureConfig().apply {
                sampleRate = config.sampleRateHz
                featureDim = 80
                dither = 0.0f
            }
            this.modelConfig = modelConfig
            enableEndpoint = true
            decodingMethod = "greedy_search"
            maxActivePaths = 4
        }
    }

    private fun safeReleaseStream() {
        try {
            stream?.release()
        } catch (_: Throwable) {
        }
        stream = null
        lastPartial.set("")
    }
}
