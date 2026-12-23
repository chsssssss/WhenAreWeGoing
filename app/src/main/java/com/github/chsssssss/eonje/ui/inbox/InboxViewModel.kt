package com.github.chsssssss.eonje.ui.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.github.chsssssss.eonje.data.local.SavedPostEntity
import com.github.chsssssss.eonje.data.local.isCapture
import com.github.chsssssss.eonje.data.worker.CaptionParsingWorker
import com.github.chsssssss.eonje.domain.model.ResolveStatus
import com.github.chsssssss.eonje.domain.model.UnresolvedReason
import com.github.chsssssss.eonje.domain.repository.CaptureConsentRepository
import com.github.chsssssss.eonje.domain.repository.SavedPostRepository
import com.github.chsssssss.eonje.domain.usecase.PostMatchScheduler
import com.github.chsssssss.eonje.domain.usecase.PostOutcomeStore
import com.github.chsssssss.eonje.domain.util.RelativeTimeFormatter
import com.github.chsssssss.eonje.domain.util.captionPreview
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val STALE_THRESHOLD_MILLIS = TimeUnit.DAYS.toMillis(30)

@HiltViewModel
class InboxViewModel @Inject constructor(
    private val repository: SavedPostRepository,
    private val postMatchScheduler: PostMatchScheduler,
    private val outcomeStore: PostOutcomeStore,
    private val captureConsent: CaptureConsentRepository,
    workManager: WorkManager,
) : ViewModel() {

    private val showCleanupDialog = MutableStateFlow(false)
    private val pendingDeleteId = MutableStateFlow<String?>(null)
    private val consentPostId = MutableStateFlow<String?>(null)

    // 게시물별 CaptionParsingWorker가 아직 안 끝났으면 그 postId가 여기 들어있다 — 정리함에서 "찾는 중" 표시용.
    private val processingPostIds = workManager
        .getWorkInfosByTagFlow(CaptionParsingWorker.TAG)
        .map { infos -> infos.filter { !it.state.isFinished }.flatMap(WorkInfo::tags).toSet() }

    val uiState: StateFlow<InboxUiState> = combine(
        repository.observeUnresolved(),
        showCleanupDialog,
        pendingDeleteId,
        processingPostIds,
        consentPostId,
    ) { posts, showDialog, deleteId, processingIds, consentId ->
        val staleThreshold = System.currentTimeMillis() - STALE_THRESHOLD_MILLIS
        InboxUiState(
            items = posts.map { it.toInboxItem(isProcessing = it.id in processingIds) },
            isLoading = false,
            staleItemIds = posts.filter { it.createdAt < staleThreshold }.map { it.id },
            showCleanupDialog = showDialog,
            pendingDeleteId = deleteId,
            consentPostId = consentId,
        )
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = InboxUiState(),
        )

    /** 못 찾은 게시물을 처음부터 다시 찾는다. 카드는 "찾는 중" 묶음으로 옮겨간다. */
    fun onRetry(postId: String) {
        val isCapture = uiState.value.items.any { it.id == postId && it.isCapture }
        if (isCapture && !captureConsent.isAgreed.value) {
            consentPostId.update { postId }
            return
        }
        viewModelScope.launch { postMatchScheduler.retry(postId) }
    }

    fun onConsentAgreed() {
        val postId = consentPostId.value ?: return
        consentPostId.update { null }
        captureConsent.setAgreed(true)
        onRetry(postId)
    }

    fun onConsentDeclined() {
        consentPostId.update { null }
    }

    fun onCleanupStaleClick() {
        showCleanupDialog.update { true }
    }

    fun onDismissCleanupDialog() {
        showCleanupDialog.update { false }
    }

    fun onConfirmCleanup() {
        val staleIds = uiState.value.staleItemIds
        if (staleIds.isEmpty()) return
        viewModelScope.launch {
            deletePosts(staleIds)
            showCleanupDialog.update { false }
        }
    }

    fun onDeleteRequested(postId: String) {
        pendingDeleteId.update { postId }
    }

    fun onCancelDelete() {
        pendingDeleteId.update { null }
    }

    fun onConfirmDelete() {
        val postId = pendingDeleteId.value ?: return
        viewModelScope.launch {
            deletePosts(listOf(postId))
            pendingDeleteId.update { null }
        }
    }

    // 찾는 중인 게시물을 지우면 자동 매칭도 멈춘다 — 그러지 않으면 지운 게시물의 가게가 뒤늦게 저장된다.
    private suspend fun deletePosts(postIds: List<String>) {
        postIds.forEach(postMatchScheduler::cancel)
        outcomeStore.delete(postIds)
    }

    private fun SavedPostEntity.toInboxItem(isProcessing: Boolean) = InboxItem(
        id = id,
        title = captionPreview(caption),
        relativeTime = RelativeTimeFormatter.format(createdAt),
        state = when {
            isProcessing -> InboxItemState.SEARCHING
            status == ResolveStatus.NEEDS_REVIEW -> InboxItemState.NEEDS_CHOICE
            isCapture && status == ResolveStatus.PENDING -> InboxItemState.NOT_STARTED
            else -> InboxItemState.NOT_FOUND
        },
        extractedCount = extractedCount,
        isNetworkError = unresolvedReason == UnresolvedReason.NETWORK_ERROR,
        thumbnailUrl = thumbnailUrl,
        isCapture = isCapture,
    )
}
