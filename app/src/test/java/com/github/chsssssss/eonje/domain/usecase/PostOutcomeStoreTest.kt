package com.github.chsssssss.eonje.domain.usecase

import com.github.chsssssss.eonje.data.local.PlaceEntity
import com.github.chsssssss.eonje.data.local.SavedPostEntity
import com.github.chsssssss.eonje.domain.model.ExtractedPlace
import com.github.chsssssss.eonje.domain.model.ResolveStatus
import com.github.chsssssss.eonje.domain.model.UnresolvedReason
import com.github.chsssssss.eonje.domain.repository.ExtractedPlaceRepository
import com.github.chsssssss.eonje.domain.repository.PlaceRepository
import com.github.chsssssss.eonje.domain.repository.SavedPostRepository
import java.lang.reflect.Proxy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PostOutcomeStoreTest {

    private val posts = mutableMapOf("post" to post(ResolveStatus.PENDING))
    private val savedPlaces = mutableListOf<PlaceEntity>()
    private val extracted = mutableMapOf<String, List<ExtractedPlace>>()

    private val store = PostOutcomeStore(
        savedPostRepository = object : SavedPostRepository by unused() {
            override suspend fun findById(id: String) = posts[id]
            override suspend fun updateStatus(id: String, status: ResolveStatus, unresolvedReason: UnresolvedReason?) {
                posts[id]?.let { posts[id] = it.copy(status = status, unresolvedReason = unresolvedReason) }
            }
            override suspend fun deleteByIds(ids: List<String>) {
                ids.forEach(posts::remove)
            }
        },
        placeRepository = object : PlaceRepository by unused() {
            override suspend fun save(place: PlaceEntity): String {
                savedPlaces += place
                return place.id
            }
            override suspend fun linkPostToPlace(postId: String, placeId: String) = Unit
        },
        extractedPlaceRepository = object : ExtractedPlaceRepository by unused() {
            override suspend fun replaceForPost(postId: String, places: List<ExtractedPlace>) {
                extracted[postId] = places
            }
        },
    )

    private val place = ExtractedPlace("소하염", "성수동")

    @Test
    fun `대기 중인 게시물은 자동으로 확정한다`() = runBlocking {
        assertTrue(store.autoResolve("post", place, candidate("1")))

        assertEquals(ResolveStatus.RESOLVED, posts["post"]?.status)
        assertEquals("1", savedPlaces.single().kakaoPlaceId)
    }

    @Test
    fun `사용자가 확정한 게시물은 뒤늦은 자동 매칭이 바꾸지 못한다`() = runBlocking {
        store.confirm("post") {}

        assertFalse(store.autoResolve("post", place, candidate("1")))
        assertFalse(store.needsReview("post", listOf(place)))
        assertFalse(store.unresolved("post", UnresolvedReason.NETWORK_ERROR))

        assertEquals(ResolveStatus.RESOLVED, posts["post"]?.status)
        assertTrue(savedPlaces.isEmpty())
        assertEquals(emptyList<ExtractedPlace>(), extracted["post"])
    }

    @Test
    fun `지운 게시물의 가게는 저장하지 않는다`() = runBlocking {
        store.delete(listOf("post"))

        assertFalse(store.autoResolve("post", place, candidate("1")))

        assertTrue(savedPlaces.isEmpty())
        assertNull(posts["post"])
    }

    @Test
    fun `사용자가 저장하는 도중에 끝난 자동 매칭도 버린다`() = runBlocking {
        val confirming = CompletableDeferred<Unit>()
        val confirm = async { store.confirm("post") { confirming.await() } }
        yield()
        val auto = async { store.autoResolve("post", place, candidate("1")) }
        yield()
        confirming.complete(Unit)

        confirm.await()
        assertFalse(auto.await())
        assertTrue(savedPlaces.isEmpty())
    }

    private fun post(status: ResolveStatus) = SavedPostEntity(
        id = "post",
        shortcode = "abc",
        instagramUrl = "https://www.instagram.com/p/abc/",
        caption = null,
        thumbnailUrl = null,
        status = status,
        extractedCount = 0,
        createdAt = 0L,
    )

    private inline fun <reified T> unused(): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
            error("${method.name}은 이 테스트에서 부르지 않는다")
        } as T
}
