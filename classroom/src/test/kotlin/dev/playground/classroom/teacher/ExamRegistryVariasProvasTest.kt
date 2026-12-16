package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.protocol.StudentMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExamRegistryVariasProvasTest {
    private var now = 1_000_000L
    private val registry = ExamRegistry { now }
    private val files = mapOf("Main.kt" to "fun main() {}")
    private val questions = listOf(ExamQuestion.Practical("Programe.", project = files))

    private fun runOf(title: String) = registry.runs.value.single { it.title == title }

    @Test
    fun duasProvasRodamAoMesmoTempoParaSemestresDiferentes() {
        assertTrue(registry.start("Prova A", questions, emptyMap(), 30, ExamTarget.Semester("s1")))
        assertTrue(registry.start("Prova B", questions, emptyMap(), 30, ExamTarget.Semester("s3")))
        assertEquals(listOf(false, false), registry.runs.value.map { it.ended })
    }

    @Test
    fun cadaAlunoRecebeSoAProvaDoSeuSemestre() {
        registry.start("Prova A", questions, emptyMap(), 30, ExamTarget.Semester("s1"))
        registry.start("Prova B", questions, emptyMap(), 30, ExamTarget.Semester("s3"))
        assertEquals("Prova A", registry.claim("PC-01", "s1")?.title)
        assertEquals("Prova B", registry.claim("PC-02", "s3")?.title)
        assertNull(registry.claim("PC-03", null))
    }

    @Test
    fun computadorFicaEmUmaProvaSo() {
        registry.start("Prova A", questions, emptyMap(), 30, ExamTarget.AllFree)
        assertEquals("Prova A", registry.claim("PC-01", null)?.title)
        registry.start("Prova B", questions, emptyMap(), 30, ExamTarget.AllFree)
        assertEquals("Prova A", registry.claim("PC-01", null)?.title)
    }

    @Test
    fun prorrogarUmaNaoMexeNaOutra() {
        registry.start("Prova A", questions, emptyMap(), 10, ExamTarget.Semester("s1"))
        registry.start("Prova B", questions, emptyMap(), 10, ExamTarget.Semester("s3"))
        assertTrue(registry.extend(runOf("Prova A").id, minutes = 5))
        assertEquals(now + 900_000L, runOf("Prova A").endsAtMillis)
        assertEquals(now + 600_000L, runOf("Prova B").endsAtMillis)
    }

    @Test
    fun encerrarUmaNaoEncerraAOutra() {
        registry.start("Prova A", questions, emptyMap(), 30, ExamTarget.Semester("s1"))
        registry.start("Prova B", questions, emptyMap(), 30, ExamTarget.Semester("s3"))
        assertTrue(registry.end(runOf("Prova A").id))
        assertTrue(runOf("Prova A").ended)
        assertFalse(runOf("Prova B").ended)
    }

    @Test
    fun entregaDeOutraProvaEhRecusada() {
        registry.start("Prova A", questions, emptyMap(), 30, ExamTarget.AllFree)
        registry.start("Prova B", questions, emptyMap(), 30, ExamTarget.Semester("s3"))
        registry.claim("PC-01", null)
        val deB = StudentMessage.ExamSubmission(runOf("Prova B").id, files, submittedAtMillis = now, lateByNetwork = false)
        assertIs<SubmitResult.Refused>(registry.recordSubmission("PC-01", deB))
    }

    @Test
    fun ocupadosMostraQuemEstaNumaProvaQueNaoTerminou() {
        registry.start("Prova A", questions, emptyMap(), 30, ExamTarget.AllFree)
        registry.claim("PC-01", null)
        assertEquals(setOf("PC-01"), registry.busy.value)
        registry.end(runOf("Prova A").id)
        assertEquals(emptySet(), registry.busy.value)
    }

    @Test
    fun provaParaComputadoresIgnoraQuemJaEstaEmOutraProva() {
        registry.start("Prova A", questions, emptyMap(), 30, ExamTarget.AllFree)
        registry.claim("PC-01", null)
        registry.start("Prova B", questions, emptyMap(), 30, ExamTarget.Computers(setOf("PC-01", "PC-02")))
        assertEquals(ExamTarget.Computers(setOf("PC-02")), runOf("Prova B").target)
        registry.end(runOf("Prova A").id)
        assertNull(registry.claim("PC-01", null))
    }

    @Test
    fun provaParaComputadoresTodosOcupadosNaoComeca() {
        registry.start("Prova A", questions, emptyMap(), 30, ExamTarget.AllFree)
        registry.claim("PC-01", null)
        assertFalse(registry.start("Prova B", questions, emptyMap(), 30, ExamTarget.Computers(setOf("PC-01"))))
        assertEquals(listOf("Prova A"), registry.runs.value.map { it.title })
    }
}
