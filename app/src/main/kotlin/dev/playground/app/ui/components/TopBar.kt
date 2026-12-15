package dev.playground.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.playground.app.examples.Example
import dev.playground.app.export.ExportTarget
import dev.playground.designsystem.WindowWidthClass
import dev.playground.designsystem.components.AppTopBar
import dev.playground.designsystem.components.MenuButton
import dev.playground.designsystem.components.MenuButtonStyle
import dev.playground.designsystem.components.MenuOption
import dev.playground.designsystem.components.PillTone
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.designsystem.components.StatusPill

/**
 * Cabeçalho do aluno sobre a [AppTopBar]: projeto e aviso do modo prova no meio, Exportar, Bibliotecas e
 * Exemplos à direita. Janela estreita: Exportar e Bibliotecas vão para o menu "⋮" e o aviso do modo prova
 * desce para a segunda linha; Exemplos fica sempre visível. Sem arquivo aberto não há projeto: Bibliotecas some.
 */
@Composable
fun TopBar(
    activeProject: String?,
    activeFile: String?,
    examples: List<Example>,
    onExampleSelected: (Example) -> Unit,
    onExport: (ExportTarget) -> Unit,
    onLibraries: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasProject = activeFile != null
    val exportOptions = listOfNotNull(
        activeFile?.let { MenuOption("Arquivo aberto", it) { onExport(ExportTarget.SingleFile(it)) } },
        activeProject?.let { MenuOption("Projeto atual (.zip)", it) { onExport(ExportTarget.Folder(it)) } },
        MenuOption("Todos os arquivos (.zip)") { onExport(ExportTarget.Everything) },
    )
    AppTopBar(
        appName = "Compose Playground",
        modifier = modifier,
        overflow = { width ->
            if (width == WindowWidthClass.Compact) {
                exportOptions.map { it.copy(title = "Exportar · ${it.title}") } +
                    listOfNotNull(MenuOption(LIBRARIES_LABEL, "Bibliotecas do projeto", onLibraries).takeIf { hasProject })
            } else {
                emptyList()
            }
        },
        secondRow = { ExamModeBadge() },
        content = { width ->
            if (width == WindowWidthClass.Expanded) {
                StatusPill("Projeto: ${activeProject ?: "raiz"}", PillTone.Neutral, maxLines = 1)
            }
            // O espaço livre fica todo com o aviso, alinhado à direita; só corta se não couber.
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                if (width != WindowWidthClass.Compact) ExamModeBadge()
            }
        },
        actions = { width ->
            if (width != WindowWidthClass.Compact) {
                MenuButton("Exportar", exportOptions)
                if (hasProject) {
                    SecondaryButton(onClick = onLibraries) { Text(LIBRARIES_LABEL, style = MaterialTheme.typography.labelLarge) }
                }
            }
            MenuButton(
                "Exemplos",
                examples.map { MenuOption(it.title, it.description) { onExampleSelected(it) } },
                style = MenuButtonStyle.Primary,
            )
        },
    )
}

/** Lembra o aluno de que colar conteúdo de fora não funciona. */
@Composable
private fun ExamModeBadge(modifier: Modifier = Modifier) {
    StatusPill("Modo prova · só cola o que foi copiado aqui", PillTone.Brand, modifier, maxLines = 1)
}

private const val LIBRARIES_LABEL = "Bibliotecas"
