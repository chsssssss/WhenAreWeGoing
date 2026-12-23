package com.github.chsssssss.eonje.domain.model

data class PlaceCandidate(
    val kakaoPlaceId: String,
    val name: String,
    val address: String,
    val category: String?,
    val latitude: Double,
    val longitude: Double,
    /** 지번 주소. [address]는 도로명일 때가 많아 "성수동" 같은 동네 이름이 여기에만 있다. */
    val lotAddress: String? = null,
) {
    /** 도로명·지번 주소 중 어느 쪽이든 [region]이 들어 있으면 그 지역 가게로 본다. */
    fun isIn(region: String): Boolean =
        address.contains(region) || lotAddress.orEmpty().contains(region)
}
