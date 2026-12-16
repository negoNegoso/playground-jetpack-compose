package dev.playground.app.ui

import androidx.compose.ui.text.input.TextFieldValue
import dev.playground.app.examples.Example
import dev.playground.app.export.ExportTarget
import dev.playground.app.presentation.DiagnosticItem
import dev.playground.engine.Diagnostic
import dev.playground.engine.Severity
import kotlin.test.Test
import kotlin.test.assertEquals

class EditorRevealingActionsTest {
    private val calls = mutableListOf<String>()
    private var reveals = 0

    private val delegate = object : PlaygroundActions {
        override fun onItemClick(path: String) { calls += "item:$path" }
        override fun createFile(name: String): String? { calls += "createFile:$name"; return if (name == "ruim") "Nome inválido" else null }
        override fun createFolder(name: String): String? = null
        override fun renameSelected(newName: String): String? = null
        override fun deleteSelected() { calls += "delete" }
        override fun onExampleSelected(example: Example) { calls += "example" }
        override fun onTabSelected(path: String) {}
        override fun onTabClosed(path: String) {}
        override fun onEditorChange(value: TextFieldValue) {}
        override fun onDiagnosticClick(item: DiagnosticItem) { calls += "diagnostic" }
        override fun onPreviewCrashed(error: Throwable) {}
        override fun onExport(target: ExportTarget) {}
        override fun onPasteBlocked() {}
        override fun onOpenLibraries() {}
        override fun onCloseLibraries() {}
        override fun onAddLibrary(id: String) {}
        override fun onRemoveLibrary(id: String) {}
        override fun onSavePreviewImage() {}
    }

    private val actions = EditorRevealingActions(delegate, isFile = { it.endsWith(".kt") }, revealEditor = { reveals++ })

    @Test
    fun `clicar num erro com arquivo e linha mostra o editor e repassa o clique`() {
        actions.onDiagnosticClick(DiagnosticItem(Diagnostic(Severity.ERROR, "x", line = 3), "Main.kt"))
        assertEquals(1, reveals)
        assertEquals(listOf("diagnostic"), calls)
    }

    @Test
    fun `erro sem linha ou sem arquivo não mexe no editor`() {
        actions.onDiagnosticClick(DiagnosticItem(Diagnostic(Severity.ERROR, "x"), "Main.kt"))
        actions.onDiagnosticClick(DiagnosticItem(Diagnostic(Severity.ERROR, "x", line = 3), null))
        assertEquals(0, reveals)
        assertEquals(listOf("diagnostic", "diagnostic"), calls)
    }

    @Test
    fun `criar arquivo com sucesso mostra o editor, com erro não`() {
        actions.createFile("ruim")
        assertEquals(0, reveals)
        actions.createFile("Novo.kt")
        assertEquals(1, reveals)
    }

    @Test
    fun `escolher um exemplo mostra o editor`() {
        actions.onExampleSelected(Example("id", "t", "d", emptyMap()))
        assertEquals(1, reveals)
        assertEquals(listOf("example"), calls)
    }

    @Test
    fun `clicar num arquivo da árvore mostra o editor`() {
        actions.onItemClick("Prova/Main.kt")
        assertEquals(1, reveals)
        assertEquals(listOf("item:Prova/Main.kt"), calls)
    }

    @Test
    fun `clicar numa pasta só abre ou fecha a pasta`() {
        actions.onItemClick("Prova")
        assertEquals(0, reveals)
        assertEquals(listOf("item:Prova"), calls)
    }

    @Test
    fun `outras ações só repassam`() {
        actions.deleteSelected()
        assertEquals(0, reveals)
        assertEquals(listOf("delete"), calls)
    }
}
