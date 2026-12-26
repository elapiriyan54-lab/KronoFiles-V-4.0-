package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * KronoFiles V 4.0 — Locked Reference Palette (52316.jpg style-only).
 * Zero blur / zero backdrop-filter; 100% opaque solid card surfaces with crisp 1dp borders.
 */
@Immutable
data class KronoThemeTokens(
    val topBandStart: Color,
    val topBandMid: Color,
    val topBandEnd: Color,
    val topBarText: Color,
    val bg: Color,
    val heroSurface: Color,
    val heroBorder: Color,
    val heroTextPrimary: Color,
    val heroTextMuted: Color,
    val heroTrackBg: Color,
    val heroSlotBg: Color,
    val surface: Color,
    val slot: Color,
    val border: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val ctaBg: Color,
    val ctaText: Color,
    val dockSurface: Color,
    val dockActivePill: Color,
    val dockActiveText: Color,
    val destructive: Color,
    val onDestructive: Color,
    val isDark: Boolean
)

val KronoLightTokens = KronoThemeTokens(
    topBandStart = Color(0xFF6D93A8),
    topBandMid = Color(0xFF9CB6C6),
    topBandEnd = Color(0xFFDCE5EC),
    topBarText = Color(0xFF12161C),
    bg = Color(0xFFE8EEF3),
    heroSurface = Color(0xFFF7F9FB),
    heroBorder = Color(0xFFCFD9E2),
    heroTextPrimary = Color(0xFF12161C),
    heroTextMuted = Color(0xFF5B6B7B),
    heroTrackBg = Color(0xFFDCE5EC),
    heroSlotBg = Color(0xFFDCE5EC),
    surface = Color(0xFFF7F9FB),
    slot = Color(0xFFDCE5EC),
    border = Color(0xFFCFD9E2),
    textPrimary = Color(0xFF12161C),
    textMuted = Color(0xFF5B6B7B),
    accent = Color(0xFF4A7C9B),
    onAccent = Color(0xFFF7F9FB),
    ctaBg = Color(0xFF12161C),
    ctaText = Color(0xFFF7F9FB),
    dockSurface = Color(0xFFE9EEF5),
    dockActivePill = Color(0xFF12161C),
    dockActiveText = Color(0xFFF7F9FB),
    destructive = Color(0xFFB91C1C),
    onDestructive = Color(0xFFFFFFFF),
    isDark = false
)

val KronoDarkTokens = KronoThemeTokens(
    topBandStart = Color(0xFF050811),
    topBandMid = Color(0xFF182A5A),
    topBandEnd = Color(0xFF3B5BDB),
    topBarText = Color(0xFFF8FAFC),
    bg = Color(0xFF070B14),
    heroSurface = Color(0xFFEEF2F7),
    heroBorder = Color(0xFFCBD5E1),
    heroTextPrimary = Color(0xFF0F172A),
    heroTextMuted = Color(0xFF475569),
    heroTrackBg = Color(0xFFD1DAE6),
    heroSlotBg = Color(0xFFDCE4EF),
    surface = Color(0xFF121A2D),
    slot = Color(0xFF1A2540),
    border = Color(0xFF263554),
    textPrimary = Color(0xFFE6ECF5),
    textMuted = Color(0xFF94A3B8),
    accent = Color(0xFF3B5BDB),
    onAccent = Color(0xFFF8FAFC),
    ctaBg = Color(0xFF0B0F17),
    ctaText = Color(0xFFF8FAFC),
    dockSurface = Color(0xFF101829),
    dockActivePill = Color(0xFFEEF2F7),
    dockActiveText = Color(0xFF0B0F17),
    destructive = Color(0xFFE5737B),
    onDestructive = Color(0xFF1E090B),
    isDark = true
)
