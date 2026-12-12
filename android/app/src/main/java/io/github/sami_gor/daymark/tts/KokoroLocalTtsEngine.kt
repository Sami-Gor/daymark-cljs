package io.github.sami_gor.daymark.tts

/**
 * JNI boundary for libkokoro_jni.so.
 * Native synthesis returns 24 kHz mono PCM. The library is loaded only from the device.
 */
internal object KokoroLocalTtsEngine {
    @Volatile
    var libraryLoaded: Boolean = false
        private set

    fun ensureLoaded(): Boolean {
        if (libraryLoaded) return true
        return try {
            System.loadLibrary("kokoro_jni")
            libraryLoaded = true
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    @JvmStatic
    external fun nativeInit(modelPath: String, voicesDir: String, voiceName: String): String?

    @JvmStatic
    external fun nativeSynth(text: String, lang: String, voiceName: String): FloatArray?

    @JvmStatic
    external fun nativeRelease()
}
