package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.protocol.StudentMessage
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** O app do professor fecha ou cai no meio da prova: ao reabrir, as provas continuam. */
class ExamSessionStoreTest {
    private var now = 1_000_000L
    private val dir = Files.createTempDirectory("provas-em-andamento")
    private val image = byteArrayOf(1, 2, 3)
    private val questions = listOf(
        ExamQuestion.Essay("Explique.", imageId = "img1"),
        ExamQuestion.Practical("Programe.", project = mapOf("Main.kt" to "fun main() {}")),
    )

    private fun store() = ExamSessionStore(dir, clock = { now })

    private fun reopen(): ExamRegistry = ExamRegistry(store()) { now }

    @Test
    fun `prova volta com horario, imagens, alunos e comprovante`() {
        val firstStore = store()
        val first = ExamRegistry(firstStore) { now }
        first.start("LDDM", questions, mapOf("img1" to image), 60, ExamTarget.Semester("s1"))
        first.claim("PC-01", "s1")
        val submission = StudentMessage.ExamSubmission(first.runs.value.single().id, mapOf("questao-1.md" to "x"), now, lateByNetwork = false)
        val accepted = assertIs<SubmitResult.Accepted>(first.recordSubmission("PC-01", submission))
        firstStore.awaitWrites()

        now += 5 * 60_000L
        val second = reopen()
        val run = second.runs.value.single()
        val before = first.runs.value.single()
        assertEquals(before.id, run.id)
        assertEquals(before.endsAtMillis, run.endsAtMillis)
        assertEquals(ExamTarget.Semester("s1"), run.target)
        assertContentEquals(image, run.images.getValue("img1"))
        assertEquals(listOf("LDDM"), second.openRunsOf("PC-01").map { it.title })
        assertEquals(mapOf("PC-01" to listOf("LDDM")), second.inExam.value)
        // Mesmo comprovante para o reenvio da mesma entrega, sem gravar de novo.
        val again = assertIs<SubmitResult.Accepted>(second.recordSubmission("PC-01", submission))
        assertTrue(again.isDuplicate)
        assertEquals(accepted.receipt, again.receipt)
    }

    @Test
    fun `prova que acabou enquanto o professor estava fechado volta encerrada`() {
        val firstStore = store()
        ExamRegistry(firstStore) { now }.start("LDDM", questions, emptyMap(), 30, ExamTarget.AllFree)
        firstStore.awaitWrites()
        now += 40 * 60_000L
        val second = reopen()
        second.expireIfDue()
        assertTrue(second.runs.value.single().ended)
    }

    @Test
    fun `provas antigas nao voltam e arquivo estragado nao impede o app de abrir`() {
        val firstStore = store()
        ExamRegistry(firstStore) { now }.start("LDDM", questions, mapOf("img1" to image), 30, ExamTarget.AllFree)
        firstStore.awaitWrites()
        now += ExamSessionStore.MAX_AGE_MILLIS + 1
        assertTrue(reopen().runs.value.isEmpty())
        assertTrue(Files.list(dir.resolve("imagens")).use { it.count() } == 0L, "imagens das provas antigas apagadas")

        Files.writeString(dir.resolve("provas.json"), "{ não é json")
        assertNull(store().load())
        assertTrue(reopen().runs.value.isEmpty())
    }
}
