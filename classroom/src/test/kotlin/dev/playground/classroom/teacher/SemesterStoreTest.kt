package dev.playground.classroom.teacher

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SemesterStoreTest {
    private lateinit var dir: Path
    private lateinit var file: Path

    @BeforeTest
    fun setUp() {
        dir = Files.createTempDirectory("semestres")
        file = dir.resolve("semestres.json")
    }

    @AfterTest
    fun tearDown() {
        dir.toFile().deleteRecursively()
    }

    @Test
    fun cadastraSemestreEMantemOrdemDeCadastro() {
        val store = SemesterStore(file)
        store.add("1º semestre").getOrThrow()
        store.add("3º semestre").getOrThrow()
        assertEquals(listOf("1º semestre", "3º semestre"), store.all().map { it.name })
    }

    @Test
    fun semestresSobrevivemAReiniciarOApp() {
        SemesterStore(file).add("5º semestre").getOrThrow()
        assertEquals(listOf("5º semestre"), SemesterStore(file).all().map { it.name })
    }

    @Test
    fun nomeVazioOuRepetidoNaoEntra() {
        val store = SemesterStore(file)
        store.add("1º semestre").getOrThrow()
        assertTrue(store.add("   ").isFailure)
        assertTrue(store.add("1º SEMESTRE").isFailure)
        assertEquals(1, store.all().size)
    }

    @Test
    fun renomeiaERemove() {
        val store = SemesterStore(file)
        val s = store.add("1º semestre").getOrThrow()
        store.rename(s.id, "Primeiro semestre").getOrThrow()
        assertEquals("Primeiro semestre", store.all().single().name)
        store.remove(s.id).getOrThrow()
        assertTrue(store.all().isEmpty())
    }

    @Test
    fun arquivoCorrompidoNaoDerrubaAsAulas() {
        Files.writeString(file, "{ isto não é json")
        val store = SemesterStore(file)
        assertTrue(store.all().isEmpty())
        assertFalse(store.add("2º semestre").isFailure)
    }
}
