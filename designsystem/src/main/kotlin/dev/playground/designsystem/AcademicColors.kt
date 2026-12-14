package dev.playground.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** Paleta "Academic Excellence": vermelho institucional sobre neutros em camadas. */
internal val AcademicColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF7E0009),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA31A1A),
    onPrimaryContainer = Color(0xFFFFB4AC),
    inversePrimary = Color(0xFFFFB4AB),
    secondary = Color(0xFF5F5E5E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE4E2E1),
    onSecondaryContainer = Color(0xFF656464),
    tertiary = Color(0xFF3A3C3C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF515353),
    onTertiaryContainer = Color(0xFFC6C7C7),
    background = Color(0xFFFBF9F8),
    onBackground = Color(0xFF1B1C1C),
    surface = Color(0xFFFBF9F8),
    onSurface = Color(0xFF1B1C1C),
    surfaceVariant = Color(0xFFE4E2E2),
    onSurfaceVariant = Color(0xFF5A413E),
    surfaceTint = Color(0xFFB42724),
    inverseSurface = Color(0xFF303031),
    inverseOnSurface = Color(0xFFF2F0F0),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    outline = Color(0xFF8E706D),
    outlineVariant = Color(0xFFE2BEBA),
    surfaceBright = Color(0xFFFBF9F8),
    surfaceDim = Color(0xFFDBDAD9),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F3F3),
    surfaceContainer = Color(0xFFEFEDED),
    surfaceContainerHigh = Color(0xFFE9E8E7),
    surfaceContainerHighest = Color(0xFFE4E2E2),
    primaryFixed = Color(0xFFFFDAD6),
    primaryFixedDim = Color(0xFFFFB4AB),
    onPrimaryFixed = Color(0xFF410002),
    onPrimaryFixedVariant = Color(0xFF91080F),
    secondaryFixed = Color(0xFFE4E2E1),
    secondaryFixedDim = Color(0xFFC8C6C6),
    onSecondaryFixed = Color(0xFF1B1C1C),
    onSecondaryFixedVariant = Color(0xFF474747),
    tertiaryFixed = Color(0xFFE2E2E2),
    tertiaryFixedDim = Color(0xFFC6C6C7),
    onTertiaryFixed = Color(0xFF1A1C1C),
    onTertiaryFixedVariant = Color(0xFF454747),
)

/**
 * Cores do guia que não têm papel no Material 3 (texto em carvão, campo de
 * formulário, borda de card, divisória de lista e status).
 */
data class AcademicExtraColors(
    val brand: Color = Color(0xFFA31A1A),
    val text: Color = Color(0xFF333333),
    val textMuted: Color = Color(0xFF666666),
    val inputBackground: Color = Color(0xFFF5F5F5),
    val cardBorder: Color = Color(0xFFEDEDED),
    val divider: Color = Color(0xFFF0F0F0),
    val success: Color = Color(0xFF1E7B34),
    val successContainer: Color = Color(0xFFDDF3E2),
    val warning: Color = Color(0xFF8A5A00),
    val warningContainer: Color = Color(0xFFFFEFC7),
    /** Pílula de ação e destaque (tom Brand), diferente do fundo de erro. */
    val brandTint: Color = Color(0xFFF9E3E3),
    /** Botões desabilitados. */
    val disabledContainer: Color = Color(0xFFE4E2E2),
    val disabledContent: Color = Color(0xFF8A8A8A),
)
