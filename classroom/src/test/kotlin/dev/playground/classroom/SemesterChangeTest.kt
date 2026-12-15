package dev.playground.classroom

import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.protocol.StudentStatus
import dev.playground.classroom.teacher.PresenceRegistry
import kotlin.test.Test
import kotlin.test.assertEquals

class SemesterChangeTest {
    private val registry = PresenceRegistry { 1_000L }
    private fun machine(name: String) = MachineInfo(name, "aluno", "Windows 11")

    @Test
    fun professorTrocaOSemestreDoAlunoConectado() {
        registry.connected(1, machine("LAB1-PC01"), "10.0.0.5", StudentStatus(), semesterId = "s1")
        registry.semesterChanged("LAB1-PC01", "s2")
        assertEquals("s2", registry.students.value.single().semesterId)
    }

    @Test
    fun trocaParaSemestreNuloTiraOAluno() {
        registry.connected(1, machine("LAB1-PC01"), "10.0.0.5", StudentStatus(), semesterId = "s1")
        registry.semesterChanged("LAB1-PC01", null)
        assertEquals(null, registry.students.value.single().semesterId)
    }
}
