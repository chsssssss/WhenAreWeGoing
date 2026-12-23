package com.github.chsssssss.eonje.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class EonjePalette(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val border: Color,
    val accent: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val iconMuted: Color,
    val danger: Color,
)

/** 흑백 팔레트 — 화면 바탕과 버튼은 무채색만 쓰고, 색은 폴더 표시와 게시물 사진에만 남긴다. */
val EonjeDarkPalette = EonjePalette(
    background = Color(0xFF121212),
    surface = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFF262626),
    border = Color(0xFF333333),
    accent = Color(0xFFF5F5F5),
    onAccent = Color(0xFF111111),
    textPrimary = Color(0xFFF5F5F5),
    textSecondary = Color(0xFFC4C4C4),
    textMuted = Color(0xFFA0A0A0),
    iconMuted = Color(0xFF8A8A8A),
    danger = Color(0xFFFF8A80),
)

val EonjeLightPalette = EonjePalette(
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF5F5F5),
    border = Color(0xFFE8E8E8),
    accent = Color(0xFF111111),
    onAccent = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF111111),
    textSecondary = Color(0xFF4D4D4D),
    textMuted = Color(0xFF6B6B6B),
    iconMuted = Color(0xFF8A8A8A),
    danger = Color(0xFFC62828),
)

val LocalEonjePalette = staticCompositionLocalOf { EonjeDarkPalette }

/**
 * 기존 호출부(`EonjeColors.textPrimary` 등)를 그대로 두고 라이트/다크를 지원하기 위해
 * 각 색상을 컴포저블 getter로 노출한다 — [EonjeTheme] 안에서만 읽을 수 있다.
 */
object EonjeColors {
    val background: Color @Composable get() = LocalEonjePalette.current.background
    val surface: Color @Composable get() = LocalEonjePalette.current.surface
    val surfaceVariant: Color @Composable get() = LocalEonjePalette.current.surfaceVariant
    val border: Color @Composable get() = LocalEonjePalette.current.border

    val accent: Color @Composable get() = LocalEonjePalette.current.accent
    val onAccent: Color @Composable get() = LocalEonjePalette.current.onAccent

    val textPrimary: Color @Composable get() = LocalEonjePalette.current.textPrimary
    val textSecondary: Color @Composable get() = LocalEonjePalette.current.textSecondary
    val textMuted: Color @Composable get() = LocalEonjePalette.current.textMuted
    val iconMuted: Color @Composable get() = LocalEonjePalette.current.iconMuted

    val danger: Color @Composable get() = LocalEonjePalette.current.danger
}
