package dev.playground.app.ui.components.classroom

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import dev.playground.classroom.protocol.SemesterOption
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.PlaygroundDialog
import dev.playground.designsystem.components.SecondaryButton

/**
 * Escolha do semestre na entrada da aula. Tocar numa linha escolhe; "Agora não" e fechar a janela
 * escolhem sem semestre. Só aparece uma vez por conexão (o controlador guarda a escolha).
 *
 * É uma janela real ([PlaygroundDialog]), como os outros diálogos do aluno: um `AlertDialog` desenhado
 * na cena fazia o app fechar no Mac (camada com tamanho gigante; ver NativeDialogsGuardTest).
 */
@Composable
fun SemesterChoiceDialog(options: List<SemesterOption>, onChoose: (String?) -> Unit) {
    PlaygroundDialog(
        title = TITLE,
        onDismiss = { onChoose(null) },
        height = dialogHeight(options.size),
        resizable = true,
    ) {
        SemesterChoiceContent(options, onChoose)
    }
}

/** Conteúdo do diálogo (sem a janela), separado para os testes de interface. */
@Composable
fun ColumnScope.SemesterChoiceContent(options: List<SemesterOption>, onChoose: (String?) -> Unit) {
    // Rola em janela baixa: com muitos semestres o último continua alcançável.
    Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        options.forEach { option ->
            Text(
                option.name,
                style = MaterialTheme.typography.bodyLarge,
                color = AcademicTheme.colors.text,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onChoose(option.id) }
                    .padding(vertical = AcademicTheme.spacing.listRowComfortable),
            )
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        SecondaryButton(onClick = { onChoose(null) }) { Text("Agora não", style = MaterialTheme.typography.labelLarge) }
    }
}

private const val TITLE = "Qual é o seu semestre?"

/** Altura inicial da janela em dp: cabe a lista curta inteira; lista longa rola. */
internal fun dialogHeight(count: Int): Int = (BASE_HEIGHT + count * ROW_HEIGHT).coerceAtMost(MAX_HEIGHT)

private const val BASE_HEIGHT = 150
private const val ROW_HEIGHT = 48
private const val MAX_HEIGHT = 520
