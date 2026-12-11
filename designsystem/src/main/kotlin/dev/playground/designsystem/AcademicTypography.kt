package dev.playground.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Hanken Grotesk vai dentro do app (resources/fonts, licença OFL), então o
 * visual é o mesmo em qualquer máquina, mesmo sem internet.
 */
internal val HankenGrotesk: FontFamily = FontFamily(
    bundledFont("HankenGrotesk-Regular", FontWeight.Normal),
    bundledFont("HankenGrotesk-Medium", FontWeight.Medium),
    bundledFont("HankenGrotesk-SemiBold", FontWeight.SemiBold),
    bundledFont("HankenGrotesk-Bold", FontWeight.Bold),
)

private fun bundledFont(name: String, weight: FontWeight) = Font(
    identity = name,
    data = checkNotNull(AcademicTheme::class.java.getResourceAsStream("/fonts/$name.ttf")) {
        "Fonte $name não encontrada nos recursos do app"
    }.use { it.readBytes() },
    weight = weight,
)

private fun style(size: Int, weight: FontWeight, lineHeight: Int, letterSpacing: Double = 0.0) = TextStyle(
    fontFamily = HankenGrotesk,
    fontSize = size.sp,
    fontWeight = weight,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.em,
)

/** Escala do guia (headline-lg … label-md) mapeada nos papéis do Material 3. */
internal val AcademicTypography: Typography = Typography(
    headlineLarge = style(28, FontWeight.Bold, 34, -0.02),
    headlineMedium = style(22, FontWeight.SemiBold, 28),
    headlineSmall = style(18, FontWeight.SemiBold, 24),
    titleLarge = style(22, FontWeight.SemiBold, 28),
    titleMedium = style(18, FontWeight.SemiBold, 24),
    titleSmall = style(14, FontWeight.SemiBold, 18),
    bodyLarge = style(16, FontWeight.Normal, 24),
    bodyMedium = style(14, FontWeight.Normal, 20),
    bodySmall = style(12, FontWeight.Normal, 16),
    labelLarge = style(14, FontWeight.SemiBold, 18),
    labelMedium = style(12, FontWeight.Medium, 16, 0.01),
    labelSmall = style(11, FontWeight.Medium, 14, 0.01),
)
