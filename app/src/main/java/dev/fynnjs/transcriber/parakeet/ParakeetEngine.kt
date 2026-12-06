package dev.fynnjs.transcriber.parakeet

import dev.fynnjs.transcriber.audio.PcmAudio
import dev.fynnjs.transcriber.speech.AudioWindow
import dev.fynnjs.transcriber.speech.TranscriptMerger
import dev.fynnjs.transcriber.speech.TranscriptionException
import dev.fynnjs.transcriber.speech.TranscriptionResult
import dev.fynnjs.transcriber.speech.planAudioWindows
import dev.fynnjs.transcriber.speech.transcriptionThreadCount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Runs Parakeet TDT v3 on device.
 *
 * `parakeet_full` returns the whole message as one segment, so a single call would leave the bar
 * without progress and the transcript without a preview until the end. The engine therefore
 * transcribes 30-second windows with 2 seconds of overlap: Parakeet encodes only the audio it is
 * given (no fixed 30-second padding), so the overlap costs almost nothing, while every finished
 * window updates progress and the growing transcript.
 */
@Singleton
class ParakeetEngine @Inject constructor() {

    private val mutex = Mutex()
    private var loadedFile: File? = null
    private var context: ParakeetContext? = null

    suspend fun transcribe(
        modelFile: File,
        audio: PcmAudio,
        onProgress: (Int) -> Unit,
        onPartial: suspend (String) -> Unit = {},
    ): TranscriptionResult = mutex.withLock {
        val ctx = ensureLoaded(modelFile)
        ctx.resetCancel()
        withContext(Dispatchers.Default) {
            val windows = planAudioWindows(
                totalSamples = audio.samples.size,
                windowSamples = WINDOW_SAMPLES,
                overlapSamples = OVERLAP_SAMPLES,
                singlePassSamples = SINGLE_PASS_SAMPLES,
            )
            if (windows.isEmpty()) throw TranscriptionException("No audio samples")

            val streaming = windows.size > 1
            var transcript = ""

            for (window in windows) {
                currentCoroutineContext().ensureActive()
                if (ctx.isCancelled) throw CancellationException("Transcription canceled")

                val samples = if (window.startSample == 0 && window.endSample == audio.samples.size) {
                    audio.samples
                } else {
                    audio.samples.copyOfRange(window.startSample, window.endSample)
                }

                val result = ctx.transcribe(
                    samples = samples,
                    threads = transcriptionThreadCount(),
                    onProgress = { localProgress ->
                        onProgress(globalProgress(window, audio.samples.size, localProgress))
                    },
                )

                transcript = TranscriptMerger.merge(transcript, result.text)
                if (streaming && transcript.isNotBlank()) onPartial(transcript)
            }

            TranscriptionResult(text = transcript.trim(), language = LANGUAGE_AUTO)
        }
    }

    fun cancel() {
        context?.cancel()
    }

    fun close() {
        context?.close()
        context = null
        loadedFile = null
    }

    /** Maps the progress inside one window onto the whole message; 100 belongs to the service. */
    private fun globalProgress(window: AudioWindow, totalSamples: Int, localPercent: Int): Int {
        if (totalSamples <= 0) return 0
        val decoded = window.startSample +
            (window.sampleCount.toLong() * localPercent / 100).toInt()
        return (decoded * 100 / totalSamples).coerceIn(0, 99)
    }

    private suspend fun ensureLoaded(modelFile: File): ParakeetContext {
        val existing = context
        if (existing != null && loadedFile == modelFile && modelFile.isFile) {
            return existing
        }
        existing?.close()
        context = null
        loadedFile = null
        val loaded = withContext(Dispatchers.Default) {
            ParakeetContext.load(modelFile)
        }
        context = loaded
        loadedFile = modelFile
        return loaded
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val WINDOW_SAMPLES = 30 * SAMPLE_RATE
        const val OVERLAP_SAMPLES = 2 * SAMPLE_RATE
        const val SINGLE_PASS_SAMPLES = 30 * SAMPLE_RATE

        /** Parakeet v3 detects the language on its own. */
        const val LANGUAGE_AUTO = "auto"
    }
}
