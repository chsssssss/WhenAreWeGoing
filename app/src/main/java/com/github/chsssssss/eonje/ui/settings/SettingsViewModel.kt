package com.github.chsssssss.eonje.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.chsssssss.eonje.domain.model.ThemeMode
import com.github.chsssssss.eonje.domain.repository.CaptureConsentRepository
import com.github.chsssssss.eonje.domain.repository.ThemePreferenceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val themePreferenceRepository: ThemePreferenceRepository,
    private val captureConsent: CaptureConsentRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        themePreferenceRepository.themeMode
            .onEach { mode -> _uiState.update { it.copy(themeMode = mode) } }
            .launchIn(viewModelScope)
        captureConsent.isAgreed
            .onEach { agreed -> _uiState.update { it.copy(isCaptureConsentAgreed = agreed) } }
            .launchIn(viewModelScope)
    }

    fun onThemeModeSelected(mode: ThemeMode) {
        themePreferenceRepository.setThemeMode(mode)
    }

    /** 켤 때는 무엇을 보내는지 알리고 동의를 받는다. 끄는 건 바로 적용된다. */
    fun onCaptureConsentToggled(enabled: Boolean) {
        if (enabled) {
            _uiState.update { it.copy(showCaptureConsentDialog = true) }
        } else {
            captureConsent.setAgreed(false)
        }
    }

    fun onCaptureConsentAgreed() {
        captureConsent.setAgreed(true)
        _uiState.update { it.copy(showCaptureConsentDialog = false) }
    }

    fun onCaptureConsentDeclined() {
        _uiState.update { it.copy(showCaptureConsentDialog = false) }
    }
}
