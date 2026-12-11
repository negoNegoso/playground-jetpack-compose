package dev.playground.teacher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.ButtonSize
import dev.playground.designsystem.components.PanelHeader
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.teacher.presentation.ServerUiState
import dev.playground.teacher.update.LibraryState

/** Painel lateral: como os alunos se conectam e o aviso de monitoramento. */
@Composable
fun ConnectionPanel(
    server: ServerUiState,
    showMonitoringNotice: Boolean,
    onShowNoticeChange: (Boolean) -> Unit,
    onRefreshAddresses: () -> Unit,
    studentUpdate: LibraryState,
    onDownloadUpdate: () -> Unit,
    onImportUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = AcademicTheme.spacing
    Column(modifier.verticalScroll(rememberScrollState())) {
        PanelHeader("Conexão da aula")
        Column(Modifier.padding(spacing.stackMd), verticalArrangement = Arrangement.spacedBy(spacing.stackMd)) {
            when (server) {
                ServerUiState.Starting -> Muted("Abrindo a aula na rede…")
                is ServerUiState.Failed -> Text(server.message, style = MaterialTheme.typography.bodyMedium, color = AcademicTheme.colors.brand)
                is ServerUiState.Running -> AddressSection(server.addresses, onRefreshAddresses)
            }
            NoticeToggle(showMonitoringNotice, onShowNoticeChange)
            HorizontalDivider(color = AcademicTheme.colors.divider)
            StudentUpdatePanel(studentUpdate, onDownloadUpdate, onImportUpdate)
        }
    }
}

@Composable
private fun AddressSection(addresses: List<String>, onRefresh: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm)) {
        Muted("Os playgrounds na mesma rede se conectam sozinhos.")
        Muted("Se algum não aparecer, o aluno usa \"Conectar à aula…\" e digita:")
        if (addresses.isEmpty()) {
            Muted("Nenhuma rede encontrada. Confira o cabo ou o Wi-Fi.")
        } else {
            SelectionContainer {
                Column {
                    addresses.forEach {
                        Text(it, style = MaterialTheme.typography.headlineSmall, color = AcademicTheme.colors.text)
                    }
                }
            }
        }
        SecondaryButton(onClick = onRefresh, size = ButtonSize.Small) {
            Text("Atualizar endereços", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun NoticeToggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = AcademicTheme.spacing.stackSm)) {
            Text("Mostrar aviso aos alunos", style = MaterialTheme.typography.labelLarge, color = AcademicTheme.colors.text)
            Muted("\"Professor acompanhando\" na tela do playground")
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = AcademicTheme.colors.brand),
        )
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = AcademicTheme.colors.textMuted)
}
