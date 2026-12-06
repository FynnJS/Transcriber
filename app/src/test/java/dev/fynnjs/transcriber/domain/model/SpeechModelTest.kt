package dev.fynnjs.transcriber.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechModelTest {

    @Test
    fun `every catalog entry has a usable download and checksum`() {
        SpeechModel.entries.forEach { model ->
            assertTrue("id: ${model.id}", model.id.isNotBlank())
            assertTrue("file: ${model.fileName}", model.fileName.startsWith("ggml-"))
            assertTrue("file: ${model.fileName}", model.fileName.endsWith(".bin"))
            assertTrue("size: ${model.id}", model.approxBytes > 0)
            assertTrue("sha: ${model.id}", Regex("^[0-9a-f]{64}$").matches(model.sha256))
            assertTrue("url: ${model.id}", model.downloadUrl.startsWith("https://"))
            assertTrue("url: ${model.id}", model.downloadUrl.endsWith("/${model.fileName}"))
        }
    }

    @Test
    fun `ids and file names stay unique`() {
        assertEquals(SpeechModel.entries.size, SpeechModel.entries.map { it.id }.toSet().size)
        assertEquals(SpeechModel.entries.size, SpeechModel.entries.map { it.fileName }.toSet().size)
    }

    @Test
    fun `small remains the default so no large download starts unasked`() {
        assertEquals(SpeechModel.SMALL, SpeechModel.DEFAULT)
    }

    @Test
    fun `turbo is selectable but far larger than small`() {
        assertTrue(SpeechModel.LARGE_V3_TURBO.approxBytes > SpeechModel.SMALL.approxBytes * 2)
        assertEquals("large-v3-turbo", SpeechModel.fromId("large-v3-turbo").id)
    }

    @Test
    fun `parakeet is the only non-whisper engine and stays opt-in`() {
        assertEquals(ModelEngine.PARAKEET, SpeechModel.PARAKEET_V3.engine)
        assertEquals(
            listOf(SpeechModel.PARAKEET_V3),
            SpeechModel.entries.filter { it.engine == ModelEngine.PARAKEET },
        )
        assertEquals("parakeet-v3", SpeechModel.fromId("parakeet-v3").id)
        assertTrue(SpeechModel.PARAKEET_V3.approxBytes > SpeechModel.LARGE_V3_TURBO.approxBytes)
        assertEquals(SpeechModel.SMALL, SpeechModel.DEFAULT)
    }
}
