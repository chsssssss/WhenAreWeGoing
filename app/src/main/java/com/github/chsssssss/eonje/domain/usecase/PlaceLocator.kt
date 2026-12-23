package com.github.chsssssss.eonje.domain.usecase

import com.github.chsssssss.eonje.data.local.PlaceEntity
import com.github.chsssssss.eonje.domain.model.PlaceCandidate
import com.github.chsssssss.eonje.domain.repository.KakaoLocalRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 저장한 장소 하나를 카카오에서 다시 찾은 결과. 아직 찾는 중이면 [PlaceLocator.lookups]에 없다. */
sealed interface PlaceLookup {
    data class Found(val candidate: PlaceCandidate) : PlaceLookup

    /** 검색은 됐지만 같은 장소 ID가 없다 — 폐업했거나 이름이 바뀐 경우 등. */
    data object NotFound : PlaceLookup

    /** 네트워크 문제 등으로 검색하지 못했다. 다음 [PlaceLocator.locate] 때 다시 시도한다. */
    data object Failed : PlaceLookup
}

/**
 * 저장한 장소의 상호·주소·좌표를 앱을 쓰는 동안만 메모리에 들고 있는다.
 * 카카오는 로컬 API 응답 저장을 허용하지 않으므로(장소 ID는 가능), 저장해둔 검색어로 다시 검색해 ID가 같은 결과를 쓴다.
 * 사용이 끝나면 [clear]로 버린다 — 언제 버릴지는 MainActivity가 정한다.
 */
@Singleton
class PlaceLocator @Inject constructor(
    private val kakaoLocalRepository: KakaoLocalRepository,
) {
    private val _lookups = MutableStateFlow<Map<String, PlaceLookup>>(emptyMap())

    /** 키는 [PlaceEntity.id]. */
    val lookups: StateFlow<Map<String, PlaceLookup>> = _lookups.asStateFlow()

    /** 아직 못 찾은 장소만 [CHUNK_SIZE]곳씩 나눠 찾는다. 묶음마다 결과를 내보내서 지도에 핀이 차례로 나타난다. */
    suspend fun locate(places: List<PlaceEntity>) {
        val known = _lookups.value
        val pending = places.filter { known[it.id] == null || known[it.id] == PlaceLookup.Failed }
        for ((index, chunk) in pending.chunked(CHUNK_SIZE).withIndex()) {
            val results = coroutineScope {
                chunk.map { place -> async { place.id to lookUp(place) } }.awaitAll()
            }
            _lookups.update { it + results }
            // 한 묶음이 전부 실패하면 오프라인이거나 호출 한도를 넘긴 것이다. 나머지를 마저 불러도 같으니 멈춘다.
            if (results.all { (_, result) -> result == PlaceLookup.Failed }) {
                val skipped = pending.drop((index + 1) * CHUNK_SIZE)
                _lookups.update { current -> current + skipped.map { it.id to PlaceLookup.Failed } }
                return
            }
        }
    }

    /** 방금 검색 결과에서 골라 저장한 장소는 다시 찾지 않는다. */
    fun remember(placeId: String, candidate: PlaceCandidate) {
        _lookups.update { it + (placeId to PlaceLookup.Found(candidate)) }
    }

    fun clear() {
        _lookups.value = emptyMap()
    }

    private suspend fun lookUp(place: PlaceEntity): PlaceLookup {
        val kakaoPlaceId = place.kakaoPlaceId ?: return PlaceLookup.NotFound
        // 저장할 때 쓴 검색어로 먼저 찾고, 검색 순위가 바뀌어 안 나오면 다른 조합으로도 찾아본다.
        val queries = listOfNotNull(
            place.searchQuery,
            listOfNotNull(place.region, place.name).joinToString(" "),
            place.name,
        ).filter { it.isNotBlank() }.distinct()
        for (query in queries) {
            val candidates = kakaoLocalRepository.searchPlaces(query).getOrElse { return PlaceLookup.Failed }
            candidates.firstOrNull { it.kakaoPlaceId == kakaoPlaceId }?.let { return PlaceLookup.Found(it) }
        }
        return PlaceLookup.NotFound
    }

    private companion object {
        const val CHUNK_SIZE = 8
    }
}
