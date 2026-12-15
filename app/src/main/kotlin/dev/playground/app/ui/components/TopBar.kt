package dev.playground.app.ui.components

import androidx.compose.foundation.layout.Box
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
import dev.playground.designsystem.components.StatusPill

/**
 * Cabeçalho do aluno sobre a [AppTopBar]: projeto e aviso do modo prova no meio, Exportar e Exemplos à direita.
 * Janela estreita: Exportar vai para o menu "⋮" e o aviso do modo prova desce para a segunda linha;
 * Exemplos fica sempre visível.
 */
@Composable
fun TopBar(
    activeProject: String?,
    activeFile: String?,
    examples: List<Example>,
    onExampleSelected: (Example) -> Unit,
    onExport: (ExportTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val exportOptions = listOfNotNull(
        activeFile?.let { MenuOption("Arquivo aberto", it) { onExport(ExportTarget.SingleFile(it)) } },
        activeProject?.let { MenuOption("Projeto atual (.zip)", it) { onExport(ExportTarget.Folder(it)) } },
        MenuOption("Todos os arquivos (.zip)") { onExport(ExportTarget.Everything) },
    )
    AppTopBar(
        appName = "Compose Playground",
        modifier = modifier,
        overflow = { width ->
            if (width == WindowWidthClass.Compact) exportOptions.map { it.copy(title = "Exportar · ${it.title}") } else emptyList()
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
            if (width != WindowWidthClass.Compact) MenuButton("Exportar", exportOptions)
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
