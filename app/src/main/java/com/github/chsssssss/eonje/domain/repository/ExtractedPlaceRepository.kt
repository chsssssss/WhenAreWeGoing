package com.github.chsssssss.eonje.domain.repository

import com.github.chsssssss.eonje.domain.model.ExtractedPlace

/** 자동으로 확정하지 못한 게시물에서 뽑은 가게 이름들. */
interface ExtractedPlaceRepository {
    suspend fun findForPost(postId: String): List<ExtractedPlace>
    suspend fun replaceForPost(postId: String, places: List<ExtractedPlace>)
}
