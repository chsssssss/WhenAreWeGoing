package com.github.chsssssss.eonje.domain.usecase

import com.github.chsssssss.eonje.data.local.PlaceEntity
import com.github.chsssssss.eonje.domain.model.ExtractedPlace
import com.github.chsssssss.eonje.domain.model.PlaceCandidate
import com.github.chsssssss.eonje.domain.model.ResolveStatus
import com.github.chsssssss.eonje.domain.model.UnresolvedReason
import com.github.chsssssss.eonje.domain.repository.ExtractedPlaceRepository
import com.github.chsssssss.eonje.domain.repository.PlaceRepository
import com.github.chsssssss.eonje.domain.repository.SavedPostRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 게시물의 최종 상태를 쓰는 유일한 곳. WorkManager 취소는 바로 멈춘다는 보장이 없어서, 사용자가 확정하거나 지운 뒤에도
 * 자동 매칭이 끝까지 갈 수 있다. 그래서 자동 매칭의 결과는 게시물이 아직 PENDING일 때만 반영하고(false면 버려진 것),
 * 확인과 저장 사이에 사용자의 확정·삭제가 끼어들지 못하게 한 번에 하나씩 처리한다.
 */
@Singleton
class PostOutcomeStore @Inject constructor(
    private val savedPostRepository: SavedPostRepository,
    private val placeRepository: PlaceRepository,
    private val extractedPlaceRepository: ExtractedPlaceRepository,
) {
    private val mutex = Mutex()

    suspend fun autoResolve(postId: String, place: ExtractedPlace, candidate: PlaceCandidate): Boolean =
        ifPending(postId) {
            val placeId = placeRepository.save(PlaceEntity.resolved(candidate, name = place.name, region = place.region))
            placeRepository.linkPostToPlace(postId, placeId)
            savedPostRepository.updateStatus(postId, ResolveStatus.RESOLVED, unresolvedReason = null)
        }

    /** 후보는 저장하지 않는다 — 정리 화면이 열릴 때 같은 이름으로 다시 검색한다. */
    suspend fun needsReview(postId: String, extracted: List<ExtractedPlace>): Boolean = ifPending(postId) {
        extractedPlaceRepository.replaceForPost(postId, extracted)
        savedPostRepository.updateStatus(postId, ResolveStatus.NEEDS_REVIEW, unresolvedReason = null)
    }

    suspend fun unresolved(postId: String, reason: UnresolvedReason): Boolean = ifPending(postId) {
        savedPostRepository.updateStatus(postId, ResolveStatus.UNRESOLVED, reason)
    }

    /** 사용자가 직접 확정했다. 지금 상태와 상관없이 [savePlaces]로 고른 가게를 저장하고 확정한다. */
    suspend fun confirm(postId: String, savePlaces: suspend () -> Unit) = exclusively {
        savePlaces()
        savedPostRepository.updateStatus(postId, ResolveStatus.RESOLVED, unresolvedReason = null)
        extractedPlaceRepository.replaceForPost(postId, emptyList())
    }

    suspend fun delete(postIds: List<String>) = exclusively { savedPostRepository.deleteByIds(postIds) }

    private suspend fun ifPending(postId: String, write: suspend () -> Unit): Boolean = exclusively {
        val isPending = savedPostRepository.findById(postId)?.status == ResolveStatus.PENDING
        if (isPending) write()
        isPending
    }

    // 쓰는 도중 작업이 취소돼 가게만 저장되고 상태는 그대로 남는 일이 없도록 끝까지 마친다.
    private suspend fun <T> exclusively(block: suspend () -> T): T =
        mutex.withLock { withContext(NonCancellable) { block() } }
}
