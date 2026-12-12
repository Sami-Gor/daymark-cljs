package io.github.sami_gor.daymark.voice

import android.app.Activity
import android.content.Context
import com.google.android.play.core.assetpacks.AssetPackManager
import com.google.android.play.core.assetpacks.AssetPackManagerFactory
import com.google.android.play.core.assetpacks.AssetPackState
import com.google.android.play.core.assetpacks.AssetPackStateUpdateListener
import com.google.android.play.core.assetpacks.model.AssetPackStatus
import java.io.File

/**
 * On-demand Play Asset Delivery pack for Kokoro and Parakeet.
 * Models stay on the device after the user opts in. Nothing is fetched from a Daymark server.
 */
class VoiceModelStore(context: Context) {
    private val appContext = context.applicationContext
    private val manager: AssetPackManager = AssetPackManagerFactory.getInstance(appContext)

    fun currentStatus(): String {
        if (assetsPath() != null) return STATUS_INSTALLED
        return STATUS_NOT_INSTALLED
    }

    fun queryStatus(onResult: (String) -> Unit) {
        val path = assetsPath()
        if (path != null) {
            onResult(STATUS_INSTALLED)
            return
        }
        manager.getPackStates(listOf(PACK_NAME))
            .addOnSuccessListener { states ->
                onResult(statusName(states.packStates()[PACK_NAME]?.status()))
            }
            .addOnFailureListener { onResult(STATUS_ERROR) }
    }

    fun download(
        activity: Activity?,
        onProgress: (String, Int) -> Unit,
        onDone: (String) -> Unit,
    ) {
        if (assetsPath() != null) {
            onProgress(STATUS_INSTALLED, 100)
            onDone(STATUS_INSTALLED)
            return
        }
        lateinit var listener: AssetPackStateUpdateListener
        listener = AssetPackStateUpdateListener { state ->
            if (state.name() != PACK_NAME) return@AssetPackStateUpdateListener
            if (state.status() == AssetPackStatus.REQUIRES_USER_CONFIRMATION && activity != null) {
                manager.showConfirmationDialog(activity)
            }
            val status = statusName(state.status())
            onProgress(status, progressPercent(state))
            if (status == STATUS_INSTALLED || status == STATUS_ERROR) {
                manager.unregisterListener(listener)
                onDone(status)
            }
        }
        manager.registerListener(listener)
        manager.fetch(listOf(PACK_NAME))
            .addOnFailureListener {
                manager.unregisterListener(listener)
                onDone(STATUS_ERROR)
            }
    }

    fun assetsPath(): String? = manager.getPackLocation(PACK_NAME)?.assetsPath()

    fun kokoroDirectory(): File? = assetsPath()?.let { File(it, "kokoro") }

    fun parakeetDirectory(): File? = assetsPath()?.let { File(it, "parakeet") }

    fun modelsReady(): Boolean {
        val kokoro = kokoroDirectory() ?: return false
        val parakeet = parakeetDirectory() ?: return false
        return File(kokoro, "model_quantized.onnx").isFile &&
            File(kokoro, "bm_fable.bin").isFile &&
            File(parakeet, "encoder.int8.onnx").isFile &&
            File(parakeet, "decoder.int8.onnx").isFile &&
            File(parakeet, "joiner.int8.onnx").isFile &&
            File(parakeet, "tokens.txt").isFile
    }

    companion object {
        const val PACK_NAME = "voice_models"
        const val STATUS_NOT_INSTALLED = "not_installed"
        const val STATUS_DOWNLOADING = "downloading"
        const val STATUS_INSTALLED = "installed"
        const val STATUS_ERROR = "error"

        fun statusName(code: Int?): String = when (code) {
            AssetPackStatus.COMPLETED -> STATUS_INSTALLED
            AssetPackStatus.PENDING,
            AssetPackStatus.DOWNLOADING,
            AssetPackStatus.TRANSFERRING,
            AssetPackStatus.REQUIRES_USER_CONFIRMATION,
            -> STATUS_DOWNLOADING
            AssetPackStatus.FAILED,
            AssetPackStatus.CANCELED,
            AssetPackStatus.WAITING_FOR_WIFI,
            -> STATUS_ERROR
            AssetPackStatus.NOT_INSTALLED -> STATUS_NOT_INSTALLED
            else -> STATUS_NOT_INSTALLED
        }

        fun progressPercent(state: AssetPackState): Int {
            val total = state.totalBytesToDownload()
            if (total <= 0L) return if (state.status() == AssetPackStatus.COMPLETED) 100 else 0
            return ((100.0 * state.bytesDownloaded()) / total).toInt().coerceIn(0, 100)
        }
    }
}
