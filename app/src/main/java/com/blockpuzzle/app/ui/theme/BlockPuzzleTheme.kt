package com.blockpuzzle.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class BlockPuzzlePalette(
    val isDark: Boolean,
    val background: Color,
    val surfaceCard: Color,
    val cardBorder: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val boardTray: Color,
    val boardWell: Color,
    val emptySlot: Color,
    val badgeBg: Color,
    val badgeText: Color
)

private val LightPalette = BlockPuzzlePalette(
    isDark = false,
    background = Color(0xFFF2F5FA),
    surfaceCard = Color(0xFFFFFFFF),
    cardBorder = Color(0xFFE2E8F0),
    textPrimary = Color(0xFF1E293B),
    textMuted = Color(0xFF64748B),
    accent = Color(0xFF4F46E5),
    accentSoft = Color(0x1F4F46E5),
    boardTray = Color(0xFFFFFFFF),
    boardWell = Color(0xFFE5E9F0),
    emptySlot = Color(0xFFD5DCE6),
    badgeBg = Color(0x2614B8A6),
    badgeText = Color(0xFF0F766E)
)

private val DarkPalette = BlockPuzzlePalette(
    isDark = true,
    background = Color(0xFF121622),
    surfaceCard = Color(0xFF1C2233),
    cardBorder = Color(0xFF2B344D),
    textPrimary = Color(0xFFF1F5F9),
    textMuted = Color(0xFF94A3B8),
    accent = Color(0xFF6366F1),
    accentSoft = Color(0x2E6366F1),
    boardTray = Color(0xFF1C2233),
    boardWell = Color(0xFF101420),
    emptySlot = Color(0xFF171C2B),
    badgeBg = Color(0x292DD4BF),
    badgeText = Color(0xFF5EEAD4)
)

/**
 * Paleta pastel de 5 colores inspirada en el juguete físico clásico.
 * Cada par define (color superior claro, color inferior ligeramente sombreado, color del número).
 */
data class PastelTileStyle(
    val topColor: Color,
    val bottomColor: Color,
    val textColor: Color
)

val PastelTiles = listOf(
    PastelTileStyle(Color(0xFFF7C3C3), Color(0xFFEBB0B0), Color(0xFF241E2E)), // Rosa pastel
    PastelTileStyle(Color(0xFFC1BDF0), Color(0xFFAEA9E6), Color(0xFF241E2E)), // Lila pastel
    PastelTileStyle(Color(0xFFB8E8E8), Color(0xFFA2DBDB), Color(0xFF1E2D30)), // Menta pastel
    PastelTileStyle(Color(0xFFC5DEF4), Color(0xFFB0D0EC), Color(0xFF1C2836)), // Celeste pastel
    PastelTileStyle(Color(0xFFFAE39E), Color(0xFFF2D582), Color(0xFF302816))  // Amarillo pastel
)

val LocalBlockPuzzlePalette = staticCompositionLocalOf { LightPalette }

@Composable
fun BlockPuzzleTheme(
    darkMode: Boolean,
    content: @Composable () -> Unit
) {
    val palette = if (darkMode) DarkPalette else LightPalette
    val materialColors = if (darkMode) {
        darkColorScheme(
            primary = palette.accent,
            background = palette.background,
            surface = palette.surfaceCard,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            background = palette.background,
            surface = palette.surfaceCard,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    }

    CompositionLocalProvider(LocalBlockPuzzlePalette provides palette) {
        MaterialTheme(
            colorScheme = materialColors,
            content = content
        )
    }
}

