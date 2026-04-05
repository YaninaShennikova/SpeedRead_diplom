package com.example.speedread2.speech

import android.content.Context

class AssetFileManager(private val context: Context) {

    fun validateAsrAssets(asrAssetDir: String = "sherpa/asr") {
        val names = context.assets.list(asrAssetDir)?.toSet().orEmpty()
        val required = setOf("encoder.int8.onnx", "decoder.onnx", "joiner.int8.onnx", "tokens.txt")
        val missing = required.filterNot { it in names }
        if (missing.isNotEmpty()) {
            throw IllegalStateException(
                "Sherpa ASR assets are missing in $asrAssetDir: ${missing.joinToString()}"
            )
        }
    }
}
