package com.github.chsssssss.eonje.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CaptionPreviewTest {

    @Test
    fun `첫 줄을 보여준다`() {
        assertEquals("성수 주말 코스 5곳", captionPreview("성수 주말 코스 5곳\n1. 소하염"))
    }

    @Test
    fun `빈 줄과 기호·해시태그뿐인 줄은 건너뛴다`() {
        assertEquals("연남동 파스타", captionPreview("\n📍\n#연남동 #맛집\n연남동 파스타 #데이트"))
    }

    @Test
    fun `보여줄 글자가 없으면 null이다`() {
        assertNull(captionPreview(null))
        assertNull(captionPreview("  \n#맛집 ✨"))
    }
}
