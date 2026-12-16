package dev.playground.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme

/**
 * Abas que trocam o painel mostrado em janela estreita (ex.: "Prova", "Editor", "Preview" durante a
 * prova em 360 dp). Dividem a largura por igual; a aba [selected] fica em vermelho com um traço
 * embaixo, como as abas do editor.
 */
@Composable
fun PanelTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val extra = AcademicTheme.colors
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(AcademicSizes.tabBarHeight)) {
            labels.forEachIndexed { index, label ->
                val isActive = index == selected
                Box(
                    Modifier.weight(1f).fillMaxSize().clickable { onSelect(index) }.semantics(mergeDescendants = true) {
                        role = Role.Tab
                        this.selected = isActive
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isActive) extra.brand else extra.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = AcademicTheme.spacing.stackSm),
                    )
                    if (isActive) {
                        Box(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                                .padding(horizontal = AcademicTheme.spacing.stackSm).height(AcademicSizes.tabIndicator)
                                .background(extra.brand, MaterialTheme.shapes.extraSmall),
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = extra.divider)
    }
}
