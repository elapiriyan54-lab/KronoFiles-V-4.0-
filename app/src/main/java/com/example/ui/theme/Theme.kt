package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

val LocalKronoTokens = staticCompositionLocalOf { KronoLightTokens }

private val KronoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun KronoFilesTheme(
    darkTheme: Boolean = false,
    languageCode: String = "en",
    content: @Composable () -> Unit
) {
    val tokens = if (darkTheme) KronoDarkTokens else KronoLightTokens
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = tokens.accent,
            onPrimary = tokens.onAccent,
            background = tokens.bg,
            onBackground = tokens.textPrimary,
            surface = tokens.surface,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.slot,
            onSurfaceVariant = tokens.textMuted,
            outline = tokens.border,
            error = tokens.destructive,
            onError = tokens.onDestructive
        )
    } else {
        lightColorScheme(
            primary = tokens.accent,
            onPrimary = tokens.onAccent,
            background = tokens.bg,
            onBackground = tokens.textPrimary,
            surface = tokens.surface,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.slot,
            onSurfaceVariant = tokens.textMuted,
            outline = tokens.border,
            error = tokens.destructive,
            onError = tokens.onDestructive
        )
    }

    CompositionLocalProvider(LocalKronoTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildKronoTypography(languageCode),
            shapes = KronoShapes,
            content = content
        )
    }
}

val kronoTokens: KronoThemeTokens
    @Composable
    @ReadOnlyComposable
    get() = LocalKronoTokens.current
