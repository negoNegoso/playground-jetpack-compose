package dev.playground.designsystem.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme

/** Tamanho do botão: padrão (12 dp de canto) ou utilitário, menor (8 dp). */
enum class ButtonSize { Default, Small }

/** Ação principal: vermelho institucional, texto branco, sem sombra. */
@Composable
fun PrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: ButtonSize = ButtonSize.Default,
    content: @Composable RowScope.() -> Unit,
) {
    DesktopDensity(size) { Button(
        onClick = onClick,
        enabled = enabled,
        shape = size.shape(),
        contentPadding = size.padding(),
        colors = ButtonDefaults.buttonColors(
            containerColor = AcademicTheme.colors.brand,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = AcademicTheme.colors.disabledContainer,
            disabledContentColor = AcademicTheme.colors.disabledContent,
        ),
        modifier = modifier.heightIn(min = size.minHeight()),
        content = content,
    ) }
}

/** Ação secundária: fundo cinza claro e texto em carvão. */
@Composable
fun SecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: ButtonSize = ButtonSize.Default,
    content: @Composable RowScope.() -> Unit,
) {
    DesktopDensity(size) { Button(
        onClick = onClick,
        enabled = enabled,
        shape = size.shape(),
        contentPadding = size.padding(),
        colors = ButtonDefaults.buttonColors(
            containerColor = AcademicTheme.colors.inputBackground,
            contentColor = AcademicTheme.colors.text,
            disabledContainerColor = AcademicTheme.colors.disabledContainer,
            disabledContentColor = AcademicTheme.colors.disabledContent,
        ),
        modifier = modifier.heightIn(min = size.minHeight()),
        content = content,
    ) }
}

@Composable
private fun ButtonSize.shape() = when (this) {
    ButtonSize.Default -> MaterialTheme.shapes.medium
    ButtonSize.Small -> MaterialTheme.shapes.small
}

private fun ButtonSize.padding() = when (this) {
    ButtonSize.Default -> PaddingValues(horizontal = 16.dp, vertical = 8.dp)
    ButtonSize.Small -> PaddingValues(horizontal = 10.dp, vertical = 4.dp)
}

internal fun ButtonSize.minHeight() = when (this) {
    ButtonSize.Default -> 40.dp
    ButtonSize.Small -> 28.dp
}

/**
 * No desktop o clique é de mouse: o botão utilitário não precisa da área
 * mínima de toque de 48 dp, que deixaria espaços vazios em volta dele.
 */
@Composable
private fun DesktopDensity(size: ButtonSize, content: @Composable () -> Unit) {
    if (size == ButtonSize.Small) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified, content = content)
    } else {
        content()
    }
}
