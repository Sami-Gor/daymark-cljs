package io.github.sami_gor.daymark.voice

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.AssetManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import com.getcapacitor.JSObject
import com.getcapacitor.PermissionState
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import com.getcapacitor.annotation.Permission
import com.getcapacitor.annotation.PermissionCallback
import com.google.android.play.core.assetpacks.AssetPackManager
import com.google.android.play.core.assetpacks.AssetPackManagerFactory
import com.google.android.play.core.assetpacks.AssetPackState
import com.google.android.play.core.assetpacks.AssetPackStateUpdateListener
import com.google.android.play.core.assetpacks.model.AssetPackStatus
import io.github.sami_gor.daymark.tts.KokoroLocalTtsEngine
import io.github.sami_gor.daymark.widget.DaymarkWidgetProvider
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/**
 * The Android shell's only plugin: on-device speech, the on-demand voice pack
 * and the home-screen widget snapshot.
 *
 * Decisions live in ClojureScript (`daymark.voice.modelpack` maps Play's raw
 * status code, `daymark.voice.widget` fixes the snapshot fields). This class
 * is the pass-through to framework APIs a WebView cannot reach: AudioTrack,
 * AudioRecord, Play Asset Delivery, SharedPreferences, and the JNI bridges to
 * libkokoro_jni.so and sherpa-onnx.
 */
@CapacitorPlugin(
    name = "DaymarkVoice",
    permissions = [
        Permission(strings = [Manifest.permission.RECORD_AUDIO], alias = "microphone"),
    ],
)
class DaymarkVoicePlugin : Plugin() {
    private val worker = Executors.newSingleThreadExecutor()
    private val packs: AssetPackManager by lazy { AssetPackManagerFactory.getInstance(context) }
    private val speechFormat = AudioFormat.Builder()
        .setSampleRate(SPEAK_RATE)
        .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
        .build()
    private val speechAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private var packListener: AssetPackStateUpdateListener? = null
    private var track: AudioTrack? = null
    private var recorder: AudioRecord? = null
    @Volatile private var stopped = false
    @Volatile private var cancelled = false

    // Play Asset Delivery -------------------------------------------------

    @PluginMethod
    fun packState(call: PluginCall) {
        if (packs.getPackLocation(PACK) != null) {
            call.resolve(stateJson(AssetPackStatus.COMPLETED))
            return
        }
        packs.getPackStates(listOf(PACK))
            .addOnSuccessListener { states ->
                val state = states.packStates()[PACK]
                call.resolve(
                    state?.let { stateJson(it.status(), it.bytesDownloaded(), it.totalBytesToDownload()) }
                        ?: stateJson(null),
                )
            }
            .addOnFailureListener { call.reject("Play Asset Delivery status is unavailable") }
    }

    @PluginMethod
    fun fetchPack(call: PluginCall) {
        if (packs.getPackLocation(PACK) != null) {
            call.resolve(stateJson(AssetPackStatus.COMPLETED))
            return
        }
        val listener = object : AssetPackStateUpdateListener {
            override fun onStateUpdate(state: AssetPackState) {
                if (state.name() != PACK) return
                if (state.status() == AssetPackStatus.REQUIRES_USER_CONFIRMATION) {
                    activity?.let { packs.showConfirmationDialog(it) }
                }
                val payload = stateJson(state.status(), state.bytesDownloaded(), state.totalBytesToDownload())
                notifyListeners("packProgress", payload)
                if (state.status() in TERMINAL) {
                    packListener = null
                    packs.unregisterListener(this)
                    if (state.status() == AssetPackStatus.COMPLETED) {
                        call.resolve(payload)
                    } else {
                        call.reject("Voice model download did not finish")
                    }
                }
            }
        }
        packListener?.let(packs::unregisterListener)
        packListener = listener
        packs.registerListener(listener)
        packs.fetch(listOf(PACK)).addOnFailureListener {
            packListener = null
            packs.unregisterListener(listener)
            call.reject("Voice model download did not start")
        }
    }

    private fun stateJson(status: Int?, bytes: Long = 0L, total: Long = 0L): JSObject =
        JSObject().apply {
            put("status", status ?: AssetPackStatus.NOT_INSTALLED)
            put("bytes", bytes)
            put("total", total)
            put("path", packs.getPackLocation(PACK)?.assetsPath() ?: JSONObject.NULL)
        }

    // Hear Today ----------------------------------------------------------

