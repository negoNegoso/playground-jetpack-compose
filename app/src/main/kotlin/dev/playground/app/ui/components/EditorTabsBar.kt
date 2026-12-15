package dev.playground.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.playground.app.workspace.WorkspacePaths
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme

/** Abas dos arquivos abertos. A ativa fica em vermelho, com um traço embaixo. */
@Composable
fun EditorTabsBar(
    tabs: List<String>,
    activeTab: String?,
    onSelect: (String) -> Unit,
    onClose: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().height(AcademicSizes.tabBarHeight).horizontalScroll(rememberScrollState())
                .padding(horizontal = AcademicTheme.spacing.stackSm),
        ) {
            val labels = tabLabels(tabs)
            tabs.forEach { path -> EditorTab(labels.getValue(path), path == activeTab, { onSelect(path) }, { onClose(path) }) }
        }
        HorizontalDivider(color = AcademicTheme.colors.divider)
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
    val extra = AcademicTheme.colors
    val textColor = if (isActive) extra.brand else extra.textMuted
    Box(Modifier.clickable(onClick = onSelect)) {
        Row(
            Modifier.padding(start = AcademicTheme.spacing.listRowComfortable, end = AcademicTheme.spacing.stackXs)
                .height(AcademicSizes.tabBarHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = textColor)
            Text(
                "×",
                style = MaterialTheme.typography.labelLarge,
                color = extra.textMuted,
                modifier = Modifier.padding(start = AcademicTheme.spacing.stackXs).clip(MaterialTheme.shapes.extraSmall)
                    .clickable(onClick = onClose).padding(horizontal = AcademicTheme.spacing.stackXs, vertical = AcademicTheme.spacing.stackXxs),
            )
        }
        if (isActive) {
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .padding(horizontal = AcademicTheme.spacing.stackSm).height(AcademicSizes.tabIndicator)
                    .background(extra.brand, MaterialTheme.shapes.extraSmall),
            )
        }
    }
}
