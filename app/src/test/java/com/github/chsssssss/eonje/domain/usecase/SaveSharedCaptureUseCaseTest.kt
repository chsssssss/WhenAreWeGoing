package com.github.chsssssss.eonje.domain.usecase

import com.github.chsssssss.eonje.data.local.DownscaleResult
import com.github.chsssssss.eonje.data.local.FakeCodec
import com.github.chsssssss.eonje.data.local.SavedPostEntity
import com.github.chsssssss.eonje.data.local.ThumbnailPolicy
import com.github.chsssssss.eonje.data.local.ThumbnailStore
import com.github.chsssssss.eonje.data.local.isCapture
import com.github.chsssssss.eonje.domain.model.ResolveStatus
import com.github.chsssssss.eonje.domain.repository.CaptureConsentRepository
import com.github.chsssssss.eonje.domain.repository.SavedPostRepository
import java.io.File
import java.io.InputStream
import java.lang.reflect.Proxy
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SaveSharedCaptureUseCaseTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val dir by lazy { File(temp.root, "thumbnails") }
    private val posts = mutableMapOf<String, SavedPostEntity>()
    private val scheduled = mutableListOf<String>()
    private val retried = mutableListOf<String>()
    private val consent = FakeCaptureConsent(agreed = true)

    @Test
    fun `캡처를 기기에 복사하고 찾기를 시작한다`() = runBlocking {
        assertEquals(SaveSharedCaptureResult.Saved, useCase()(image(1)))

        val post = posts.values.single()
        assertTrue(post.isCapture)
        assertEquals(ResolveStatus.PENDING, post.status)
        assertEquals("file://${File(dir, "${post.id}.jpg").absolutePath}", post.thumbnailUrl)
        assertEquals("임시 파일이 남으면 안 된다", listOf("${post.id}.jpg"), files())
        assertEquals(listOf(post.id), scheduled)
    }

    @Test
    fun `파일은 게시물을 저장한 뒤에 생긴다`() = runBlocking {
        var existedBeforeSave = true
        useCase(onSave = { existedBeforeSave = File(dir, "${it.id}.jpg").exists() })(image(1))

        assertFalse("먼저 생기면 고아 정리가 지울 수 있다", existedBeforeSave)
    }

    @Test
    fun `같은 캡처를 동시에 공유해도 하나만 저장한다`() = runBlocking {
        val useCase = useCase()

        val results = List(4) { async { useCase(image(1)) } }.awaitAll()

        assertEquals(1, results.count { it == SaveSharedCaptureResult.Saved })
        assertEquals(3, results.count { it == SaveSharedCaptureResult.AlreadySaved })
        assertEquals(1, posts.size)
        assertEquals(1, files().size)
    }

    @Test
    fun `다른 캡처는 따로 저장한다`() = runBlocking {
        val useCase = useCase()
        useCase(image(1))
        useCase(image(2))

        assertEquals(2, posts.size)
    }

    @Test
    fun `못 찾았던 캡처를 다시 공유하면 이미지를 되살리고 다시 찾는다`() = runBlocking {
        val useCase = useCase()
        useCase(image(1))
        val post = posts.values.single()
        posts[post.id] = post.copy(status = ResolveStatus.UNRESOLVED)
        File(dir, "${post.id}.jpg").delete()

        assertEquals(SaveSharedCaptureResult.Retrying, useCase(image(1)))

        assertEquals(listOf(post.id), retried)
        assertEquals(listOf("${post.id}.jpg"), files())
        assertEquals(1, posts.size)
    }

    @Test
    fun `동의하기 전에는 저장만 하고 찾기를 시작하지 않는다`() = runBlocking {
        consent.setAgreed(false)
        val useCase = useCase()

        val first = useCase(image(1))
        val post = posts.values.single()
        assertEquals(SaveSharedCaptureResult.NeedsConsent(post.id, isNew = true), first)
        assertEquals(listOf("${post.id}.jpg"), files())
        assertEquals(SaveSharedCaptureResult.NeedsConsent(post.id, isNew = false), useCase(image(1)))

        posts[post.id] = post.copy(status = ResolveStatus.UNRESOLVED)
        assertEquals(SaveSharedCaptureResult.NeedsConsent(post.id, isNew = false), useCase(image(1)))

        posts[post.id] = post.copy(status = ResolveStatus.RESOLVED)
        assertEquals("이미 확정한 캡처는 물을 필요가 없다", SaveSharedCaptureResult.AlreadySaved, useCase(image(1)))

        assertTrue(scheduled.isEmpty())
        assertTrue(retried.isEmpty())
    }

    @Test
    fun `동의한 뒤 다시 공유하면 미뤄둔 찾기를 시작한다`() = runBlocking {
        consent.setAgreed(false)
        val useCase = useCase()
        useCase(image(1))
        consent.setAgreed(true)

        useCase(image(1))

        assertEquals(listOf(posts.keys.single()), scheduled)
    }

    @Test
    fun `읽을 수 없는 이미지는 아무것도 남기지 않는다`() = runBlocking {
        val cases = mapOf<String, suspend () -> SaveSharedCaptureResult>(
            "스트림 없음" to { useCase()({ null }) },
            "권한 없음" to { useCase()({ throw SecurityException() }) },
            "빈 파일" to { useCase()({ ByteArray(0).inputStream() }) },
            "이미지 아님" to { useCase(FakeCodec(probeResult = null))(image(1)) },
            "디코딩 실패" to { useCase(FakeCodec { _, _ -> DownscaleResult.Undecodable })(image(1)) },
            "너무 큼" to { useCase()({ ByteArray(ThumbnailPolicy.MAX_DOWNLOAD_BYTES.toInt() + 1).inputStream() }) },
        )
        for ((name, share) in cases) {
            assertEquals(name, SaveSharedCaptureResult.Unreadable, share())
            assertTrue(name, posts.isEmpty())
            assertTrue(name, files().isEmpty())
        }
    }

    private fun files() = dir.list().orEmpty().toList()

    private fun image(content: Int): () -> InputStream? = { ByteArray(100) { content.toByte() }.inputStream() }

    private fun useCase(codec: FakeCodec = FakeCodec(), onSave: (SavedPostEntity) -> Unit = {}) = SaveSharedCaptureUseCase(
        repository = object : SavedPostRepository by unused() {
            override suspend fun findById(id: String) = posts[id]
            override suspend fun save(post: SavedPostEntity) {
                onSave(post)
                posts[post.id] = post
            }
        },
        thumbnailStore = ThumbnailStore(dir, OkHttpClient(), codec),
        matchQueue = object : MatchQueue {
            override fun schedule(postId: String) {
                scheduled += postId
            }
            override suspend fun retry(postId: String) {
                retried += postId
            }
        },
        captureConsent = consent,
    )

    private inline fun <reified T> unused(): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
            error("${method.name}은 이 테스트에서 부르지 않는다")
        } as T
}

internal class FakeCaptureConsent(agreed: Boolean) : CaptureConsentRepository {
    override val isAgreed = MutableStateFlow(agreed)
    override fun setAgreed(agreed: Boolean) {
        isAgreed.value = agreed
    }
}
