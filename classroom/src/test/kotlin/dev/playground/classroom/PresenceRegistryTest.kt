package dev.playground.classroom

import dev.playground.classroom.protocol.CompileStatus
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.protocol.StudentStatus
import dev.playground.classroom.teacher.PresenceRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PresenceRegistryTest {
    private var now = 1_000L
    private val registry = PresenceRegistry { now }
    private fun machine(name: String) = MachineInfo(name, "aluno", "Windows 11")

    @Test
    fun `conecta, atualiza status e marca saida da rede`() {
        registry.connected(1, machine("LAB1-PC01"), "10.0.0.5", StudentStatus())
        registry.statusChanged(1, "LAB1-PC01", StudentStatus(CompileStatus.Errors, errorCount = 2))
        assertEquals(CompileStatus.Errors, registry.students.value.single().status.compile)

        now = 5_000L
        registry.disconnected(1, "LAB1-PC01")
        val student = registry.students.value.single()
        assertEquals(5_000L, student.disconnectedAtMillis)
        assertTrue(!student.isOnline)
    }

    @Test
    fun `queda de conexao antiga nao derruba quem ja reconectou`() {
        registry.connected(1, machine("PC01"), "10.0.0.5", StudentStatus())
        registry.connected(2, machine("PC01"), "10.0.0.5", StudentStatus())
        registry.disconnected(1, "PC01")
        registry.statusChanged(1, "PC01", StudentStatus(CompileStatus.Errors))

        val student = registry.students.value.single()
        assertNull(student.disconnectedAtMillis)
        assertEquals(CompileStatus.Idle, student.status.compile)
    }

    @Test
    fun `quem saiu aparece primeiro e pode ser dispensado`() {
        registry.connected(1, machine("PC-A"), "10.0.0.1", StudentStatus())
        registry.connected(2, machine("PC-B"), "10.0.0.2", StudentStatus())
        registry.disconnected(2, "PC-B")
        assertEquals(listOf("PC-B", "PC-A"), registry.students.value.map { it.id })

        registry.dismiss("PC-A") // online: não sai da lista
        registry.dismiss("PC-B")
        assertEquals(listOf("PC-A"), registry.students.value.map { it.id })
    }
}
