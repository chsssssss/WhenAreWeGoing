package com.github.chsssssss.eonje.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface ExtractedPlaceDao {
    @Insert
    suspend fun insertAll(places: List<ExtractedPlaceEntity>)

    @Query("SELECT * FROM extracted_places WHERE postId = :postId ORDER BY extractionIndex ASC")
    suspend fun findForPost(postId: String): List<ExtractedPlaceEntity>

    @Query("DELETE FROM extracted_places WHERE postId = :postId")
    suspend fun deleteForPost(postId: String)

    @Transaction
    suspend fun replaceForPost(postId: String, places: List<ExtractedPlaceEntity>) {
        deleteForPost(postId)
        insertAll(places)
    }
}
