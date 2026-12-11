package dev.playground.teacher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.ButtonSize
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.teacher.update.LibraryState

/** Versão do playground que o professor leva para a aula e distribui pela rede. */
@Composable
fun StudentUpdatePanel(
    state: LibraryState,
    onDownload: () -> Unit,
    onImportFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AcademicTheme.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm)) {
        Text("Atualizar os playgrounds", style = MaterialTheme.typography.labelLarge, color = colors.text)
        val (text, color) = when (state) {
            LibraryState.Empty -> "Nenhuma versão guardada. Baixe em casa (com internet) e leve para a aula." to colors.textMuted
            is LibraryState.Working -> state.message to colors.textMuted
            is LibraryState.Ready ->
                (state.warning?.let { "Versão ${state.version} (a nova falhou: $it)" }
                    ?: "Versão ${state.version} pronta: os playgrounds mais antigos se atualizam ao conectar.") to colors.text
            is LibraryState.Failed -> state.message to MaterialTheme.colorScheme.error
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
        if (state is LibraryState.Working) {
            val progress = state.progress
            if (progress != null) LinearProgressIndicator(progress = { progress }, Modifier.fillMaxWidth(), color = colors.brand)
            else LinearProgressIndicator(Modifier.fillMaxWidth(), color = colors.brand)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm)) {
                SecondaryButton(onClick = onDownload, size = ButtonSize.Small) {
                    Text("Baixar da internet", style = MaterialTheme.typography.labelMedium)
                }
                SecondaryButton(onClick = onImportFolder, size = ButtonSize.Small) {
                    Text("Importar pasta…", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
