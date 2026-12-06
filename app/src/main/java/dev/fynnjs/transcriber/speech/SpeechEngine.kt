package dev.fynnjs.transcriber.speech

import dev.fynnjs.transcriber.audio.PcmAudio
import dev.fynnjs.transcriber.domain.model.ModelEngine
import dev.fynnjs.transcriber.domain.model.SpeechModel
import dev.fynnjs.transcriber.parakeet.ParakeetEngine
import dev.fynnjs.transcriber.whisper.WhisperEngine
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Runs a transcription with the engine that belongs to the selected model.
 *
 * Only one native context is kept loaded: switching between Whisper and Parakeet frees the
 * other model first, so a device never holds two multi-hundred-megabyte models at once.
 */
@Singleton
class SpeechEngine @Inject constructor(
    private val whisperEngine: WhisperEngine,
    private val parakeetEngine: ParakeetEngine,
) {

    suspend fun transcribe(
        model: SpeechModel,
        modelFile: File,
        audio: PcmAudio,
        language: String,
        onProgress: (Int) -> Unit,
        onPartial: suspend (String) -> Unit = {},
    ): TranscriptionResult = when (model.engine) {
        ModelEngine.WHISPER -> {
            parakeetEngine.close()
            whisperEngine.transcribe(
                model = model,
                modelFile = modelFile,
                audio = audio,
                language = language,
                onProgress = onProgress,
                onPartial = onPartial,
            )
        }

        ModelEngine.PARAKEET -> {
            whisperEngine.close()
            parakeetEngine.transcribe(
                modelFile = modelFile,
                audio = audio,
                onProgress = onProgress,
                onPartial = onPartial,
            )
        }
    }

    /** Aborts a running transcription; the service calls this on cancellation. */
    fun cancel() {
        whisperEngine.cancel()
        parakeetEngine.cancel()
    }

    /** Frees both native contexts, for example between benchmark runs. */
    fun close() {
        whisperEngine.close()
        parakeetEngine.close()
    }
}
