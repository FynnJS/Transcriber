package dev.fynnjs.transcriber.ui.screens.onboarding

import dev.fynnjs.transcriber.domain.model.AppSettings
import dev.fynnjs.transcriber.domain.model.AudioRetention
import dev.fynnjs.transcriber.domain.model.ModelState
import dev.fynnjs.transcriber.domain.model.SpeechModel
import dev.fynnjs.transcriber.domain.model.ThemeMode
import dev.fynnjs.transcriber.domain.model.TranscriptRetention
import dev.fynnjs.transcriber.domain.model.TranscriptionLanguage
import dev.fynnjs.transcriber.domain.repository.ModelRepository
import dev.fynnjs.transcriber.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun downloadWithBaseRequestsDefaultAndBaseModel() = runTest(dispatcher) {
        val repository = RecordingModelRepository()
        val settings = RecordingSettingsRepository()
        val viewModel = OnboardingViewModel(repository, settings)

        viewModel.download(includeBase = true)

        assertEquals(listOf(SpeechModel.SMALL, SpeechModel.BASE), repository.downloads)
        assertEquals(listOf(SpeechModel.SMALL), settings.models)
    }

    @Test
    fun downloadWithoutBaseRequestsOnlyDefaultModel() = runTest(dispatcher) {
        val repository = RecordingModelRepository()
        val viewModel = OnboardingViewModel(repository, RecordingSettingsRepository())

        viewModel.download(includeBase = false)

        assertEquals(listOf(SpeechModel.SMALL), repository.downloads)
    }

    @Test
    fun selectingParakeetDownloadsAndActivatesIt() = runTest(dispatcher) {
        val repository = RecordingModelRepository()
        val settings = RecordingSettingsRepository()
        val viewModel = OnboardingViewModel(repository, settings)

        viewModel.selectModel(SpeechModel.PARAKEET_V3)
        viewModel.download(includeBase = true)

        assertEquals(listOf(SpeechModel.PARAKEET_V3), repository.downloads)
        assertEquals(listOf(SpeechModel.PARAKEET_V3), settings.models)
    }

    private class RecordingModelRepository : ModelRepository {

        private val modelStates = MutableStateFlow(
            SpeechModel.entries.associateWith { ModelState.NotDownloaded },
        )

        val downloads = mutableListOf<SpeechModel>()

        override val states: StateFlow<Map<SpeechModel, ModelState>> = modelStates.asStateFlow()

        override fun state(model: SpeechModel): ModelState = modelStates.value.getValue(model)

        override fun isReady(model: SpeechModel): Boolean = state(model).isReady

        override fun modelFile(model: SpeechModel): File = File(model.fileName)

        override suspend fun refresh() = Unit

        override fun download(model: SpeechModel) {
            downloads += model
        }

        override fun delete(model: SpeechModel) = Unit
    }

    private class RecordingSettingsRepository : SettingsRepository {

        private val settingsFlow = MutableStateFlow(AppSettings())

        val models = mutableListOf<SpeechModel>()

        override val settings: StateFlow<AppSettings> = settingsFlow.asStateFlow()

        override suspend fun current(): AppSettings = settingsFlow.value

        override suspend fun setModel(model: SpeechModel) {
            models += model
        }

        override suspend fun setTheme(theme: ThemeMode) = Unit

        override suspend fun setLanguage(language: TranscriptionLanguage) = Unit

        override suspend fun setAudioRetention(retention: AudioRetention) = Unit

        override suspend fun setTranscriptRetention(retention: TranscriptRetention) = Unit

        override suspend fun setAppLock(enabled: Boolean) = Unit

        override suspend fun setSecureScreen(enabled: Boolean) = Unit
    }
}
