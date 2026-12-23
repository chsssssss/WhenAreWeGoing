package com.github.chsssssss.eonje.domain.model

/** 카카오 로컬 검색 결과 하나. 화면에 보여주는 동안만 쓰고 저장하지 않는다 — 저장해도 되는 값은 [kakaoPlaceId]와 [query]뿐이다. */
data class PlaceCandidate(
    val kakaoPlaceId: String,
    val name: String,
    val address: String,
    val category: String?,
    val latitude: Double,
    val longitude: Double,
    /** 지번 주소. [address]는 도로명일 때가 많아 "성수동" 같은 동네 이름이 여기에만 있다. */
    val lotAddress: String? = null,
    /** 이 결과를 돌려준 검색어. 같은 검색어로 다시 찾으면 같은 장소가 나온다. */
    val query: String = "",
) {
    /** 도로명·지번 주소 중 어느 쪽이든 [region]이 들어 있으면 그 지역 가게로 본다. */
    fun isIn(region: String): Boolean =
        address.contains(region) || lotAddress.orEmpty().contains(region)
}
