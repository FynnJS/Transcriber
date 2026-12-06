package dev.fynnjs.transcriber.parakeet

import androidx.annotation.Keep
import dev.fynnjs.transcriber.speech.TranscriptionException
import dev.fynnjs.transcriber.speech.TranscriptionResult
import kotlinx.coroutines.CancellationException
import java.io.Closeable
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Kotlin wrapper around the Parakeet JNI bridge.
 *
 * One call transcribes one window; [ParakeetEngine] plans the windows, merges their text and
 * turns the per-call progress into the progress of the whole message. A context is not
 * thread-safe; [ParakeetEngine] serializes access.
 */
class ParakeetContext private constructor(private var handle: Long) : Closeable {

    private val cancelRequested = AtomicBoolean(false)

    val isCancelled: Boolean get() = cancelRequested.get()

    fun transcribe(
        samples: FloatArray,
        threads: Int,
        onProgress: (Int) -> Unit,
    ): TranscriptionResult {
        check(handle != 0L) { "Parakeet context is closed" }
        if (!libraryAvailable) {
            throw TranscriptionException("Parakeet native library is not available for this ABI")
        }
        cancelRequested.set(false)
        val listener = object : ProgressListener {
            override fun onProgress(percent: Int) {
                onProgress(percent.coerceIn(0, 100))
            }
        }
        val output = try {
            nativeTranscribe(handle, samples, threads, listener)
        } catch (e: UnsatisfiedLinkError) {
            throw TranscriptionException("Parakeet native library is not available", e)
        }
        if (output == null) {
            if (cancelRequested.get()) throw CancellationException("Transcription canceled")
            throw TranscriptionException("Transcription failed")
        }
        if (output.size < 2) {
            throw TranscriptionException("Malformed transcription result")
        }
        return TranscriptionResult(text = output[0].trim(), language = output[1])
    }

    /** Clears a cancel request that an earlier service shutdown left behind. */
    fun resetCancel() {
        cancelRequested.set(false)
    }

    fun cancel() {
        cancelRequested.set(true)
        if (handle != 0L && libraryAvailable) {
            runCatching { nativeCancel(handle) }
        }
    }

    override fun close() {
        val current = handle
        handle = 0L
        if (current != 0L && libraryAvailable) {
            runCatching { nativeFree(current) }
        }
    }

    companion object {
        val libraryAvailable: Boolean by lazy {
            runCatching { System.loadLibrary("transcriber_whisper") }.isSuccess
        }

        /** Blocks while the model is loaded; call from a background dispatcher. */
        fun load(modelFile: File): ParakeetContext {
            if (!libraryAvailable) {
                throw TranscriptionException("Parakeet native library is not available for this ABI")
            }
            if (!modelFile.isFile) {
                throw TranscriptionException("Model file missing")
            }
            val handle = runCatching { nativeInit(modelFile.absolutePath) }
                .getOrElse { throw TranscriptionException("Could not load Parakeet model", it) }
            if (handle == 0L) {
                throw TranscriptionException("Could not load Parakeet model")
            }
            return ParakeetContext(handle)
        }

        @JvmStatic
        private external fun nativeInit(modelPath: String): Long

        @JvmStatic
        private external fun nativeFree(handle: Long)

        @JvmStatic
        private external fun nativeCancel(handle: Long)

        @JvmStatic
        private external fun nativeTranscribe(
            handle: Long,
            samples: FloatArray,
            threads: Int,
            listener: ProgressListener?,
        ): Array<String>?
    }

    /** Called from native code by method name, so R8 must not rename it. */
    @Keep
    private interface ProgressListener {
        @Suppress("unused")
        fun onProgress(percent: Int)
    }
}
