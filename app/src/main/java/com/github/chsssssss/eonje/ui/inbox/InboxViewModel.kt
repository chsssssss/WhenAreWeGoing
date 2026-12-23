package com.github.chsssssss.eonje.ui.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.github.chsssssss.eonje.data.local.SavedPostEntity
import com.github.chsssssss.eonje.data.worker.CaptionParsingWorker
import com.github.chsssssss.eonje.domain.model.ResolveStatus
import com.github.chsssssss.eonje.domain.model.UnresolvedReason
import com.github.chsssssss.eonje.domain.repository.SavedPostRepository
import com.github.chsssssss.eonje.domain.usecase.PostMatchScheduler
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
    workManager: WorkManager,
) : ViewModel() {

    private val showCleanupDialog = MutableStateFlow(false)
    private val pendingDeleteId = MutableStateFlow<String?>(null)

    // 게시물별 CaptionParsingWorker가 아직 안 끝났으면 그 postId가 여기 들어있다 — 정리함에서 "찾는 중" 표시용.
    private val processingPostIds = workManager
        .getWorkInfosByTagFlow(CaptionParsingWorker.TAG)
        .map { infos -> infos.filter { !it.state.isFinished }.flatMap(WorkInfo::tags).toSet() }

    val uiState: StateFlow<InboxUiState> = combine(
        repository.observeUnresolved(),
        showCleanupDialog,
        pendingDeleteId,
        processingPostIds,
    ) { posts, showDialog, deleteId, processingIds ->
        val staleThreshold = System.currentTimeMillis() - STALE_THRESHOLD_MILLIS
        InboxUiState(
            items = posts.map { it.toInboxItem(isProcessing = it.id in processingIds) },
            isLoading = false,
            staleItemIds = posts.filter { it.createdAt < staleThreshold }.map { it.id },
            showCleanupDialog = showDialog,
            pendingDeleteId = deleteId,
        )
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = InboxUiState(),
        )

    /** 못 찾은 게시물을 처음부터 다시 찾는다. 카드는 "찾는 중" 묶음으로 옮겨간다. */
    fun onRetry(postId: String) {
        viewModelScope.launch { postMatchScheduler.retry(postId) }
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
            repository.deleteByIds(staleIds)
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
            repository.deleteByIds(listOf(postId))
            pendingDeleteId.update { null }
        }
    }

    private fun SavedPostEntity.toInboxItem(isProcessing: Boolean) = InboxItem(
        id = id,
        title = captionPreview(caption),
        relativeTime = RelativeTimeFormatter.format(createdAt),
        state = when {
            isProcessing -> InboxItemState.SEARCHING
            status == ResolveStatus.NEEDS_REVIEW -> InboxItemState.NEEDS_CHOICE
            else -> InboxItemState.NOT_FOUND
        },
        extractedCount = extractedCount,
        isNetworkError = unresolvedReason == UnresolvedReason.NETWORK_ERROR,
        thumbnailUrl = thumbnailUrl,
    )
}