    @PluginMethod
    fun speak(call: PluginCall) {
        val text = call.getString("text")
        if (text.isNullOrBlank()) {
            call.reject("Nothing to speak")
            return
        }
        val locale = call.getString("locale") ?: "en"
        onWorker(call) {
            synthesize(text, locale)
            JSObject()
        }
    }

    @PluginMethod
    fun stopSpeaking(call: PluginCall) {
        stopAudio()
        call.resolve()
    }

    /** Kokoro, 24 kHz mono PCM, played from memory. No network and no TTS engine. */
    private fun synthesize(text: String, locale: String) {
        val dir = kokoroDir() ?: notInstalled()
        val model = File(dir, "model_quantized.onnx")
        if (!model.isFile || !File(dir, VOICE).isFile) notInstalled()
        check(KokoroLocalTtsEngine.ensureLoaded()) { "On-device Kokoro library is not available" }
        KokoroLocalTtsEngine.nativeInit(model.absolutePath, dir.absolutePath, VOICE)?.let { error(it) }
        val pcm = KokoroLocalTtsEngine.nativeSynth(text, locale, VOICE)
            ?: error("On-device synthesis produced no audio")
        play(pcm)
    }

    private fun play(pcm: FloatArray) {
        stopAudio()
        val audio = AudioTrack.Builder()
            .setAudioAttributes(speechAttributes)
            .setAudioFormat(speechFormat)
            .setBufferSizeInBytes(
                maxOf(
                    AudioTrack.getMinBufferSize(SPEAK_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT),
                    pcm.size * 4,
                ),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track = audio
        try {
            audio.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
            if (!stopped) audio.play()
        } catch (_: IllegalStateException) {
            // Stopped from the UI while the buffer was being written.
        }
    }

    private fun stopAudio() {
        stopped = true
        track?.let { audio ->
            runCatching {
                audio.pause()
                audio.flush()
                audio.stop()
            }
            audio.release()
        }
        track = null
        if (KokoroLocalTtsEngine.libraryLoaded) KokoroLocalTtsEngine.nativeRelease()
        stopped = false
    }

    // Ask Daymark ---------------------------------------------------------

    @PluginMethod
    fun listenOnce(call: PluginCall) {
        when {
            parakeetFiles() == null -> call.reject("Voice models are not installed")
            getPermissionState("microphone") == PermissionState.GRANTED -> record(call)
            else -> requestPermissionForAlias("microphone", call, "microphoneResult")
        }
    }

    @PermissionCallback
    private fun microphoneResult(call: PluginCall) {
        if (getPermissionState("microphone") == PermissionState.GRANTED) {
            record(call)
        } else {
            call.reject("Microphone permission was denied")
        }
    }

    @PluginMethod
    fun cancelListening(call: PluginCall) {
        cancelled = true
        recorder?.let { runCatching { it.stop() } }
        call.resolve()
    }

    private fun record(call: PluginCall) =
        onWorker(call) { JSObject().put("transcript", capture()) }

    /** One short 16 kHz mono take, held in memory and zeroed afterwards. */
    private fun capture(): String {
        val dir = parakeetFiles() ?: notInstalled()
        val min = AudioRecord.getMinBufferSize(RECORD_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (min <= 0) error("Microphone buffer is unavailable")
        val input = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            RECORD_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            min * 2,
        )
        if (input.state != AudioRecord.STATE_INITIALIZED) {
            input.release()
            error("Microphone is unavailable")
        }
        cancelled = false
        recorder = input
        val take = ShortArray(RECORD_RATE * MAX_SECONDS)
        var filled = 0
        try {
            input.startRecording()
            val chunk = ShortArray(min)
            while (!cancelled && filled < take.size) {
                val read = input.read(chunk, 0, chunk.size)
                if (read <= 0) break
                val copy = minOf(read, take.size - filled)
                chunk.copyInto(take, filled, 0, copy)
                filled += copy
            }
            if (cancelled || filled == 0) error("Listening was cancelled")
            return transcribe(dir, take.copyOf(filled))
        } finally {
            runCatching { input.stop() }
            input.release()
            take.fill(0)
            recorder = null
        }
    }

    /** Calls the packaged sherpa-onnx transducer; the runtime is optional at build time. */
    private fun transcribe(dir: File, pcm: ShortArray): String {
        val text = try {
            recognize(dir, pcm)
        } catch (failure: Exception) {
            throw IllegalStateException("On-device transcription is unavailable", failure)
        } catch (failure: LinkageError) {
            throw IllegalStateException("On-device transcription is unavailable", failure)
        } finally {
            pcm.fill(0)
        }
        if (text.isNullOrBlank()) error("On-device transcription returned no words")
        return text.trim()
    }

    private fun recognize(dir: File, pcm: ShortArray): String? {
        val recognizerClass = Class.forName("com.k2fsa.sherpa.onnx.OfflineRecognizer")
        val transducer = sherpaConfig("OfflineTransducerModelConfig")
        setPath(transducer, "setEncoder", dir, "encoder.int8.onnx")
        setPath(transducer, "setDecoder", dir, "decoder.int8.onnx")
        setPath(transducer, "setJoiner", dir, "joiner.int8.onnx")
        val model = sherpaConfig("OfflineModelConfig")
        model.javaClass.getMethod("setTransducer", transducer.javaClass).invoke(model, transducer)
        setPath(model, "setTokens", dir, "tokens.txt")
        val config = sherpaConfig("OfflineRecognizerConfig")
        config.javaClass.getMethod("setModelConfig", model.javaClass).invoke(config, model)
        // sherpa-onnx 1.13.8 only exposes OfflineRecognizer(AssetManager?, config).
        val ctor = runCatching { recognizerClass.getConstructor(AssetManager::class.java, config.javaClass) }
            .getOrElse { recognizerClass.getConstructor(config.javaClass) }
        val recognizer = if (ctor.parameterCount == 2) ctor.newInstance(null, config) else ctor.newInstance(config)
        try {
            val stream = recognizerClass.getMethod("createStream").invoke(recognizer)
            val wave = FloatArray(pcm.size) { pcm[it] / 32768.0f }
            stream.javaClass
                .getMethod("acceptWaveform", FloatArray::class.java, Int::class.javaPrimitiveType)
                .invoke(stream, wave, RECORD_RATE)
            recognizerClass.getMethod("decode", stream.javaClass).invoke(recognizer, stream)
            val result = recognizerClass.getMethod("getResult", stream.javaClass).invoke(recognizer, stream)
            return result.javaClass.getMethod("getText").invoke(result) as? String
        } finally {
            runCatching { recognizerClass.getMethod("release").invoke(recognizer) }
        }
    }

    private fun sherpaConfig(name: String): Any =
        Class.forName("com.k2fsa.sherpa.onnx.$name").getDeclaredConstructor().newInstance()

    private fun setPath(target: Any, setter: String, dir: File, name: String) {
        target.javaClass.getMethod(setter, String::class.java).invoke(target, File(dir, name).absolutePath)
    }

    // Home-screen widget --------------------------------------------------

    @PluginMethod
    fun updateSnapshot(call: PluginCall) {
        val data = call.data
        if (data.keys().asSequence().any { it in FORBIDDEN }) {
            call.reject("Widget snapshots cannot include coordinates")
            return
        }
        context.getSharedPreferences(DaymarkWidgetProvider.PREFS, Context.MODE_PRIVATE)
            .edit()
            .apply { data.keys().forEach { putString(it, data.optString(it, "")) } }
            .apply()
        val ids = AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, DaymarkWidgetProvider::class.java))
        context.sendBroadcast(
            Intent(context, DaymarkWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            },
        )
        call.resolve()
    }

    // Helpers -------------------------------------------------------------

    /** Runs a blocking native call off the bridge thread and answers on the UI thread. */
    private fun onWorker(call: PluginCall, block: () -> JSObject) {
        worker.execute {
            val outcome = runCatching(block)
            activity.runOnUiThread { outcome.fold({ call.resolve(it) }, { call.reject(it.message) }) }
        }
    }

    private fun packAssets(): File? = packs.getPackLocation(PACK)?.assetsPath()?.let(::File)

    private fun kokoroDir(): File? = packAssets()?.resolve("kokoro")

    private fun parakeetFiles(): File? =
        packAssets()?.resolve("parakeet")?.takeIf { dir -> PARAKEET_FILES.all { File(dir, it).isFile } }

    private fun notInstalled(): Nothing = throw IllegalStateException("Voice models are not installed")

    companion object {
        private const val PACK = "voice_models"
        private const val VOICE = "bm_fable"
        private const val SPEAK_RATE = 24000
        private const val RECORD_RATE = 16000
        private const val MAX_SECONDS = 8
        private val TERMINAL = setOf(
            AssetPackStatus.COMPLETED,
            AssetPackStatus.FAILED,
            AssetPackStatus.CANCELED,
            AssetPackStatus.WAITING_FOR_WIFI,
        )
        private val PARAKEET_FILES =
            listOf("encoder.int8.onnx", "decoder.int8.onnx", "joiner.int8.onnx", "tokens.txt")
        private val FORBIDDEN = setOf("lat", "lon", "latitude", "longitude")
    }
}
