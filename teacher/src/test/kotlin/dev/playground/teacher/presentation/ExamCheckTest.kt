package dev.playground.teacher.presentation

import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.teacher.ExamImageStore
import dev.playground.classroom.teacher.ExamTemplate
import dev.playground.designsystem.components.StatementImageUiState
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ExamCheckTest {
    private val store = ExamImageStore(Files.createTempDirectory("imagens"))

    private fun png(width: Int = 20, height: Int = 20): ByteArray = ByteArrayOutputStream().also {
        ImageIO.write(BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", it)
    }.toByteArray()

    /** KB arredondado para cima, como a conferência mostra. */
    private fun kb(bytes: ByteArray) = (bytes.size + 1023) / 1024

    private val project = mapOf("Main.kt" to "fun main() {}", "README.md" to "Leia.")

    private fun template(questions: List<ExamQuestion>, minutes: Int? = 60) = ExamTemplate("t1", "Prova 1", questions, minutes)

    @Test
    fun `prova pronta tem composicao imagens projeto tamanho e aviso da questao sem imagem`() {
        val bytes = png()
        val first = store.put(bytes).getOrThrow()
        val second = store.put(bytes).getOrThrow()
        val exam = template(
            listOf(
                ExamQuestion.Essay("Explique.", imageId = first),
                ExamQuestion.Essay("Compare.", imageId = second),
                ExamQuestion.Practical("Programe.", project = project),
            ),
        )

        val items = ExamCheck.of(exam, store::read)

        assertEquals(
            listOf(
                CheckItem(true, "2 dissertativas e 1 prática"),
                // Achado 6 da revisão final: a imagem de 20x20 tem menos de 1 KB e aparece como 1 KB, não "0 KB".
                CheckItem(true, "2 imagens abrem (1 KB cada)"),
                CheckItem(true, "Projeto da questão 3: 2 arquivos, com .kt"),
                CheckItem(true, "Tamanho: 1 mil de 300 mil caracteres"),
                CheckItem(false, "Questão 3 não tem imagem (ok se for de propósito)"),
            ),
            items,
        )
    }

    @Test
    fun `imagem apagada do disco vira item falso da questao`() {
        val id = store.put(png()).getOrThrow()
        store.remove(id)
        val exam = template(listOf(ExamQuestion.Essay("Explique.", imageId = id), ExamQuestion.Practical("Programe.", project = project)))

        val items = ExamCheck.of(exam, store::read)

        assertTrue(CheckItem(false, "A imagem da questão 1 não abre") in items, "itens: $items")
        assertTrue(items.none { it.text.contains("imagens abrem") || it.text.contains("imagem abre") }, "itens: $items")
    }

    @Test
    fun `imagens de tamanhos diferentes listam cada tamanho e bytes que nao sao imagem nao abrem`() {
        val small = png(10, 10)
        val big = ByteArrayOutputStream().also {
            val noisy = BufferedImage(200, 200, BufferedImage.TYPE_INT_RGB)
            for (x in 0 until 200) for (y in 0 until 200) noisy.setRGB(x, y, (x * 7919 + y * 104729) and 0xFFFFFF)
            ImageIO.write(noisy, "png", it)
        }.toByteArray()
        val files = mapOf("a.png" to small, "b.png" to big, "c.png" to "não é imagem".toByteArray())
        val exam = template(
            listOf(
                ExamQuestion.Essay("Um.", imageId = "a.png"),
                ExamQuestion.Essay("Dois.", imageId = "b.png"),
                ExamQuestion.Practical("Três.", imageId = "c.png", project = project),
            ),
        )

        val items = ExamCheck.of(exam, files::get)

        assertTrue(CheckItem(true, "2 imagens abrem (${kb(small)} KB e ${kb(big)} KB)") in items, "itens: $items")
        assertTrue(CheckItem(false, "A imagem da questão 3 não abre") in items, "itens: $items")
    }

    @Test
    fun `uma imagem so fica no singular`() {
        val bytes = png()
        val exam = template(listOf(ExamQuestion.Essay("Um.", imageId = "a.png"), ExamQuestion.Practical("Dois.", project = project)))
        val items = ExamCheck.of(exam, mapOf("a.png" to bytes)::get)
        assertTrue(CheckItem(true, "1 imagem abre (${kb(bytes)} KB)") in items, "itens: $items")
    }

    @Test
    fun `composicao errada e projeto sem kt e sem arquivos ficam falsos`() {
        val exam = template(
            listOf(
                ExamQuestion.Practical("Um.", project = mapOf("README.md" to "x")),
                ExamQuestion.Practical("Dois."),
            ),
        )

        val items = ExamCheck.of(exam) { null }

        assertEquals(CheckItem(false, "0 dissertativas e 2 práticas"), items.first())
        assertTrue(CheckItem(false, "Projeto da questão 1: 1 arquivo, sem .kt") in items, "itens: $items")
        assertTrue(CheckItem(false, "Questão 2 não tem projeto (ok se for de propósito)") in items, "itens: $items")
    }

    @Test
    fun `tamanho acima do limite fica falso`() {
        val exam = template(
            listOf(ExamQuestion.Essay("x".repeat(10_000)), ExamQuestion.Practical("P.", project = mapOf("Main.kt" to "y".repeat(291_000)))),
        )
        val size = ExamCheck.of(exam) { null }.single { it.text.startsWith("Tamanho") }
        assertEquals(CheckItem(false, "Tamanho: 302 mil de 300 mil caracteres"), size)
    }

    @Test
    fun `previa monta abas enunciados imagens e arquivos com tempo parado`() {
        val bytes = png()
        val id = store.put(bytes).getOrThrow()
        val exam = template(
            listOf(
                ExamQuestion.Essay("Explique.", imageId = id),
                ExamQuestion.Practical("Programe.", imageId = "sumiu.png", project = mapOf("src/Main.kt" to "fun main() {}", "Leia.md" to "x")),
            ),
            minutes = 90,
        )

        val preview = ExamPreviewUiState.of(exam, store::read)

        assertEquals("t1", preview.templateId)
        assertEquals("Prova 1", preview.title)
        assertEquals("Faltam 90:00 · tempo parado", preview.timeText)
        assertEquals(listOf("Questão 1", "Questão 2"), preview.questions.map { it.tab.label })
        assertEquals(listOf("Dissertativa", "Prática"), preview.questions.map { it.tab.kindLabel })
        assertTrue(preview.questions.none { it.tab.answered })
        assertEquals("Explique.", preview.questions[0].statement)
        assertTrue(preview.questions[0].isEssay)
        assertFalse(preview.questions[1].isEssay)
        assertEquals(StatementImageUiState.Ready(bytes), preview.questions[0].image)
        assertIs<StatementImageUiState.Failed>(preview.questions[1].image)
        assertEquals(listOf("Leia.md", "src/Main.kt"), preview.questions[1].projectFiles)
        assertEquals(ExamCheck.of(exam, store::read), preview.checks)
    }

    @Test
    fun `previa sem horario mostra tempo de prova parado`() {
        val exam = template(listOf(ExamQuestion.Essay("Um."), ExamQuestion.Practical("Dois.", project = project)), minutes = null)
        assertEquals("Tempo de prova 00:00 · tempo parado", ExamPreviewUiState.of(exam) { null }.timeText)
    }

    /** Achado 2a da revisão final: a conferência mostra a entrega que passaria do limite de arquivos. */
    @Test
    fun `entrega com arquivos demais aparece como problema`() {
        val big = (1..50).associate { "Arquivo$it.kt" to "fun a() {}" }
        val exam = template(listOf(ExamQuestion.Essay("Explique."), ExamQuestion.Practical("Programe.", project = big)))

        val items = ExamCheck.of(exam, store::read)

        assertTrue(CheckItem(false, "A entrega teria 51 arquivos; o limite é 50 (respostas e projetos somados).") in items)
    }
}
