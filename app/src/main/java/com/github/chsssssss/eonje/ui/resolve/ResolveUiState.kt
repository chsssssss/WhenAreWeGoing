package com.github.chsssssss.eonje.ui.resolve

import com.github.chsssssss.eonje.data.local.FolderEntity
import com.github.chsssssss.eonje.domain.model.PlaceCandidate

data class MultiCandidateGroup(
    val extractionIndex: Int,
    val extractedName: String,
    val candidates: List<PlaceCandidate> = emptyList(),
    val selected: PlaceCandidate? = null,
    val checked: Boolean = false,
    val expanded: Boolean = false,
    val region: String? = null,
    val isSearching: Boolean = false,
    val hasSearchError: Boolean = false,
)

/** 저장할 가게. [name]·[region]은 게시물에서 뽑았거나 사용자가 입력한 값이고, [candidate]의 카카오 정보는 저장하지 않는다. */
data class PlaceToSave(val candidate: PlaceCandidate, val name: String, val region: String?)

/** 다중 모드에서 직접 검색으로 고른 가게를 어디에 넣을지. */
sealed interface SearchTarget {
    /** 게시물에 있는데 자동으로 찾지 못한 가게를 새 항목으로 추가한다. */
    data object NewGroup : SearchTarget

    /** 후보 중에 맞는 가게가 없는 항목의 가게를 바꾼다. */
    data class Group(val extractionIndex: Int) : SearchTarget
}

data class ResolveUiState(
    val postId: String = "",
    val instagramUrl: String = "",
    val thumbnailUrl: String? = null,
    /** 링크가 없는 캡처 게시물 — 원본 대신 저장해둔 이미지를 보여준다. */
    val isCapture: Boolean = false,
    val showCapture: Boolean = false,
    /** 캡션 첫 줄. 캡션을 못 받아온 게시물은 null. */
    val postTitle: String? = null,
    val subtitle: String = "",
    val isLoadingPost: Boolean = true,
    val isMultiMode: Boolean = false,
    /** 자동으로 찾다가 실패한 게시물 — "다시 찾기"를 보여준다. */
    val canRetry: Boolean = false,
    // 직접 검색: 단일 모드에선 화면에 바로, 다중 모드에선 [searchTarget]이 있을 때 시트로 보여준다.
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<PlaceCandidate> = emptyList(),
    val hasSearchError: Boolean = false,
    val searchTarget: SearchTarget? = null,
    // 단일 모드에서 고른 가게
    val selected: PlaceCandidate? = null,
    // 다중 모드: 추출된 항목별 후보 + 체크박스
    val multiGroups: List<MultiCandidateGroup> = emptyList(),
    val isSaving: Boolean = false,
    // 폴더: 단일/다중 공통 — 이번에 확정하는 장소(들)에 한 번에 적용된다. null이면 미분류.
    val folders: List<FolderEntity> = emptyList(),
    val selectedFolderId: String? = null,
    val showFolderPicker: Boolean = false,
) {
    val selectedFolder: FolderEntity? get() = folders.firstOrNull { it.id == selectedFolderId }

    /** 저장 버튼을 누르면 저장될 가게들. 두 항목에서 같은 가게를 골랐으면 한 곳으로 센다. */
    val placesToSave: List<PlaceToSave>
        get() = if (isMultiMode) {
            multiGroups.filter { it.checked }
                .mapNotNull { group -> group.selected?.let { PlaceToSave(it, group.extractedName, group.region) } }
                .distinctBy { it.candidate.kakaoPlaceId }
        } else {
            listOfNotNull(selected?.let { PlaceToSave(it, name = it.query, region = null) })
        }
}
