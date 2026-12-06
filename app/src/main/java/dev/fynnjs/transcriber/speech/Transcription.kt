package dev.fynnjs.transcriber.speech

/** Result of one transcription run. [language] is the code reported by the engine. */
data class TranscriptionResult(
    val text: String,
    val language: String,
)

/** A transcription could not run, for example because the native library is missing. */
class TranscriptionException(message: String, cause: Throwable? = null) : Exception(message, cause)
