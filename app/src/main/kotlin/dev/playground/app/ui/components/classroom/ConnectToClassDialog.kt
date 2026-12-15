package dev.playground.app.ui.components.classroom

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.TextFieldValue
import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.DialogButtons
import dev.playground.designsystem.components.FilledField
import dev.playground.designsystem.components.PlaygroundDialog
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.designsystem.components.onEnter

/**
 * Conexão manual, para quando o aluno está numa parte da rede que a busca
 * automática não alcança. Também lista os professores achados, se houver mais de um.
 */
@Composable
fun ConnectToClassDialog(
    teachers: List<TeacherEndpoint>,
    onChooseTeacher: (TeacherEndpoint) -> Unit,
    onConnectAddress: (String) -> String?,
    onDismiss: () -> Unit,
) {
    var value by remember { mutableStateOf(TextFieldValue()) }
    var error by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    val submit = { onConnectAddress(value.text).let { if (it == null) onDismiss() else error = it } }

    PlaygroundDialog("Conectar à aula", onDismiss, height = 290 + teachers.size * 48) {
        if (teachers.isNotEmpty()) {
            Text("Professores encontrados", style = MaterialTheme.typography.labelLarge, color = AcademicTheme.colors.text)
            teachers.forEach { teacher ->
                SecondaryButton(onClick = { onChooseTeacher(teacher) }, modifier = Modifier.fillMaxWidth()) {
                    Text(teacher.teacherName ?: teacher.address, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Text(
            "Endereço que aparece na tela do professor",
            style = MaterialTheme.typography.labelLarge,
            color = AcademicTheme.colors.text,
        )
        FilledField(
            value = value,
            onValueChange = { value = it; error = null },
            error = error,
            modifier = Modifier.fillMaxWidth().focusRequester(focus).onEnter(submit),
        )
        DialogButtons("Conectar", submit, onDismiss)
        LaunchedEffect(Unit) { focus.requestFocus() }
    }
}
