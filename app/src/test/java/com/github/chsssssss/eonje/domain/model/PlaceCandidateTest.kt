package com.github.chsssssss.eonje.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceCandidateTest {

    private val candidate = PlaceCandidate(
        kakaoPlaceId = "1",
        name = "소하염",
        address = "서울 성동구 연무장길 45",
        category = null,
        latitude = 37.544,
        longitude = 127.055,
        lotAddress = "서울 성동구 성수동2가 315-1",
    )

    @Test
    fun `도로명 주소에 없는 동네 이름도 지번 주소로 알아본다`() {
        assertTrue(candidate.isIn("성동구"))
        assertTrue(candidate.isIn("성수동"))
    }

    @Test
    fun `다른 지역 가게는 걸러낸다`() {
        assertFalse(candidate.isIn("부산"))
        assertFalse(candidate.copy(lotAddress = null).isIn("성수동"))
    }
}
