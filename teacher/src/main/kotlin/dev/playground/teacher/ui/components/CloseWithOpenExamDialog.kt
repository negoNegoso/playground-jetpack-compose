package dev.playground.teacher.ui.components

import androidx.compose.runtime.Composable
import dev.playground.designsystem.components.ConfirmDialog

/**
 * Confirmação ao fechar (ou atualizar, que fecha) o app com prova aberta. As provas ficam guardadas e voltam ao
 * abrir de novo, mas, enquanto o app estiver fechado, os alunos não recebem o fim da prova nem comprovantes.
 *
 * @param updating o professor clicou em atualizar (o texto do botão muda).
 */
@Composable
fun CloseWithOpenExamDialog(updating: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = "Há prova em andamento",
        message = "A prova fica guardada e volta quando você abrir o app de novo. Até lá, os alunos ficam sem " +
            "professor: não recebem o fim da prova nem os comprovantes de entrega.",
        confirmLabel = if (updating) "Atualizar mesmo assim" else "Fechar mesmo assim",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
