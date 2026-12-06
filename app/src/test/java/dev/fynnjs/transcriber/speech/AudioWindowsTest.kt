package dev.fynnjs.transcriber.speech

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioWindowsTest {

    private val sampleRate = 16_000
    private val window = 30 * sampleRate
    private val overlap = 2 * sampleRate

    @Test
    fun `audio up to the single pass length stays one window`() {
        val windows = planAudioWindows(
            totalSamples = 30 * sampleRate,
            windowSamples = window,
            overlapSamples = overlap,
            singlePassSamples = 30 * sampleRate,
        )

        assertEquals(listOf(AudioWindow(0, 30 * sampleRate)), windows)
    }

    @Test
    fun `long audio is split into overlapping windows`() {
        val windows = planAudioWindows(
            totalSamples = 60 * sampleRate,
            windowSamples = window,
            overlapSamples = overlap,
            singlePassSamples = 30 * sampleRate,
        )

        assertEquals(3, windows.size)
        assertEquals(AudioWindow(0, 30 * sampleRate), windows[0])
        assertEquals(AudioWindow(28 * sampleRate, 58 * sampleRate), windows[1])
        assertEquals(AudioWindow(56 * sampleRate, 60 * sampleRate), windows[2])
    }

    @Test
    fun `empty audio produces no window`() {
        assertEquals(
            emptyList<AudioWindow>(),
            planAudioWindows(0, window, overlap, 30 * sampleRate),
        )
    }
}
