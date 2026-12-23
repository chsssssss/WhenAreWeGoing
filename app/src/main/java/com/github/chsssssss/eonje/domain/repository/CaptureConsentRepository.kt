package com.github.chsssssss.eonje.domain.repository

import kotlinx.coroutines.flow.StateFlow

/**
 * 캡처 이미지를 Google Gemini로 보내도 된다는 동의. 무료 티어는 받은 이미지를 Google 제품 개선에도 쓰므로,
 * 동의하기 전에는 이미지가 기기 밖으로 나가면 안 된다.
 */
interface CaptureConsentRepository {
    val isAgreed: StateFlow<Boolean>
    fun setAgreed(agreed: Boolean)
}
