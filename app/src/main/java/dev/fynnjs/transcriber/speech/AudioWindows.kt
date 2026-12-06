package dev.fynnjs.transcriber.speech

/** One window of 16 kHz mono PCM that is transcribed in a single native pass. */
internal data class AudioWindow(val startSample: Int, val endSample: Int) {
    val sampleCount: Int get() = endSample - startSample
}

/**
 * Splits audio into overlapping windows.
 *
 * Only engines whose encoder cost scales with the window length should use this: Parakeet has
 * no fixed 30-second padding, so the overlap costs the extra seconds only. Whisper keeps its own
 * planner because every whisper call encodes a full 30 seconds regardless of the window.
 */
internal fun planAudioWindows(
    totalSamples: Int,
    windowSamples: Int,
    overlapSamples: Int,
    singlePassSamples: Int,
): List<AudioWindow> {
    if (totalSamples <= 0) return emptyList()
    if (totalSamples <= singlePassSamples) return listOf(AudioWindow(0, totalSamples))

    val stride = windowSamples - overlapSamples
    require(stride > 0) { "overlap must be smaller than the window" }

    val windows = mutableListOf<AudioWindow>()
    var start = 0
    while (true) {
        val end = minOf(start + windowSamples, totalSamples)
        windows += AudioWindow(start, end)
        if (end == totalSamples) break
        start += stride
    }
    return windows
}
