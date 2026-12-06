package dev.fynnjs.transcriber.ui.screens.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.fynnjs.transcriber.domain.model.ModelState
import dev.fynnjs.transcriber.domain.model.SpeechModel
import dev.fynnjs.transcriber.domain.repository.ModelRepository
import dev.fynnjs.transcriber.domain.repository.SettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val modelRepository: ModelRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _model = MutableStateFlow(SpeechModel.SMALL)

    /** The model downloaded and used after onboarding; either Small or Parakeet. */
    val model: StateFlow<SpeechModel> = _model.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<ModelState> = _model
        .flatMapLatest { selected ->
            modelRepository.states.map { it[selected] ?: ModelState.NotDownloaded }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ModelState.NotDownloaded)

    /** State of the optional base model, downloaded in addition to Small. */
    val baseState: StateFlow<ModelState> = modelRepository.states
        .map { it[SpeechModel.BASE] ?: ModelState.NotDownloaded }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ModelState.NotDownloaded)

    fun selectModel(model: SpeechModel) {
        _model.value = model
    }

    fun download(includeBase: Boolean) {
        val selected = _model.value
        viewModelScope.launch {
            settingsRepository.setModel(selected)
            modelRepository.download(selected)
            if (includeBase && selected == SpeechModel.SMALL) {
                modelRepository.download(SpeechModel.BASE)
            }
        }
    }
}
