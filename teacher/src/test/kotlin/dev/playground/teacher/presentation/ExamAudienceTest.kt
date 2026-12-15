package dev.playground.teacher.presentation

import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.teacher.ExamTarget
import dev.playground.classroom.teacher.StudentPresence
import dev.playground.classroom.protocol.StudentStatus
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExamAudienceTest {
    private fun aluno(nome: String, semestre: String?) = StudentPresence(
        id = nome,
        machine = MachineInfo(nome, "aluno", "Windows 11"),
        address = "10.0.0.5",
        status = StudentStatus(),
        connectedAtMillis = 0L,
        semesterId = semestre,
    )

    @Test
    fun provaParaTodosAlcancaQualquerAluno() {
        assertTrue(ExamAudience.reaches(ExamTarget.AllFree, aluno("PC01", null)))
    }

    @Test
    fun provaDeSemestreSoAlcancaOSemestreCerto() {
        val target = ExamTarget.Semester("s1")
        assertTrue(ExamAudience.reaches(target, aluno("PC01", "s1")))
        assertFalse(ExamAudience.reaches(target, aluno("PC02", "s2")))
        assertFalse(ExamAudience.reaches(target, aluno("PC03", null)))
    }

    @Test
    fun provaDeComputadoresSoAlcancaQuemEstaNaLista() {
        val target = ExamTarget.Computers(setOf("PC01"))
        assertTrue(ExamAudience.reaches(target, aluno("PC01", null)))
        assertFalse(ExamAudience.reaches(target, aluno("PC02", null)))
    }
}
