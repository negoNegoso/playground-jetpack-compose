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
import dev.playground.app.exam.PasswordExamMode
import dev.playground.app.exam.PasteGuard
import dev.playground.app.examples.ExampleCatalog
import dev.playground.app.export.AwtSaveLocationPicker
import dev.playground.app.presentation.PlaygroundViewModel
import dev.playground.app.presentation.PreviewPipeline
import dev.playground.app.presentation.ViewModelActions
import dev.playground.app.preview.ClassLoaderPreviewLoader
import dev.playground.app.ui.PlaygroundScreen
import dev.playground.app.workspace.FileSystemWorkspaceRepository
import dev.playground.app.workspace.WorkspaceStore
import dev.playground.engine.EmbeddedKotlinCompiler
import java.nio.file.Path

/** Configurações do app (fora da pasta de trabalho, para o aluno não mexer por engano). */
private fun settingsDir(): Path = Path.of(System.getProperty("user.home"), ".compose-playground")

/** Pasta dos arquivos do aluno. Pode ser trocada com -Dplayground.workspace=/outro/caminho. */
private fun workspaceRoot(): Path =
    System.getProperty("playground.workspace")?.let(Path::of)
        ?: Path.of(System.getProperty("user.home"), "ComposePlayground")

fun main() {
    // O preview roda num painel Swing próprio (isolamento). Popups e diálogos precisam
    // ser janelas reais para aparecer por cima dele.
    System.setProperty("compose.layers.type", "WINDOW")
    runPlayground()
}

private fun runPlayground() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Compose Playground",
        state = rememberWindowState(width = 1440.dp, height = 860.dp),
    ) {
        val scope = rememberCoroutineScope()
        val examMode = remember {
            PasswordExamMode(settingsDir().resolve("modo-prova"), PasswordExamMode.bundledPasswordHash())
        }
        val pasteGuard = remember { PasteGuard(isExamMode = { examMode.isEnabled.value }) }
        val viewModel = remember {
            PlaygroundViewModel(
                workspace = WorkspaceStore(FileSystemWorkspaceRepository(workspaceRoot()), scope),
                pipeline = PreviewPipeline(EmbeddedKotlinCompiler(), ClassLoaderPreviewLoader()),
                examMode = examMode,
                scope = scope,
                defaultExample = ExampleCatalog.default,
            )
        }
        val actions = remember(viewModel) { ViewModelActions(viewModel, AwtSaveLocationPicker(window)) }
        val state by viewModel.state.collectAsState()

        MaterialTheme {
            PlaygroundScreen(state = state, examples = ExampleCatalog.all, pasteGuard = pasteGuard, actions = actions)
        }
    }
}
