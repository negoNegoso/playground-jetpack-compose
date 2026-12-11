package dev.playground.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.playground.app.workspace.WorkspacePaths

@Composable
fun EditorTabsBar(
    tabs: List<String>,
    activeTab: String?,
    onSelect: (String) -> Unit,
    onClose: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .horizontalScroll(rememberScrollState()),
    ) {
        val labels = tabLabels(tabs)
        tabs.forEach { path -> EditorTab(labels.getValue(path), path == activeTab, { onSelect(path) }, { onClose(path) }) }
    }
}

/** Nome do arquivo; se dois abertos tiverem o mesmo nome, mostra também a pasta. */
internal fun tabLabels(tabs: List<String>): Map<String, String> {
    val duplicated = tabs.groupingBy(WorkspacePaths::nameOf).eachCount().filterValues { it > 1 }.keys
    return tabs.associateWith { path ->
        val name = WorkspacePaths.nameOf(path)
        val folder = WorkspacePaths.parentOf(path)
        if (name in duplicated && folder != null) "$name · $folder" else name
    }
}

@Composable
private fun EditorTab(label: String, isActive: Boolean, onSelect: () -> Unit, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.background(if (isActive) colors.surface else colors.surfaceVariant)
            .clickable(onClick = onSelect)
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Text(
            "×",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.clickable(onClick = onClose).padding(horizontal = 8.dp),
        )
    }
}
