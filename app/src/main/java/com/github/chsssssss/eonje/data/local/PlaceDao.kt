package com.github.chsssssss.eonje.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(place: PlaceEntity)

    @Query("SELECT * FROM places WHERE kakaoPlaceId = :kakaoPlaceId LIMIT 1")
    suspend fun findByKakaoPlaceId(kakaoPlaceId: String): PlaceEntity?

    @Query("SELECT * FROM places WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): PlaceEntity?

    @Query("SELECT * FROM places ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PlaceEntity>>

    @Query("UPDATE places SET folderId = :folderId WHERE id = :placeId")
    suspend fun updateFolder(placeId: String, folderId: String?)

    @Query("UPDATE places SET folderId = :folderId WHERE id IN (:placeIds)")
    suspend fun updateFolderForPlaces(placeIds: List<String>, folderId: String?)

    @Query("UPDATE places SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolder(folderId: String)

    @Query("UPDATE places SET memo = :memo WHERE id = :placeId")
    suspend fun updateMemo(placeId: String, memo: String?)

    @Query("UPDATE places SET name = :name, region = :region, searchQuery = :searchQuery WHERE id = :placeId")
    suspend fun updateName(placeId: String, name: String, region: String?, searchQuery: String)

    @Query("DELETE FROM places WHERE id = :id")
    suspend fun delete(id: String)
}
