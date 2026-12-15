package dev.playground.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.playground.designsystem.AcademicBreakpoints
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.WindowWidthClass

/**
 * Barra superior dos dois apps (canvas: "Sistema · AppTopBar"): [BrandMark] à esquerda,
 * [content] no espaço livre, [actions] à direita e, se houver opções, o menu "⋮" no fim.
 *
 * Cada parte recebe a [WindowWidthClass] da barra para decidir o que mostrar:
 * - Expanded (acima de 840 dp): tudo na linha.
 * - Medium (601 a 840 dp): o conteúdo encolhe e corta com reticências.
 * - Compact (até 600 dp): a marca vira só o quadrado e [secondRow], se houver, aparece
 *   numa segunda linha para o conteúdo não espremer as ações.
 *
 * @param overflow opções do menu "⋮" para a largura dada; lista vazia esconde o botão.
 * @param secondRow segunda linha, mostrada só na largura Compact.
 */
@Composable
fun AppTopBar(
    appName: String,
    modifier: Modifier = Modifier,
    overflow: (WindowWidthClass) -> List<MenuOption> = { emptyList() },
    secondRow: (@Composable (WindowWidthClass) -> Unit)? = null,
    content: @Composable RowScope.(WindowWidthClass) -> Unit = {},
    actions: @Composable RowScope.(WindowWidthClass) -> Unit = {},
) {
    val spacing = AcademicTheme.spacing
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        BoxWithConstraints {
            val widthClass = AcademicBreakpoints.widthClassOf(maxWidth)
            val compact = widthClass == WindowWidthClass.Compact
            Column {
                Row(
                    Modifier.fillMaxWidth().height(AcademicSizes.topBarHeight).padding(horizontal = spacing.stackLg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.stackMd),
                ) {
                    BrandMark(appName = if (compact) null else appName)
                    Row(
                        Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.stackMd),
                    ) { content(widthClass) }
                    actions(widthClass)
                    val options = overflow(widthClass)
                    if (options.isNotEmpty()) OverflowMenuButton(options)
                }
                if (compact && secondRow != null) {
                    Row(Modifier.fillMaxWidth().padding(start = spacing.stackLg, end = spacing.stackLg, bottom = spacing.stackSm)) {
                        secondRow(widthClass)
                    }
                }
                HorizontalDivider(color = AcademicTheme.colors.cardBorder)
            }
        }
    }
}
