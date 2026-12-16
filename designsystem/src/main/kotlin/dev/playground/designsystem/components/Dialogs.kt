package dev.playground.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import dev.playground.designsystem.AcademicTheme

/**
 * Janela de diálogo nativa. Usamos janelas reais (e não diálogos desenhados na
 * tela) porque o preview é um painel Swing que ficaria por cima deles.
 * [width] e [height] em dp; [resizable] deixa o aluno mudar o tamanho (o conteúdo
 * precisa se ajustar à largura).
 */
@Composable
fun PlaygroundDialog(
    title: String,
    onDismiss: () -> Unit,
    height: Int = 200,
    width: Int = 440,
    resizable: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    DialogWindow(
        onCloseRequest = onDismiss,
        title = title,
        resizable = resizable,
        state = rememberDialogState(size = DpSize(width.dp, height.dp)),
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

/** Linha de botões dos diálogos: "Cancelar" e a ação principal, alinhados à direita. */
@Composable
fun DialogButtons(confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm, Alignment.End)) {
        SecondaryButton(onClick = onDismiss) { Text("Cancelar", style = MaterialTheme.typography.labelLarge) }
        PrimaryButton(onClick = onConfirm) { Text(confirmLabel, style = MaterialTheme.typography.labelLarge) }
    }
}

/** Campo de texto preenchido do tema, com a mensagem de [error] abaixo quando houver. */
@Composable
fun FilledField(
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
