package com.github.chsssssss.eonje.ui.resolve

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.chsssssss.eonje.data.analytics.Events
import com.github.chsssssss.eonje.data.local.ExtractedCandidateEntity
import com.github.chsssssss.eonje.data.local.PlaceEntity
import com.github.chsssssss.eonje.domain.model.PlaceCandidate
import com.github.chsssssss.eonje.domain.model.ResolveStatus
import com.github.chsssssss.eonje.domain.repository.ExtractedCandidateRepository
import com.github.chsssssss.eonje.domain.repository.FolderRepository
import com.github.chsssssss.eonje.domain.repository.KakaoLocalRepository
import com.github.chsssssss.eonje.domain.repository.PlaceRepository
import com.github.chsssssss.eonje.domain.repository.SavedPostRepository
import com.github.chsssssss.eonje.domain.usecase.PostMatchScheduler
import com.github.chsssssss.eonje.domain.util.RelativeTimeFormatter
import com.github.chsssssss.eonje.domain.util.captionPreview
import com.github.chsssssss.eonje.ui.navigation.EonjeDestinations
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.logEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ResolveEvent {
    data class Toast(val message: String) : ResolveEvent
    data object NavigateBack : ResolveEvent
    data class OpenUrl(val url: String) : ResolveEvent
}

