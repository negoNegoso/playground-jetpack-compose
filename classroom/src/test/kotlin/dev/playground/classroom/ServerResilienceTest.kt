package dev.playground.classroom

import dev.playground.classroom.protocol.ClassroomProtocol
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.protocol.StudentMessage
import dev.playground.classroom.protocol.StudentStatus
import dev.playground.classroom.teacher.ClassroomServer
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Bug: aluno desconectando derrubava o app do professor. No app, o escopo vem
 * da tela (Compose), que repassa qualquer exceção solta e fecha a janela.
 * Aqui o escopo "pai" registra essas exceções: nenhuma pode escapar.
 */
class ServerResilienceTest {
    private val escaped = CopyOnWriteArrayList<Throwable>()
    private val parent = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e -> escaped += e })

    private fun hello(name: String) = ClassroomProtocol.json.encodeToString(
        StudentMessage.serializer(),
        StudentMessage.Hello(ClassroomProtocol.VERSION, MachineInfo(name, "aluno", "Windows"), StudentStatus()),
    ) + "\n"

    @Test
    fun `alunos caindo no meio do keep-alive nao derrubam o professor`() = runBlocking {
        val server = ClassroomServer("Prof", parent, tcpPort = 0, discoveryPort = 0, keepAliveMillis = 1, readTimeoutMillis = 2_000)
        val port = server.start()

        repeat(40) { i ->
            val socket = Socket("127.0.0.1", port)
            socket.getOutputStream().write(hello("PC-$i").toByteArray())
            socket.getOutputStream().flush()
            delay(15) // professor manda keep-alives sem parar
            socket.setSoLinger(true, 0) // fecha "na marra" (RST), como cabo puxado
            socket.close()
        }
        withTimeout(10_000) { while (server.students.value.count { !it.isOnline } < 40) delay(20) }

        assertEquals(emptyList(), escaped.map { it.toString() }, "exceções escaparam para o app do professor")
        assertTrue(parent.coroutineContext[kotlinx.coroutines.Job]!!.isActive)
        server.stop()
        parent.cancel()
    }

    @Test
    fun `professor caindo varias vezes nao derruba o playground do aluno`() = runBlocking {
        val client = dev.playground.classroom.student.ClassroomClient(
            discovery = { emptyList() },
            parentScope = parent,
            machine = { MachineInfo("PC-1", "aluno", "Linux") },
            retryMillis = 10,
            keepAliveMillis = 1,
        )
        repeat(10) {
            val server = ClassroomServer("Prof", parent, tcpPort = 0, discoveryPort = 0, keepAliveMillis = 1)
            val port = server.start()
            client.connectTo(dev.playground.classroom.discovery.TeacherEndpoint("127.0.0.1", port))
            withTimeout(10_000) {
                while (client.state.value !is dev.playground.classroom.student.ConnectionState.Connected) delay(5)
            }
            server.stop()
        }
        delay(200)
        assertEquals(emptyList(), escaped.map { it.toString() }, "exceções escaparam para o playground do aluno")
        client.stop()
        parent.cancel()
    }
}
