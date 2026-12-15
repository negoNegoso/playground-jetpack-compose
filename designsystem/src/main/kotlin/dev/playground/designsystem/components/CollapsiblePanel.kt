package dev.playground.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.playground.designsystem.AcademicTheme

/**
 * Para que lado o painel recolhe. Define a seta do botão e o formato da faixa:
 * [Start] e [End] viram uma faixa vertical (painéis laterais); [Bottom], uma faixa horizontal.
 */
enum class CollapseEdge(internal val hideGlyph: String, internal val showGlyph: String) {
    Start(hideGlyph = "‹", showGlyph = "›"),
    End(hideGlyph = "›", showGlyph = "‹"),
    Bottom(hideGlyph = "▾", showGlyph = "▴"),
}

/**
 * Painel que pode ser recolhido. Aberto: card com cabeçalho e botão de recolher.
 * Fechado: faixa com o título e o botão de mostrar. O tamanho vem de [modifier], que quem
 * chama escolhe conforme o estado (ex.: 260 dp aberto, 44 dp fechado).
 */
@Composable
fun CollapsiblePanel(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    edge: CollapseEdge = CollapseEdge.Start,
    trailing: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    PanelCard(modifier) {
        if (expanded) {
            PanelHeader(title) {
                trailing()
                ToggleButton("Recolher $title", edge.hideGlyph, onToggle)
            }
            content()
        } else {
            CollapsedRail(title, edge, onToggle)
        }
    }
}

@Composable
private fun CollapsedRail(title: String, edge: CollapseEdge, onToggle: () -> Unit) {
    val spacing = AcademicTheme.spacing
    val show = @Composable { ToggleButton("Mostrar $title", edge.showGlyph, onToggle) }
    if (edge == CollapseEdge.Bottom) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = spacing.stackMd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.stackSm),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = AcademicTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            show()
        }
    } else {
        Column(
            Modifier.fillMaxSize().padding(vertical = spacing.stackSm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.stackSm),
        ) {
            show()
            // Letras empilhadas: texto girado não cabe na medida da faixa e quebraria em janela pequena.
            title.forEach { letter ->
                Text(letter.toString(), style = MaterialTheme.typography.labelMedium, color = AcademicTheme.colors.textMuted)
            }
        }
    }
}

/** Botão utilitário com a seta; a descrição diz o que ele faz para leitores de tela. */
@Composable
private fun ToggleButton(description: String, glyph: String, onClick: () -> Unit) {
    SecondaryButton(
        onClick = onClick,
        size = ButtonSize.Small,
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        // A seta é só visual: o leitor de tela lê a descrição do botão.
        Text(glyph, style = MaterialTheme.typography.labelLarge, modifier = Modifier.clearAndSetSemantics {})
    }
}
