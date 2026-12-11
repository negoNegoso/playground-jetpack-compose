package dev.playground.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.playground.app.presentation.PreviewState

/** Mostra o composable do aluno ou o motivo de não haver preview. */
@Composable
fun PreviewPane(
    preview: PreviewState,
    isCompiling: Boolean,
    onPreviewCrashed: (Throwable) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        when (preview) {
            is PreviewState.Ready -> key(preview.version) {
                IsolatedPreviewHost(content = preview.content, onCrash = onPreviewCrashed)
            }
            PreviewState.Idle -> Placeholder(if (isCompiling) "Compilando…" else "Abra um arquivo .kt para ver o preview.")
            PreviewState.MissingEntry -> Placeholder("Crie a função de entrada do preview:\n\n@Composable\nfun App() { ... }")
            is PreviewState.CompileError -> Placeholder("O código tem ${preview.errorCount} erro(s). Veja o painel abaixo.")
            is PreviewState.RuntimeError -> Placeholder("O preview quebrou ao executar:\n${preview.message}")
        }
    }
}

@Composable
private fun Placeholder(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}
