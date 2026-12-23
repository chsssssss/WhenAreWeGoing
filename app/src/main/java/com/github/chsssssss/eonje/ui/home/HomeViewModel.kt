package com.github.chsssssss.eonje.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.chsssssss.eonje.data.local.FolderEntity
import com.github.chsssssss.eonje.data.local.PlaceEntity
import com.github.chsssssss.eonje.data.local.SavedPostEntity
import com.github.chsssssss.eonje.data.local.isCapture
import com.github.chsssssss.eonje.domain.model.FolderVisuals
import com.github.chsssssss.eonje.domain.model.GeoPoint
import com.github.chsssssss.eonje.domain.model.LocationAvailability
import com.github.chsssssss.eonje.domain.model.PlaceCandidate
import com.github.chsssssss.eonje.domain.repository.FolderRepository
import com.github.chsssssss.eonje.domain.repository.KakaoLocalRepository
import com.github.chsssssss.eonje.domain.repository.LocationRepository
import com.github.chsssssss.eonje.domain.repository.PlaceRepository
import com.github.chsssssss.eonje.domain.repository.SavedPostRepository
import com.github.chsssssss.eonje.domain.usecase.LegacyPlaceCleaner
import com.github.chsssssss.eonje.domain.usecase.PlaceLocator
import com.github.chsssssss.eonje.domain.usecase.PlaceLookup
import com.github.chsssssss.eonje.domain.util.RelativeTimeFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val savedPostRepository: SavedPostRepository,
    private val placeRepository: PlaceRepository,
    private val folderRepository: FolderRepository,
    private val locationRepository: LocationRepository,
    private val kakaoLocalRepository: KakaoLocalRepository,
    private val placeLocator: PlaceLocator,
    private val legacyPlaceCleaner: LegacyPlaceCleaner,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedPlaceId = MutableStateFlow<String?>(null)
    private val currentLocation = MutableStateFlow<GeoPoint?>(null)
    private val folderFilter = MutableStateFlow<FolderFilter>(FolderFilter.All)
    private val folderPickerForPlaceId = MutableStateFlow<String?>(null)
    private val showCreateFolderSheet = MutableStateFlow(false)

    /** 화면이 보일 때마다 하나씩 늘어난다 — 장소의 위치를 다시 찾아야 하는지 확인하라는 신호. */
    private val locateRequests = MutableStateFlow(0)

    private val locationAvailability = MutableStateFlow(LocationAvailability.AVAILABLE)
    private val locationNoticeDismissed = MutableStateFlow(false)

    /** 지도 위 위치 안내 배너 — 위치를 쓸 수 없고 사용자가 닫지 않았을 때만 값이 있다. 지도 상태와 무관해 따로 둔다. */
    val locationNotice: StateFlow<LocationAvailability?> =
        combine(locationAvailability, locationNoticeDismissed) { availability, dismissed ->
            availability.takeUnless { it == LocationAvailability.AVAILABLE || dismissed }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _newPlaceSearch = MutableStateFlow(NewPlaceSearchState())

    /** 같은 검색어로 카카오에서 찾은 새 가게. 디바운스가 있는 독립된 흐름이라 메인 화면 상태와 따로 둔다. */
    val newPlaceSearch: StateFlow<NewPlaceSearchState> = _newPlaceSearch.asStateFlow()

    private val _toastMessages = Channel<String>(Channel.BUFFERED)
    val toastMessages = _toastMessages.receiveAsFlow()

    init {
        viewModelScope.launch {
            searchQuery
                .map { it.trim() }
                .distinctUntilChanged()
                .collectLatest { query -> searchNewPlaces(query) }
        }
        viewModelScope.launch {
            // conflate라 찾는 도중에 목록이 바뀌어도 하던 검색을 버리지 않고, 끝난 뒤 새로 생긴 장소만 마저 찾는다.
            combine(placeRepository.observeAll(), locateRequests) { places, requests -> places.takeIf { requests > 0 } }
                .filterNotNull()
                .conflate()
                .collect { places ->
                    placeLocator.locate(places)
                    legacyPlaceCleaner.clean(places, placeLocator.lookups.value)
                }
        }
    }

    /** 화면이 다시 보일 때마다 호출한다. 못 찾은 장소가 없으면 아무것도 검색하지 않는다. */
    fun refreshPlaceLocations() {
        locateRequests.update { it + 1 }
    }

    // collectLatest라 다음 글자가 들어오면 기다리던 검색은 취소된다(디바운스).
    private suspend fun searchNewPlaces(query: String) {
        if (query.isEmpty()) {
            _newPlaceSearch.value = NewPlaceSearchState()
            return
        }
        _newPlaceSearch.value = NewPlaceSearchState(isSearching = true)
        delay(SEARCH_DEBOUNCE_MILLIS)
        _newPlaceSearch.value = kakaoLocalRepository.searchPlaces(query).fold(
            onSuccess = { found ->
                val savedIds = placeRepository.observeAll().first().mapNotNull { it.kakaoPlaceId }.toSet()
                NewPlaceSearchState(results = found.filterNot { it.kakaoPlaceId in savedIds })
            },
            onFailure = { NewPlaceSearchState(hasError = true) },
        )
    }

    // combine은 인자 5개까지만 받아서, 화면 상태들을 하나로 묶어 한 자리를 차지하게 한다.
    private val viewState: Flow<ViewState> =
        combine(
            selectedPlaceId,
            currentLocation,
            folderPickerForPlaceId,
            showCreateFolderSheet,
            placeLocator.lookups,
        ) { selectedId, location, pickerFor, showCreateFolder, lookups ->
            ViewState(selectedId, location, pickerFor, showCreateFolder, lookups)
        }

    val uiState: StateFlow<HomeUiState> = combine(
        placeRepository.observeAll(),
        searchQuery,
        folderRepository.observeAll(),
        folderFilter,
        viewState,
    ) { places, query, folders, filter, (selectedPlaceId, currentLocation, folderPickerForPlaceId, showCreateFolder, lookups) ->
        val folderFiltered = when (filter) {
            FolderFilter.All -> places
            FolderFilter.Unclassified -> places.filter { it.folderId == null }
            is FolderFilter.ByFolder -> places.filter { it.folderId == filter.folderId }
        }
        val trimmedQuery = query.trim()
        val visiblePlaces = if (trimmedQuery.isEmpty()) {
            folderFiltered
        } else {
            // 검색은 보고 있던 폴더와 상관없이 저장한 가게 전체에서 찾는다.
            places.filter { place ->
                val found = (lookups[place.id] as? PlaceLookup.Found)?.candidate
                listOfNotNull(place.name, place.region, found?.name, found?.category, found?.address, found?.lotAddress)
                    .any { it.contains(trimmedQuery, ignoreCase = true) }
            }
        }
        val foldersById = folders.associateBy { it.id }
        val placesWithPosts = visiblePlaces.map { place ->
            val postIds = placeRepository.postIdsForPlace(place.id)
            place to savedPostRepository.findByIds(postIds)
        }
        val selectedPosts = placesWithPosts
            .firstOrNull { (place, _) -> place.id == selectedPlaceId }
            ?.second.orEmpty()
            .map { it.toHomePlacePost() }

        HomeUiState(
            places = placesWithPosts.map { (place, posts) ->
                place.toHomePlace(
                    thumbnailUrl = posts.firstNotNullOfOrNull { it.thumbnailUrl },
                    folder = foldersById[place.folderId],
                    lookup = lookups[place.id],
                )
            },
            folders = folders,
            folderFilter = filter,
            searchQuery = query,
            selectedPlaceId = selectedPlaceId,
            selectedPlacePosts = selectedPosts,
            currentLocation = currentLocation,
            folderPickerForPlaceId = folderPickerForPlaceId,
            showCreateFolderSheet = showCreateFolder,
            placeCounts = places.groupingBy { it.folderId }.eachCount(),
            hasNoSavedPlaces = places.isEmpty(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onSelectPlace(placeId: String?) {
        selectedPlaceId.value = placeId
    }

    /** 장소 상세 열기 — 필터·검색에 가려 상세가 안 열리는 일이 없도록 둘 다 풀고 선택한다. */
    fun showPlace(placeId: String) {
        searchQuery.value = ""
        folderFilter.value = FolderFilter.All
        selectedPlaceId.value = placeId
    }

    fun onSelectFolderFilter(filter: FolderFilter) {
        folderFilter.value = filter
    }

    /**
     * 화면이 다시 보일 때마다(설정에서 돌아온 경우 포함)와 권한 요청 직후에 호출한다.
     * 위치를 못 쓰면 배너로 안내하고, 지도는 저장된 장소 기준으로 그려진다.
     */
    fun refreshCurrentLocation() {
        val availability = locationRepository.checkAvailability()
        locationAvailability.value = availability
        if (availability != LocationAvailability.AVAILABLE) {
            currentLocation.value = null
            return
        }
        viewModelScope.launch {
            currentLocation.value = locationRepository.getCurrentLocation()
        }
    }

    /** 배너를 닫으면 이번 실행 동안은 다시 띄우지 않는다. */
    fun onDismissLocationNotice() {
        locationNoticeDismissed.value = true
    }

    fun onOpenFolderPicker(placeId: String) {
        folderPickerForPlaceId.value = placeId
    }

    fun onDismissFolderPicker() {
        folderPickerForPlaceId.value = null
    }

    fun onSelectFolder(folderId: String?) {
        val placeId = folderPickerForPlaceId.value ?: return
        folderPickerForPlaceId.value = null
        viewModelScope.launch { placeRepository.assignFolder(placeId, folderId) }
    }

    fun onCreateFolder(name: String, color: Int) {
        if (name.isBlank()) return
        val placeId = folderPickerForPlaceId.value ?: return
        folderPickerForPlaceId.value = null
        viewModelScope.launch {
            val folder = folderRepository.create(name, color)
            placeRepository.assignFolder(placeId, folder.id)
        }
    }

    fun onOpenCreateFolderSheet() {
        showCreateFolderSheet.value = true
    }

    fun onDismissCreateFolderSheet() {
        showCreateFolderSheet.value = false
    }

    fun onCreateEmptyFolder(name: String, color: Int) {
        if (name.isBlank()) return
        viewModelScope.launch {
            folderRepository.create(name, color)
            showCreateFolderSheet.value = false
        }
    }

    fun onDeleteFolder(folderId: String) {
        viewModelScope.launch {
            folderRepository.delete(folderId)
            val filter = folderFilter.value
            if (filter is FolderFilter.ByFolder && filter.folderId == folderId) {
                folderFilter.value = FolderFilter.All
            }
        }
    }

    fun onSaveMemo(placeId: String, memo: String) {
        viewModelScope.launch { placeRepository.updateMemo(placeId, memo) }
    }

    fun onDeletePlace(placeId: String) {
        viewModelScope.launch {
            placeRepository.delete(placeId)
            if (selectedPlaceId.value == placeId) selectedPlaceId.value = null
            _toastMessages.trySend("장소를 삭제했어요")
        }
    }

    /** 게시물 없이 검색 결과를 바로 저장하고 상세를 연다 — 폴더·메모를 이어서 정할 수 있게. */
    fun onSaveNewPlace(candidate: PlaceCandidate) {
        viewModelScope.launch {
            // 이름으로는 사용자가 입력한 검색어를 저장한다(카카오 상호는 저장할 수 없다).
            val placeId = placeRepository.save(PlaceEntity.resolved(candidate, name = candidate.query, region = null))
            placeLocator.remember(placeId, candidate)
            showPlace(placeId)
            _toastMessages.trySend("${candidate.name} 저장했어요")
        }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MILLIS = 400L
    }
}

private data class ViewState(
    val selectedPlaceId: String?,
    val currentLocation: GeoPoint?,
    val folderPickerForPlaceId: String?,
    val showCreateFolderSheet: Boolean,
    val lookups: Map<String, PlaceLookup>,
)

private fun PlaceEntity.toHomePlace(thumbnailUrl: String?, folder: FolderEntity?, lookup: PlaceLookup?): HomePlace {
    val found = (lookup as? PlaceLookup.Found)?.candidate
    return HomePlace(
        id = id,
        name = found?.name ?: name ?: "이름 없는 장소",
        category = found?.category.orEmpty(),
        address = found?.address ?: region.orEmpty(),
        latitude = found?.latitude,
        longitude = found?.longitude,
        locationStatus = when (lookup) {
            null -> LocationStatus.LOADING
            is PlaceLookup.Found -> LocationStatus.FOUND
            PlaceLookup.NotFound -> LocationStatus.NOT_FOUND
            PlaceLookup.Failed -> LocationStatus.FAILED
        },
        kakaoPlaceId = kakaoPlaceId,
        thumbnailUrl = thumbnailUrl,
        folderId = folderId,
        folderName = folder?.name,
        folderColor = folder?.color ?: FolderVisuals.UNCLASSIFIED_COLOR,
        memo = memo.orEmpty(),
    )
}

private fun SavedPostEntity.toHomePlacePost() = HomePlacePost(
    id = id,
    url = instagramUrl.takeUnless { isCapture },
    savedAt = RelativeTimeFormatter.format(createdAt) + " 저장",
    thumbnailUrl = thumbnailUrl,
)
