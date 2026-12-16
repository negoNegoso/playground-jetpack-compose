package dev.playground.teacher.presentation

import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.teacher.ExamTemplate
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExamEditorStateTest {
    private fun png(): ByteArray = ByteArrayOutputStream().also {
        ImageIO.write(BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "png", it)
    }.toByteArray()

    private fun valid(): ExamEditorState {
        val empty = ExamEditorState.empty().copy(title = "Prova 1")
        return empty.questions.fold(empty) { s, q ->
            s.edit(q.key) {
                it.copy(
                    statement = "Enunciado",
                    project = if (q.kind == QuestionKind.PRACTICAL) ProjectDraft("p", mapOf("Main.kt" to "fun main() {}")) else null,
                )
            }
        }
    }

    @Test
    fun vaziaTemUmaDissertativaEUmaPraticaENaoSalva() {
        val s = ExamEditorState.empty()
        assertEquals(listOf(QuestionKind.ESSAY, QuestionKind.PRACTICAL), s.questions.map { it.kind })
        assertEquals(2, s.questions.map { it.key }.toSet().size)
        assertFalse(s.canSave)
        assertEquals("Dissertativas 1 de 2 · Práticas 1 de 2", s.compositionText)
    }

    @Test
    fun adicionarDuasDissertativasTravaOBotao() {
        val s = ExamEditorState.empty().addQuestion(QuestionKind.ESSAY)
        assertEquals(2, s.essayCount)
        assertFalse(s.canAddEssay)
        assertTrue(s.canAddPractical)
        assertEquals(s, s.addQuestion(QuestionKind.ESSAY))
    }

    @Test
    fun imagemGrandeGeraErroEMantemAAntiga() {
        val base = ExamEditorState.empty()
        val key = base.questions[0].key
        val withImage = base.attachImage(key, "a.png", png())
        assertNotNull(withImage.questions[0].image)
        assertNull(withImage.questions[0].imageError)
        val s = withImage.attachImage(key, "grande.png", ByteArray(600_000))
        assertTrue(s.questions[0].imageError!!.contains("586 KB"))
        assertEquals("a.png", s.questions[0].image!!.name)
        val ok = valid()
        assertFalse(ok.attachImage(ok.questions[0].key, "x", ByteArray(600_000)).canSave)
    }

    @Test
    fun imagemRecusadaQueMantemAAnteriorNaoBloqueiaSalvar() {
        val ok = valid()
        val key = ok.questions[0].key
        val comImagem = ok.attachImage(key, "a.png", png())
        assertTrue(comImagem.canSave)
        val recusada = comImagem.attachImage(key, "grande.png", ByteArray(600_000))
        assertNotNull(recusada.questions[0].imageError)
        assertEquals("a.png", recusada.questions[0].image!!.name)
        assertTrue(recusada.canSave)
    }

    @Test
    fun imagemRecusadaSemImagemAnteriorBloqueiaSalvar() {
        val ok = valid()
        assertFalse(ok.attachImage(ok.questions[0].key, "x.png", ByteArray(600_000)).canSave)
    }

    @Test
    fun imagemComCorpoQuebradoNaoEAceita() {
        val big = ByteArrayOutputStream().also {
            val img = BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB)
            val random = java.util.Random(1)
            for (x in 0 until 64) for (y in 0 until 64) img.setRGB(x, y, random.nextInt())
            ImageIO.write(img, "png", it)
        }.toByteArray()
        val broken = big.copyOf(big.size / 2)
        val base = valid()
        val key = base.questions[0].key
        val s = base.attachImage(key, "quebrada.png", broken)
        assertEquals("Não foi possível abrir esta imagem.", s.questions[0].imageError)
        assertNull(s.questions[0].image)
        assertFalse(s.canSave)
        // Com uma imagem boa antes, ela fica e salvar continua liberado.
        val kept = base.attachImage(key, "a.png", png()).attachImage(key, "quebrada.png", broken)
        assertEquals("a.png", kept.questions[0].image!!.name)
        assertEquals("Não foi possível abrir esta imagem.", kept.questions[0].imageError)
        assertTrue(kept.canSave)
    }

    @Test
    fun imagemGrandeMostraOTamanhoRealDoArquivo() {
        val base = ExamEditorState.empty()
        val key = base.questions[0].key
        val s = base.attachImage(key, "enorme.png", ByteArray(512_001), fileSize = 17L * 1024 * 1024)
        assertTrue(s.questions[0].imageError!!.contains("17408 KB"))
        assertNull(s.questions[0].image)
    }

    @Test
    fun removerImagemLimpaImagemEErro() {
        val base = ExamEditorState.empty()
        val key = base.questions[0].key
        val comErro = base.attachImage(key, "a.png", png()).attachImage(key, "grande.png", ByteArray(600_000))
        assertNotNull(comErro.questions[0].imageError)
        val s = comErro.removeImage(key)
        assertNull(s.questions[0].image)
        assertNull(s.questions[0].imageError)
        val sumida = ExamEditorState.from(
            ExamTemplate("t", "P", listOf(ExamQuestion.Essay("x", "img"), ExamQuestion.Practical("y")), null),
        ) { null }
        assertNotNull(sumida.questions[0].imageError)
        assertNull(sumida.removeImage(sumida.questions[0].key).questions[0].imageError)
    }

    @Test
    fun sizeTextDaImagemArredondaParaCima() {
        val base = ExamEditorState.empty()
        val img = base.attachImage(base.questions[0].key, "a.png", png()).questions[0].image!!
        assertEquals("${(img.bytes.size + 1023) / 1024} KB", img.sizeText)
    }

    @Test
    fun moverTrocaAOrdemELimitaNasPontas() {
        val s = ExamEditorState.empty()
        val (a, b) = s.questions.map { it.key }
        assertEquals(listOf(b, a), s.move(a, 1).questions.map { it.key })
        assertEquals(listOf(a, b), s.move(a, -1).questions.map { it.key })
    }

    @Test
    fun removerTiraAQuestao() {
        val s = ExamEditorState.empty()
        assertEquals(1, s.remove(s.questions[0].key).questions.size)
    }

    @Test
    fun provaValidaSalvaEConverteEmQuestoes() {
        val s = valid()
        assertTrue(s.canSave, s.errors.toString())
        val q = s.toQuestions { null }
        assertTrue(q[0] is ExamQuestion.Essay)
        assertEquals(mapOf("Main.kt" to "fun main() {}"), q[1].project)
    }

    @Test
    fun toQuestionsUsaOIdDaImagem() {
        val base = ExamEditorState.empty()
        val s = base.attachImage(base.questions[0].key, "a.png", png())
        assertEquals("img-1", s.toQuestions { "img-1" }[0].imageId)
        assertNull(s.toQuestions { null }[0].imageId)
    }

    @Test
    fun legadoTemErroDeFaltaDeDissertativa() {
        val t = ExamTemplate("1", "Antiga", emptyList(), null, legacyFiles = mapOf("a.md" to "x"))
        val s = ExamEditorState.from(t) { null }
        assertTrue("Falta pelo menos uma questão dissertativa." in s.errors)
        assertFalse(s.canSave)
    }

    @Test
    fun fromCarregaImagemEProjeto() {
        val bytes = png()
        val t = ExamTemplate(
            "1", "P",
            listOf(
                ExamQuestion.Essay("e", imageId = "i1"),
                ExamQuestion.Practical("p", project = mapOf("A.kt" to "x", "B.kt" to "y", "c.txt" to "z")),
            ),
            30,
        )
        val s = ExamEditorState.from(t) { if (it == "i1") bytes else null }
        assertEquals("1", s.id)
        assertTrue(s.timed)
        assertEquals("30", s.minutesText)
        assertEquals("i1", s.questions[0].image!!.imageId)
        assertEquals("3 arquivos", s.questions[1].project!!.summary.substringAfter("· "))
        assertTrue(s.canSave)
    }

    @Test
    fun imagemQueNaoAbrePedeParaEscolherDeNovo() {
        val t = ExamTemplate(
            "1", "P",
            listOf(ExamQuestion.Essay("e", imageId = "sumiu.png"), ExamQuestion.Practical("p", project = mapOf("A.kt" to "x"))),
            null,
        )
        val s = ExamEditorState.from(t) { null }
        assertNull(s.questions[0].image)
        assertEquals("A imagem desta questão não foi encontrada. Escolha de novo.", s.questions[0].imageError)
        assertNull(s.questions[1].imageError)
        assertFalse(s.canSave)
    }

    @Test
    fun resumoDoProjetoNoSingular() {
        assertEquals("login-inicial · 1 arquivo", ProjectDraft("login-inicial", mapOf("A.kt" to "")).summary)
    }

    @Test
    fun tituloEDuracaoInvalidos() {
        val s = valid().copy(title = " ", timed = true, minutesText = "4")
        assertTrue("O título da prova não pode ficar vazio." in s.errors)
        assertTrue("Entre 5 minutos e 6 horas." in s.errors)
        assertTrue(valid().copy(timed = true, minutesText = "abc").errors.contains("Entre 5 minutos e 6 horas."))
        assertTrue(valid().copy(timed = true, minutesText = "360").canSave)
        assertTrue(valid().copy(timed = false, minutesText = "4").canSave)
    }

    @Test
    fun tamanhoEmMilCaracteres() {
        val s = valid()
        val q = s.questions[0].key
        val big = s.edit(q) { it.copy(statement = "a".repeat(9_000)) }
        assertEquals("Tamanho: 9 mil de 300 mil caracteres", big.sizeText)
    }
}
