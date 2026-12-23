package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalDnsGuardPalette = staticCompositionLocalOf { DnsGuardPalettes.Titanium }

@Composable
fun DnsGuardTheme(
    themeId: DnsGuardThemeId = DnsGuardThemeId.TITANIUM,
    content: @Composable () -> Unit
) {
    val palette = DnsGuardPalettes.byId(themeId)
    val scheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = Color(0xFF041016),
            secondary = palette.secondary,
            onSecondary = Color(0xFF041016),
            tertiary = palette.tertiary,
            onTertiary = Color(0xFF041016),
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = Color.White,
            secondary = palette.secondary,
            onSecondary = Color.White,
            tertiary = palette.tertiary,
            onTertiary = Color.White,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger,
            onError = Color.White
        )
    }

    CompositionLocalProvider(LocalDnsGuardPalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = DnsGuardTypography,
            content = content
        )
    }
}
