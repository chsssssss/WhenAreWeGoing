package com.github.chsssssss.eonje.domain.usecase

import com.github.chsssssss.eonje.domain.model.ExtractedPlace
import com.github.chsssssss.eonje.domain.model.PlaceCandidate
import com.github.chsssssss.eonje.domain.repository.KakaoLocalRepository
import javax.inject.Inject

/** [isLoose]는 지역까지 맞춘 정확한 결과가 아니라 상호명만으로 느슨하게 건진 결과라는 표시다. */
data class ExtractedPlaceSearch(val candidates: List<PlaceCandidate>, val isLoose: Boolean)

/** 게시물에서 뽑은 가게를 카카오에서 찾는다. 자동 매칭과 정리 화면이 같은 후보를 보게 하려고 한곳에 둔다. */
class SearchExtractedPlaceUseCase @Inject constructor(
    private val kakaoLocalRepository: KakaoLocalRepository,
) {
    suspend operator fun invoke(place: ExtractedPlace): Result<ExtractedPlaceSearch> {
        val region = place.region?.takeIf { it.isNotBlank() }
        val precise = kakaoLocalRepository.searchPlaces(listOfNotNull(region, place.name).joinToString(" "))
        if (region == null || precise.isFailure || precise.getOrNull()?.isNotEmpty() == true) {
            return precise.map { ExtractedPlaceSearch(it, isLoose = false) }
        }

        // 지역과 상호명을 전부 이어붙이면("춘천시 후평동 반마리닭국수 후평점") 카카오가 0건을 주는 일이 잦다.
        // 상호명만으로 다시 찾되, 같은 이름의 다른 도시 가게가 딸려오지 않도록 지역명으로 걸러낸다.
        val regionKeyword = region.substringBefore(' ')
        return kakaoLocalRepository.searchPlaces(place.name)
            .map { candidates ->
                ExtractedPlaceSearch(candidates.filter { it.isIn(regionKeyword) }, isLoose = true)
            }
    }
}
