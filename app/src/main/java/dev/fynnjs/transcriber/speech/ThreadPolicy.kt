package dev.fynnjs.transcriber.speech

/**
 * Thread count for on-device inference: leave one core for the UI and system, and stay at four
 * because whisper.cpp scales badly past that. Parakeet uses the same budget so a switch between
 * engines does not change how much of the device the app occupies.
 */
internal fun transcriptionThreadCount(): Int {
    val cores = Runtime.getRuntime().availableProcessors()
    return (cores - 1).coerceIn(1, 4)
}
