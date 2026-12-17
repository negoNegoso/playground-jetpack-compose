package dev.playground.teacher.presentation

import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.protocol.StudentStatus
import dev.playground.classroom.teacher.StudentPresence
import kotlin.test.Test
import kotlin.test.assertEquals

class ExamComputerMapperTest {
    private fun aluno(nome: String, semestre: String? = null, offline: Boolean = false) = StudentPresence(
        id = nome,
        machine = MachineInfo(nome, "aluno", "Windows 11"),
        address = "10.0.0.5",
        status = StudentStatus(),
        connectedAtMillis = 0L,
        disconnectedAtMillis = if (offline) 1L else null,
        semesterId = semestre,
    )

    @Test
    fun listaSoOsConectadosEmOrdemDeNome() {
        val choices = ExamComputerMapper.map(
            students = listOf(aluno("PC03"), aluno("PC01"), aluno("PC02", offline = true)),
            inExam = emptyMap(),
            semesterNames = emptyMap(),
        )
        assertEquals(listOf("PC01", "PC03"), choices.map { it.id })
    }

    @Test
    fun detalheMostraSemestreEAsProvasEmQueJaEsta() {
        val choices = ExamComputerMapper.map(
            students = listOf(aluno("PC01", "s1"), aluno("PC02"), aluno("PC03", "s1")),
            inExam = mapOf("PC03" to listOf("LDDM", "PDMII")),
            semesterNames = mapOf("s1" to "2026/2"),
        )
        assertEquals(
            listOf(
                ExamComputerChoice("PC01", "PC01", "Semestre 2026/2"),
                ExamComputerChoice("PC02", "PC02", "Sem semestre"),
                ExamComputerChoice("PC03", "PC03", "Semestre 2026/2 · também em: LDDM, PDMII"),
            ),
            choices,
        )
    }
}
