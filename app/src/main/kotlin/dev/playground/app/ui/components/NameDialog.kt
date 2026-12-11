package dev.playground.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import dev.playground.designsystem.components.PrimaryButton
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.designsystem.AcademicTheme

/**
 * Janela de diálogo nativa. Usamos janelas reais (e não diálogos desenhados na
 * tela) porque o preview é um painel Swing que ficaria por cima deles.
 */
@Composable
internal fun PlaygroundDialog(
    title: String,
    onDismiss: () -> Unit,
    height: Int = 200,
    content: @Composable ColumnScope.() -> Unit,
) {
    DialogWindow(
        onCloseRequest = onDismiss,
        title = title,
        resizable = false,
        state = rememberDialogState(size = DpSize(440.dp, height.dp)),
    ) {
        // Janela nova = composição nova: o tema precisa ser aplicado de novo.
        AcademicTheme {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                Column(
                    Modifier.padding(AcademicTheme.spacing.stackLg),
                    verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
                ) {
                    Text(title, style = MaterialTheme.typography.headlineSmall, color = AcademicTheme.colors.text)
                    content()
                }
            }
        }
    }
}

@Composable
internal fun DialogButtons(confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm, Alignment.End)) {
        SecondaryButton(onClick = onDismiss) { Text("Cancelar", style = MaterialTheme.typography.labelLarge) }
        PrimaryButton(onClick = onConfirm) { Text(confirmLabel, style = MaterialTheme.typography.labelLarge) }
    }
}

/**
 * Pede um nome (novo arquivo, nova pasta, renomear). [onConfirm] devolve uma
 * mensagem de erro para exibir, ou null quando deu certo e o diálogo pode fechar.
 */
@Composable
fun NameDialog(
    title: String,
    initialName: String = "",
    confirmLabel: String = "Criar",
    onConfirm: (String) -> String?,
    onDismiss: () -> Unit,
) {
    var value by remember { mutableStateOf(TextFieldValue(initialName, TextRange(0, initialName.substringBeforeLast('.').length))) }
    var error by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    val submit = { onConfirm(value.text.trim()).let { if (it == null) onDismiss() else error = it } }

    PlaygroundDialog(title, onDismiss, height = 250) {
        Text("Nome", style = MaterialTheme.typography.labelLarge, color = AcademicTheme.colors.text)
        FilledField(
            value = value,
            onValueChange = { value = it; error = null },
            error = error,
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
    PlaygroundDialog(title, onDismiss, height = 210) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = AcademicTheme.colors.textMuted)
        Spacer(Modifier.weight(1f))
        DialogButtons(confirmLabel, onConfirm = { onConfirm(); onDismiss() }, onDismiss = onDismiss)
    }
}

/** Campo do guia: fundo cinza claro, sem borda, cantos de 12 dp. */
@Composable
internal fun FilledField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    error: String?,
    modifier: Modifier = Modifier,
) {
    val extra = AcademicTheme.colors
    TextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        isError = error != null,
        supportingText = { Text(error.orEmpty()) },
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = MaterialTheme.shapes.medium,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = extra.inputBackground,
            unfocusedContainerColor = extra.inputBackground,
            errorContainerColor = extra.inputBackground,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            errorIndicatorColor = Color.Transparent,
            cursorColor = extra.brand,
        ),
        modifier = modifier,
    )
}
