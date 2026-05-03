package com.example.speedread2.speech

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class VoskSpeechEngine : SpeechEngine {

    private var appContext: Context? = null
    private var callback: SpeechEngine.Callback? = null
    private var config: SpeechEngine.Config = SpeechEngine.Config()

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var recognitionJob: Job? = null

    @Volatile
    private var listening = false

    @Volatile
    private var isModelReady = false

    private var model: Model? = null
    private var recognizer: Recognizer? = null
    private var audioRecord: AudioRecord? = null

    private val MARKER_FILE = ".unpack_complete"

    override fun initialize(context: Context, callback: SpeechEngine.Callback, config: SpeechEngine.Config) {
        this.appContext = context.applicationContext
        this.callback = callback
        this.config = config
        this.isModelReady = false

        engineScope.launch(Dispatchers.IO) {
            try {
                Log.d("VoskSpeechEngine", "--- Vosk Initialization Started ---")

                val targetDir = File(context.filesDir, "vosk_models/${config.modelAssetPath.replace("/", "_")}")
                val modelDir = if (isModelValid(targetDir)) {
                    targetDir
                } else {
                    unpackModel(context, config.modelAssetPath, targetDir)
                }

                val actualModelDir = findModelRoot(modelDir)
                    ?: throw IOException("Model root NOT FOUND in ${modelDir.absolutePath}")

                val loadedModel = Model(actualModelDir.absolutePath)

                withContext(Dispatchers.Main) {
                    model = loadedModel
                    recognizer = Recognizer(loadedModel, config.sampleRateHz.toFloat())
                    isModelReady = true
                    Log.d("VoskSpeechEngine", "SUCCESS: Vosk Model loaded and ready!")
                    callback.onReady()
                }
            } catch (t: Throwable) {
                isModelReady = false
                Log.e("VoskSpeechEngine", "CRITICAL: Vosk init failed", t)
                withContext(Dispatchers.Main) {
                    callback.onError("Vosk init failed: ${t.message}")
                }
            }
        }
    }

    private fun isModelValid(dir: File): Boolean {
        if (!File(dir, MARKER_FILE).exists()) return false
        return findModelRoot(dir) != null
    }

    private fun findModelRoot(dir: File): File? {
        if (!dir.exists() || !dir.isDirectory) return null
        val hasAm = File(dir, "am").exists()
        val hasConf = File(dir, "conf").exists()
        val hasGraph = File(dir, "graph").exists()
        if (hasAm && hasConf && hasGraph) return dir
        return dir.listFiles()?.filter { it.isDirectory }?.firstNotNullOfOrNull { findModelRoot(it) }
    }

    private fun unpackModel(context: Context, assetPath: String, targetDir: File): File {
        Log.d("VoskSpeechEngine", "Unpacking assets/$assetPath...")
        targetDir.deleteRecursively()
        targetDir.mkdirs()
        copyAssetsRecursive(context, assetPath, targetDir)
        File(targetDir, MARKER_FILE).createNewFile()
        return targetDir
    }

    private fun copyAssetsRecursive(context: Context, assetPath: String, targetDir: File) {
        val assets = context.assets
        val items = assets.list(assetPath) ?: return
        for (item in items) {
            val fullAssetPath = if (assetPath.isEmpty()) item else "$assetPath/$item"
            val targetFile = File(targetDir, item)
            val subItems = assets.list(fullAssetPath)
            if (!subItems.isNullOrEmpty()) {
                targetFile.mkdirs()
                copyAssetsRecursive(context, fullAssetPath, targetFile)
            } else {
                try {
                    assets.open(fullAssetPath).use { input ->
                        targetFile.parentFile?.mkdirs()
                        FileOutputStream(targetFile).use { output -> input.copyTo(output) }
                    }
                } catch (e: IOException) { targetFile.mkdirs() }
            }
        }
    }

    override fun updateGrammar(grammar: String) {}

    @SuppressLint("MissingPermission")
    override fun startListening() {
        val cb = callback ?: return

        if (!isModelReady) {
            cb.onError("Model is not loaded yet")
            return
        }

        if (listening) return

        releaseAudioRecord()

        val minBufferSize = AudioRecord.getMinBufferSize(
            config.sampleRateHz,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3200)

        try {
            val ar = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                config.sampleRateHz,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBufferSize * 4
            )
            audioRecord = ar

            if (ar.state != AudioRecord.STATE_INITIALIZED) {
                throw RuntimeException("AudioRecord initialization failed")
            }

            ar.startRecording()
            listening = true
            Log.d("VoskSpeechEngine", "AudioRecord started")

            recognitionJob = engineScope.launch(Dispatchers.IO) {
                val buffer = ByteArray(minBufferSize * 4)
                recognizer?.reset()

                while (listening) {
                    val read = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                    if (read <= 0) continue

                    try {
                        val rec = recognizer ?: continue
                        val isFinal = rec.acceptWaveForm(buffer, read)

                        if (isFinal) {
                            val result = rec.result
                            val jsonObj = JSONObject(result)
                            val text = jsonObj.optString("text", "")
                            if (text.isNotBlank()) {
                                withContext(Dispatchers.Main) {
                                    cb.onFinalText(text)
                                }
                            }
                        } else {
                            val partial = rec.partialResult
                            val jsonObj = JSONObject(partial)
                            val text = jsonObj.optString("partial", "")
                            if (text.isNotBlank()) {
                                withContext(Dispatchers.Main) {
                                    cb.onPartialText(text)
                                }
                            }
                        }
                    } catch (t: Throwable) {
                        Log.e("VoskSpeechEngine", "Error: ${t.message}")
                    }
                }

                try {
                    val finalResult = recognizer?.finalResult
                    if (!finalResult.isNullOrEmpty()) {
                        val jsonObj = JSONObject(finalResult)
                        val text = jsonObj.optString("text", "")
                        if (text.isNotBlank()) {
                            withContext(Dispatchers.Main) {
                                cb.onFinalText(text)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("VoskSpeechEngine", "Error getting final result: ${e.message}")
                }
            }
        } catch (t: Throwable) {
            listening = false
            Log.e("VoskSpeechEngine", "Start failed", t)
            cb.onError("Start failed: ${t.message}")
            releaseAudioRecord()
        }
    }

    private fun releaseAudioRecord() {
        try {
            audioRecord?.apply {
                if (recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    stop()
                }
                release()
            }
        } catch (e: Exception) {
            Log.w("VoskSpeechEngine", "Error releasing AudioRecord: ${e.message}")
        } finally {
            audioRecord = null
        }
    }

    override fun stopListening() {
        listening = false
        recognitionJob?.cancel()
        releaseAudioRecord()
        Log.d("VoskSpeechEngine", "Listening stopped")
    }

    override fun release() {
        stopListening()
        engineScope.cancel()
        recognizer?.close()
        model?.close()
        recognizer = null
        model = null
        isModelReady = false
        Log.d("VoskSpeechEngine", "Engine released")
    }
}