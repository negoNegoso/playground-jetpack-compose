package dev.playground.classroom.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExamQuestionRulesTest {
    private val essay = ExamQuestion.Essay("Explique remember.")
    private val practical = ExamQuestion.Practical("Faça uma tela.")

    @Test
    fun composicaoValidaNaoTemProblemas() {
        assertEquals(emptyList(), ExamQuestionRules.problems(listOf(essay, practical)))
    }

    @Test
    fun faltaPraticaQuandoSoHaDissertativas() {
        assertEquals(listOf(QuestionProblem.MissingPractical), ExamQuestionRules.problems(listOf(essay, essay)))
    }

    @Test
    fun faltaDissertativaQuandoSoHaPraticas() {
        assertEquals(listOf(QuestionProblem.MissingEssay), ExamQuestionRules.problems(listOf(practical)))
    }

    @Test
    fun tresDissertativasSaoDemais() {
        val problems = ExamQuestionRules.problems(listOf(essay, essay, essay, practical))
        assertEquals(listOf(QuestionProblem.TooManyEssays), problems)
    }

    @Test
    fun tresPraticasSaoDemais() {
        val problems = ExamQuestionRules.problems(listOf(essay, practical, practical, practical))
        assertEquals(listOf(QuestionProblem.TooManyPracticals), problems)
    }

    @Test
    fun enunciadoEmBrancoEhVazio() {
        val problems = ExamQuestionRules.problems(listOf(ExamQuestion.Essay("  "), practical))
        assertEquals(listOf(QuestionProblem.EmptyStatement(0)), problems)
        assertEquals("O enunciado da questão 1 não pode ficar vazio.", problems.single().message)
    }

    @Test
    fun enunciadoComDezMilEUmCaracteresEhLongo() {
        val long = ExamQuestion.Practical("a".repeat(10_001))
        assertEquals(listOf(QuestionProblem.StatementTooLong(1)), ExamQuestionRules.problems(listOf(essay, long)))
        assertEquals(emptyList(), ExamQuestionRules.problems(listOf(essay, ExamQuestion.Practical("a".repeat(10_000)))))
    }

    @Test
    fun praticaComProjetoSemKotlinEhProblema() {
        val p = ExamQuestion.Practical("Faça.", project = mapOf("README.md" to "oi"))
        val problems = ExamQuestionRules.problems(listOf(essay, p))
        assertEquals(listOf(QuestionProblem.PracticalWithoutKotlin(1)), problems)
        assertEquals("O projeto da questão 2 não tem nenhum arquivo .kt.", problems.single().message)
    }

    @Test
    fun praticaSemProjetoEhValida() {
        assertEquals(emptyList(), ExamQuestionRules.problems(listOf(essay, ExamQuestion.Practical("Faça."))))
    }

    @Test
    fun provaMuitoGrandeEhProblema() {
        val p = ExamQuestion.Practical("Faça.", project = mapOf("Main.kt" to "x".repeat(300_001)))
        val problems = ExamQuestionRules.problems(listOf(essay, p))
        val tooLarge = problems.filterIsInstance<QuestionProblem.TooLarge>().single()
        assertEquals(300_001 + essay.statement.length + "Faça.".length, tooLarge.chars)
        assertEquals("A prova passou do limite de 300 mil caracteres (300 mil).", tooLarge.message)
        assertTrue(ExamQuestionRules.totalChars(listOf(essay, p)) > ExamQuestionRules.MAX_EXAM_CHARS)
    }

    @Test
    fun sanitizeProjectDescartaCaminhoPerigoso() {
        val clean = ExamQuestionRules.sanitizeProject(mapOf("Main.kt" to "ok", "../fora.kt" to "x", "a.exe" to "y"))
        assertEquals(mapOf("Main.kt" to "ok"), clean)
    }

    @Test
    fun jsonPreservaOTipo() {
        val json = ClassroomProtocol.json
        val list: List<ExamQuestion> = listOf(essay, ExamQuestion.Practical("P", "img1", mapOf("Main.kt" to "k")))
        val text = json.encodeToString(kotlinx.serialization.builtins.ListSerializer(ExamQuestion.serializer()), list)
        assertTrue(text.contains("\"type\":\"essay\""))
        assertTrue(text.contains("\"type\":\"practical\""))
        assertEquals(list, json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(ExamQuestion.serializer()), text))
    }

    /** Achado 2a da revisão final: a entrega do aluno não pode passar de AssignmentRules.MAX_FILES arquivos. */
    @Test
    fun projetosSomadosComAsDissertativasPassandoDoLimiteDeArquivosEhProblema() {
        val project = (1..49).associate { "Arquivo$it.kt" to "x" }
        val ok = ExamQuestionRules.problems(listOf(essay, ExamQuestion.Practical("Programe.", project = project)))
        assertEquals(emptyList(), ok)

        val problems = ExamQuestionRules.problems(listOf(essay, essay, ExamQuestion.Practical("Programe.", project = project)))
        assertEquals(listOf(QuestionProblem.TooManyDeliveryFiles(51)), problems)
        assertEquals("A entrega teria 51 arquivos; o limite é 50 (respostas e projetos somados).", problems.single().message)
    }

    @Test
    fun praticaSemProjetoContaUmArquivoNaEntrega() {
        val twoFiles = ExamQuestion.Practical("B", project = mapOf("A.kt" to "", "B.kt" to ""))
        assertEquals(4, ExamQuestionRules.deliveryFiles(listOf(essay, practical, twoFiles)))
    }
}
