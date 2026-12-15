package dev.playground.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.playground.app.presentation.PreviewState
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.PillTone
import dev.playground.designsystem.components.StatusPill

/** Mostra o composable do aluno ou o motivo de não haver preview. */
@Composable
fun PreviewPane(
    preview: PreviewState,
    isCompiling: Boolean,
    onPreviewCrashed: (Throwable) -> Unit,
    modifier: Modifier = Modifier,
    capture: GraphicsLayerPreviewCapture? = null,
) {
    // Cabeçalho e recolher ficam no CollapsiblePanel de quem chama.
    Column(modifier.fillMaxSize()) {
        // Margem interna: o preview é um painel nativo e não respeitaria os cantos arredondados do card.
        Box(Modifier.weight(1f).padding(AcademicTheme.spacing.stackSm)) {
            when (preview) {
                is PreviewState.Ready -> key(preview.version) {
                    IsolatedPreviewHost(content = preview.content, onCrash = onPreviewCrashed, capture = capture)
                }
                PreviewState.Idle -> Placeholder(if (isCompiling) "Compilando…" else "Abra um arquivo .kt para ver o preview.")
                PreviewState.MissingEntry -> Placeholder("Crie a função de entrada do preview:\n\n@Composable\nfun App() { ... }")
                is PreviewState.CompileError -> Placeholder("O código tem ${preview.errorCount} erro(s).\nVeja o painel Problemas.")
                is PreviewState.RuntimeError -> Placeholder("O preview quebrou ao executar:\n${preview.message}")
            }
        }
    }
}

/** Pílula de status do preview, mostrada no cabeçalho do painel. */
@Composable
fun PreviewStatusPill(preview: PreviewState, isCompiling: Boolean) {
    when {
        isCompiling -> StatusPill("Compilando", PillTone.Warning)
        preview is PreviewState.Ready -> StatusPill("Ao vivo", PillTone.Success)
        preview is PreviewState.CompileError || preview is PreviewState.RuntimeError -> StatusPill("Com erro", PillTone.Error)
        else -> StatusPill("Parado", PillTone.Neutral)
    }
}

@Composable
private fun Placeholder(text: String) {
    Box(Modifier.fillMaxSize().padding(AcademicTheme.spacing.stackLg), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = AcademicTheme.colors.textMuted,
            textAlign = TextAlign.Center,
        )
    }
}
