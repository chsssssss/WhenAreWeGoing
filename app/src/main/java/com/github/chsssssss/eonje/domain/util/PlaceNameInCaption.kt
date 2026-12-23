package com.github.chsssssss.eonje.domain.util

import com.github.chsssssss.eonje.domain.model.PlaceCandidate

/**
 * [placeName]이 캡션에 적혀 있으면 캡션의 표기 그대로 돌려준다(띄어쓰기 차이는 무시). 게시물엔 지점명을 빼고 적는 일이 많아서
 * "소하염 성수점"이 없으면 "소하염"으로도 찾는다. 없으면 null.
 */
fun nameInCaption(placeName: String, caption: String): String? {
    val words = placeName.split(whitespace).filter { it.isNotEmpty() }
    val withoutBranch = words.dropLast(1).takeIf { it.isNotEmpty() && words.last().endsWith("점") }
    return listOfNotNull(words, withoutBranch).firstNotNullOfOrNull { findIgnoringSpaces(it.joinToString(""), caption) }
}

/** [candidate]의 주소에 나오는 지역 이름 중 캡션에도 적혀 있는 것. 좁은 지역(동 → 구 → 시)부터 찾는다. */
fun regionInCaption(candidate: PlaceCandidate, caption: String): String? =
    listOfNotNull(candidate.lotAddress, candidate.address)
        .flatMap { it.split(whitespace).take(REGION_WORDS).reversed() }
        .map { it.replace(dongNumber, "") } // 성수동2가 → 성수동
        .firstOrNull { word -> word.length >= 2 && word.none(Char::isDigit) && caption.contains(word) }

private fun findIgnoringSpaces(text: String, caption: String): String? {
    if (text.length < 2) return null
    val pattern = text.map { Regex.escape(it.toString()) }.joinToString("\\s*")
    return Regex(pattern, RegexOption.IGNORE_CASE).find(caption)?.value?.replace(whitespace, " ")
}

/** 주소 앞부분의 시·도, 시·군·구, 읍·면·동까지만 지역으로 본다. */
private const val REGION_WORDS = 4

private val whitespace = Regex("\\s+")
private val dongNumber = Regex("\\d+가$")
