package com.techwadh.stockfinderpro.core.designsystem

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class ThemeMode(val label: String) {
    SYSTEM("System"), DARK("Dark"), LIGHT("Light"), AMOLED("AMOLED");
    fun isDark(systemDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemDark
        DARK, AMOLED -> true
        LIGHT -> false
    }
    companion object {
        fun fromStorage(value: String?): ThemeMode = entries.firstOrNull { it.name == value } ?: DARK
    }
}

private val Night = darkColorScheme(
    primary = Color(0xFF70E2B2), onPrimary = Color(0xFF003824),
    primaryContainer = Color(0xFF163F35), onPrimaryContainer = Color(0xFFA0F4CD),
    secondary = Color(0xFFA9C8F5), onSecondary = Color(0xFF18304F),
    secondaryContainer = Color(0xFF23364E), onSecondaryContainer = Color(0xFFD9E8FF),
    background = Color(0xFF0B1018), onBackground = Color(0xFFE8EFF8),
    surface = Color(0xFF111A26), onSurface = Color(0xFFE8EFF8),
    surfaceVariant = Color(0xFF223041), onSurfaceVariant = Color(0xFFAFBFD1),
    surfaceContainerLowest = Color(0xFF090E16), surfaceContainerLow = Color(0xFF131E2A),
    surfaceContainer = Color(0xFF182331), surfaceContainerHigh = Color(0xFF202D3D), surfaceContainerHighest = Color(0xFF2A394B),
    outline = Color(0xFF899CB1), outlineVariant = Color(0xFF304154)
)
private val Day = lightColorScheme(
    primary = Color(0xFF006B4C), onPrimary = Color.White,
    primaryContainer = Color(0xFFB2F2D4), onPrimaryContainer = Color(0xFF003824),
    secondary = Color(0xFF3E5F91), secondaryContainer = Color(0xFFD8E6FF),
    onSecondaryContainer = Color(0xFF173052),
    background = Color(0xFFF6F8FC), onBackground = Color(0xFF162334),
    surface = Color.White, onSurface = Color(0xFF162334),
    surfaceVariant = Color(0xFFE2E9F1), onSurfaceVariant = Color(0xFF45576B),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF0F4F9),
    surfaceContainer = Color(0xFFEBF0F6), surfaceContainerHigh = Color(0xFFE1E9F3), surfaceContainerHighest = Color(0xFFD7E2EE),
    outline = Color(0xFF657689), outlineVariant = Color(0xFFCDD7E3)
)
private val Black = Night.copy(
    background = Color.Black, surface = Color(0xFF080C10),
    surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF0C1016),
    surfaceContainer = Color(0xFF10161D), surfaceContainerHigh = Color(0xFF17212B), surfaceContainerHighest = Color(0xFF222F3D)
)

@Composable
fun StockFinderTheme(mode: ThemeMode, dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = when {
        mode == ThemeMode.AMOLED -> Black
        dark -> Night
        else -> Day
    }, typography=PremiumTokens.typography, shapes=PremiumTokens.shapes, content = content)
}
