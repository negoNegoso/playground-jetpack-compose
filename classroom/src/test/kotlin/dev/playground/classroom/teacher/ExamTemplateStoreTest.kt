package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.storage.JsonListFile
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExamTemplateStoreTest {
    private lateinit var dir: Path
    private lateinit var file: Path
    private lateinit var images: ExamImageStore
    private lateinit var store: ExamTemplateStore
    private val project = mapOf("Main.kt" to "fun main() {}")

    private fun essay(imageId: String? = null) = ExamQuestion.Essay("Explique.", imageId)
    private fun practical(imageId: String? = null) = ExamQuestion.Practical("Programe.", imageId, project)
    private fun valid(imageId: String? = null) = listOf(essay(imageId), practical())

    private fun png(width: Int = 4): ByteArray {
        val out = ByteArrayOutputStream()
        ImageIO.write(BufferedImage(width, 4, BufferedImage.TYPE_INT_RGB), "png", out)
        return out.toByteArray()
    }

    @BeforeTest
    fun setUp() {
        dir = Files.createTempDirectory("provas-cadastradas")
        file = dir.resolve("provas.json")
        images = ExamImageStore(dir.resolve("imagens"))
        store = ExamTemplateStore(file, images)
    }

    @AfterTest
    fun tearDown() {
        dir.toFile().deleteRecursively()
    }

    private fun reopen() = ExamTemplateStore(file, images)

    @Test
    fun cadastraPersisteEVoltaAoReabrir() {
        store.add("Prova 1", valid(), durationMinutes = 60).getOrThrow()
        val back = reopen().all().single()
        assertEquals("Prova 1", back.title)
        assertEquals(60, back.durationMinutes)
        assertEquals(valid(), back.questions)
        assertTrue(back.isComplete)
        assertNull(back.legacyFiles)
    }

    @Test
    fun semHorarioGuardaNulo() {
        store.add("Prova livre", valid(), durationMinutes = null).getOrThrow()
        assertNull(store.all().single().durationMinutes)
    }

    @Test
    fun editarMudaSoOCadastro() {
        val t = store.add("Prova 1", valid(), durationMinutes = 60).getOrThrow()
        store.update(t.id, "Prova 1 revisada", valid(), durationMinutes = 90).getOrThrow()
        val edited = store.all().single()
        assertEquals("Prova 1 revisada", edited.title)
        assertEquals(90, edited.durationMinutes)
    }

    @Test
    fun duplicarCriaCopiaComOutroIdEImagensNovas() {
        val bytes = png()
        val imageId = images.put(bytes).getOrThrow()
        val original = store.add("Prova 1", valid(imageId), durationMinutes = 60).getOrThrow()
        val copy = store.duplicate(original.id).getOrThrow()
        assertNotEquals(original.id, copy.id)
        assertEquals("Prova 1 (cópia)", copy.title)
        assertEquals(2, store.all().size)
        val newImage = copy.questions.first().imageId!!
        assertNotEquals(imageId, newImage)
        assertContentEquals(bytes, images.read(newImage))
        assertContentEquals(bytes, images.read(imageId))
    }

    @Test
    fun tituloVazioNaoEntra() {
        assertTrue(store.add("  ", valid(), durationMinutes = 60).isFailure)
        assertTrue(store.all().isEmpty())
    }

    @Test
    fun provaSemDissertativaOuComDuasPraticasDemaisRecusa() {
        val tooManyEssays = listOf(essay(), essay(), essay(), practical())
        val result = store.add("P", tooManyEssays, durationMinutes = null)
        assertEquals("Use no máximo 2 questões dissertativas.", result.exceptionOrNull()?.message)
        assertTrue(store.add("P", listOf(practical()), durationMinutes = null).isFailure)
        assertTrue(store.all().isEmpty())
    }

    @Test
    fun updateInvalidoRecusaEMantemAProva() {
        val t = store.add("P", valid(), durationMinutes = null).getOrThrow()
        assertTrue(store.update(t.id, "P", listOf(essay()), durationMinutes = null).isFailure)
        assertEquals(valid(), store.all().single().questions)
    }

    @Test
    fun arquivoCorrompidoVoltaVazio() {
        Files.writeString(file, "{ não é json")
        assertTrue(reopen().all().isEmpty())
    }

    @Test
    fun jsonAntigoViraProvaIncompletaComUmaPratica() {
        Files.writeString(file, """[{"id":"a","title":"T","files":{"Main.kt":"x"},"durationMinutes":45}]""")
        val t = store.all().single()
        assertEquals(
            listOf(ExamQuestion.Practical("(enunciado na pasta do projeto)", project = mapOf("Main.kt" to "x"))),
            t.questions,
        )
        assertTrue(!t.isComplete)
        assertEquals(45, t.durationMinutes)
    }

    @Test
    fun legadoNuncaEGravadoDeNovo() {
        Files.writeString(file, """[{"id":"a","title":"T","files":{"Main.kt":"x"},"durationMinutes":45}]""")
        store.update("a", "T", valid(), durationMinutes = 45).getOrThrow()
        assertTrue(!Files.readString(file).contains("\"files\""))
        assertNull(reopen().all().single().legacyFiles)
    }

    @Test
    fun removerNaoApagaImagemUsadaPorOutraProva() {
        val shared = images.put(png()).getOrThrow()
        val own = images.put(png(5)).getOrThrow()
        val a = store.add("A", listOf(essay(shared), ExamQuestion.Practical("p", own, project)), null).getOrThrow()
        store.add("B", valid(shared), null).getOrThrow()
        store.remove(a.id).getOrThrow()
        assertNotNull(images.read(shared))
        assertNull(images.read(own))
    }

    @Test
    fun updateQueTrocaImagemApagaAVelha() {
        val old = images.put(png()).getOrThrow()
        val new = images.put(png(5)).getOrThrow()
        val t = store.add("A", valid(old), null).getOrThrow()
        store.update(t.id, "A", valid(new), null).getOrThrow()
        assertNull(images.read(old))
        assertNotNull(images.read(new))
    }

    @Test
    fun updateNaoReleOArquivoDepoisDeGravarParaNaoApagarImagensEmUso() {
        val kept = images.put(png()).getOrThrow()
        val old = images.put(png(5)).getOrThrow()
        val other = images.put(png(6)).getOrThrow()
        store.add("A", listOf(essay(kept), practical()), null).getOrThrow()
        val b = store.add("B", listOf(essay(other), practical(old)), null).getOrThrow()
        // Só a primeira leitura funciona: qualquer releitura devolve vazio (como num erro de disco).
        val reads = java.util.concurrent.atomic.AtomicInteger()
        val flaky = object : JsonListFile<ExamTemplate>(file, ExamTemplate.serializer()) {
            override fun read(): List<ExamTemplate> = if (reads.incrementAndGet() > 1) emptyList() else super.read()
        }
        ExamTemplateStore(flaky, images).update(b.id, "B", listOf(essay(other), practical()), null).getOrThrow()
        assertEquals(1, reads.get())
        assertNotNull(images.read(kept))
        assertNotNull(images.read(other))
        assertNull(images.read(old))
    }

    @Test
    fun duplicarComImagemSumidaDoDiscoCopiaSemAquelaImagem() {
        val ok = images.put(png()).getOrThrow()
        val t = store.add("A", listOf(essay(ok), practical("sumiu.png")), null).getOrThrow()
        val copy = store.duplicate(t.id).getOrThrow()
        assertNotNull(copy.questions[0].imageId)
        assertNotEquals(ok, copy.questions[0].imageId)
        assertNull(copy.questions[1].imageId)
        assertEquals(2, store.all().size)
    }

    /** Achado 11 da revisão final: o projeto é limpo antes de conferir, então um .kt de caminho perigoso não conta. */
    @Test
    fun praticaCujoUnicoKtTemCaminhoPerigosoERecusada() {
        val project = mapOf("../fora/Main.kt" to "fun main() {}", "Leia.md" to "Leia.")
        val result = store.add("Prova 1", listOf(essay(), ExamQuestion.Practical("Programe.", project = project)), null)

        assertEquals("O projeto da questão 2 não tem nenhum arquivo .kt.", result.exceptionOrNull()?.message)
        assertTrue(store.all().isEmpty())
    }
}
