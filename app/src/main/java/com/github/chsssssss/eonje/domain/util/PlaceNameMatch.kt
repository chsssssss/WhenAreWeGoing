package com.github.chsssssss.eonje.domain.util

/**
 * 게시물에서 뽑은 이름과 카카오 상호가 같은 가게를 가리킨다고 봐도 되는지. 띄어쓰기·기호·괄호 안 설명은 무시하고,
 * 한쪽에만 지점명이 붙은 차이("소하염"과 "소하염 성수점")까지만 같다고 본다.
 * 확신이 없으면 false — 틀린 가게를 저장하는 것보다 사용자에게 한 번 묻는 편이 낫다.
 */
fun isSamePlaceName(extracted: String, kakaoName: String): Boolean {
    val a = nameWords(extracted)
    val b = nameWords(kakaoName)
    val joinedA = a.joinToString("")
    val joinedB = b.joinToString("")
    if (joinedA.isEmpty() || joinedB.isEmpty()) return false
    return joinedA == joinedB || isBranchOf(b, joinedA) || isBranchOf(a, joinedB)
}

/** [words]가 [baseName] 뒤에 지점명만 더 붙은 이름인지. */
private fun isBranchOf(words: List<String>, baseName: String): Boolean {
    if (!words.last().endsWith("점") || words.last() in notBranchWords) return false
    return (1 until words.size).any { words.take(it).joinToString("") == baseName }
}

private fun nameWords(name: String): List<String> =
    name.replace(parenthesized, " ")
        .lowercase()
        .split(whitespace)
        .map { word -> word.filter(Char::isLetterOrDigit) }
        .filter { it.isNotEmpty() }

private val parenthesized = Regex("\\([^)]*\\)")
private val whitespace = Regex("\\s+")

/** "점"으로 끝나지만 지점이 아니라 업종을 나타내는 말. */
private val notBranchWords = setOf("전문점", "음식점", "백화점", "할인점", "주점", "제과점")
