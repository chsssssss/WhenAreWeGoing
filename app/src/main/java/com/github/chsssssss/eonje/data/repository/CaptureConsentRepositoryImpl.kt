package com.github.chsssssss.eonje.data.repository

import android.content.Context
import androidx.core.content.edit
import com.github.chsssssss.eonje.domain.repository.CaptureConsentRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CaptureConsentRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
) : CaptureConsentRepository {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _isAgreed = MutableStateFlow(prefs.getBoolean(KEY_AGREED, false))
    override val isAgreed: StateFlow<Boolean> = _isAgreed.asStateFlow()

    override fun setAgreed(agreed: Boolean) {
        prefs.edit { putBoolean(KEY_AGREED, agreed) }
        _isAgreed.value = agreed
    }

    private companion object {
        const val PREFS_NAME = "capture_consent"
        const val KEY_AGREED = "agreed"
    }
}
