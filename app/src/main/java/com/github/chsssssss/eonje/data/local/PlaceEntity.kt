package com.github.chsssssss.eonje.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.github.chsssssss.eonje.domain.model.PlaceCandidate
import com.github.chsssssss.eonje.domain.model.ResolveStatus
import java.util.UUID

/**
 * 저장한 장소. 카카오 로컬 API의 응답(상호·주소·좌표·업종)은 저장하면 안 되므로 컬럼 자체를 두지 않는다 —
 * 카카오 값 중에는 장소 ID만 남기고, 화면에 보여줄 값은 앱을 쓰는 동안 PlaceLocator가 다시 검색해서 채운다.
 */
@Entity(tableName = "places", indices = [Index(value = ["kakaoPlaceId"]), Index(value = ["folderId"])])
data class PlaceEntity(
    @PrimaryKey val id: String,
    /** 게시물에서 뽑은 상호명이나 사용자가 입력한 검색어. */
    val name: String?,
    /** 게시물에서 뽑은 지역. 직접 추가한 장소는 null. */
    val region: String?,
    /** 저장할 때 이 장소를 찾아낸 검색어. null이면 v9 이전에 저장돼 [name]이 아직 카카오 상호인 장소다(LegacyPlaceCleaner). */
    val searchQuery: String?,
    val kakaoPlaceId: String?,
    val memo: String?,
    val status: ResolveStatus,
    val createdAt: Long,
    val resolvedAt: Long?,
    // null이면 미분류. 폴더는 장소당 하나만 가질 수 있다(다대다 아님).
    val folderId: String? = null,
) {
    companion object {
        /** 고른 [candidate]에서는 장소 ID와 검색어만 가져온다. [name]·[region]에 카카오 응답 값을 넣지 말 것. */
        fun resolved(candidate: PlaceCandidate, name: String, region: String?): PlaceEntity {
            val now = System.currentTimeMillis()
            return PlaceEntity(
                id = UUID.randomUUID().toString(),
                name = name,
                region = region,
                searchQuery = candidate.query,
                kakaoPlaceId = candidate.kakaoPlaceId,
                memo = null,
                status = ResolveStatus.RESOLVED,
                createdAt = now,
                resolvedAt = now,
            )
        }
    }
}
