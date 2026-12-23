package com.github.chsssssss.eonje.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        SavedPostEntity::class,
        PlaceEntity::class,
        PostPlaceCrossRef::class,
        ExtractedPlaceEntity::class,
        FolderEntity::class,
    ],
    version = 10,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class EonjeDatabase : RoomDatabase() {
    abstract fun savedPostDao(): SavedPostDao
    abstract fun placeDao(): PlaceDao
    abstract fun postPlaceCrossRefDao(): PostPlaceCrossRefDao
    abstract fun extractedPlaceDao(): ExtractedPlaceDao
    abstract fun folderDao(): FolderDao
}
