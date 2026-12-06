package dev.fynnjs.transcriber.whisper

import dev.fynnjs.transcriber.speech.TranscriptionException
import dev.fynnjs.transcriber.speech.TranscriptionResult
import dev.fynnjs.transcriber.speech.transcriptionThreadCount
import kotlinx.coroutines.CancellationException
import java.io.Closeable
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Kotlin wrapper around the JNI bridge. A context is not thread-safe; [WhisperEngine]
 * serializes access.
 */
class WhisperContext private constructor(private var handle: Long) : Closeable {

    private val cancelRequested = AtomicBoolean(false)

    /** True once [cancel] was requested; the chunked loop stops before the next window. */
    val isCancelled: Boolean get() = cancelRequested.get()

    fun transcribe(
        samples: FloatArray,
        language: String,
        threads: Int,
        onProgress: (Int) -> Unit,
    ): TranscriptionResult {
        check(handle != 0L) { "Whisper context is closed" }
        if (!libraryAvailable) {
            throw TranscriptionException("Whisper native library is not available for this ABI")
        }
        cancelRequested.set(false)
        val listener = object : ProgressListener {
            override fun onProgress(percent: Int) {
                onProgress(percent.coerceIn(0, 100))
            }
        }
        val output = try {
            nativeTranscribe(handle, samples, language, threads, listener)
        } catch (e: UnsatisfiedLinkError) {
            throw TranscriptionException("Whisper native library is not available", e)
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

    /**
     * Clears a cancel request from an earlier transcription. The service cancels the context
     * when it is destroyed, so without this reset the next run would abort before its first
     * window and the entry would fall back to QUEUED forever.
     */
    fun resetCancel() {
        cancelRequested.set(false)
    }

    /** Requests an abort; safe to call from another thread. */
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
        fun load(modelFile: File, threads: Int): WhisperContext {
            if (!libraryAvailable) {
                throw TranscriptionException("Whisper native library is not available for this ABI")
            }
            if (!modelFile.isFile) {
                throw TranscriptionException("Model file missing")
            }
            val handle = runCatching { nativeInit(modelFile.absolutePath, threads) }
                .getOrElse { throw TranscriptionException("Could not load whisper model", it) }
            if (handle == 0L) {
                throw TranscriptionException("Could not load whisper model")
            }
            return WhisperContext(handle)
        }

        /** Leaves one core for the UI and system; whisper scales badly past four threads. */
        internal fun defaultThreadCount(): Int = transcriptionThreadCount()

        @JvmStatic
        private external fun nativeInit(modelPath: String, threads: Int): Long

        @JvmStatic
        private external fun nativeFree(handle: Long)

        @JvmStatic
        private external fun nativeCancel(handle: Long)

        @JvmStatic
        private external fun nativeTranscribe(
            handle: Long,
            samples: FloatArray,
            language: String,
            threads: Int,
            listener: ProgressListener?,
        ): Array<String>?
    }

    private interface ProgressListener {
        @Suppress("unused")
        fun onProgress(percent: Int)
    }
}
