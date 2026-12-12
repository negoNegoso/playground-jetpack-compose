package dev.playground.classroom

import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.protocol.ClassroomSettings
import dev.playground.classroom.protocol.LiveCode
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.student.ClassroomClient
import dev.playground.classroom.student.ConnectionState
import dev.playground.classroom.teacher.ClassroomServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** O playground publica código e foto só enquanto o aviso "Professor acompanhando" está ligado. */
class LivePublishTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val servers = mutableListOf<ClassroomServer>()
    private val client = ClassroomClient(
        discovery = { emptyList() },
        parentScope = scope,
        machine = { MachineInfo("PC-1", "aluno", "Linux") },
        retryMillis = 100,
        keepAliveMillis = 200,
        readTimeoutMillis = 2_000,
    )
    private val code = LiveCode("aula", "Main.kt", mapOf("Main.kt" to "fun App() {}"), emptyList())
    private val png = ByteArrayOutputStream().also { ImageIO.write(BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB), "png", it) }.toByteArray()

    @AfterTest
    fun tearDown() {
        client.stop()
        servers.forEach { it.stop() }
        scope.cancel()
    }

    private fun connectedServer(): ClassroomServer {
        val server = ClassroomServer("Prof", scope, tcpPort = 0, discoveryPort = 0, keepAliveMillis = 200, readTimeoutMillis = 2_000)
        servers += server
        client.connectTo(TeacherEndpoint("127.0.0.1", server.start()))
        await { client.state.value is ConnectionState.Connected && server.students.value.any { it.isOnline } }
        return server
    }

    private fun await(condition: () -> Boolean) = runBlocking { withTimeout(10_000) { while (!condition()) delay(10) } }

    @Test
    fun `codigo e foto chegam com o aviso ligado`() {
        val server = connectedServer()
        client.publishCode(code)
        client.publishFrame(png, 3, 2)
        await { server.liveWork.work.value["PC-1"]?.let { it.code != null && it.frame != null } == true }
        assertEquals(code, server.liveWork.work.value["PC-1"]!!.code)
    }

    @Test
    fun `aviso desligado manda live stopped e nada depois`() {
        val server = connectedServer()
        client.publishCode(code)
        await { server.liveWork.work.value["PC-1"]?.code != null }

        server.updateSettings(ClassroomSettings(showMonitoringNotice = false))
        await { server.liveWork.work.value["PC-1"]?.isStopped == true }
        client.publishCode(code.copy(files = mapOf("Main.kt" to "fun App() { /* novo */ }")))
        client.publishFrame(png, 3, 2)
        runBlocking { delay(1_000) }

        val work = server.liveWork.work.value["PC-1"]!!
        assertNull(work.code)
        assertNull(work.frame)
    }

    @Test
    fun `religar o aviso reenvia o ultimo estado`() {
        val server = connectedServer()
        server.updateSettings(ClassroomSettings(showMonitoringNotice = false))
        await { (client.state.value as? ConnectionState.Connected)?.settings?.showMonitoringNotice == false }
        client.publishCode(code)
        client.publishFrame(png, 3, 2)

        server.updateSettings(ClassroomSettings(showMonitoringNotice = true))
        await { server.liveWork.work.value["PC-1"]?.let { it.code == code && it.frame != null } == true }
    }

    @Test
    fun `reconectar reenvia o ultimo codigo`() {
        val first = connectedServer()
        client.publishCode(code)
        await { first.liveWork.work.value["PC-1"]?.code != null }
        first.stop()

        val second = connectedServer()
        await { second.liveWork.work.value["PC-1"]?.code == code }
    }
}
