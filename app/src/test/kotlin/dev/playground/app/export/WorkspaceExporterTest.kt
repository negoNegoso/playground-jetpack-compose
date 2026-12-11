package dev.playground.app.export

import dev.playground.app.workspace.WorkspaceSnapshot
import java.nio.file.Files
import java.util.zip.ZipFile
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals

class WorkspaceExporterTest {

    private val snapshot = WorkspaceSnapshot(
        files = mapOf("prova/Main.kt" to "fun App() {}", "prova/ui/Card.kt" to "card", "outro/Main.kt" to "x"),
    )
    private val exporter = WorkspaceExporter()
    private val dir = Files.createTempDirectory("export")

    private fun zipEntries(path: java.nio.file.Path) =
        ZipFile(path.toFile()).use { zip -> zip.entries().toList().associate { it.name to zip.getInputStream(it).readBytes().decodeToString() } }

    @Test
    fun `exporta um arquivo`() {
        val target = dir.resolve("Main.kt")
        exporter.export(snapshot, ExportTarget.SingleFile("prova/Main.kt"), target)
        assertEquals("fun App() {}", target.readText())
    }

    @Test
    fun `exporta o projeto como zip com a pasta na raiz`() {
        val target = dir.resolve("prova.zip")

        val count = exporter.export(snapshot, ExportTarget.Folder("prova"), target)

        assertEquals(2, count)
        assertEquals(mapOf("prova/Main.kt" to "fun App() {}", "prova/ui/Card.kt" to "card"), zipEntries(target))
    }

    @Test
    fun `exporta tudo`() {
        val target = dir.resolve("tudo.zip")
        exporter.export(snapshot, ExportTarget.Everything, target)
        assertEquals(snapshot.files, zipEntries(target))
    }
}
