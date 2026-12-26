package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.ClassroomProtocol
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.protocol.StudentMessage
import dev.playground.classroom.protocol.StudentStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.Socket
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConnectionLimiterTest {
    @Test
    fun `limita por endereco e no total e devolve a vaga ao fechar`() {
        val limiter = ConnectionLimiter(maxTotal = 3, maxPerAddress = 2)
        assertTrue(limiter.tryAcquire("10.0.0.1"))
        assertTrue(limiter.tryAcquire("10.0.0.1"))
        assertFalse(limiter.tryAcquire("10.0.0.1"), "terceira do mesmo endereço")
        assertTrue(limiter.tryAcquire("10.0.0.2"))
        assertFalse(limiter.tryAcquire("10.0.0.3"), "passou do total")
        limiter.release("10.0.0.1")
        assertTrue(limiter.tryAcquire("10.0.0.3"))
        limiter.release("10.0.0.9") // endereço desconhecido: nada muda
        assertFalse(limiter.tryAcquire("10.0.0.4"))
    }

    @Test
    fun `conexoes alem do limite sao fechadas e o aluno de verdade ainda entra`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val server = ClassroomServer(
            "Prof", scope, tcpPort = 0, discoveryPort = 0, limiter = ConnectionLimiter(maxTotal = 10, maxPerAddress = 3),
        )
        val port = server.start()
        val idle = List(3) { Socket("127.0.0.1", port) } // ocupam as vagas sem mandar nada
        val extra = Socket("127.0.0.1", port).apply { soTimeout = 2_000 }
        assertEquals(-1, extra.getInputStream().read(), "a quarta conexão do mesmo endereço é fechada")

        idle.first().close() // libera uma vaga
        delay(200)
        val student = Socket("127.0.0.1", port)
        val hello = ClassroomProtocol.json.encodeToString(
            StudentMessage.serializer(),
            StudentMessage.Hello(ClassroomProtocol.VERSION, MachineInfo("PC-1", "aluno", "Windows"), StudentStatus()),
        )
        student.getOutputStream().apply { write("$hello\n".toByteArray()); flush() }
        withTimeout(5_000) { while (server.students.value.none { it.id == "PC-1" && it.isOnline }) delay(20) }

        (idle + extra + student).forEach { it.close() }
        server.stop()
        scope.cancel()
    }
}
