package com.github.chsssssss.eonje.domain.usecase

import com.github.chsssssss.eonje.data.local.SavedPostEntity
import com.github.chsssssss.eonje.domain.model.ExtractedPlace
import com.github.chsssssss.eonje.domain.model.ResolveStatus
import com.github.chsssssss.eonje.domain.repository.CaptionParsingRepository
import com.github.chsssssss.eonje.domain.repository.SavedPostRepository
import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 동의 없이는 캡처 이미지가 Gemini로 나가지 않는지 확인한다. */
class MatchPostConsentTest {

    private val sent = mutableListOf<String>()

    @Test
    fun `동의가 없으면 이미지를 보내지 않고 그대로 둔다`() = runBlocking {
        // 게시물 조회 말고는 아무것도 부르지 않아야 한다 — 상태를 바꾸면 fake가 실패시킨다.
        assertEquals(MatchPostResult.Done, useCase(agreed = false)("capture"))

        assertTrue(sent.isEmpty())
    }

    @Test
    fun `동의했으면 이미지를 보낸다`() = runBlocking {
        runCatching { useCase(agreed = true)("capture") }

        assertEquals(listOf("file:///capture.jpg"), sent)
    }

    private fun useCase(agreed: Boolean): MatchPostUseCase {
        val posts = object : SavedPostRepository by unused() {
            override suspend fun findById(id: String) = SavedPostEntity(
                id = id,
                shortcode = null,
                instagramUrl = "",
                caption = null,
                thumbnailUrl = "file:///capture.jpg",
                status = ResolveStatus.PENDING,
                extractedCount = 0,
                createdAt = 0,
            )
        }
        val parser = object : CaptionParsingRepository by unused() {
            override suspend fun extractPlacesFromCapture(imageUrl: String): Result<List<ExtractedPlace>> {
                sent += imageUrl
                error("여기까지만 확인한다")
            }
        }
        return MatchPostUseCase(
            savedPostRepository = posts,
            metaLookupRepository = unused(),
            captionParsingRepository = parser,
            searchExtractedPlace = SearchExtractedPlaceUseCase(unused()),
            outcomeStore = PostOutcomeStore(posts, unused(), unused()),
            thumbnailStore = uninitialized(),
            notifier = unused(),
            captureConsent = FakeCaptureConsent(agreed),
            analytics = uninitialized(),
        )
    }

    /** 생성자를 부를 수 없는 클래스의 자리 채우기. 이 테스트에서 쓰이면 안 된다. */
    @Suppress("UNCHECKED_CAST")
    private inline fun <reified T> uninitialized(): T {
        val unsafeClass = Class.forName("sun.misc.Unsafe")
        val unsafe = unsafeClass.getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null)
        return unsafeClass.getMethod("allocateInstance", Class::class.java).invoke(unsafe, T::class.java) as T
    }

    private inline fun <reified T> unused(): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
            error("${method.name}은 이 테스트에서 부르지 않는다")
        } as T
}
