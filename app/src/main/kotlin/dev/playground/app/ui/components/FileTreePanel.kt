package dev.playground.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.playground.app.workspace.TreeRow

/** Ações da árvore. Cada função devolve mensagem de erro ou null em caso de sucesso. */
interface FileTreeActions {
    fun onItemClick(path: String)
    fun createFile(name: String): String?
    fun createFolder(name: String): String?
    fun renameSelected(newName: String): String?
    fun deleteSelected()
}

private enum class PendingDialog { NEW_FILE, NEW_FOLDER, RENAME, DELETE }

@Composable
fun FileTreePanel(
    rows: List<TreeRow>,
    selectedPath: String?,
    actions: FileTreeActions,
    modifier: Modifier = Modifier,
) {
    var dialog by remember { mutableStateOf<PendingDialog?>(null) }
    val selectedName = selectedPath?.substringAfterLast('/')

    Column(modifier.fillMaxSize()) {
        Text("Arquivos", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(12.dp, 8.dp))
        FlowRow(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
            SmallAction("+ Arquivo") { dialog = PendingDialog.NEW_FILE }
            SmallAction("+ Pasta") { dialog = PendingDialog.NEW_FOLDER }
            SmallAction("Renomear", enabled = selectedPath != null) { dialog = PendingDialog.RENAME }
            SmallAction("Excluir", enabled = selectedPath != null) { dialog = PendingDialog.DELETE }
        }
        HorizontalDivider()
        LazyColumn(Modifier.fillMaxSize()) {
            items(rows, key = { it.path }) { row ->
                TreeRowItem(row, isSelected = row.path == selectedPath, onClick = { actions.onItemClick(row.path) })
            }
        }
    }

    val close = { dialog = null }
    when (dialog) {
        PendingDialog.NEW_FILE -> NameDialog("Novo arquivo Kotlin", onConfirm = actions::createFile, onDismiss = close)
        PendingDialog.NEW_FOLDER -> NameDialog("Nova pasta", onConfirm = actions::createFolder, onDismiss = close)
        PendingDialog.RENAME -> NameDialog(
            title = "Renomear",
            initialName = selectedName.orEmpty(),
            confirmLabel = "Renomear",
            onConfirm = actions::renameSelected,
            onDismiss = close,
        )
        PendingDialog.DELETE -> ConfirmDialog(
            title = "Excluir",
            message = "Excluir \"$selectedName\"? Se for uma pasta, tudo dentro dela será apagado.",
            confirmLabel = "Excluir",
            onConfirm = actions::deleteSelected,
            onDismiss = close,
        )
        null -> Unit
    }
}

@Composable
private fun SmallAction(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, contentPadding = PaddingValues(horizontal = 6.dp)) { Text(label, style = MaterialTheme.typography.labelMedium) }
}

@Composable
private fun TreeRowItem(row: TreeRow, isSelected: Boolean, onClick: () -> Unit) {
    val background = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
    val icon = when {
        !row.isFolder -> " "
        row.isExpanded -> "▾"
        else -> "▸"
    }
    Row(
        Modifier.fillMaxWidth()
            .background(background)
            .clickable(onClick = onClick)
            .padding(start = (12 + row.depth * 14).dp, top = 4.dp, bottom = 4.dp, end = 8.dp),
    ) {
        Text(icon, Modifier.width(16.dp), style = MaterialTheme.typography.bodyMedium)
        Text(
            row.name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (row.isFolder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