@HiltViewModel
class ResolveViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val savedPostRepository: SavedPostRepository,
    private val placeRepository: PlaceRepository,
    private val kakaoLocalRepository: KakaoLocalRepository,
    private val extractedCandidateRepository: ExtractedCandidateRepository,
    private val folderRepository: FolderRepository,
    private val postMatchScheduler: PostMatchScheduler,
    private val analytics: FirebaseAnalytics,
) : ViewModel() {

    private val postId: String = checkNotNull(savedStateHandle[EonjeDestinations.RESOLVE_POST_ID_ARG])

    private val _uiState = MutableStateFlow(ResolveUiState(postId = postId))
    val uiState: StateFlow<ResolveUiState> = _uiState.asStateFlow()

    private val queryFlow = MutableStateFlow("")

    private val _events = Channel<ResolveEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val post = savedPostRepository.findById(postId)
            val isMulti = post?.status == ResolveStatus.NEEDS_REVIEW
            _uiState.update {
                it.copy(
                    instagramUrl = post?.instagramUrl.orEmpty(),
                    thumbnailUrl = post?.thumbnailUrl,
                    postTitle = captionPreview(post?.caption),
                    canRetry = post?.status == ResolveStatus.UNRESOLVED,
                    subtitle = post?.let { p -> RelativeTimeFormatter.format(p.createdAt) + " 저장" }.orEmpty(),
                    isLoadingPost = false,
                    isMultiMode = isMulti,
                )
            }
            if (isMulti) {
                // 한 번만 읽는다 — 계속 구독하면 표가 바뀔 때마다 사용자가 고른 내용이 초기화된다.
                val groups = buildGroups(extractedCandidateRepository.observeForPost(postId).first())
                _uiState.update { it.copy(multiGroups = groups) }
            }
        }

        viewModelScope.launch {
            queryFlow.collectLatest { query -> runSearch(query) }
        }

        viewModelScope.launch {
            folderRepository.observeAll().collect { folders ->
                _uiState.update { it.copy(folders = folders) }
            }
        }
    }

    private fun buildGroups(rows: List<ExtractedCandidateEntity>): List<MultiCandidateGroup> {
        val rowsByIndex = rows.groupBy { it.extractionIndex }.toSortedMap()
        return rowsByIndex.map { (index, group) ->
            val sorted = group.sortedBy { it.rank }
            val candidates = sorted.map { it.toPlaceCandidate() }
            MultiCandidateGroup(
                extractionIndex = index,
                extractedName = sorted.first().extractedName,
                candidates = candidates,
                selected = candidates.firstOrNull(),
                checked = candidates.isNotEmpty(),
                // 가게가 하나뿐이면 후보를 비교하는 게 할 일의 전부라 처음부터 펼쳐둔다.
                expanded = rowsByIndex.size == 1 && candidates.size > 1,
            )
        }
    }

    private fun ExtractedCandidateEntity.toPlaceCandidate() = PlaceCandidate(
        kakaoPlaceId = kakaoPlaceId,
        name = name,
        address = address,
        category = category,
        latitude = latitude,
        longitude = longitude,
    )

    // collectLatest에서 부르므로 다음 글자가 들어오면 기다리던 검색은 취소된다(디바운스).
    private suspend fun runSearch(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isEmpty()) {
            _uiState.update { it.copy(results = emptyList(), isSearching = false, hasSearchError = false) }
            return
        }
        _uiState.update { it.copy(isSearching = true, hasSearchError = false) }
        delay(SEARCH_DEBOUNCE_MILLIS)
        val result = kakaoLocalRepository.searchPlaces(query)
        _uiState.update {
            it.copy(results = result.getOrDefault(emptyList()), isSearching = false, hasSearchError = result.isFailure)
        }
    }

    fun onQueryChange(value: String) {
        _uiState.update { it.copy(query = value, selected = null) }
        queryFlow.value = value
    }

    /** 다중 모드에서 직접 검색 시트를 연다. 후보를 바꾸는 경우엔 추출된 이름을 검색어로 채워둔다. */
    fun onOpenSearch(target: SearchTarget) {
        val initialQuery = when (target) {
            SearchTarget.NewGroup -> ""
            is SearchTarget.Group ->
                _uiState.value.multiGroups.firstOrNull { it.extractionIndex == target.extractionIndex }?.extractedName.orEmpty()
        }
        _uiState.update { it.copy(searchTarget = target) }
        onQueryChange(initialQuery)
    }

    fun onDismissSearch() {
        _uiState.update { it.copy(searchTarget = null) }
        onQueryChange("")
    }

    fun onPickSearchResult(candidate: PlaceCandidate) {
        val target = _uiState.value.searchTarget ?: return
        _uiState.update { state ->
            state.copy(
                multiGroups = when (target) {
                    is SearchTarget.Group -> state.multiGroups.map { group ->
                        if (group.extractionIndex == target.extractionIndex) group.withPicked(candidate) else group
                    }
                    SearchTarget.NewGroup -> state.multiGroups + MultiCandidateGroup(
                        extractionIndex = (state.multiGroups.maxOfOrNull { it.extractionIndex } ?: -1) + 1,
                        extractedName = candidate.name,
                        candidates = listOf(candidate),
                        selected = candidate,
                        checked = true,
                    )
                }
            )
        }
        onDismissSearch()
    }

    private fun MultiCandidateGroup.withPicked(candidate: PlaceCandidate) = copy(
        candidates = (listOf(candidate) + candidates).distinctBy { it.kakaoPlaceId },
        selected = candidate,
        checked = true,
        expanded = false,
    )

    /** 처음부터 다시 찾게 맡기고 정리함으로 돌아간다. */
    fun onRetry() {
        viewModelScope.launch {
            postMatchScheduler.retry(postId)
            _events.send(ResolveEvent.Toast("다시 찾고 있어요"))
            _events.send(ResolveEvent.NavigateBack)
        }
    }

    fun onSelectCandidate(candidate: PlaceCandidate) {
        _uiState.update { it.copy(selected = candidate) }
    }

    fun onOpenOriginal() {
        val url = _uiState.value.instagramUrl
        if (url.isBlank()) return
        _events.trySend(ResolveEvent.OpenUrl(url))
    }

    fun onToggleGroupChecked(extractionIndex: Int) {
        _uiState.update { state ->
            state.copy(
                multiGroups = state.multiGroups.map {
                    if (it.extractionIndex == extractionIndex) it.copy(checked = !it.checked) else it
                }
            )
        }
    }

    fun onToggleGroupExpanded(extractionIndex: Int) {
        _uiState.update { state ->
            state.copy(
                multiGroups = state.multiGroups.map {
                    if (it.extractionIndex == extractionIndex) it.copy(expanded = !it.expanded) else it
                }
            )
        }
    }

    fun onSelectMultiCandidate(extractionIndex: Int, candidate: PlaceCandidate) {
        _uiState.update { state ->
            state.copy(
                multiGroups = state.multiGroups.map {
                    if (it.extractionIndex == extractionIndex) {
                        it.copy(selected = candidate, checked = true)
                    } else it
                }
            )
        }
    }

    fun onOpenFolderPicker() {
        _uiState.update { it.copy(showFolderPicker = true) }
    }

    fun onDismissFolderPicker() {
        _uiState.update { it.copy(showFolderPicker = false) }
    }

    fun onSelectFolder(folderId: String?) {
        _uiState.update { it.copy(selectedFolderId = folderId, showFolderPicker = false) }
    }

    fun onCreateFolder(name: String, color: Int) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val folder = folderRepository.create(name, color)
            _uiState.update { it.copy(selectedFolderId = folder.id, showFolderPicker = false) }
        }
    }

    fun onDeleteFolder(folderId: String) {
        viewModelScope.launch {
            folderRepository.delete(folderId)
            if (_uiState.value.selectedFolderId == folderId) {
                _uiState.update { it.copy(selectedFolderId = null) }
            }
        }
    }

    fun onConfirm() {
        val state = _uiState.value
        val places = state.placesToSave
        if (places.isEmpty() || state.isSaving) return

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            postMatchScheduler.cancel(postId)
            val placeIds = places.map { savePlace(it) }
            // 이미 저장돼 있던 가게도 이번에 고른 폴더로 옮긴다. 폴더를 안 골랐으면 원래 폴더를 그대로 둔다.
            state.selectedFolderId?.let { placeRepository.assignFolderToPlaces(placeIds, it) }
            savedPostRepository.updateStatus(postId, ResolveStatus.RESOLVED, unresolvedReason = null)
            extractedCandidateRepository.replaceForPost(postId, emptyList())
            logSaved(state, savedCount = places.size)

            _uiState.update { it.copy(isSaving = false) }
            val message = if (places.size == 1) "${places.first().name} 저장했어요" else "${places.size}곳 저장했어요"
            _events.send(ResolveEvent.Toast(message))
            _events.send(ResolveEvent.NavigateBack)
        }
    }

    private fun logSaved(state: ResolveUiState, savedCount: Int) {
        analytics.logEvent(Events.POST_RESOLVED) { param(Events.Param.SOURCE, Events.Source.MANUAL) }
        if (!state.isMultiMode) return
        analytics.logEvent(Events.MULTI_PLACE_SAVED) {
            param(Events.Param.EXTRACTED_COUNT, state.multiGroups.size.toLong())
            param(Events.Param.SAVED_COUNT, savedCount.toLong())
        }
    }

    private suspend fun savePlace(candidate: PlaceCandidate): String {
        val now = System.currentTimeMillis()
        val placeId = placeRepository.save(
            PlaceEntity(
                id = UUID.randomUUID().toString(),
                name = candidate.name,
                address = candidate.address,
                latitude = candidate.latitude,
                longitude = candidate.longitude,
                kakaoPlaceId = candidate.kakaoPlaceId,
                category = candidate.category,
                memo = null,
                status = ResolveStatus.RESOLVED,
                createdAt = now,
                resolvedAt = now,
            )
        )
        placeRepository.linkPostToPlace(postId, placeId)
        return placeId
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MILLIS = 400L
    }
}
