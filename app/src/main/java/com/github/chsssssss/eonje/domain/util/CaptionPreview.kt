package com.github.chsssssss.eonje.domain.util

/** 캡션에서 목록에 보여줄 한 줄을 고른다 — 해시태그·기호뿐인 줄은 건너뛴다. 보여줄 게 없으면 null. */
fun captionPreview(caption: String?): String? =
    caption.orEmpty()
        .lineSequence()
        .map { line -> line.trim().split(whitespace).filterNot { it.startsWith("#") }.joinToString(" ") }
        .firstOrNull { line -> line.any(Char::isLetterOrDigit) }

private val whitespace = Regex("\\s+")
