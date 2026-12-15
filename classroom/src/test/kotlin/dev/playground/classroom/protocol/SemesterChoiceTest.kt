package dev.playground.classroom.protocol

import kotlin.test.Test
import kotlin.test.assertEquals

class SemesterChoiceTest {
    private fun <T> ida(serializer: kotlinx.serialization.KSerializer<T>, value: T): T =
        ClassroomProtocol.json.decodeFromString(serializer, ClassroomProtocol.json.encodeToString(serializer, value))

    @Test
    fun `escolha de semestre volta igual pela rede`() {
        val escolha = StudentMessage.SemesterChosen("sem-2")
        assertEquals(escolha, ida(StudentMessage.serializer(), escolha))
    }

    @Test
    fun `agora nao volta como escolha sem semestre`() {
        val escolha = StudentMessage.SemesterChosen(null)
        assertEquals(escolha, ida(StudentMessage.serializer(), escolha))
    }

    @Test
    fun `professor manda a lista de semestres`() {
        val lista = TeacherMessage.SemestersAvailable(listOf(SemesterOption("sem-1", "2026/2"), SemesterOption("sem-2", "2027/1")))
        assertEquals(lista, ida(TeacherMessage.serializer(), lista))
    }
}
