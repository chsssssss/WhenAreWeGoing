package com.github.chsssssss.eonje.domain.usecase

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceLocatorTest {

    @Test
    fun `검색 결과 중 저장한 장소 ID와 같은 것을 쓴다`() = runBlocking {
        val kakao = FakeKakaoLocalRepository(mapOf("소하염" to listOf(candidate("other"), candidate("kakao-1"))))
        val locator = PlaceLocator(kakao)

        locator.locate(listOf(savedPlace("1", "소하염")))

        assertEquals("kakao-1", (locator.lookups.value["1"] as PlaceLookup.Found).candidate.kakaoPlaceId)
    }

    @Test
    fun `저장한 검색어로 안 나오면 다른 조합으로 찾고 그래도 없으면 못 찾은 것으로 둔다`() = runBlocking {
        val kakao = FakeKakaoLocalRepository(mapOf("성수 소하염" to listOf(candidate("kakao-1"))))
        val locator = PlaceLocator(kakao)

        locator.locate(
            listOf(
                savedPlace("1", "소하염", region = "성수", searchQuery = "예전 검색어"),
                savedPlace("2", "없는 가게"),
            )
        )

        assertTrue(locator.lookups.value["1"] is PlaceLookup.Found)
        assertEquals(PlaceLookup.NotFound, locator.lookups.value["2"])
    }

    @Test
    fun `이미 찾은 장소와 방금 저장한 장소는 다시 검색하지 않는다`() = runBlocking {
        val kakao = FakeKakaoLocalRepository(mapOf("소하염" to listOf(candidate("kakao-1"))))
        val locator = PlaceLocator(kakao)
        val places = listOf(savedPlace("1", "소하염"), savedPlace("2", "새 가게"))

        locator.remember("2", candidate("kakao-2"))
        locator.locate(places)
        locator.locate(places)
        assertEquals(listOf("소하염"), kakao.queries)

        locator.clear()
        assertTrue(locator.lookups.value.isEmpty())
    }

    @Test
    fun `오프라인이면 첫 묶음에서 멈추고 다음에 다시 시도한다`() = runBlocking {
        val places = (1..20).map { savedPlace("$it", "가게$it") }
        val kakao = FakeKakaoLocalRepository(places.associate { it.name!! to listOf(candidate(it.kakaoPlaceId!!)) })
        val locator = PlaceLocator(kakao)

        kakao.isOffline = true
        locator.locate(places)
        assertEquals(8, kakao.queries.size)
        assertEquals(20, locator.lookups.value.values.count { it == PlaceLookup.Failed })

        kakao.isOffline = false
        locator.locate(places)
        assertEquals(20, locator.lookups.value.values.count { it is PlaceLookup.Found })
    }
}
