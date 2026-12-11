package dev.playground.classroom

import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.protocol.ClassroomProtocol
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TeacherEndpointTest {
    @Test
    fun `aceita endereco com e sem porta`() {
        assertEquals(TeacherEndpoint("192.168.0.10", ClassroomProtocol.TCP_PORT), TeacherEndpoint.parse(" 192.168.0.10 "))
        assertEquals(TeacherEndpoint("192.168.0.10", 5000), TeacherEndpoint.parse("192.168.0.10:5000"))
        assertEquals(TeacherEndpoint("prof-pc", ClassroomProtocol.TCP_PORT), TeacherEndpoint.parse("prof-pc"))
    }

    @Test
    fun `recusa endereco invalido`() {
        listOf("", "  ", "192.168.0.10:abc", "192.168.0.10:0", ":5000", "a b").forEach {
            assertNull(TeacherEndpoint.parse(it), "deveria recusar '$it'")
        }
    }
}
