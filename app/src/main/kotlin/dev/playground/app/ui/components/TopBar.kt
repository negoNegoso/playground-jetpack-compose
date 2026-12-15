package dev.playground.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.playground.app.examples.Example
import dev.playground.app.export.ExportTarget
import dev.playground.designsystem.AcademicBreakpoints
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.WindowWidthClass
import dev.playground.designsystem.components.ButtonSize
import dev.playground.designsystem.components.PillTone
import dev.playground.designsystem.components.PrimaryButton
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.designsystem.components.StatusPill

/** Itens de um menu suspenso simples: rótulo, descrição opcional e ação. */
data class MenuOption(val title: String, val description: String? = null, val onClick: () -> Unit)

/** Estilo do botão que abre um menu. */
private enum class MenuButtonStyle { Primary, Secondary }

/** Cabeçalho limpo: marca à esquerda, contexto no meio e ações à direita. */
@Composable
fun TopBar(
    activeProject: String?,
    activeFile: String?,
    examples: List<Example>,
    onExampleSelected: (Example) -> Unit,
    onExport: (ExportTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = AcademicTheme.spacing
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        // Responsivo: em janela estreita some o que é contexto, e as ações (Exportar, Exemplos) ficam sempre visíveis.
        BoxWithConstraints {
            val widthClass = AcademicBreakpoints.widthClassOf(maxWidth)
            val compact = widthClass == WindowWidthClass.Compact
            Column {
                Row(
                    Modifier.fillMaxWidth().height(64.dp).padding(horizontal = spacing.stackLg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.stackMd),
                ) {
                    Brand(showName = !compact)
                    if (widthClass == WindowWidthClass.Expanded) {
                        StatusPill("Projeto: ${activeProject ?: "raiz"}", PillTone.Neutral, maxLines = 1)
                    }
                    // O espaço livre fica todo com o aviso, alinhado à direita; só corta se não couber.
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        if (!compact) ExamModeBadge()
                    }
                    DropdownButton(
                        label = "Exportar",
                        style = MenuButtonStyle.Secondary,
                        options = listOfNotNull(
                            activeFile?.let { MenuOption("Arquivo aberto", it) { onExport(ExportTarget.SingleFile(it)) } },
                            activeProject?.let { MenuOption("Projeto atual (.zip)", it) { onExport(ExportTarget.Folder(it)) } },
                            MenuOption("Todos os arquivos (.zip)") { onExport(ExportTarget.Everything) },
                        ),
                    )
                    DropdownButton(
                        label = "Exemplos",
                        style = MenuButtonStyle.Primary,
                        options = examples.map { MenuOption(it.title, it.description) { onExampleSelected(it) } },
                    )
                }
                // Janela estreita: o aviso do modo prova ganha linha própria para não espremer as ações.
                if (compact) {
                    ExamModeBadge(Modifier.padding(start = spacing.stackLg, end = spacing.stackLg, bottom = spacing.stackSm))
                }
                HorizontalDivider(color = AcademicTheme.colors.cardBorder)
            }
        }
    }
}

/** Marca: quadrado vermelho com "{ }" e o nome do app. */
@Composable
private fun Brand(showName: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.size(32.dp).background(AcademicTheme.colors.brand, MaterialTheme.shapes.small),
            contentAlignment = Alignment.Center,
        ) {
            Text("{ }", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
        }
        if (showName) {
            Text("Compose Playground", style = MaterialTheme.typography.headlineSmall, color = AcademicTheme.colors.text, maxLines = 1)
        }
    }
}

@Composable
private fun DropdownButton(label: String, style: MenuButtonStyle, options: List<MenuOption>) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        val content: @Composable () -> Unit = { Text("$label  ▾", style = MaterialTheme.typography.labelLarge) }
        when (style) {
            MenuButtonStyle.Primary -> PrimaryButton(onClick = { expanded = true }, size = ButtonSize.Default) { content() }
            MenuButtonStyle.Secondary -> SecondaryButton(onClick = { expanded = true }, size = ButtonSize.Default) { content() }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Text(option.title, style = MaterialTheme.typography.labelLarge, color = AcademicTheme.colors.text)
                            option.description?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = AcademicTheme.colors.textMuted)
                            }
                        }
                    },
                    onClick = { expanded = false; option.onClick() },
                )
            }
        }
    }
}

/** Lembra o aluno de que colar conteúdo de fora não funciona. */
@Composable
private fun ExamModeBadge(modifier: Modifier = Modifier) {
    StatusPill("Modo prova · só cola o que foi copiado aqui", PillTone.Brand, modifier, maxLines = 1)
}
