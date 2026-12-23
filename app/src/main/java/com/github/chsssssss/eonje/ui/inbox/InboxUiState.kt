package com.github.chsssssss.eonje.ui.inbox

data class InboxUiState(
    val items: List<InboxItem> = emptyList(),
    val isLoading: Boolean = true,
    val staleItemIds: List<String> = emptyList(),
    val showCleanupDialog: Boolean = false,
    val pendingDeleteId: String? = null,
    /** 동의를 받으면 가게를 찾을 캡처. null이 아니면 동의 다이얼로그를 띄운다. */
    val consentPostId: String? = null,
)

/** 사용자가 이 게시물에 무엇을 하면 되는지 — 정리함은 이 순서대로 묶어서 보여준다. */
enum class InboxItemState {
    /** 가게 후보가 있어서 고르기만 하면 된다. */
    NEEDS_CHOICE,

    /** 자동으로 찾지 못했다. 다시 찾거나 직접 검색해야 한다. */
    NOT_FOUND,

    /** 이미지를 보내도 된다는 동의가 없어서 찾기를 시작하지 않은 캡처. */
    NOT_STARTED,

    /** 아직 찾는 중이라 기다리면 된다. */
    SEARCHING,
}

data class InboxItem(
    val id: String,
    /** 캡션 첫 줄. 캡션을 못 받아온 게시물은 null. */
    val title: String?,
    val relativeTime: String,
    val state: InboxItemState,
    val extractedCount: Int = 0,
    val isNetworkError: Boolean = false,
    val thumbnailUrl: String? = null,
    val isCapture: Boolean = false,
)
