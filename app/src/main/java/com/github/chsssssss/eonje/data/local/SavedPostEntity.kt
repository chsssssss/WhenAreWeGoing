package com.github.chsssssss.eonje.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.github.chsssssss.eonje.domain.model.ResolveStatus
import com.github.chsssssss.eonje.domain.model.UnresolvedReason

@Entity(tableName = "saved_posts", indices = [Index(value = ["shortcode"])])
data class SavedPostEntity(
    @PrimaryKey val id: String,
    val shortcode: String?,
    val instagramUrl: String,
    val caption: String?,
    val thumbnailUrl: String?,
    val status: ResolveStatus,
    val extractedCount: Int,
    val createdAt: Long,
    val unresolvedReason: UnresolvedReason? = null,
)

/** 링크 대신 캡처 이미지로 공유받은 게시물. 링크와 캡션이 없고, 이미지는 [SavedPostEntity.thumbnailUrl]에 있다. */
val SavedPostEntity.isCapture: Boolean get() = instagramUrl.isBlank()
