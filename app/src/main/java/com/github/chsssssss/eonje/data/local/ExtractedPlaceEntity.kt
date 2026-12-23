package com.github.chsssssss.eonje.data.local

import androidx.room.Entity

/** 사용자가 골라야 하는 게시물에서 뽑은 가게 하나. 카카오 후보는 저장하지 않고 정리 화면을 열 때 다시 검색한다. */
@Entity(tableName = "extracted_places", primaryKeys = ["postId", "extractionIndex"])
data class ExtractedPlaceEntity(
    val postId: String,
    val extractionIndex: Int,
    val name: String,
    val region: String?,
)
