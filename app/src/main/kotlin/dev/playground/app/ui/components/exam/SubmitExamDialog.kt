package dev.playground.app.ui.components.exam

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.PlaygroundDialog
import dev.playground.designsystem.components.PrimaryButton
import dev.playground.designsystem.components.QuestionTabUiState
import dev.playground.designsystem.components.SecondaryButton

/** O que a confirmação do "Entregar agora…" mostra. A entrega é da prova [examId], escolhida ao abrir. */
data class SubmitExamUiState(
    /** Prova que será entregue (fica fixa mesmo se o aluno trocar de aba com a janela aberta). */
    val examId: String,
    /** Frase principal, com o título da prova. */
    val message: String,
    /** "Respondidas: 1 de 2 questões."; nulo quando o painel da prova não está montado. */
    val answeredText: String?,
) {
    companion object {
        /** Estado da prova [examId] de título [title]; [tabs] são as abas do painel (para contar as respondidas). */
        fun of(examId: String, title: String, tabs: List<QuestionTabUiState>?): SubmitExamUiState = SubmitExamUiState(
            examId = examId,
            message = "Vamos enviar suas respostas da prova \"$title\" para o professor.",
            answeredText = tabs?.takeIf { it.isNotEmpty() }?.let { all ->
                val answered = all.count { it.answered }
                if (all.size == 1) "Respondida: $answered de 1 questão." else "Respondidas: $answered de ${all.size} questões."
            },
        )
    }
}

/**
 * Confirmação do "Entregar agora…" (canvas: Aluno · Confirmar Entregar agora). A entrega antes do fim é a final:
 * depois dela a prova fica só para leitura. Janela real ([PlaygroundDialog]), como os outros diálogos do aluno.
 */
@Composable
fun SubmitExamDialog(state: SubmitExamUiState, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    PlaygroundDialog(title = TITLE, onDismiss = onDismiss, height = DIALOG_HEIGHT, width = DIALOG_WIDTH, resizable = true) {
        SubmitExamContent(state, onConfirm, onDismiss)
    }
}

/** Conteúdo da confirmação (sem a janela), separado para os testes de interface. */
@Composable
fun ColumnScope.SubmitExamContent(state: SubmitExamUiState, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    // Os textos rolam e os botões ficam sempre à vista, mesmo com título longo ou fonte maior no sistema.
    Column(
        Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
    ) {
        Text(state.message, style = MaterialTheme.typography.bodyMedium, color = AcademicTheme.colors.text)
        state.answeredText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = AcademicTheme.colors.text) }
        Text(FINAL_NOTICE, style = MaterialTheme.typography.bodyMedium, color = AcademicTheme.colors.textMuted)
    }
    Spacer(Modifier.height(AcademicTheme.spacing.stackSm))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm, Alignment.End)) {
        SecondaryButton(onClick = onDismiss) { Text("Voltar", style = MaterialTheme.typography.labelLarge) }
        // Uma entrega por janela: dois cliques rápidos não mandam duas vezes.
        var sent by remember { mutableStateOf(false) }
        PrimaryButton(onClick = {
            if (!sent) {
                sent = true
                onConfirm()
            }
        }) { Text("Entregar", style = MaterialTheme.typography.labelLarge) }
    }
}

private const val TITLE = "Entregar a prova agora?"
private const val FINAL_NOTICE = "Depois de entregar, a prova fica só para leitura e não dá para entregar de novo."
private const val DIALOG_WIDTH = 480
private const val DIALOG_HEIGHT = 320
