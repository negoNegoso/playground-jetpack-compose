package dev.playground.classroom.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Achado 2b da revisão final: a entrega é medida antes de sair e nunca passa do que o professor aceita. */
class ExamDeliveryRulesTest {

    private fun lineLength(files: Map<String, String>): Int = ClassroomProtocol.json.encodeToString(
        StudentMessage.serializer(),
        StudentMessage.ExamSubmission("p1", files, submittedAtMillis = Long.MAX_VALUE, lateByNetwork = true),
    ).length

    @Test
    fun entregaQueCabeSaiInteira() {
        val files = mapOf("questao-1.md" to "Resposta.", "questao-2/Main.kt" to "fun main() {}")

        val fit = ExamDeliveryRules.fit(files)

        assertEquals(files, fit.files)
        assertEquals(emptyList(), fit.oversized)
    }

    @Test
    fun praticaComArquivosDemaisLevaSoOQueCabeEAvisaAQuestao() {
        val files = mapOf("questao-1.md" to "Resposta.") + (1..60).associate { "questao-2/Arquivo$it.kt" to "x" }

        val fit = ExamDeliveryRules.fit(files)

        assertEquals(AssignmentRules.MAX_FILES, fit.files.size)
        assertEquals("Resposta.", fit.files["questao-1.md"])
        assertEquals(listOf(2), fit.oversized)
    }

    @Test
    fun respostasDissertativasEntramAntesDosProjetos() {
        val files = (1..60).associate { "questao-1/Arquivo$it.kt" to "x" } + mapOf("questao-2.md" to "Resposta.")

        val fit = ExamDeliveryRules.fit(files)

        assertEquals("Resposta.", fit.files["questao-2.md"])
        assertEquals(listOf(1), fit.oversized)
    }

    @Test
    fun praticaComTextoDemaisNaoPassaDoLimiteDeCaracteres() {
        val files = mapOf(
            "questao-1.md" to "Resposta.",
            "questao-2/A.kt" to "a".repeat(300_000),
            "questao-2/B.kt" to "b".repeat(300_000),
        )

        val fit = ExamDeliveryRules.fit(files)

        assertTrue(fit.files.values.sumOf { it.length } <= ClassroomProtocol.EXAM_MAX_TOTAL_CHARS)
        assertEquals(setOf("questao-1.md", "questao-2/A.kt"), fit.files.keys)
        assertEquals(listOf(2), fit.oversized)
    }

    @Test
    fun textoQueOJsonEscapaMuitoNaoPassaDoLimiteDaLinha() {
        // Caractere de controle vira "\u0001" no JSON: 6 vezes o tamanho, mesmo dentro do limite de caracteres.
        val files = mapOf("questao-1.md" to "ok", "questao-2/A.kt" to "\u0001".repeat(300_000))

        val fit = ExamDeliveryRules.fit(files)

        assertTrue(lineLength(fit.files) <= ClassroomProtocol.MAX_MESSAGE_CHARS)
        assertEquals(listOf(2), fit.oversized)
    }

    @Test
    fun mesmaEntregaPassadaDeNovoNaoMuda() {
        val files = mapOf("questao-1.md" to "Resposta.") + (1..60).associate { "questao-2/Arquivo$it.kt" to "x" }
        val once = ExamDeliveryRules.fit(files).files

        assertEquals(once, ExamDeliveryRules.fit(once).files)
    }
}
