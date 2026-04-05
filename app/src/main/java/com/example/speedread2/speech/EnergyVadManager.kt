package com.example.speedread2.speech

import kotlin.math.abs

/**
 * Heuristic VAD based on signal energy.
 * NOTE: This class does NOT run Silero ONNX.
 */
class EnergyVadManager(
    private val speechThreshold: Double = 500.0,
    private val silenceMsForEndpoint: Long = 700L
) {
    data class VadState(
        val speechDetected: Boolean,
        val endpoint: Boolean
    )

    private var inSpeech = false
    private var lastSpeechTimestamp = 0L

    fun reset() {
        inSpeech = false
        lastSpeechTimestamp = 0L
    }

    fun acceptPcm(frame: ShortArray, size: Int): VadState {
        val now = System.currentTimeMillis()
        val energy = rms(frame, size)
        val speech = energy >= speechThreshold
        if (speech) {
            inSpeech = true
            lastSpeechTimestamp = now
        }

        val endpoint = inSpeech && !speech && (now - lastSpeechTimestamp) >= silenceMsForEndpoint
        if (endpoint) {
            inSpeech = false
        }
        return VadState(speechDetected = speech, endpoint = endpoint)
    }

    private fun rms(frame: ShortArray, size: Int): Double {
        if (size <= 0) return 0.0
        var sum = 0.0
        for (i in 0 until size) {
            val v = abs(frame[i].toInt())
            sum += (v * v).toDouble()
        }
        return kotlin.math.sqrt(sum / size)
    }
}
