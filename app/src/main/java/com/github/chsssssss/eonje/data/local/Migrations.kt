package com.github.chsssssss.eonje.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v10: 카카오 로컬 API 응답을 저장하지 않는다.
 * - places: 주소·좌표·업종을 지운다. 장소 ID가 남아 있어 앱을 열 때 다시 찾을 수 있다. 상호는 사용자가 저장한 가게를
 *   알아보는 유일한 값이라 여기서 지우지 않고, searchQuery를 null로 둬서 LegacyPlaceCleaner가 캡션의 이름으로 바꾸게 한다.
 * - extracted_candidates: 카카오 후보를 버리고, 게시물에서 뽑은 이름만 extracted_places로 옮긴다.
 *
 * 오래된 기기의 SQLite에는 DROP COLUMN이 없어서 새 표를 만들어 옮긴다.
 */
internal val MIGRATION_9_10_STATEMENTS = listOf(
    "CREATE TABLE `places_new` (`id` TEXT NOT NULL, `name` TEXT, `region` TEXT, `searchQuery` TEXT, " +
        "`kakaoPlaceId` TEXT, `memo` TEXT, `status` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
        "`resolvedAt` INTEGER, `folderId` TEXT, PRIMARY KEY(`id`))",
    "INSERT INTO `places_new` (`id`, `name`, `kakaoPlaceId`, `memo`, `status`, `createdAt`, `resolvedAt`, `folderId`) " +
        "SELECT `id`, `name`, `kakaoPlaceId`, `memo`, `status`, `createdAt`, `resolvedAt`, `folderId` FROM `places`",
    "DROP TABLE `places`",
    "ALTER TABLE `places_new` RENAME TO `places`",
    "CREATE INDEX `index_places_kakaoPlaceId` ON `places` (`kakaoPlaceId`)",
    "CREATE INDEX `index_places_folderId` ON `places` (`folderId`)",
    "CREATE TABLE `extracted_places` (`postId` TEXT NOT NULL, `extractionIndex` INTEGER NOT NULL, " +
        "`name` TEXT NOT NULL, `region` TEXT, PRIMARY KEY(`postId`, `extractionIndex`))",
    "INSERT INTO `extracted_places` (`postId`, `extractionIndex`, `name`) " +
        "SELECT `postId`, `extractionIndex`, MIN(`extractedName`) FROM `extracted_candidates` " +
        "GROUP BY `postId`, `extractionIndex`",
    "DROP TABLE `extracted_candidates`",
)

internal val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) = MIGRATION_9_10_STATEMENTS.forEach(db::execSQL)
}
