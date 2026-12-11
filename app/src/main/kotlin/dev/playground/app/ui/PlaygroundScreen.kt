package dev.playground.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.playground.app.presentation.PlaygroundUiState
import dev.playground.app.ui.components.CodeEditor
import dev.playground.app.ui.components.DiagnosticsPanel
import dev.playground.app.ui.components.PreviewPane
import dev.playground.app.ui.components.StatusBar

/** Tela principal: sem estado próprio, só desenha [state] e repassa eventos. */
@Composable
fun PlaygroundScreen(
    state: PlaygroundUiState,
    onCodeChange: (String) -> Unit,
    onPreviewCrashed: (Throwable) -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column {
            Row(Modifier.weight(1f)) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    CodeEditor(state.code, onCodeChange, Modifier.weight(1f))
                    HorizontalDivider()
                    DiagnosticsPanel(state.diagnostics, Modifier.fillMaxWidth().height(140.dp))
                }
                VerticalDivider()
                PreviewPane(state.preview, onPreviewCrashed, Modifier.weight(1f))
            }
            HorizontalDivider()
            StatusBar(state.isCompiling, state.lastCompileMillis)
        }
    }
}
