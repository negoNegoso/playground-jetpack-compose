package dev.playground.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme

/** Para que lado a faixa de um painel recolhido fica: em coluna (ao lado) ou em linha (em cima/embaixo). */
enum class RailAxis { Vertical, Horizontal }

/**
 * Painel que pode ser recolhido. Aberto: card com cabeçalho e botão "Recolher".
 * Fechado: faixa com o título e o botão "Mostrar". O tamanho vem de [modifier], que quem chama escolhe
 * conforme o estado (ex.: 260 dp aberto, 44 dp fechado).
 */
@Composable
fun CollapsiblePanel(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    rail: RailAxis = RailAxis.Vertical,
    trailing: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    if (expanded) {
        PanelCard(modifier) {
            PanelHeader(title) {
                trailing()
                ToggleLabel("Recolher $title", "Recolher", onToggle)
            }
            content()
        }
    } else {
        PanelCard(modifier) {
            CollapsedRail(title, rail, onToggle)
        }
    }
}

@Composable
private fun CollapsedRail(title: String, axis: RailAxis, onToggle: () -> Unit) {
    val reopen = "Mostrar $title"
    when (axis) {
        RailAxis.Vertical -> Column(
            Modifier.fillMaxSize().padding(vertical = AcademicTheme.spacing.stackSm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
        ) {
            ToggleLabel(reopen, "›", onToggle)
            // Letras empilhadas: texto vertical rotacionado quebraria em janela pequena.
            title.forEach { letter ->
                Text(
                    letter.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = AcademicTheme.colors.textMuted,
                )
            }
        }
        RailAxis.Horizontal -> Row(
            Modifier.fillMaxSize().padding(horizontal = AcademicTheme.spacing.stackMd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = AcademicTheme.colors.text,
                modifier = Modifier.weight(1f),
            )
            ToggleLabel(reopen, "Mostrar", onToggle)
        }
    }
}

/** Botão de texto simples; área de toque mínima de 44 dp. */
@Composable
private fun ToggleLabel(description: String, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
            .semantics { contentDescription = description }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
}
