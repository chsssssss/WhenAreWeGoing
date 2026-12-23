package com.github.chsssssss.eonje.domain.usecase

import com.github.chsssssss.eonje.data.local.SavedPostEntity
import com.github.chsssssss.eonje.domain.model.PlaceCandidate
import com.github.chsssssss.eonje.domain.model.ResolveStatus
import com.github.chsssssss.eonje.domain.repository.PlaceRepository
import com.github.chsssssss.eonje.domain.repository.SavedPostRepository
import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyPlaceCleanerTest {

    private val renames = mutableListOf<List<String?>>()

    @Test
    fun `캡션의 이름으로 같은 장소가 검색되면 이름을 바꾼다`() = runBlocking {
        clean(mapOf("성수동 소하염" to listOf(candidate("kakao-1"))))
        assertEquals(listOf(listOf("1", "소하염", "성수동", "성수동 소하염")), renames)
    }

    @Test
    fun `바꾼 이름으로 같은 장소를 찾을 수 없으면 그대로 둔다`() = runBlocking {
        clean(mapOf("소하염" to listOf(candidate("kakao-other"))))
        assertTrue(renames.isEmpty())
    }

    @Test
    fun `이미 정리된 장소는 건드리지 않는다`() = runBlocking {
        clean(mapOf("성수동 소하염" to listOf(candidate("kakao-1"))), searchQuery = "소하염")
        assertTrue(renames.isEmpty())
    }

    private suspend fun clean(results: Map<String, List<PlaceCandidate>>, searchQuery: String? = null) {
        val post = SavedPostEntity(
            id = "post", shortcode = null, instagramUrl = "", caption = "성수동 소하염 다녀왔어요", thumbnailUrl = null,
            status = ResolveStatus.RESOLVED, extractedCount = 1, createdAt = 0L, unresolvedReason = null,
        )
        val cleaner = LegacyPlaceCleaner(
            placeRepository = object : PlaceRepository by unused() {
                override suspend fun postIdsForPlace(placeId: String) = listOf("post")
                override suspend fun updateName(placeId: String, name: String, region: String?, searchQuery: String) {
                    renames += listOf(placeId, name, region, searchQuery)
                }
            },
            savedPostRepository = object : SavedPostRepository by unused() {
                override suspend fun findByIds(ids: List<String>) = listOf(post)
            },
            kakaoLocalRepository = FakeKakaoLocalRepository(results),
        )
        cleaner.clean(
            places = listOf(savedPlace("1", "소하염 성수점", searchQuery = searchQuery)),
            lookups = mapOf("1" to PlaceLookup.Found(candidate("kakao-1"))),
        )
    }

    private inline fun <reified T> unused(): T = Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
        error("쓰지 않을 메서드: ${method.name}")
    } as T
}
