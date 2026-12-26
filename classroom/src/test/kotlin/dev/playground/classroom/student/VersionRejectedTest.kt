package dev.playground.classroom.student

import dev.playground.classroom.discovery.TeacherDiscovery
import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.protocol.ClassroomProtocol
import dev.playground.classroom.protocol.ClassroomSettings
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.protocol.TeacherMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertFalse

/** Regra do produto: mudança de protocolo recusa a versão antiga COM aviso para atualizar. */
class VersionRejectedTest {
    @Test
    fun `recusa por versao liga o aviso e a conexao aceita desliga`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val server = ServerSocket(0)
        val accept = AtomicBoolean(false)
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                thread(isDaemon = true) {
                    socket.use {
                        val reader = it.getInputStream().bufferedReader()
                        reader.readLine() // Hello
                        val reply: TeacherMessage = if (accept.get()) {
                            TeacherMessage.Welcome("Prof", ClassroomSettings())
                        } else {
                            TeacherMessage.Rejected("versão")
                        }
                        val line = ClassroomProtocol.json.encodeToString(TeacherMessage.serializer(), reply)
                        it.getOutputStream().apply { write("$line\n".toByteArray()); flush() }
                        if (accept.get()) reader.readLine() // fica conectado até o teste acabar
                    }
                }
            }
        }
        val endpoint = TeacherEndpoint("127.0.0.1", server.localPort, "Prof")
        val client = ClassroomClient(
            TeacherDiscovery { listOf(endpoint) },
            scope,
            machine = { MachineInfo("PC-1", "aluno", "Linux") },
            retryMillis = 50,
        )
        assertFalse(client.versionRejected.value)
        client.start()
        withTimeout(5_000) { while (!client.versionRejected.value) delay(20) }

        accept.set(true)
        withTimeout(5_000) { while (client.versionRejected.value || client.state.value !is ConnectionState.Connected) delay(20) }

        client.stop()
        server.close()
        scope.cancel()
    }
}
