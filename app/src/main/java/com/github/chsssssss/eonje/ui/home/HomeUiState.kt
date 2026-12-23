package com.github.chsssssss.eonje.ui.home

import com.github.chsssssss.eonje.data.local.FolderEntity
import com.github.chsssssss.eonje.domain.model.FolderVisuals
import com.github.chsssssss.eonje.domain.model.GeoPoint
import com.github.chsssssss.eonje.domain.model.PlaceCandidate

/** 폴더 탭에서 고를 수 있는 세 가지 필터 — 전체, 미분류, 특정 폴더. */
sealed interface FolderFilter {
    data object All : FolderFilter
    data object Unclassified : FolderFilter
    data class ByFolder(val folderId: String) : FolderFilter
}

/** 저장한 장소의 위치를 카카오에서 다시 찾은 상태. */
enum class LocationStatus { LOADING, FOUND, NOT_FOUND, FAILED }

data class HomePlace(
    val id: String,
    val name: String,
    val category: String,
    val address: String,
    val latitude: Double?,
    val longitude: Double?,
    val locationStatus: LocationStatus = LocationStatus.FOUND,
    val kakaoPlaceId: String? = null,
    val thumbnailUrl: String? = null,
    val folderId: String? = null,
    val folderName: String? = null,
    val folderColor: Int = FolderVisuals.UNCLASSIFIED_COLOR,
    val memo: String = "",
)

data class HomePlacePost(
    val id: String,
    /** 원본 게시물 링크. 캡처 이미지로 저장한 게시물은 null. */
    val url: String?,
    val savedAt: String,
    val thumbnailUrl: String? = null,
)

data class HomeUiState(
    val places: List<HomePlace> = emptyList(),
    val folders: List<FolderEntity> = emptyList(),
    val folderFilter: FolderFilter = FolderFilter.All,
    val searchQuery: String = "",
    val selectedPlaceId: String? = null,
    val selectedPlacePosts: List<HomePlacePost> = emptyList(),
    val currentLocation: GeoPoint? = null,
    val folderPickerForPlaceId: String? = null,
    val showCreateFolderSheet: Boolean = false,
    /** 폴더별 장소 수(키 null은 미분류) — 필터·검색과 무관한 전체 기준. */
    val placeCounts: Map<String?, Int> = emptyMap(),
    /** 필터·검색과 무관하게 저장된 장소가 하나도 없는지 — 빈 상태 안내 카드용. 로딩 중 깜빡이지 않게 기본값은 false. */
    val hasNoSavedPlaces: Boolean = false,
) {
    /** 선택된 장소 — 바텀시트가 목록 모드인지 상세 모드인지도 이 값의 null 여부로 결정된다. */
    val highlighted: HomePlace? get() = places.firstOrNull { it.id == selectedPlaceId }
    val folderPickerForPlace: HomePlace? get() = places.firstOrNull { it.id == folderPickerForPlaceId }
}

/** 검색어로 카카오에서 찾은, 아직 저장하지 않은 가게들. 저장된 가게 검색([HomeUiState.places])과 나란히 보여준다. */
data class NewPlaceSearchState(
    val results: List<PlaceCandidate> = emptyList(),
    val isSearching: Boolean = false,
    val hasError: Boolean = false,
)
