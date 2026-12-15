package dev.playground.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.playground.app.presentation.LibrariesUiState
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.LibraryRow
import dev.playground.designsystem.components.LibraryRowStatus
import dev.playground.designsystem.components.LibraryRowUiState
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.engine.dependencies.BuildScriptParser

/**
 * Tela Bibliotecas: o catálogo embutido no playground, com o estado de cada biblioteca no projeto aberto.
 * Adicionar e Remover editam o `build.gradle.kts` do projeto. A lista rola em janela baixa, e cada
 * linha se ajusta à largura (o botão desce para baixo do texto em janela estreita).
 */
@Composable
fun LibrariesDialog(
    state: LibrariesUiState,
    onAdd: (id: String) -> Unit,
    onRemove: (id: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val (included, optional) = state.rows.partition { it.status == LibraryRowStatus.Included }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = {
            Column {
                Text("Bibliotecas do projeto", style = MaterialTheme.typography.headlineSmall, color = AcademicTheme.colors.text)
                Text(
                    "${state.project ?: "raiz"} · ${BuildScriptParser.FILE_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AcademicTheme.colors.textMuted,
                )
            }
        },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Section("Disponíveis offline", optional, onAdd, onRemove)
                Section("Já incluídas", included, onAdd, onRemove)
                Text(
                    "Só bibliotecas que vêm com o playground. Nada é baixado da internet, e arquivos de fora " +
                        "continuam bloqueados (modo prova).",
                    style = MaterialTheme.typography.bodySmall,
                    color = AcademicTheme.colors.textMuted,
                    modifier = Modifier.padding(top = AcademicTheme.spacing.stackMd),
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            SecondaryButton(onClick = onDismiss) { Text("Fechar", style = MaterialTheme.typography.labelLarge) }
        },
    )
}

@Composable
private fun Section(title: String, rows: List<LibraryRowUiState>, onAdd: (String) -> Unit, onRemove: (String) -> Unit) {
    if (rows.isEmpty()) return
    Text(
        title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = AcademicTheme.colors.textMuted,
        modifier = Modifier.padding(top = AcademicTheme.spacing.stackSm),
    )
    rows.forEach { row ->
        LibraryRow(row, onAdd = { onAdd(row.id) }, onRemove = { onRemove(row.id) })
        HorizontalDivider(color = AcademicTheme.colors.divider)
    }
}
