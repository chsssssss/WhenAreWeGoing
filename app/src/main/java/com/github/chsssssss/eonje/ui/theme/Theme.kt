package com.github.chsssssss.eonje.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.github.chsssssss.eonje.domain.model.ThemeMode

private fun colorSchemeFrom(palette: EonjePalette, dark: Boolean): ColorScheme {
    return if (dark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.accent,
            onSecondary = palette.onAccent,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceVariant,
            // 지정하지 않으면 다이얼로그·메뉴·시트 바탕에 Material 기본값(보랏빛)이 섞인다.
            surfaceTint = palette.surface,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.surface,
            surfaceContainer = palette.surface,
            surfaceContainerHigh = palette.surface,
            surfaceContainerHighest = palette.surfaceVariant,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            outlineVariant = palette.border,
            error = palette.danger,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.accent,
            onSecondary = palette.onAccent,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceVariant,
            // 지정하지 않으면 다이얼로그·메뉴·시트 바탕에 Material 기본값(보랏빛)이 섞인다.
            surfaceTint = palette.surface,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.surface,
            surfaceContainer = palette.surface,
            surfaceContainerHigh = palette.surface,
            surfaceContainerHighest = palette.surfaceVariant,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            outlineVariant = palette.border,
            error = palette.danger,
        )
    }
}

/** 앱과 같은 Material 3 색 체계 — 홈 화면 위젯(Glance)도 이걸로 라이트/다크 색을 맞춘다. */
fun eonjeColorScheme(dark: Boolean): ColorScheme =
    colorSchemeFrom(if (dark) EonjeDarkPalette else EonjeLightPalette, dark)

/** 사용자가 고른 화면 테마가 지금 다크로 보여야 하는지. */
@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun EonjeTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val palette = if (darkTheme) EonjeDarkPalette else EonjeLightPalette

    CompositionLocalProvider(LocalEonjePalette provides palette) {
        MaterialTheme(
            colorScheme = colorSchemeFrom(palette, darkTheme),
            typography = Typography,
            content = content,
        )
    }
}
