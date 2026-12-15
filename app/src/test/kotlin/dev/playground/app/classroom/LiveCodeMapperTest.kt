package dev.playground.app.classroom

import dev.playground.app.presentation.CompilationUiState
import dev.playground.app.presentation.DiagnosticItem
import dev.playground.app.presentation.PlaygroundUiState
import dev.playground.app.workspace.WorkspaceSnapshot
import dev.playground.classroom.protocol.DiagnosticSeverity
import dev.playground.classroom.protocol.LiveDiagnostic
import dev.playground.engine.Diagnostic
import dev.playground.engine.Severity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LiveCodeMapperTest {
    private val snapshot = WorkspaceSnapshot(
        files = mapOf("aula/Main.kt" to "fun App() {}", "aula/telas/Home.kt" to "// home", "aula/LEIAME.md" to "leia", "outra/Main.kt" to "x"),
        folders = setOf("aula", "aula/telas", "outra"),
    )

    @Test
    fun `sem aba aberta nao ha codigo`() {
        assertNull(LiveCodeMapper.from(snapshot, PlaygroundUiState()))
    }

    @Test
    fun `manda os kt do projeto da aba ativa com caminhos relativos`() {
        val state = PlaygroundUiState(
            activeTab = "aula/telas/Home.kt",
            activeProject = "aula",
            compilation = CompilationUiState(
                diagnostics = listOf(
                    DiagnosticItem(Diagnostic(Severity.ERROR, "Unresolved reference: Txt", "Home.kt", 3, 5), "aula/telas/Home.kt"),
                    DiagnosticItem(Diagnostic(Severity.WARNING, "sem arquivo"), null),
                ),
            ),
        )
        val code = LiveCodeMapper.from(snapshot, state)!!

        assertEquals("aula", code.project)
        assertEquals("telas/Home.kt", code.activeFile)
        assertEquals(setOf("Main.kt", "telas/Home.kt"), code.files.keys)
        assertEquals(
            listOf(
                LiveDiagnostic(DiagnosticSeverity.Error, "Unresolved reference: Txt", "telas/Home.kt", 3, 5),
                LiveDiagnostic(DiagnosticSeverity.Warning, "sem arquivo"),
            ),
            code.diagnostics,
        )
    }

    @Test
    fun `arquivo solto na raiz`() {
        val root = WorkspaceSnapshot(files = mapOf("Solto.kt" to "fun App() {}"))
        val code = LiveCodeMapper.from(root, PlaygroundUiState(activeTab = "Solto.kt"))!!
        assertNull(code.project)
        assertEquals("Solto.kt", code.activeFile)
        assertEquals(setOf("Solto.kt"), code.files.keys)
    }

    @Test
    fun `manda tambem o build gradle kts da raiz do projeto`() {
        val withScript = snapshot.copy(files = snapshot.files + ("aula/build.gradle.kts" to "dependencies {}"))
        val code = LiveCodeMapper.from(withScript, PlaygroundUiState(activeTab = "aula/Main.kt"))!!

        assertEquals("dependencies {}", code.files["build.gradle.kts"])
        assertEquals(setOf("Main.kt", "telas/Home.kt", "build.gradle.kts"), code.files.keys)
    }
}
