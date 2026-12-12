package io.github.sami_gor.daymark.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import io.github.sami_gor.daymark.tts.KokoroLocalTtsEngine
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Hear Today. Synthesizes speech from the on-device Kokoro model and plays PCM.
 * There is no network speech path and no platform speech fallback.
 */
class KokoroEngine(private val store: VoiceModelStore) {
    private val stopped = AtomicBoolean(false)
    private var track: AudioTrack? = null

    fun speak(text: String, locale: String): Result<Unit> {
        val kokoro = store.kokoroDirectory()
            ?: return Result.failure(IllegalStateException("Voice models are not installed"))
        val model = File(kokoro, "model_quantized.onnx")
        val voice = File(kokoro, "bm_fable.bin")
        if (!model.isFile || !voice.isFile) {
            return Result.failure(IllegalStateException("Voice models are not installed"))
        }
        if (!KokoroLocalTtsEngine.ensureLoaded()) {
            return Result.failure(IllegalStateException("On-device Kokoro library is not available"))
        }
        val initError = KokoroLocalTtsEngine.nativeInit(
            model.absolutePath,
            kokoro.absolutePath,
            "bm_fable",
        )
        if (initError != null) {
            return Result.failure(IllegalStateException(initError))
        }
        val samples = KokoroLocalTtsEngine.nativeSynth(text, locale, "bm_fable")
            ?: return Result.failure(IllegalStateException("On-device synthesis produced no audio"))
        stopped.set(false)
        play(samples)
        return Result.success(Unit)
    }

    fun stop() {
        stopped.set(true)
        track?.let { audio ->
            try {
                audio.pause()
                audio.flush()
                audio.stop()
            } catch (_: IllegalStateException) {
                // Already stopped.
            } finally {
                audio.release()
            }
        }
        track = null
        if (KokoroLocalTtsEngine.libraryLoaded) {
            KokoroLocalTtsEngine.nativeRelease()
        }
    }

    private fun play(samples: FloatArray) {
        stop()
        stopped.set(false)
        val minBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_FLOAT,
        )
        val audio = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(maxOf(minBytes, samples.size * 4))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track = audio
        audio.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
        if (!stopped.get()) audio.play()
    }

    companion object {
        const val SAMPLE_RATE = 24000
    }
}
