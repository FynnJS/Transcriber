package dev.fynnjs.transcriber.domain.repository

import dev.fynnjs.transcriber.domain.model.ModelState
import dev.fynnjs.transcriber.domain.model.SpeechModel
import kotlinx.coroutines.flow.StateFlow
import java.io.File

interface ModelRepository {
    /** State of every model, always complete for [SpeechModel.entries]. */
    val states: StateFlow<Map<SpeechModel, ModelState>>

    fun state(model: SpeechModel): ModelState

    fun isReady(model: SpeechModel): Boolean

    fun modelFile(model: SpeechModel): File

    /** Re-checks files on disk (after app start or manual deletion). */
    suspend fun refresh()

    /** Starts a resumable download through WorkManager; no-op if already running. */
    fun download(model: SpeechModel)

    fun delete(model: SpeechModel)
}
