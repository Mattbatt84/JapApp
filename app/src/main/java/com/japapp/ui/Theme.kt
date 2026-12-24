package com.japapp.ui

import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.japapp.data.ThemeMode
import com.japapp.model.Language

data class HalfPalette(
    val background: List<Color>,
    val text: Color,
    val textSecondary: Color,
    val card: Color,
    val cardBorder: Color,
    val accent: Color,
    val divider: Color,
)

fun halfPalette(language: Language, mode: ThemeMode): HalfPalette {
    val dark = mode == ThemeMode.DARK
    return when (language) {
        Language.JAPANESE -> if (dark) {
            HalfPalette(
                background = listOf(Color(0xFF4C2784), Color(0xFF2F1A55)),
                text = Color(0xFFF8F5FF),
                textSecondary = Color(0xFFDDD0F7),
                card = Color(0x24FFFFFF),
                cardBorder = Color(0x45FFFFFF),
                accent = Color(0xFFD8C7FF),
                divider = Color(0x55FFFFFF),
            )
        } else {
            HalfPalette(
                background = listOf(Color(0xFFE9DDFB), Color(0xFFD3BDF2)),
                text = Color(0xFF1E1238),
                textSecondary = Color(0xFF4B3A6E),
                card = Color(0xD9FFFFFF),
                cardBorder = Color(0x33000000),
                accent = Color(0xFF6D28D9),
                divider = Color(0x554B3A6E),
            )
        }

        Language.ENGLISH -> if (dark) {
            HalfPalette(
                background = listOf(Color(0xFF144A8C), Color(0xFF0A2A56)),
                text = Color(0xFFF3F8FF),
                textSecondary = Color(0xFFC7DDF7),
                card = Color(0x24FFFFFF),
                cardBorder = Color(0x45FFFFFF),
                accent = Color(0xFFBFDBFE),
                divider = Color(0x55FFFFFF),
            )
        } else {
            HalfPalette(
                background = listOf(Color(0xFFDCEAFE), Color(0xFFB7D4F8)),
                text = Color(0xFF0B2242),
                textSecondary = Color(0xFF29496F),
                card = Color(0xD9FFFFFF),
                cardBorder = Color(0x33000000),
                accent = Color(0xFF1D4ED8),
                divider = Color(0x5529496F),
            )
        }

        Language.AUSSIE -> if (dark) {
            HalfPalette(
                background = listOf(Color(0xFF155E3A), Color(0xFF0A3A22)),
                text = Color(0xFFFFF7E6),
                textSecondary = Color(0xFFD9F99D),
                card = Color(0x26FFFFFF),
                cardBorder = Color(0x4DFFFFFF),
                accent = Color(0xFFFDE68A),
                divider = Color(0x55FFFFFF),
            )
        } else {
            HalfPalette(
                background = listOf(Color(0xFFE7F5EC), Color(0xFFC8E6D2)),
                text = Color(0xFF0D2A1A),
                textSecondary = Color(0xFF305B41),
                card = Color(0xD9FFFFFF),
                cardBorder = Color(0x33000000),
                accent = Color(0xFF92400E),
                divider = Color(0x55305B41),
            )
        }

        Language.DUTCH -> if (dark) {
            HalfPalette(
                background = listOf(Color(0xFF9A3412), Color(0xFF5B1A0A)),
                text = Color(0xFFFFF7ED),
                textSecondary = Color(0xFFFED7AA),
                card = Color(0x26FFFFFF),
                cardBorder = Color(0x4DFFFFFF),
                accent = Color(0xFFFDBA74),
                divider = Color(0x55FFFFFF),
            )
        } else {
            HalfPalette(
                background = listOf(Color(0xFFFFF1E0), Color(0xFFFFDCB8)),
                text = Color(0xFF3B1A0A),
                textSecondary = Color(0xFF7C3A1D),
                card = Color(0xD9FFFFFF),
                cardBorder = Color(0x33000000),
                accent = Color(0xFFC2410C),
                divider = Color(0x557C3A1D),
            )
        }
    }
}

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9B7BF7),
    onPrimary = Color(0xFF14092B),
    primaryContainer = Color(0xFF3A2868),
    onPrimaryContainer = Color(0xFFEDE4FF),
    secondary = Color(0xFF7DB7FF),
    onSecondary = Color(0xFF04213F),
    secondaryContainer = Color(0xFF1E3B63),
    onSecondaryContainer = Color(0xFFDCEBFF),
    background = Color(0xFF0A1526),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF0F1D31),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF182A43),
    onSurfaceVariant = Color(0xFFC1CEDF),
    outline = Color(0xFF3B4D67),
    outlineVariant = Color(0xFF2A3A52),
    error = Color(0xFFFF8A8A),
    onError = Color(0xFF3A0505),
    errorContainer = Color(0xFF5C1A1A),
    onErrorContainer = Color(0xFFFFDADA),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF6D28D9),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEBDDFF),
    onPrimaryContainer = Color(0xFF2B1553),
    secondary = Color(0xFF1D4ED8),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE8FF),
    onSecondaryContainer = Color(0xFF0A2550),
    background = Color(0xFFF3F5FA),
    onBackground = Color(0xFF10203A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF10203A),
    surfaceVariant = Color(0xFFE9EEF6),
    onSurfaceVariant = Color(0xFF45546B),
    outline = Color(0xFFB4C0D2),
    outlineVariant = Color(0xFFD5DDE9),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

@Composable
fun JapAppTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val colors = if (mode == ThemeMode.DARK) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors,
        typography = Typography(),
        content = content,
    )
}
