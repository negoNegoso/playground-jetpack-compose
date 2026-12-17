package dev.playground.classroom.protocol

import dev.playground.classroom.protocol.ClassroomProtocol.EXAM_MAX_TOTAL_CHARS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ExamMessagesTest {
    private val json = ClassroomProtocol.json

    @Test
    fun protocoloSobeParaSete() {
        assertEquals(7, ClassroomProtocol.VERSION)
    }

    @Test
    fun examStartedLevaAsQuestoesEFazIdaEVolta() {
        val questions = listOf(
            ExamQuestionInfo("essay", "Explique.", emptyMap(), ImageRef("a.png", bytes = 120, sha256 = "ab12")),
            ExamQuestionInfo("practical", "Programe.", mapOf("Main.kt" to "fun main() {}"), image = null),
        )
        val msg = TeacherMessage.ExamStarted(ExamInfo("p1", "Prova 1", questions, endsAtMillis = 900_000L, serverNowMillis = 1_000L))
        val line = json.encodeToString(TeacherMessage.serializer(), msg)
        assertTrue("\"questions\"" in line && "\"files\"" !in line, line)
        assertEquals(msg, json.decodeFromString(TeacherMessage.serializer(), line))
    }

    @Test
    fun examImageTemTipoProprioEFazIdaEVolta() {
        val msg = TeacherMessage.ExamImage("p1", "a.png", base64 = "iVBORw0KGgo=")
        val line = json.encodeToString(TeacherMessage.serializer(), msg)
        assertTrue("\"type\":\"exam-image\"" in line, line)
        assertEquals(msg, json.decodeFromString(TeacherMessage.serializer(), line))
    }

    @Test
    fun infoDaQuestaoDizOTipoELimpaOProjeto() {
        val essay = ExamQuestionInfo.from(ExamQuestion.Essay("Explique."), image = null)
        val practical = ExamQuestionInfo.from(
            ExamQuestion.Practical("Programe.", project = mapOf("Main.kt" to "x", "../fora.kt" to "y")),
            image = ImageRef("b.png", 3, "ff"),
        )
        assertEquals("essay", essay.kind)
        assertEquals("practical", practical.kind)
        assertEquals(mapOf("Main.kt" to "x"), practical.project)
        assertEquals("b.png", practical.image?.id)
    }

    @Test
    fun imagemDoMaiorTamanhoCabeNaLinha() {
        val base64 = java.util.Base64.getEncoder().encodeToString(ByteArray(ExamImageRules.MAX_BYTES))
        val line = json.encodeToString(TeacherMessage.serializer(), TeacherMessage.ExamImage("p1", "a.png", base64))
        assertTrue(line.length < ClassroomProtocol.MAX_MESSAGE_CHARS, "linha com ${line.length} caracteres")
    }

    @Test
    fun examEndedEReceiptFazemIdaEVolta() {
        val ended = TeacherMessage.ExamEnded("p1", serverNowMillis = 5L)
        val refused = TeacherMessage.ExamRefused("p1", "A prova já terminou.")
        val receipt = TeacherMessage.ExamReceipt("p1", receivedAtMillis = 6L, fileCount = 2, code = "ABC234", droppedFiles = 0, lateByNetwork = false)
        for (m in listOf<TeacherMessage>(ended, receipt, refused)) {
            assertEquals(m, json.decodeFromString(TeacherMessage.serializer(), json.encodeToString(TeacherMessage.serializer(), m)))
        }
    }

    @Test
    fun submissionFazIdaEVolta() {
        val msg = StudentMessage.ExamSubmission("p1", mapOf("Main.kt" to "x"), submittedAtMillis = 7L, lateByNetwork = true)
        val back = json.decodeFromString(StudentMessage.serializer(), json.encodeToString(StudentMessage.serializer(), msg))
        assertEquals(msg, back)
        assertIs<StudentMessage.ExamSubmission>(back)
    }

    @Test
    fun piorCasoDeEscapeCabeNaLinha() {
        // Aspas viram \" no JSON (dobram): 400 mil caracteres de aspas são o pior caso dentro do limite de entrega.
        val quotes = "\"".repeat(ClassroomProtocol.EXAM_MAX_TOTAL_CHARS / 50)
        val files = (1..50).associate { "f$it.kt" to quotes }
        val line = json.encodeToString(StudentMessage.serializer(), StudentMessage.ExamSubmission("p1", files, 1L, false))
        assertTrue(line.length < ClassroomProtocol.MAX_MESSAGE_CHARS, "linha com ${line.length} caracteres")
    }
}
