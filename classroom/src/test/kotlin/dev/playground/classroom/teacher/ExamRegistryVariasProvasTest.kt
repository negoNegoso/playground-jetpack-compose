package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.protocol.StudentMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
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
        assertEquals(listOf("Prova A"), registry.claim("PC-01", "s1").map { it.title })
        assertEquals(listOf("Prova B"), registry.claim("PC-02", "s3").map { it.title })
        assertEquals(emptyList(), registry.claim("PC-03", null))
    }

    @Test
    fun computadorFazDuasProvasAoMesmoTempo() {
        registry.start("LDDM", questions, emptyMap(), 30, ExamTarget.AllFree)
        registry.start("PDMII", questions, emptyMap(), 60, ExamTarget.Semester("s1"))
        assertEquals(listOf("LDDM", "PDMII"), registry.claim("PC-01", "s1").map { it.title })
        assertEquals(listOf("LDDM", "PDMII"), registry.openRunsOf("PC-01").map { it.title })
        // Já está nas duas: não recebe de novo.
        assertEquals(emptyList(), registry.claim("PC-01", "s1"))
    }

    @Test
    fun provaQueComecaDepoisEntraParaQuemJaEstaEmOutra() {
        registry.start("LDDM", questions, emptyMap(), 30, ExamTarget.AllFree)
        assertEquals(listOf("LDDM"), registry.claim("PC-01", null).map { it.title })
        registry.start("PDMII", questions, emptyMap(), 30, ExamTarget.AllFree)
        assertEquals(listOf("PDMII"), registry.claim("PC-01", null).map { it.title })
        assertEquals(2, registry.openRunsOf("PC-01").size)
    }

    @Test
    fun mesmaProvaDuasVezesNaoDuplica() {
        assertTrue(registry.start("LDDM", questions, emptyMap(), 30, ExamTarget.AllFree))
        // Clique duplo em "Aplicar" para o mesmo alvo: recusado, sem segunda barra vazia.
        assertFalse(registry.start("LDDM", questions, emptyMap(), 30, ExamTarget.AllFree))
        assertEquals(1, registry.runs.value.size)
        assertEquals(listOf("LDDM"), registry.claim("PC-01", null).map { it.title })
        assertEquals(emptyList(), registry.claim("PC-01", null))
        assertEquals(1, registry.openRunsOf("PC-01").size)
    }

    @Test
    fun mesmaProvaDuasVezesNoMesmoSemestreNaoVoltaDepoisDoFim() {
        assertTrue(registry.start("LDDM", questions, emptyMap(), 30, ExamTarget.Semester("s1")))
        assertFalse(registry.start("LDDM", questions, emptyMap(), 30, ExamTarget.Semester("s1")))
        assertTrue(registry.start("LDDM", questions, emptyMap(), 30, ExamTarget.Semester("s3")))
        registry.claim("PC-01", "s1")
        val doS1 = registry.runs.value.single { it.title == "LDDM" && it.target == ExamTarget.Semester("s1") }
        assertTrue(registry.end(doS1.id))
        registry.start("PDMII", questions, emptyMap(), 30, ExamTarget.Semester("s1"))
        assertEquals(listOf("PDMII"), registry.claim("PC-01", "s1").map { it.title })
    }

    @Test
    fun mesmaProvaParaAlvosQueSeCruzamNaoVoltaDepoisDoFim() {
        // LDDM para todos e, enquanto aberta, LDDM para o s1: quem é do s1 já fez a primeira e não recebe a segunda.
        assertTrue(registry.start("LDDM", questions, emptyMap(), 30, ExamTarget.AllFree))
        now += 1_000
        assertTrue(registry.start("LDDM", questions, emptyMap(), 30, ExamTarget.Semester("s1")))
        assertEquals(1, registry.claim("PC-01", "s1").size)
        val geral = registry.runs.value.single { it.target == ExamTarget.AllFree }
        now += 1_000
        assertTrue(registry.end(geral.id))
        assertEquals(emptyList(), registry.claim("PC-01", "s1").map { it.title })
        // Quem chega depois do fim da geral ainda recebe a do s1.
        assertEquals(listOf("LDDM"), registry.claim("PC-02", "s1").map { it.title })
    }

    @Test
    fun depoisDoFimAMesmaProvaPodeSerAplicadaDeNovo() {
        assertTrue(registry.start("LDDM", questions, emptyMap(), 30, ExamTarget.AllFree))
        registry.claim("PC-01", null)
        assertTrue(registry.end(runOf("LDDM").id))
        now += 1_000
        assertTrue(registry.start("LDDM", questions, emptyMap(), 30, ExamTarget.AllFree))
        assertEquals(listOf("LDDM"), registry.claim("PC-01", null).map { it.title })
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
        registry.start("Prova A", questions, emptyMap(), 30, ExamTarget.AllFree)
        registry.start("Prova B", questions, emptyMap(), 30, ExamTarget.AllFree)
        registry.claim("PC-01", null)
        assertTrue(registry.end(runOf("Prova A").id))
        assertTrue(runOf("Prova A").ended)
        assertFalse(runOf("Prova B").ended)
        assertEquals(listOf("Prova B"), registry.openRunsOf("PC-01").map { it.title })
        assertEquals(listOf("Prova A", "Prova B"), registry.runsOf("PC-01").map { it.title })
    }

    @Test
    fun entregaDeProvaEmQueNaoEstaEhRecusada() {
        registry.start("Prova A", questions, emptyMap(), 30, ExamTarget.AllFree)
        registry.start("Prova B", questions, emptyMap(), 30, ExamTarget.Semester("s3"))
        registry.claim("PC-01", null)
        val deB = StudentMessage.ExamSubmission(runOf("Prova B").id, files, submittedAtMillis = now, lateByNetwork = false)
        assertIs<SubmitResult.Refused>(registry.recordSubmission("PC-01", deB))
    }

    @Test
    fun entregaDeCadaProvaFicaNaSuaProva() {
        registry.start("Prova A", questions, emptyMap(), 30, ExamTarget.AllFree)
        registry.start("Prova B", questions, emptyMap(), 30, ExamTarget.AllFree)
        registry.claim("PC-01", null)
        val deA = StudentMessage.ExamSubmission(runOf("Prova A").id, mapOf("a.kt" to "A"), now, lateByNetwork = false)
        val deB = StudentMessage.ExamSubmission(runOf("Prova B").id, mapOf("b.kt" to "B"), now, lateByNetwork = false)
        assertIs<SubmitResult.Accepted>(registry.recordSubmission("PC-01", deA))
        assertIs<SubmitResult.Accepted>(registry.recordSubmission("PC-01", deB))
        assertEquals(setOf("a.kt"), runOf("Prova A").deliveries.getValue("PC-01").files.keys)
        assertEquals(setOf("b.kt"), runOf("Prova B").deliveries.getValue("PC-01").files.keys)
    }

    @Test
    fun inExamListaOsTitulosDasProvasAbertas() {
        registry.start("Prova A", questions, emptyMap(), 30, ExamTarget.AllFree)
        registry.start("Prova B", questions, emptyMap(), 30, ExamTarget.AllFree)
        registry.claim("PC-01", null)
        assertEquals(mapOf("PC-01" to listOf("Prova A", "Prova B")), registry.inExam.value)
        registry.end(runOf("Prova A").id)
        assertEquals(mapOf("PC-01" to listOf("Prova B")), registry.inExam.value)
        registry.end(runOf("Prova B").id)
        assertEquals(emptyMap(), registry.inExam.value)
    }

    @Test
    fun provaParaComputadoresAceitaQuemEstaEmOutraProva() {
        registry.start("Prova A", questions, emptyMap(), 30, ExamTarget.AllFree)
        registry.claim("PC-01", null)
        assertTrue(registry.start("Prova B", questions, emptyMap(), 30, ExamTarget.Computers(setOf("PC-01", "PC-02"))))
        assertEquals(ExamTarget.Computers(setOf("PC-01", "PC-02")), runOf("Prova B").target)
        assertEquals(listOf("Prova B"), registry.claim("PC-01", null).map { it.title })
    }

    @Test
    fun provaParaComputadoresTiraQuemJaTemProvaDeMesmoTitulo() {
        registry.start("LDDM", questions, emptyMap(), 30, ExamTarget.AllFree)
        registry.claim("PC-01", null)
        assertFalse(registry.start("LDDM", questions, emptyMap(), 30, ExamTarget.Computers(setOf("PC-01"))))
        assertTrue(registry.start("LDDM", questions, emptyMap(), 30, ExamTarget.Computers(setOf("PC-01", "PC-02"))))
        assertEquals(ExamTarget.Computers(setOf("PC-02")), registry.runs.value.last().target)
    }
}
