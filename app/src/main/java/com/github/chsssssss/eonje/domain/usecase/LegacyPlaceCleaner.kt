package com.github.chsssssss.eonje.domain.usecase

import com.github.chsssssss.eonje.data.local.PlaceEntity
import com.github.chsssssss.eonje.domain.model.PlaceCandidate
import com.github.chsssssss.eonje.domain.repository.KakaoLocalRepository
import com.github.chsssssss.eonje.domain.repository.PlaceRepository
import com.github.chsssssss.eonje.domain.repository.SavedPostRepository
import com.github.chsssssss.eonje.domain.util.nameInCaption
import com.github.chsssssss.eonje.domain.util.regionInCaption
import javax.inject.Inject
import javax.inject.Singleton

/**
 * v9 이전에 저장한 장소의 이름은 카카오 상호 그대로다. 연결된 게시물의 캡션에 가게 이름이 적혀 있으면 그 표기로 바꾼다.
 * 바꾼 이름으로 검색해 같은 장소가 나올 때만 저장한다 — 확인 없이 바꾸면 지도에서 가게를 잃을 수 있다.
 * 캡션에 이름이 없거나 게시물 없이 직접 추가한 장소는 그대로 둔다.
 */
@Singleton
class LegacyPlaceCleaner @Inject constructor(
    private val placeRepository: PlaceRepository,
    private val savedPostRepository: SavedPostRepository,
    private val kakaoLocalRepository: KakaoLocalRepository,
) {
    // 못 바꾼 장소를 화면을 열 때마다 다시 검색하지 않는다.
    private val attemptedIds = mutableSetOf<String>()

    suspend fun clean(places: List<PlaceEntity>, lookups: Map<String, PlaceLookup>) {
        for (place in places) {
            if (place.searchQuery != null) continue
            val found = lookups[place.id] as? PlaceLookup.Found ?: continue
            if (attemptedIds.add(place.id)) rename(place, found.candidate)
        }
    }

    private suspend fun rename(place: PlaceEntity, candidate: PlaceCandidate) {
        val captions = savedPostRepository.findByIds(placeRepository.postIdsForPlace(place.id)).mapNotNull { it.caption }
        for (caption in captions) {
            val name = nameInCaption(candidate.name, caption) ?: continue
            val region = regionInCaption(candidate, caption)
            for (query in listOf(listOfNotNull(region, name).joinToString(" "), name).distinct()) {
                val results = kakaoLocalRepository.searchPlaces(query).getOrNull().orEmpty()
                if (results.any { it.kakaoPlaceId == place.kakaoPlaceId }) {
                    placeRepository.updateName(place.id, name, region, query)
                    return
                }
            }
        }
    }
}
