package com.github.chsssssss.eonje.domain.model

/**
 * 폴더 색 팔레트. 지도 마커와 목록·칩의 색 점에 같은 색을 쓴다. 화면 나머지는 무채색이라
 * 폴더 색이 곧 지도 범례 역할을 한다.
 */
object FolderVisuals {
    const val DEFAULT_COLOR = 0xFFE5484D.toInt()

    /** 폴더 아이콘(이모지)은 더 이상 화면에 쓰지 않는다. DB 컬럼(NOT NULL)을 채우는 기본값으로만 남아 있다. */
    const val DEFAULT_ICON = "📍"

    /** 폴더가 없는(미분류) 장소의 색. */
    const val UNCLASSIFIED_COLOR = 0xFF8A8A8A.toInt()

    val colorPalette = listOf(
        0xFFE5484D.toInt(), // 빨강
        0xFFF0862E.toInt(), // 주황
        0xFFE3B008.toInt(), // 노랑
        0xFF2B9A66.toInt(), // 초록
        0xFF12A5B5.toInt(), // 청록
        0xFF2F6FED.toInt(), // 파랑
        0xFF7A52D1.toInt(), // 보라
        0xFFD6408B.toInt(), // 핑크
    )

    /** 새 폴더의 기본 색 — 아직 안 쓴 색을 앞에서부터 고르고, 다 썼으면 처음부터 다시 쓴다. */
    fun nextColor(usedColors: Collection<Int>): Int =
        colorPalette.firstOrNull { it !in usedColors } ?: colorPalette[usedColors.size % colorPalette.size]
}
