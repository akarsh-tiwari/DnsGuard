package com.example.ui.theme

import androidx.compose.ui.graphics.Color

enum class DnsGuardThemeId(val displayName: String, val tagline: String) {
    TITANIUM("Titanium", "OLED dark + electric cyan"),
    AURORA("Aurora", "Deep midnight + violet/indigo glass"),
    PORCELAIN("Porcelain", "Crisp gallery light + slate accent"),
    TACTICAL("Tactical", "Matte charcoal + radar jade green"),
    VELVET_EMBER("Velvet Ember", "Obsidian + coral & warm gold")
}

data class DnsGuardPalette(
    val id: DnsGuardThemeId,
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val danger: Color,
    val warning: Color,
    val success: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color
)

object DnsGuardPalettes {
    val Titanium = DnsGuardPalette(
        id = DnsGuardThemeId.TITANIUM,
        isDark = true,
        background = Color(0xFF05080F),
        surface = Color(0xFF0E1420),
        surfaceElevated = Color(0xFF162033),
        primary = Color(0xFF00E5FF),
        secondary = Color(0xFF38BDF8),
        tertiary = Color(0xFF2DD4BF),
        danger = Color(0xFFFF4D6D),
        warning = Color(0xFFFFB703),
        success = Color(0xFF10B981),
        textPrimary = Color(0xFFF1F5F9),
        textSecondary = Color(0xFF94A3B8),
        border = Color(0xFF1E293B)
    )

    val Aurora = DnsGuardPalette(
        id = DnsGuardThemeId.AURORA,
        isDark = true,
        background = Color(0xFF09071A),
        surface = Color(0xFF14112B),
        surfaceElevated = Color(0xFF201A42),
        primary = Color(0xFFA78BFA),
        secondary = Color(0xFF818CF8),
        tertiary = Color(0xFF38BDF8),
        danger = Color(0xFFFB7185),
        warning = Color(0xFFFBBF24),
        success = Color(0xFF34D399),
        textPrimary = Color(0xFFF5F3FF),
        textSecondary = Color(0xFFA5B4FC),
        border = Color(0xFF2E265B)
    )

    val Porcelain = DnsGuardPalette(
        id = DnsGuardThemeId.PORCELAIN,
        isDark = false,
        background = Color(0xFFF6F8FB),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFEDF2F7),
        primary = Color(0xFF0F62FE),
        secondary = Color(0xFF0EA5E9),
        tertiary = Color(0xFF0D9488),
        danger = Color(0xFFE11D48),
        warning = Color(0xFFD97706),
        success = Color(0xFF059669),
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF475569),
        border = Color(0xFFE2E8F0)
    )

    val Tactical = DnsGuardPalette(
        id = DnsGuardThemeId.TACTICAL,
        isDark = true,
        background = Color(0xFF0A0D0C),
        surface = Color(0xFF121815),
        surfaceElevated = Color(0xFF1B241F),
        primary = Color(0xFF10F59D),
        secondary = Color(0xFF34D399),
        tertiary = Color(0xFF84CC16),
        danger = Color(0xFFEF4444),
        warning = Color(0xFFF59E0B),
        success = Color(0xFF22C55E),
        textPrimary = Color(0xFFECFDF5),
        textSecondary = Color(0xFF86A797),
        border = Color(0xFF22332A)
    )

    val VelvetEmber = DnsGuardPalette(
        id = DnsGuardThemeId.VELVET_EMBER,
        isDark = true,
        background = Color(0xFF0D0809),
        surface = Color(0xFF191012),
        surfaceElevated = Color(0xFF26171B),
        primary = Color(0xFFFF6B57),
        secondary = Color(0xFFFFB74D),
        tertiary = Color(0xFFF472B6),
        danger = Color(0xFFFF3B5C),
        warning = Color(0xFFFBBF24),
        success = Color(0xFF2DD4BF),
        textPrimary = Color(0xFFFFF5F2),
        textSecondary = Color(0xFFCBB2AE),
        border = Color(0xFF382025)
    )

    val all: List<DnsGuardPalette> = listOf(Titanium, Aurora, Porcelain, Tactical, VelvetEmber)

    fun byId(id: DnsGuardThemeId): DnsGuardPalette = when (id) {
        DnsGuardThemeId.TITANIUM -> Titanium
        DnsGuardThemeId.AURORA -> Aurora
        DnsGuardThemeId.PORCELAIN -> Porcelain
        DnsGuardThemeId.TACTICAL -> Tactical
        DnsGuardThemeId.VELVET_EMBER -> VelvetEmber
    }
}
