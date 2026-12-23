package com.github.chsssssss.eonje.domain.usecase

import com.github.chsssssss.eonje.domain.model.ExtractedPlace
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchExtractedPlaceUseCaseTest {

    @Test
    fun `지역과 이름으로 찾으면 느슨한 검색을 하지 않는다`() = runBlocking {
        val kakao = FakeKakaoLocalRepository(mapOf("성수동 소하염" to listOf(candidate("1"))))

        val search = SearchExtractedPlaceUseCase(kakao)(ExtractedPlace("소하염", "성수동")).getOrThrow()

        assertFalse(search.isLoose)
        assertEquals("성수동 소하염", search.candidates.single().query)
        assertEquals(1, kakao.queries.size)
    }

    @Test
    fun `이름만으로 찾을 때는 다른 지역 가게를 걸러낸다`() = runBlocking {
        val busan = candidate("2").copy(address = "부산 해운대구 1", lotAddress = null)
        val kakao = FakeKakaoLocalRepository(mapOf("소하염" to listOf(candidate("1"), busan)))

        val search = SearchExtractedPlaceUseCase(kakao)(ExtractedPlace("소하염", "성수동")).getOrThrow()

        assertTrue(search.isLoose)
        assertEquals(listOf("1"), search.candidates.map { it.kakaoPlaceId })
    }
}
