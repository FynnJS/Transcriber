package dev.fynnjs.transcriber.whisper

import dev.fynnjs.transcriber.speech.planAudioWindows

/** One window of 16 kHz mono PCM that is transcribed in a single whisper pass. */
internal data class AudioChunk(val startSample: Int, val endSample: Int) {
    val sampleCount: Int get() = endSample - startSample
}

/**
 * Splits a decoded voice message into overlapping windows for whisper.
 *
 * whisper always decodes in windows of at most 30 s. Shorter windows trade a little context for
 * a preview that grows while the transcription runs; the overlap keeps words at the window
 * borders intact, and [dev.fynnjs.transcriber.speech.TranscriptMerger] removes the repeated text.
 */
internal object TranscriptChunks {
    const val SAMPLE_RATE = 16_000

    const val WINDOW_SAMPLES = 10 * SAMPLE_RATE
    const val OVERLAP_SAMPLES = 2 * SAMPLE_RATE

    /** Messages up to this length are transcribed in one pass, exactly as before. */
    const val SINGLE_PASS_SAMPLES = 15 * SAMPLE_RATE

    fun plan(totalSamples: Int): List<AudioChunk> =
        planAudioWindows(
            totalSamples = totalSamples,
            windowSamples = WINDOW_SAMPLES,
            overlapSamples = OVERLAP_SAMPLES,
            singlePassSamples = SINGLE_PASS_SAMPLES,
        ).map { AudioChunk(it.startSample, it.endSample) }
}
