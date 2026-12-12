package io.github.sami_gor.daymark.voice

import java.io.File

/**
 * Calls the on-device sherpa-onnx transducer when that library is packaged.
 * The audio samples stay in memory and are discarded by the caller.
 */
internal object SherpaOnnxBridge {
    fun transcribe(modelDir: File, samples: ShortArray, sampleRate: Int): String? {
        val configClass = Class.forName("com.k2fsa.sherpa.onnx.OfflineRecognizerConfig")
        val modelClass = Class.forName("com.k2fsa.sherpa.onnx.OfflineModelConfig")
        val transducerClass = Class.forName("com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig")
        val recognizerClass = Class.forName("com.k2fsa.sherpa.onnx.OfflineRecognizer")

        val transducer = transducerClass.getDeclaredConstructor().newInstance()
        setPath(transducer, "setEncoder", File(modelDir, "encoder.int8.onnx"))
        setPath(transducer, "setDecoder", File(modelDir, "decoder.int8.onnx"))
        setPath(transducer, "setJoiner", File(modelDir, "joiner.int8.onnx"))

        val model = modelClass.getDeclaredConstructor().newInstance()
        invoke(model, "setTransducer", transducerClass, transducer)
        setPath(model, "setTokens", File(modelDir, "tokens.txt"))

        val config = configClass.getDeclaredConstructor().newInstance()
        invoke(config, "setModelConfig", modelClass, model)

        val recognizer = recognizerClass.getConstructor(configClass).newInstance(config)
        return try {
            val stream = recognizerClass.getMethod("createStream").invoke(recognizer)
            val streamClass = stream.javaClass
            val floats = FloatArray(samples.size) { index -> samples[index] / 32768.0f }
            streamClass.getMethod("acceptWaveform", FloatArray::class.java, Int::class.javaPrimitiveType)
                .invoke(stream, floats, sampleRate)
            recognizerClass.getMethod("decode", streamClass).invoke(recognizer, stream)
            val result = recognizerClass.getMethod("getResult", streamClass).invoke(recognizer, stream)
            result.javaClass.getMethod("getText").invoke(result) as? String
        } finally {
            recognizerClass.methods.firstOrNull { it.name == "release" && it.parameterCount == 0 }
                ?.invoke(recognizer)
        }
    }

    private fun setPath(target: Any, method: String, file: File) {
        target.javaClass.getMethod(method, String::class.java).invoke(target, file.absolutePath)
    }

    private fun invoke(target: Any, method: String, type: Class<*>, value: Any) {
        target.javaClass.getMethod(method, type).invoke(target, value)
    }
}
