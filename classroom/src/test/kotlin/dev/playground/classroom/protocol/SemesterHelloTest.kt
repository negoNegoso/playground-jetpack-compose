package dev.playground.classroom.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SemesterHelloTest {
    private val machine = MachineInfo("PC01", "aluno", "Windows 11")

    @Test
    fun `hello com semestre volta igual depois de ida e volta pela rede`() {
        val hello = StudentMessage.Hello(ClassroomProtocol.VERSION, machine, StudentStatus(), semesterId = "sem-3")
        val text = ClassroomProtocol.json.encodeToString(StudentMessage.serializer(), hello)
        assertEquals(hello, ClassroomProtocol.json.decodeFromString(StudentMessage.serializer(), text))
    }

    @Test
    fun `hello sem escolha de semestre tem semestre nulo`() {
        val hello = StudentMessage.Hello(ClassroomProtocol.VERSION, machine, StudentStatus())
        assertNull(hello.semesterId)
        val text = ClassroomProtocol.json.encodeToString(StudentMessage.serializer(), hello)
        assertNull((ClassroomProtocol.json.decodeFromString(StudentMessage.serializer(), text) as StudentMessage.Hello).semesterId)
    }
}
