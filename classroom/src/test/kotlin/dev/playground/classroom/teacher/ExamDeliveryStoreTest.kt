package dev.playground.classroom.teacher

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExamDeliveryStoreTest {
    private lateinit var root: Path
    private lateinit var store: ExamDeliveryStore

    @BeforeTest
    fun setUp() {
        root = Files.createTempDirectory("entregas")
        store = ExamDeliveryStore(root)
    }

    @AfterTest
    fun tearDown() {
        root.toFile().deleteRecursively()
    }

    private fun delivery(code: String, content: String, dropped: Int = 0) = Delivery(
        files = mapOf("Main.kt" to content),
        code = code,
        submittedAtMillis = 1L,
        receivedAtMillis = 2L,
        lateByNetwork = false,
        droppedFiles = dropped,
    )

    @Test
    fun gravaArquivosEEntregaJson() {
        val path = store.save("Prova 1", "a1b2c3d4", student = "PC-01/aluno", computer = "PC-01", delivery("ABC234", "fun main() {}")).getOrThrow()
        assertEquals("fun main() {}", path.resolve("Main.kt").readText())
        assertTrue(path.resolve("entrega.json").exists())
        assertTrue(path.resolve("entrega.json").readText().contains("ABC234"))
    }

    @Test
    fun caminhoComDoisPontosNaoSaiDaPasta() {
        val d = delivery("ABC234", "x").copy(files = mapOf("../fora.kt" to "x"))
        store.save("Prova 1", "a1b2c3d4", student = "PC-01/aluno", computer = "PC-01", d).getOrThrow()
        assertFalse(root.resolve("fora.kt").exists())
    }

    @Test
    fun nomeDoComputadorVindoDoAlunoNaoSaiDaPasta() {
        val path = store.save("Prova 1", "a1b2c3d4", "../../fora/aluno", "../../fora", delivery("ABC234", "x")).getOrThrow()
        assertTrue(path.normalize().startsWith(root.normalize()), "gravou fora da pasta da prova: $path")
    }

    @Test
    fun mesmoAlunoEMesmoCodigoNaoDuplica() {
        val first = store.save("Prova 1", "a1b2c3d4", "PC-01/aluno", "PC-01", delivery("ABC234", "x")).getOrThrow()
        val again = store.save("Prova 1", "a1b2c3d4", "PC-01/aluno", "PC-01", delivery("ABC234", "x")).getOrThrow()
        assertEquals(first, again)
        assertEquals(1, Files.list(first.parent).count().toInt())
    }

    @Test
    fun novaEntregaDoMesmoAlunoSubstituiAAnterior() {
        val path = store.save("Prova 1", "a1b2c3d4", "PC-01/aluno", "PC-01", delivery("ABC234", "versão 1")).getOrThrow()
        store.save("Prova 1", "a1b2c3d4", "PC-01/aluno", "PC-01", delivery("XYZ789", "versão 2")).getOrThrow()
        assertEquals("versão 2", path.resolve("Main.kt").readText())
        assertEquals(1, Files.list(path.parent).count().toInt())
    }

    @Test
    fun doisComputadoresComOMesmoNomeGanhamPastasSeparadas() {
        val a = store.save("Prova 1", "a1b2c3d4", "PC-01/aluno-a", "PC-01", delivery("ABC234", "a")).getOrThrow()
        val b = store.save("Prova 1", "a1b2c3d4", "PC-01/aluno-b", "PC-01", delivery("ABC234", "b")).getOrThrow()
        assertEquals("PC-01", a.fileName.toString())
        assertEquals("PC-01-2", b.fileName.toString())
        assertEquals("a", a.resolve("Main.kt").readText())
    }

    @Test
    fun falhaDeDiscoDevolveFalhaSemLancar() {
        val fileNotDir = Files.createTempFile("nao-e-pasta", ".txt")
        val broken = ExamDeliveryStore(fileNotDir)
        val result = broken.save("Prova 1", "a1b2c3d4", "PC-01/aluno", "PC-01", delivery("ABC234", "x"))
        assertTrue(result.isFailure)
        fileNotDir.toFile().delete()
    }
}
