package io.github.sami_gor.daymark.voice

import com.getcapacitor.JSObject
import com.getcapacitor.PermissionState
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import com.getcapacitor.annotation.Permission
import com.getcapacitor.annotation.PermissionCallback
import java.util.concurrent.Executors

@CapacitorPlugin(
    name = "DaymarkVoice",
    permissions = [
        Permission(
            strings = [android.Manifest.permission.RECORD_AUDIO],
            alias = "microphone",
        ),
    ],
)
class DaymarkVoicePlugin : Plugin() {
    private val worker = Executors.newSingleThreadExecutor()
    private val store by lazy { VoiceModelStore(context) }
    private val kokoro by lazy { KokoroEngine(store) }
    private val parakeet by lazy { ParakeetEngine(store) }

    @PluginMethod
    fun getModelStatus(call: PluginCall) {
        store.queryStatus { status ->
            val payload = JSObject()
            payload.put("status", status)
            payload.put("ready", store.modelsReady())
            store.assetsPath()?.let { payload.put("assetsPath", it) }
            call.resolve(payload)
        }
    }

    @PluginMethod
    fun downloadModels(call: PluginCall) {
        store.download(
            activity,
            onProgress = { status, progress ->
                val event = JSObject()
                event.put("status", status)
                event.put("progress", progress)
                notifyListeners("modelProgress", event)
            },
            onDone = { status ->
                if (status == VoiceModelStore.STATUS_INSTALLED) {
                    val payload = JSObject()
                    payload.put("status", status)
                    payload.put("ready", store.modelsReady())
                    call.resolve(payload)
                } else {
                    call.reject("Voice model download did not finish")
                }
            },
        )
    }

    @PluginMethod
    fun speak(call: PluginCall) {
        if (!store.modelsReady()) {
            call.reject("Voice models are not installed")
            return
        }
        val text = call.getString("text")
        if (text.isNullOrBlank()) {
            call.reject("Nothing to speak")
            return
        }
        val locale = call.getString("locale") ?: "en"
        worker.execute {
            val result = kokoro.speak(text, locale)
            activity.runOnUiThread {
                result.fold(
                    onSuccess = { call.resolve() },
                    onFailure = { error -> call.reject(error.message) },
                )
            }
        }
    }

    @PluginMethod
    fun stopSpeaking(call: PluginCall) {
        kokoro.stop()
        call.resolve()
    }

    @PluginMethod
    fun listenOnce(call: PluginCall) {
        if (!store.modelsReady()) {
            call.reject("Voice models are not installed")
            return
        }
        if (getPermissionState("microphone") == PermissionState.GRANTED) {
            startListening(call)
        } else {
            requestPermissionForAlias("microphone", call, "microphoneResult")
        }
    }

    @PermissionCallback
    private fun microphoneResult(call: PluginCall) {
        if (getPermissionState("microphone") == PermissionState.GRANTED) {
            startListening(call)
        } else {
            call.reject("Microphone permission was denied")
        }
    }

    @PluginMethod
    fun cancelListening(call: PluginCall) {
        parakeet.cancel()
        call.resolve()
    }

    private fun startListening(call: PluginCall) {
        worker.execute {
            val result = parakeet.listenOnce()
            activity.runOnUiThread {
                result.fold(
                    onSuccess = { transcript ->
                        val payload = JSObject()
                        payload.put("transcript", transcript)
                        call.resolve(payload)
                    },
                    onFailure = { error -> call.reject(error.message) },
                )
            }
        }
    }
}
