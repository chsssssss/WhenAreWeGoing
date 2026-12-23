package com.github.chsssssss.eonje.domain.repository

import com.github.chsssssss.eonje.data.local.FolderEntity
import kotlinx.coroutines.flow.Flow

interface FolderRepository {
    fun observeAll(): Flow<List<FolderEntity>>

    /** 색을 지정해서 폴더를 만든다. 같은 이름이 이미 있으면 새로 만들지 않고 그 폴더의 색만 바꾼다. */
    suspend fun create(name: String, color: Int): FolderEntity

    /** 폴더를 지우고, 그 폴더에 있던 장소는 전부 미분류로 되돌린다. */
    suspend fun delete(folderId: String)
}
