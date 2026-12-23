package com.github.chsssssss.eonje.domain.usecase

import com.github.chsssssss.eonje.data.local.PlaceEntity
import com.github.chsssssss.eonje.domain.model.PlaceCandidate
import com.github.chsssssss.eonje.domain.model.ResolveStatus
import com.github.chsssssss.eonje.domain.repository.KakaoLocalRepository
import java.io.IOException

/** 검색어별로 정해둔 결과를 돌려준다. */
internal class FakeKakaoLocalRepository(
    private val results: Map<String, List<PlaceCandidate>> = emptyMap(),
) : KakaoLocalRepository {
    val queries = mutableListOf<String>()
    var isOffline = false

    override suspend fun searchPlaces(query: String): Result<List<PlaceCandidate>> {
        queries += query
        if (isOffline) return Result.failure(IOException())
        return Result.success(results[query].orEmpty().map { it.copy(query = query) })
    }
}

internal fun candidate(id: String, name: String = "소하염 성수점") = PlaceCandidate(
    kakaoPlaceId = id,
    name = name,
    address = "서울 성동구 연무장길 45",
    category = null,
    latitude = 37.544,
    longitude = 127.055,
    lotAddress = "서울 성동구 성수동2가 315-1",
)

internal fun savedPlace(id: String, name: String, region: String? = null, searchQuery: String? = name) = PlaceEntity(
    id = id,
    name = name,
    region = region,
    searchQuery = searchQuery,
    kakaoPlaceId = "kakao-$id",
    memo = null,
    status = ResolveStatus.RESOLVED,
    createdAt = 0L,
    resolvedAt = 0L,
)
