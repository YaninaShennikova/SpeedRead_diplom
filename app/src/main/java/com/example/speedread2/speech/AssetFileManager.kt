package com.example.speedread2.speech

import android.content.Context
import java.io.File

class AssetFileManager(private val context: Context) {

    data class SherpaPaths(
        val asrDir: File,
        val encoder: File,
        val decoder: File,
        val joiner: File,
        val tokens: File,
        val vadModel: File
    )

    @Synchronized
    fun prepareSherpaAssets(
        asrAssetDir: String = "sherpa/asr",
        vadAssetPath: String = "sherpa/vad/silero_vad.onnx"
    ): SherpaPaths {
        val asrOutDir = File(context.filesDir, asrAssetDir)
        val vadOutFile = File(context.filesDir, vadAssetPath)

        copyAssetTreeIfMissing(asrAssetDir, asrOutDir)
        copyAssetTreeIfMissing(vadAssetPath, vadOutFile)

        val paths = SherpaPaths(
            asrDir = asrOutDir,
            encoder = File(asrOutDir, "encoder.int8.onnx"),
            decoder = File(asrOutDir, "decoder.onnx"),
            joiner = File(asrOutDir, "joiner.int8.onnx"),
            tokens = File(asrOutDir, "tokens.txt"),
            vadModel = vadOutFile
        )
        validate(paths)
        return paths
    }

    private fun validate(paths: SherpaPaths) {
        val required = listOf(paths.encoder, paths.decoder, paths.joiner, paths.tokens, paths.vadModel)
        val missing = required.filterNot { it.exists() && it.length() > 0L }
        if (missing.isNotEmpty()) {
            throw IllegalStateException(
                "Sherpa assets are missing: ${missing.joinToString { it.absolutePath }}"
            )
        }
    }

    private fun copyAssetTreeIfMissing(assetPath: String, out: File) {
        if (out.exists() && (out.isDirectory && out.list()?.isNotEmpty() == true || out.isFile && out.length() > 0L)) {
            return
        }

        val entries = context.assets.list(assetPath).orEmpty()
        if (entries.isEmpty()) {
            out.parentFile?.mkdirs()
            context.assets.open(assetPath).use { input ->
                out.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            return
        }

        if (!out.exists()) out.mkdirs()
        entries.forEach { child ->
            copyAssetTreeIfMissing("$assetPath/$child", File(out, child))
        }
    }
}
