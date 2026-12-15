package dev.playground.teacher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.PrimaryButton
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.teacher.presentation.ExamTemplateForm

/** Dados que o formulário devolve ao salvar. [durationMinutes] nulo: sem horário. */
data class ExamTemplateDraft(val title: String, val durationMinutes: Int?)

/**
 * Formulário de "Nova prova" (quando [isNew]) e "Editar prova".
 * [folderName]: nome da pasta do enunciado já escolhida, ou nulo.
 * [onPickFolder]: abre o seletor de pasta; o resultado volta pela tela.
 * Responsivo: o diálogo ocupa a largura disponível e rola se a janela for baixa.
 */
@Composable
fun ExamTemplateDialog(
    isNew: Boolean,
    initialTitle: String,
    initialDurationMinutes: Int?,
    folderName: String?,
    onPickFolder: () -> Unit,
    onSave: (ExamTemplateDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var timed by remember { mutableStateOf(initialDurationMinutes != null) }
    var minutesText by remember { mutableStateOf((initialDurationMinutes ?: 60).toString()) }
    val result = ExamTemplateForm.validate(title, timed, minutesText, hasFiles = isNew.not() || folderName != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.widthIn(max = AcademicSizes.dialogMaxWidth),
        title = {
            Text(
                if (isNew) "Nova prova" else "Editar prova",
                style = MaterialTheme.typography.headlineSmall,
                color = AcademicTheme.colors.text,
            )
        },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(max = AcademicSizes.dialogContentMaxHeight),
                verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
            ) {
                TextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Nome da prova") },
                    isError = result.titleError != null,
                    supportingText = { result.titleError?.let { Text(it) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Horário", style = MaterialTheme.typography.titleSmall, color = AcademicTheme.colors.text)
                Row(
                    Modifier.fillMaxWidth().selectable(selected = timed, role = Role.RadioButton, onClick = { timed = true }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = timed, onClick = null)
                    Text("Com horário", style = MaterialTheme.typography.bodyLarge)
                }
                Row(
                    Modifier.fillMaxWidth().selectable(selected = !timed, role = Role.RadioButton, onClick = { timed = false }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = !timed, onClick = null)
                    Text("Sem horário", style = MaterialTheme.typography.bodyLarge)
                }
                if (timed) {
                    TextField(
                        value = minutesText,
                        onValueChange = { minutesText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Duração em minutos") },
                        isError = result.durationError != null,
                        supportingText = { result.durationError?.let { Text(it) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text("Enunciado", style = MaterialTheme.typography.titleSmall, color = AcademicTheme.colors.text)
                Text(
                    folderName?.let { "Pasta: $it" } ?: if (isNew) "Nenhuma pasta escolhida" else "Mantém o enunciado atual",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AcademicTheme.colors.textMuted,
                )
                SecondaryButton(onClick = onPickFolder) { Text("Escolher pasta", style = MaterialTheme.typography.labelLarge) }
                result.filesError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            PrimaryButton(
                onClick = {
                    onSave(ExamTemplateDraft(title.trim(), result.durationMinutes))
                    onDismiss()
                },
                enabled = result.canSave,
            ) { Text("Salvar", style = MaterialTheme.typography.labelLarge) }
        },
        dismissButton = {
            SecondaryButton(onClick = onDismiss) { Text("Cancelar", style = MaterialTheme.typography.labelLarge) }
        },
    )
}
