package dev.playground.classroom.student

import dev.playground.classroom.protocol.ExamInfo
import dev.playground.classroom.protocol.ExamQuestionInfo
import dev.playground.classroom.protocol.TeacherMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExamTrackerTest {
    private var local = 50_000_000L
    private val tracker = ExamTracker { local }
    private val info = ExamInfo(
        id = "p1",
        title = "Prova 1",
        questions = listOf(ExamQuestionInfo("practical", "Programe.", mapOf("Main.kt" to "x"), image = null)),
        endsAtMillis = 900_000L,
        serverNowMillis = 100_000L,
    )

    @Test
    fun tempQueFaltaSegueOProfessorMesmoComRelogioLocalDiferente() {
        tracker.started(info) // professor: agora 100 s, fim 900 s; o aluno recebeu neste instante
        local += 200_000L // 200 s depois, no relógio local do aluno
        assertEquals(600_000L, tracker.remainingMillis())
    }

    @Test
    fun prorrogacaoMudaOFimNoRelogioDoProfessor() {
        tracker.started(info)
        tracker.extended("p1", endsAtMillis = 1_200_000L, serverNowMillis = 100_000L)
        assertEquals(1_100_000L, tracker.remainingMillis())
    }

    @Test
    fun semHorarioNaoHaRestante() {
        tracker.started(info.copy(endsAtMillis = null))
        assertNull(tracker.remainingMillis())
    }

    @Test
    fun encerradaFicaMarcadaEFicaComOTempoZerado() {
        tracker.started(info)
        tracker.ended("p1", serverNowMillis = 100_000L)
        assertTrue(tracker.view.value!!.ended)
    }

    @Test
    fun comprovanteEMotivoDeRecusaFicamNaProvaCerta() {
        tracker.started(info)
        tracker.receipt(TeacherMessage.ExamReceipt("p1", 1L, 1, "ABC234", 0, false))
        assertEquals("ABC234", tracker.view.value!!.receipt!!.code)
        tracker.refused("outra", "Entrega de outra prova.") // de outra prova: ignorado
        assertNull(tracker.view.value!!.refusal)
    }

    @Test
    fun entregaDepoisDoFimDeveSerMarcadaComoAtrasadaPorRede() {
        tracker.started(info)
        tracker.ended("p1", serverNowMillis = 100_000L)
        assertFalse(tracker.lateForEnd()) // encerrada ao vivo, sem falha de rede
        tracker.markDisconnected()
        assertTrue(tracker.lateForEnd()) // perdeu a conexão durante a prova
    }

    @Test
    fun sumirDoRelogioEMarcarFimLocalContaComoAtrasada() {
        tracker.started(info)
        local += 800_000L // quase 900 s: o aluno perdeu a conexão
        tracker.markDisconnected()
        local += 200_000L
        assertEquals(0L, tracker.remainingMillis())
        assertTrue(tracker.lateForEnd())
    }

    @Test
    fun tempoDeProvaSemHorarioContaDesdeOInicioDoProfessor() {
        tracker.started(info.copy(endsAtMillis = null, serverNowMillis = 100_000L)) // professor começou em 100 s
        local += 90_000L
        assertEquals(90_000L, tracker.elapsedMillis())
    }

    @Test
    fun reconectarNaProvaNaoApagaOComprovanteJaRecebido() {
        tracker.started(info)
        tracker.receipt(TeacherMessage.ExamReceipt("p1", 1L, 1, "ABC234", 0, false))
        tracker.started(info) // professor manda a prova de novo ao reconectar
        assertEquals("ABC234", tracker.view.value!!.receipt!!.code)
    }

    @Test
    fun questoesViramArquivosAchatadosProvisorios() {
        val questions = listOf(
            ExamQuestionInfo("essay", "Explique.", emptyMap(), image = null),
            ExamQuestionInfo("practical", "Programe.", mapOf("Main.kt" to "x", "../fora.kt" to "y"), image = null),
        )
        tracker.started(info.copy(questions = questions))
        assertEquals(
            mapOf("questao-1.md" to "Explique.", "questao-2.md" to "Programe.", "questao-2/Main.kt" to "x"),
            tracker.view.value!!.files,
        )
    }
}
