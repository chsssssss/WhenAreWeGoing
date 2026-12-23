package com.github.chsssssss.eonje.domain.util

import com.github.chsssssss.eonje.domain.model.PlaceCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaceNameInCaptionTest {

    @Test
    fun `캡션에 적힌 표기를 그대로 돌려준다`() {
        assertEquals("소하염 성수점", nameInCaption("소하염성수점", "오늘은 소하염 성수점 다녀옴"))
        assertEquals("소하염", nameInCaption("소하염 성수점", "성수 소하염 웨이팅"))
        assertEquals("(주)밥집", nameInCaption("(주)밥집", "(주)밥집 후기"))
    }

    @Test
    fun `캡션에 없는 이름은 만들어내지 않는다`() {
        assertNull(nameInCaption("소하염 성수점", "성수점 어디게요"))
        assertNull(nameInCaption("성수점", "강남 맛집"))
    }

    @Test
    fun `캡션에 적힌 가장 좁은 지역을 고른다`() {
        val candidate = PlaceCandidate(
            kakaoPlaceId = "1",
            name = "소하염",
            address = "서울 성동구 연무장길 45",
            category = null,
            latitude = 0.0,
            longitude = 0.0,
            lotAddress = "서울 성동구 성수동2가 315-1",
        )
        assertEquals("성수동", regionInCaption(candidate, "서울 성수동 맛집"))
        assertEquals("서울", regionInCaption(candidate, "서울 맛집"))
        assertNull(regionInCaption(candidate, "부산 맛집"))
    }
}
