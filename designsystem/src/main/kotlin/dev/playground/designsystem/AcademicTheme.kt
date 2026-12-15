package dev.playground.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalExtraColors = staticCompositionLocalOf { AcademicExtraColors() }
private val LocalSpacing = staticCompositionLocalOf { AcademicSpacing() }

/**
 * Tema do playground (design "Academic Excellence"). Envolve o MaterialTheme,
 * então componentes Material já saem com cores, fonte e cantos certos, e
 * expõe os tokens extras do guia por [AcademicTheme.colors] e [AcademicTheme.spacing].
 */
@Composable
fun AcademicTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalExtraColors provides AcademicExtraColors(),
        LocalSpacing provides AcademicSpacing(),
    ) {
        MaterialTheme(
            colorScheme = AcademicColorScheme,
            typography = AcademicTypography,
            shapes = AcademicShapes,
            content = content,
        )
    }
}

/** Tokens do tema que o Material 3 não tem. Só valem dentro da função `AcademicTheme { }`. */
object AcademicTheme {
    /** Cores extras (marca, texto suave, sucesso, alerta...). */
    val colors: AcademicExtraColors
        @Composable @ReadOnlyComposable
        get() = LocalExtraColors.current

    /** Espaçamentos padronizados. */
    val spacing: AcademicSpacing
        @Composable @ReadOnlyComposable
        get() = LocalSpacing.current

    /** Forma de pílula (cantos totalmente arredondados). */
    val pill: RoundedCornerShape get() = PillShape
}
