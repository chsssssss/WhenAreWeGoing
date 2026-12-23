package com.github.chsssssss.eonje.domain.usecase

import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.github.chsssssss.eonje.data.worker.CaptionParsingWorker
import com.github.chsssssss.eonje.domain.model.ResolveStatus
import com.github.chsssssss.eonje.domain.repository.SavedPostRepository
import javax.inject.Inject

/** 공유받은 게시물을 자동 매칭(F2)에 넘기는 창구. */
interface MatchQueue {
    fun schedule(postId: String)

    /** 못 찾고 끝난 게시물을 처음 공유했을 때처럼 다시 찾는다. */
    suspend fun retry(postId: String)
}

/** 게시물별 자동 매칭(F2) 작업을 예약·재시도·취소한다. 같은 게시물의 작업이 동시에 둘 이상 돌지 않는다. */
class PostMatchScheduler @Inject constructor(
    private val repository: SavedPostRepository,
    private val workManager: WorkManager,
) : MatchQueue {
    override fun schedule(postId: String) {
        workManager.enqueueUniqueWork(uniqueName(postId), ExistingWorkPolicy.KEEP, CaptionParsingWorker.request(postId))
    }

    override suspend fun retry(postId: String) {
        repository.updateStatus(postId, ResolveStatus.PENDING, unresolvedReason = null)
        schedule(postId)
    }

    /** 사용자가 직접 확정했거나 게시물을 지웠을 때 남은 자동 매칭을 멈춘다. 이미 진행 중인 매칭은 PostOutcomeStore가 막는다. */
    fun cancel(postId: String) {
        workManager.cancelAllWorkByTag(postId)
    }

    private fun uniqueName(postId: String) = "caption_parsing_$postId"
}
