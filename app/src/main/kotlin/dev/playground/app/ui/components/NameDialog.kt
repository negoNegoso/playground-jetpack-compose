package dev.playground.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState

/**
 * Janela de diálogo nativa. Usamos janelas reais (e não diálogos desenhados na
 * tela) porque o preview é um painel Swing que ficaria por cima deles.
 */
@Composable
private fun PlaygroundDialog(
    title: String,
    onDismiss: () -> Unit,
    height: Int = 200,
    content: @Composable () -> Unit,
) {
    DialogWindow(
        onCloseRequest = onDismiss,
        title = title,
        resizable = false,
        state = rememberDialogState(size = DpSize(440.dp, height.dp)),
    ) {
        MaterialTheme {
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
            }
        }
    }
}

@Composable
private fun DialogButtons(confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = onDismiss) { Text("Cancelar") }
        TextButton(onClick = onConfirm) { Text(confirmLabel) }
    }
}

/**
 * Pede um texto curto: nome (novo arquivo, nova pasta, renomear) ou senha. [onConfirm] devolve uma
 * mensagem de erro para exibir, ou null quando deu certo e o diálogo pode fechar.
 */
@Composable
fun NameDialog(
    title: String,
    initialName: String = "",
    confirmLabel: String = "Criar",
    isPassword: Boolean = false,
    onConfirm: (String) -> String?,
    onDismiss: () -> Unit,
) {
    var value by remember { mutableStateOf(TextFieldValue(initialName, TextRange(0, initialName.substringBeforeLast('.').length))) }
    var error by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    val submit = { onConfirm(value.text.trim()).let { if (it == null) onDismiss() else error = it } }

    PlaygroundDialog(title, onDismiss) {
        OutlinedTextField(
            value = value,
            onValueChange = { value = it; error = null },
            singleLine = true,
            isError = error != null,
            supportingText = { Text(error.orEmpty()) },
            visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.fillMaxWidth().focusRequester(focus).onEnter(submit),
        )
        DialogButtons(confirmLabel, submit, onDismiss)
        LaunchedEffect(Unit) { focus.requestFocus() }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    PlaygroundDialog(title, onDismiss, height = 180) {
        Text(message, style = MaterialTheme.typography.bodyMedium)
        DialogButtons(confirmLabel, onConfirm = { onConfirm(); onDismiss() }, onDismiss = onDismiss)
    }
}
