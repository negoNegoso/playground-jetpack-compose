package dev.playground.app.ui.components.classroom

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.playground.app.classroom.ClassroomUiState
import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.ButtonSize
import dev.playground.designsystem.components.PillTone
import dev.playground.designsystem.components.PrimaryButton
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.designsystem.components.StatusPill

/** Eventos da parte de aula, para não espalhar lambdas pela tela. */
interface ClassroomActions {
    /** Devolve a mensagem de erro, ou null quando aceitou o endereço. */
    fun connectTo(address: String): String?
    fun connectTo(teacher: TeacherEndpoint)
    fun toggleHand()
}

/** Rodapé da aula: aviso de monitoramento, escolha de professor e conexão manual. */
@Composable
fun ClassroomStatus(state: ClassroomUiState, actions: ClassroomActions, modifier: Modifier = Modifier) {
    var dialogOpen by remember { mutableStateOf(false) }
    // FlowRow: em janela estreita o que não cabe desce de linha, em vez de espremer o último botão.
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
        verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.showMonitoringNotice) StatusPill("Professor acompanhando", PillTone.Brand)
        // Texto fixo (não o motivo enviado pela rede): o playground só é recusado por versão diferente.
        if (state.needsUpdate) StatusPill(NEEDS_UPDATE_TEXT, PillTone.Warning)
        if (state.isConnected) {
            if (state.isHandRaised) {
                PrimaryButton(onClick = actions::toggleHand, size = ButtonSize.Small) {
                    Text("Mão levantada · baixar", style = MaterialTheme.typography.labelMedium)
                }
            } else {
                SecondaryButton(onClick = actions::toggleHand, size = ButtonSize.Small) {
                    Text("Levantar a mão", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        if (state.teachersToChoose.isNotEmpty()) {
            PrimaryButton(onClick = { dialogOpen = true }, size = ButtonSize.Small) {
                Text("Escolher a aula", style = MaterialTheme.typography.labelMedium)
            }
        }
        SecondaryButton(onClick = { dialogOpen = true }, size = ButtonSize.Small) {
            Text("Conectar à aula…", style = MaterialTheme.typography.labelMedium)
        }
    }
    if (dialogOpen) {
        ConnectToClassDialog(
            teachers = state.teachersToChoose,
            onChooseTeacher = { actions.connectTo(it); dialogOpen = false },
            onConnectAddress = actions::connectTo,
            onDismiss = { dialogOpen = false },
        )
    }
}

/** Aviso de versão recusada pelo professor; a atualização chega pelo próprio professor ou pela internet. */
internal const val NEEDS_UPDATE_TEXT = "Versão diferente da do professor: atualize o playground"
