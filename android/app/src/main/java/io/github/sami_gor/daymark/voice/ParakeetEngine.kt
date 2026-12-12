package io.github.sami_gor.daymark.voice

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Ask Daymark. Records a short 16 kHz mono buffer, transcribes it on device,
 * then zeroes the buffer. Audio and transcripts are never written to disk.
 */
class ParakeetEngine(private val store: VoiceModelStore) {
    private val cancelled = AtomicBoolean(false)
    private var recorder: AudioRecord? = null

    fun listenOnce(): Result<String> {
        val modelDir = store.parakeetDirectory()
            ?: return Result.failure(IllegalStateException("Voice models are not installed"))
        if (!modelFilesPresent(modelDir)) {
            return Result.failure(IllegalStateException("Voice models are not installed"))
        }
        cancelled.set(false)
        val min = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING)
        if (min <= 0) {
            return Result.failure(IllegalStateException("Microphone buffer is unavailable"))
        }
        val audio = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            CHANNEL,
            ENCODING,
            min * 2,
        )
        if (audio.state != AudioRecord.STATE_INITIALIZED) {
            audio.release()
            return Result.failure(IllegalStateException("Microphone is unavailable"))
        }
        recorder = audio
        val captured = ShortArray(SAMPLE_RATE * MAX_SECONDS)
        var filled = 0
        try {
            audio.startRecording()
            val chunk = ShortArray(min)
            while (!cancelled.get() && filled < captured.size) {
                val read = audio.read(chunk, 0, chunk.size)
                if (read <= 0) break
                val copy = minOf(read, captured.size - filled)
                chunk.copyInto(captured, filled, 0, copy)
                filled += copy
            }
            if (cancelled.get() || filled == 0) {
                return Result.failure(IllegalStateException("Listening was cancelled"))
            }
            val samples = captured.copyOf(filled)
            return transcribe(modelDir, samples)
        } finally {
            stopRecorder(audio)
            captured.fill(0)
            recorder = null
        }
    }

    fun cancel() {
        cancelled.set(true)
        recorder?.let { stopRecorder(it) }
        recorder = null
    }

    private fun transcribe(modelDir: File, samples: ShortArray): Result<String> {
        return try {
            val text = SherpaOnnxBridge.transcribe(modelDir, samples, SAMPLE_RATE)
            if (text.isNullOrBlank()) {
                Result.failure(IllegalStateException("On-device transcription returned no words"))
            } else {
                Result.success(text.trim())
            }
        } catch (error: ClassNotFoundException) {
            Result.failure(IllegalStateException("On-device Parakeet library is not available"))
        } catch (error: UnsatisfiedLinkError) {
            Result.failure(IllegalStateException("On-device Parakeet library is not available"))
        } finally {
            samples.fill(0)
        }
    }

    private fun stopRecorder(audio: AudioRecord) {
        try {
            if (audio.recordingState == AudioRecord.RECORDSTATE_RECORDING) audio.stop()
        } catch (_: IllegalStateException) {
            // Already stopped.
        } finally {
            audio.release()
        }
    }

    private fun modelFilesPresent(dir: File): Boolean =
        listOf("encoder.int8.onnx", "decoder.int8.onnx", "joiner.int8.onnx", "tokens.txt")
            .all { File(dir, it).isFile }

    companion object {
        const val SAMPLE_RATE = 16000
        private const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        private const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
        private const val MAX_SECONDS = 8
    }
}
