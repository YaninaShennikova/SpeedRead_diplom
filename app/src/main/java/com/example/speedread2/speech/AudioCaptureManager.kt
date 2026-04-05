package com.example.speedread2.speech

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.util.concurrent.atomic.AtomicBoolean

class AudioCaptureManager(
    private val sampleRate: Int = 16_000,
    private val frameSize: Int = 1600
) {
    private var audioRecord: AudioRecord? = null
    private var readThread: Thread? = null
    private val running = AtomicBoolean(false)

    fun start(onFrame: (ShortArray, Int) -> Unit) {
        if (running.get()) return

        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) throw IllegalStateException("AudioRecord minBufferSize: $minBuffer")

        val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuffer * 2, frameSize * 4)
        )
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            throw IllegalStateException("AudioRecord init failed")
        }

        audioRecord = record
        running.set(true)
        record.startRecording()

        readThread = Thread {
            val buffer = ShortArray(frameSize)
            while (running.get()) {
                val read = record.read(buffer, 0, buffer.size)
                if (read > 0) {
                    onFrame(buffer, read)
                }
            }
        }.apply {
            name = "AudioCaptureManager"
            start()
        }
    }

    fun stop() {
        running.set(false)
        try {
            readThread?.join(300)
        } catch (_: InterruptedException) {
        }
        readThread = null

        try {
            audioRecord?.stop()
        } catch (_: Throwable) {
        }
        try {
            audioRecord?.release()
        } catch (_: Throwable) {
        }
        audioRecord = null
    }
}
