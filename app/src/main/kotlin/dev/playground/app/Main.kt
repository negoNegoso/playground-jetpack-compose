package dev.playground.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.playground.app.presentation.PlaygroundViewModel
import dev.playground.app.presentation.SAMPLE_CODE
import dev.playground.app.preview.ClassLoaderPreviewLoader
import dev.playground.app.ui.PlaygroundScreen
import dev.playground.engine.EmbeddedKotlinCompiler

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Compose Playground",
        state = rememberWindowState(width = 1280.dp, height = 800.dp),
    ) {
        val scope = rememberCoroutineScope()
        val viewModel = remember {
            PlaygroundViewModel(
                initialCode = SAMPLE_CODE,
                compiler = EmbeddedKotlinCompiler(),
                previewLoader = ClassLoaderPreviewLoader(),
                scope = scope,
            )
        }
        val state by viewModel.state.collectAsState()

        MaterialTheme {
            PlaygroundScreen(
                state = state,
                onCodeChange = viewModel::onCodeChange,
                onPreviewCrashed = viewModel::onPreviewCrashed,
            )
        }
    }
}
