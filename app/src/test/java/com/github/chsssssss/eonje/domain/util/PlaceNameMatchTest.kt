package com.github.chsssssss.eonje.domain.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceNameMatchTest {

    @Test
    fun `띄어쓰기와 기호와 괄호 설명이 달라도 같은 이름으로 본다`() {
        assertTrue(isSamePlaceName("소하염", "소하염"))
        assertTrue(isSamePlaceName("카페 온도", "카페온도"))
        assertTrue(isSamePlaceName("Cafe & Bar", "cafe bar"))
        assertTrue(isSamePlaceName("소하염 (SOHAYEOM)", "소하염"))
    }

    @Test
    fun `한쪽에만 지점명이 붙은 것은 같은 이름으로 본다`() {
        assertTrue(isSamePlaceName("소하염", "소하염 성수점"))
        assertTrue(isSamePlaceName("소하염 성수점", "소하염"))
        assertTrue(isSamePlaceName("카페온도", "카페 온도 서울숲 직영점"))
    }

    @Test
    fun `다른 이름이나 다른 지점은 같다고 보지 않는다`() {
        assertFalse(isSamePlaceName("소하염", "소하연"))
        assertFalse(isSamePlaceName("소하염", "소하염 주차장"))
        assertFalse(isSamePlaceName("온", "카페 온"))
        assertFalse(isSamePlaceName("성수 족발", "성수 족발 전문점"))
        assertFalse(isSamePlaceName("소하염 성수점", "소하염 강남점"))
    }

    @Test
    fun `비교할 글자가 없으면 같다고 보지 않는다`() {
        assertFalse(isSamePlaceName("", ""))
        assertFalse(isSamePlaceName("🍜", "🍜"))
    }
}
