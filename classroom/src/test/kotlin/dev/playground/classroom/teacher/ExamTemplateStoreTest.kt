package dev.playground.classroom.teacher

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ExamTemplateStoreTest {
    private lateinit var dir: Path
    private lateinit var file: Path
    private val files = mapOf("Main.kt" to "fun main() {}")

    @BeforeTest
    fun setUp() {
        dir = Files.createTempDirectory("provas-cadastradas")
        file = dir.resolve("provas.json")
    }

    @AfterTest
    fun tearDown() {
        dir.toFile().deleteRecursively()
    }

    @Test
    fun cadastraPersisteEVoltaAoReabrir() {
        ExamTemplateStore(file).add("Prova 1", files, durationMinutes = 60).getOrThrow()
        val back = ExamTemplateStore(file).all().single()
        assertEquals("Prova 1", back.title)
        assertEquals(60, back.durationMinutes)
        assertEquals(files, back.files)
    }

    @Test
    fun semHorarioGuardaNulo() {
        val store = ExamTemplateStore(file)
        store.add("Prova livre", files, durationMinutes = null).getOrThrow()
        assertEquals(null, store.all().single().durationMinutes)
    }

    @Test
    fun editarMudaSoOCadastro() {
        val store = ExamTemplateStore(file)
        val t = store.add("Prova 1", files, durationMinutes = 60).getOrThrow()
        store.update(t.id, "Prova 1 revisada", files, durationMinutes = 90).getOrThrow()
        val edited = store.all().single()
        assertEquals("Prova 1 revisada", edited.title)
        assertEquals(90, edited.durationMinutes)
    }

    @Test
    fun duplicarCriaCopiaComOutroId() {
        val store = ExamTemplateStore(file)
        val original = store.add("Prova 1", files, durationMinutes = 60).getOrThrow()
        val copy = store.duplicate(original.id).getOrThrow()
        assertNotEquals(original.id, copy.id)
        assertEquals("Prova 1 (cópia)", copy.title)
        assertEquals(2, store.all().size)
    }

    @Test
    fun tituloVazioNaoEntra() {
        val store = ExamTemplateStore(file)
        assertTrue(store.add("  ", files, durationMinutes = 60).isFailure)
        assertTrue(store.all().isEmpty())
    }

    @Test
    fun arquivoCorrompidoVoltaVazio() {
        Files.writeString(file, "{ não é json")
        assertTrue(ExamTemplateStore(file).all().isEmpty())
    }
}
