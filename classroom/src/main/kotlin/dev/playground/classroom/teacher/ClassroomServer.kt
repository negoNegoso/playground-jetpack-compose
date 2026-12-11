package dev.playground.classroom.teacher

import dev.playground.classroom.discovery.DiscoveryResponder
import dev.playground.classroom.protocol.Assignment
import dev.playground.classroom.protocol.ClassroomProtocol
import dev.playground.classroom.protocol.ClassroomSettings
import dev.playground.classroom.protocol.StudentMessage
import dev.playground.classroom.protocol.TeacherMessage
import dev.playground.classroom.transport.JsonLineChannel
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Servidor do app do professor: responde à descoberta (UDP), aceita os alunos (TCP)
 * e mantém a lista de presença.
 */
class ClassroomServer(
    private val teacherName: String,
    parentScope: CoroutineScope,
    private val tcpPort: Int = ClassroomProtocol.TCP_PORT,
    private val discoveryPort: Int = ClassroomProtocol.DISCOVERY_PORT,
    val registry: PresenceRegistry = PresenceRegistry(),
    private val keepAliveMillis: Long = ClassroomProtocol.KEEP_ALIVE_MILLIS,
    private val readTimeoutMillis: Int = ClassroomProtocol.READ_TIMEOUT_MILLIS,
) {
    /**
     * Escopo próprio, com handler que engole exceções: o escopo do app vem da
     * tela (Compose), que fecha a janela com qualquer exceção solta. Um aluno
     * caindo nunca pode derrubar o app do professor.
     */
    private val scope = CoroutineScope(
        parentScope.coroutineContext + SupervisorJob(parentScope.coroutineContext[Job]) + Dispatchers.IO +
            CoroutineExceptionHandler { _, _ -> },
    )
    private val sessions = ConcurrentHashMap<Long, Session>()

    private class Session(val studentId: String, val channel: JsonLineChannel)
    private val nextSessionId = AtomicLong()
    private val _settings = MutableStateFlow(ClassroomSettings())

    @Volatile
    private var updatePort: Int? = null
    private var serverSocket: ServerSocket? = null
    private var responder: DiscoveryResponder? = null

    val students: StateFlow<List<StudentPresence>> get() = registry.students
    val settings: StateFlow<ClassroomSettings> = _settings.asStateFlow()

    /** Abre as portas. Devolve a porta TCP usada (útil quando [tcpPort] é 0, nos testes). */
    fun start(): Int {
        val server = ServerSocket(tcpPort).also { serverSocket = it }
        responder = DiscoveryResponder(teacherName, server.localPort, discoveryPort).also { r -> scope.launch { runCatching { r.run() } } }
        scope.launch { runCatching { acceptLoop(server) } }
        return server.localPort
    }

    val discoveryPortInUse: Int? get() = responder?.port

    fun updateSettings(settings: ClassroomSettings) {
        _settings.value = settings
        broadcast(TeacherMessage.SettingsChanged(settings))
    }

    /** Há versão nova do playground no servidor HTTP [port]: avisa todos os alunos. */
    fun offerUpdate(port: Int) {
        updatePort = port
        broadcast(TeacherMessage.UpdateAvailable(port))
    }

    /** Envia um enunciado. [to]: id do aluno, ou null para a turma toda. Devolve quantos receberam. */
    fun sendAssignment(assignment: Assignment, to: String? = null): Int =
        send(TeacherMessage.AssignmentSent(assignment), to)

    /** Envia um aviso. [to]: id do aluno, ou null para a turma toda. Devolve quantos receberam. */
    fun sendAnnouncement(text: String, to: String? = null): Int = send(TeacherMessage.AnnouncementSent(text), to)

    /** Professor atendeu o aluno: a mão abaixa nos dois lados. */
    fun lowerHand(studentId: String) {
        registry.lowerHand(studentId)
        send(TeacherMessage.HandLowered, studentId)
    }

    private fun broadcast(message: TeacherMessage) {
        send(message, to = null)
    }

    private fun send(message: TeacherMessage, to: String?): Int =
        sessions.values
            .filter { to == null || it.studentId == to }
            .count { session -> runCatching { session.channel.send(TeacherMessage.serializer(), message) }.isSuccess }

    fun stop() {
        runCatching { serverSocket?.close() }
        runCatching { responder?.close() }
        sessions.values.forEach { it.channel.close() }
        scope.cancel()
    }

    private fun acceptLoop(server: ServerSocket) {
        while (scope.isActive && !server.isClosed) {
            val socket = runCatching { server.accept() }.getOrNull() ?: continue
            scope.launch { handle(socket) }
        }
    }

    private suspend fun handle(socket: Socket) {
        socket.soTimeout = readTimeoutMillis
        socket.tcpNoDelay = true
        val channel = JsonLineChannel(socket)
        val sessionId = nextSessionId.incrementAndGet()
        var studentId: String? = null
        var keepAlive: Job? = null
        try {
            val hello = channel.receive(StudentMessage.serializer()) as? StudentMessage.Hello ?: return
            if (hello.protocolVersion != ClassroomProtocol.VERSION) {
                channel.send(TeacherMessage.serializer(), TeacherMessage.Rejected("Versões diferentes do playground e do app do professor. Atualize os dois.", updatePort))
                return
            }
            studentId = hello.machine.hostName
            registry.connected(sessionId, hello.machine, channel.remoteAddress, hello.status, hello.handRaised)
            sessions[sessionId] = Session(studentId, channel)
            channel.send(TeacherMessage.serializer(), TeacherMessage.Welcome(teacherName, _settings.value, updatePort))
            keepAlive = scope.launch {
                try {
                    while (isActive) {
                        delay(keepAliveMillis)
                        channel.send(TeacherMessage.serializer(), TeacherMessage.KeepAlive)
                    }
                } catch (_: IOException) {
                    channel.close() // aluno caiu: a leitura abaixo termina e marca "saiu da rede"
                }
            }
            while (true) {
                when (val message = channel.receive(StudentMessage.serializer()) ?: break) {
                    is StudentMessage.StatusChanged -> registry.statusChanged(sessionId, studentId, message.status)
                    is StudentMessage.HandChanged -> registry.handChanged(sessionId, studentId, message.raised)
                    StudentMessage.KeepAlive, is StudentMessage.Hello -> Unit
                }
            }
        } catch (_: Exception) {
            // Timeout, cabo desligado, JSON inválido: tudo vira "saiu da rede".
        } finally {
            keepAlive?.cancel()
            sessions.remove(sessionId)
            channel.close()
            studentId?.let { registry.disconnected(sessionId, it) }
        }
    }
}
