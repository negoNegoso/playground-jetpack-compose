package dev.playground.designsystem.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.playground.designsystem.AcademicTheme

/**
 * Ação no cabeçalho de um painel (ex.: "Salvar como imagem" no Preview): botão utilitário pequeno.
 *
 * Com [compact] (painel estreito), mostra só o [glyph]; o [label] vira a descrição para leitores de
 * tela e aparece como dica ao passar o mouse. Desativado ([enabled] = false), a dica mostra [hint],
 * que explica o que falta para a ação funcionar (ex.: "Rode o código para ter um preview.").
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PanelActionButton(
    label: String,
    glyph: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    hint: String? = null,
    compact: Boolean = false,
) {
    val tip = when {
        !enabled && hint != null -> hint
        compact -> label
        else -> null
    }
    val button = @Composable {
        SecondaryButton(
            onClick = onClick,
            enabled = enabled,
            size = ButtonSize.Small,
            // Compacto é um quadrado: sem a largura mínima de 58 dp do Material, que empurraria o resto do cabeçalho.
            modifier = if (compact) {
                Modifier.widthIn(min = ButtonSize.Small.minHeight()).semantics { contentDescription = label }
            } else {
                Modifier
            },
        ) {
            if (compact) {
                // O glifo é só visual: o leitor de tela lê o rótulo.
                Text(glyph, style = MaterialTheme.typography.labelLarge, modifier = Modifier.clearAndSetSemantics {})
            } else {
                Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (tip == null) {
        Box(modifier) { button() }
    } else {
        TooltipArea(tooltip = { PanelActionTip(tip) }, modifier = modifier) { button() }
    }
}

/** Balão da dica: fundo carvão e texto branco, para contrastar com o cabeçalho claro. */
@Composable
private fun PanelActionTip(text: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = AcademicTheme.colors.text,
        contentColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = AcademicTheme.spacing.stackSm, vertical = AcademicTheme.spacing.stackXs),
        )
    }
}
