package com.github.chsssssss.eonje.domain.usecase

import com.github.chsssssss.eonje.data.local.SavedPostEntity
import com.github.chsssssss.eonje.data.local.ThumbnailStore
import com.github.chsssssss.eonje.domain.model.ResolveStatus
import com.github.chsssssss.eonje.domain.repository.CaptureConsentRepository
import com.github.chsssssss.eonje.domain.repository.SavedPostRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject

sealed interface SaveSharedCaptureResult {
    data object Saved : SaveSharedCaptureResult
    data object AlreadySaved : SaveSharedCaptureResult
    /** 전에 가게를 못 찾았던 캡처를 다시 공유함 — 새로 저장하지 않고 한 번 더 찾는다. */
    data object Retrying : SaveSharedCaptureResult
    /** 저장은 됐지만 이미지를 Google로 보내도 된다는 동의가 아직 없어서 찾기를 시작하지 않았다. */
    data class NeedsConsent(val postId: String, val isNew: Boolean) : SaveSharedCaptureResult
    /** 이미지가 아니거나 읽을 수 없어서 저장할 것이 없다. */
    data object Unreadable : SaveSharedCaptureResult
}

/**
 * 게시물 링크 대신 캡처 이미지를 저장한다. 공유한 앱이 준 이미지는 공유 화면이 닫히면 읽을 수 없어서,
 * 돌아오기 전에 기기에 복사까지 마친다. 가게를 찾는 일은 링크와 똑같이 백그라운드로 넘긴다.
 */
class SaveSharedCaptureUseCase @Inject constructor(
    private val repository: SavedPostRepository,
    private val thumbnailStore: ThumbnailStore,
    private val matchQueue: MatchQueue,
    private val captureConsent: CaptureConsentRepository,
) {
    suspend operator fun invoke(open: () -> InputStream?): SaveSharedCaptureResult {
        val capture = thumbnailStore.stageCapture(open) ?: return SaveSharedCaptureResult.Unreadable
        try {
            return saveMutex.withLock {
                val isAgreed = captureConsent.isAgreed.value
                val existing = repository.findById(capture.key)
                if (existing != null && existing.status != ResolveStatus.UNRESOLVED) {
                    if (existing.status == ResolveStatus.PENDING) {
                        if (!isAgreed) return@withLock SaveSharedCaptureResult.NeedsConsent(capture.key, isNew = false)
                        // 동의하기 전에 저장해서 찾기를 시작하지 않은 캡처일 수 있다. 이미 찾는 중이면 아무 일도 없다.
                        matchQueue.schedule(capture.key)
                    }
                    return@withLock SaveSharedCaptureResult.AlreadySaved
                }
                if (existing == null) {
                    repository.save(
                        SavedPostEntity(
                            id = capture.key,
                            shortcode = null,
                            instagramUrl = "",
                            caption = null,
                            thumbnailUrl = capture.fileUrl,
                            status = ResolveStatus.PENDING,
                            extractedCount = 0,
                            createdAt = System.currentTimeMillis(),
                        )
                    )
                }
                // 다시 공유한 경우에도 파일을 새로 놓는다 — 기기를 옮긴 뒤처럼 기록만 남고 이미지가 없을 수 있다.
                try {
                    thumbnailStore.commitCapture(capture)
                } catch (e: IOException) {
                    if (existing == null) repository.deleteByIds(listOf(capture.key))
                    return@withLock SaveSharedCaptureResult.Unreadable
                }
                if (!isAgreed) {
                    SaveSharedCaptureResult.NeedsConsent(capture.key, isNew = existing == null)
                } else if (existing == null) {
                    matchQueue.schedule(capture.key)
                    SaveSharedCaptureResult.Saved
                } else {
                    matchQueue.retry(capture.key)
                    SaveSharedCaptureResult.Retrying
                }
            }
        } finally {
            thumbnailStore.discardCapture(capture)
        }
    }

    private companion object {
        val saveMutex = Mutex()
    }
}
