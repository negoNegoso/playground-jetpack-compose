package dev.playground.classroom

import dev.playground.classroom.discovery.TeacherDiscovery
import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.discovery.UdpTeacherDiscovery
import dev.playground.classroom.protocol.ClassroomSettings
import dev.playground.classroom.protocol.CompileStatus
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.protocol.StudentStatus
import dev.playground.classroom.student.ClassroomClient
import dev.playground.classroom.student.ConnectionState
import dev.playground.classroom.teacher.ClassroomServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.InetAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Professor e aluno de verdade, conversando por localhost. */
class ClassroomConnectionTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val machine = MachineInfo("LAB2-PC07", "aluno", "Linux")

    @AfterTest
    fun tearDown() = scope.cancel()

    private fun server(name: String = "Prof. Yuri") =
        ClassroomServer(name, scope, tcpPort = 0, discoveryPort = 0, keepAliveMillis = 200, readTimeoutMillis = 2_000)

    private fun client(discovery: TeacherDiscovery) =
        ClassroomClient(discovery, scope, machine = { machine }, retryMillis = 100, keepAliveMillis = 200, readTimeoutMillis = 2_000)

    private suspend fun awaitUntil(message: String, condition: () -> Boolean) {
        try {
            withTimeout(10_000) { while (!condition()) delay(20) }
        } catch (e: Exception) {
            throw AssertionError("Tempo esgotado esperando: $message", e)
        }
    }

    @Test
    fun `aluno acha o professor sozinho, aparece online e manda o status`() = runBlocking {
        val server = server()
        server.start()
        val discovery = UdpTeacherDiscovery(
            port = server.discoveryPortInUse!!,
            waitMillis = 300,
            extraTargets = listOf(InetAddress.getLoopbackAddress()),
        )
        val client = client(discovery)
        client.start()

        awaitUntil("aluno conectado") { client.state.value is ConnectionState.Connected }
        assertEquals("Prof. Yuri", (client.state.value as ConnectionState.Connected).teacherName)
        awaitUntil("professor vê o aluno") { server.students.value.any { it.id == "LAB2-PC07" && it.isOnline } }

        client.updateStatus(StudentStatus(CompileStatus.Errors, errorCount = 3, project = "contador"))
        awaitUntil("status chega ao professor") { server.students.value.single().status.errorCount == 3 }

        server.updateSettings(ClassroomSettings(showMonitoringNotice = false))
        awaitUntil("aviso desligado no aluno") {
            (client.state.value as? ConnectionState.Connected)?.settings?.showMonitoringNotice == false
        }
        client.stop()
        server.stop()
    }

    @Test
    fun `professor fica sabendo quando o aluno sai da rede`() = runBlocking {
        val server = server()
        val port = server.start()
        val client = client { emptyList() }
        client.connectTo(TeacherEndpoint("127.0.0.1", port))
        awaitUntil("aluno online") { server.students.value.any { it.isOnline } }

        client.stop()
        awaitUntil("aluno marcado como fora da rede") { server.students.value.single().disconnectedAtMillis != null }
        server.stop()
    }

    @Test
    fun `aluno volta a procurar quando o professor cai`() = runBlocking {
        val server = server()
        val port = server.start()
        val client = client { emptyList() }
        client.connectTo(TeacherEndpoint("127.0.0.1", port))
        awaitUntil("conectado") { client.state.value is ConnectionState.Connected }

        server.stop()
        awaitUntil("procurando de novo") { client.state.value !is ConnectionState.Connected }
        client.stop()
    }

    @Test
    fun `com dois professores na rede o aluno escolhe`() = runBlocking {
        val teachers = listOf(TeacherEndpoint("10.0.0.1", teacherName = "A"), TeacherEndpoint("10.0.0.2", teacherName = "B"))
        val client = client { teachers }
        client.start()
        awaitUntil("lista de professores") { client.state.value is ConnectionState.ChoosingTeacher }
        assertEquals(teachers, (client.state.value as ConnectionState.ChoosingTeacher).teachers)
        client.stop()
    }

    @Test
    fun `falha na rede nunca escapa do cliente`() = runBlocking {
        var attempts = 0
        val client = client {
            attempts++
            error("rede indisponível")
        }
        client.start()
        awaitUntil("várias tentativas") { attempts >= 3 }
        val state = client.state.value
        assertIs<ConnectionState.Searching>(state)
        assertTrue(scope.coroutineContext[kotlinx.coroutines.Job]!!.isActive, "o escopo do app continua vivo")

        // Endereço digitado que não existe também não derruba nada.
        client.connectTo(TeacherEndpoint("127.0.0.1", 1))
        awaitUntil("volta a procurar") { (client.state.value as? ConnectionState.Searching)?.lastError != null }
        client.stop()
    }

    @Test
    fun `professor com versao nova avisa o aluno ao conectar e depois`() = runBlocking {
        val server = server()
        val port = server.start()
        server.offerUpdate(47999)
        val client = client { emptyList() }
        val offers = java.util.concurrent.CopyOnWriteArrayList<dev.playground.classroom.student.UpdateOffer>()
        val collector = scope.launch { client.updateOffers.collect { offers += it } }
        delay(50)
        client.connectTo(TeacherEndpoint("127.0.0.1", port))
        awaitUntil("oferta na conexão") { offers.any { it.port == 47999 && it.host == "127.0.0.1" } }

        server.offerUpdate(48000)
        awaitUntil("oferta depois") { offers.any { it.port == 48000 } }
        collector.cancel()
        client.stop()
        server.stop()
    }

    @Test
    fun `enunciado, aviso e mao levantada vao e voltam`() = runBlocking {
        val server = server()
        val port = server.start()
        val client = client { emptyList() }
        val events = java.util.concurrent.CopyOnWriteArrayList<dev.playground.classroom.student.ClassroomEvent>()
        val collector = scope.launch { client.events.collect { events += it } }
        client.setHandRaised(true) // antes de conectar: vai junto no Hello
        client.connectTo(TeacherEndpoint("127.0.0.1", port))
        awaitUntil("mão levantada no professor") { server.students.value.singleOrNull()?.isHandRaised == true }

        val assignment = dev.playground.classroom.protocol.Assignment("Lista 1", mapOf("Main.kt" to "fun App() {}", "../x.kt" to "x"))
        assertEquals(1, server.sendAssignment(assignment))
        assertEquals(1, server.sendAnnouncement("Faltam 10 minutos", to = "LAB2-PC07"))
        assertEquals(0, server.sendAnnouncement("só para outro", to = "OUTRO-PC"))
        awaitUntil("enunciado e aviso no aluno") { events.size == 2 }
        val received = (events[0] as dev.playground.classroom.student.ClassroomEvent.AssignmentReceived).assignment
        assertEquals(setOf("Main.kt"), received.files.keys) // caminho perigoso descartado no aluno
        assertEquals("Faltam 10 minutos", (events[1] as dev.playground.classroom.student.ClassroomEvent.AnnouncementReceived).text)

        server.lowerHand("LAB2-PC07")
        awaitUntil("mão abaixada no aluno") { !client.handRaised.value }
        assertTrue(!server.students.value.single().isHandRaised)
        collector.cancel()
        client.stop()
        server.stop()
    }
}
