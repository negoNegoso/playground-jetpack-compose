package dev.playground.classroom

import dev.playground.classroom.protocol.ClassroomProtocol
import dev.playground.classroom.protocol.LiveCode
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.protocol.StudentMessage
import dev.playground.classroom.protocol.StudentStatus
import dev.playground.classroom.teacher.ClassroomServer
import dev.playground.classroom.teacher.LiveWorkRegistry
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.Socket
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Código e foto do preview chegando ao professor por uma conexão de verdade. */
class LiveWorkTest {
    private val escaped = CopyOnWriteArrayList<Throwable>()
    private val parent = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e -> escaped += e })
    private val server = ClassroomServer("Prof", parent, tcpPort = 0, discoveryPort = 0)
    private val port = server.start()
    private val code = LiveCode("aula", "Main.kt", mapOf("Main.kt" to "fun App() {}"), emptyList())

    @AfterTest
    fun tearDown() {
        server.stop()
        parent.cancel()
    }

    private fun png(width: Int, height: Int): String {
        val out = ByteArrayOutputStream()
        ImageIO.write(BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", out)
        return Base64.getEncoder().encodeToString(out.toByteArray())
    }

    private fun student(vararg messages: StudentMessage): Socket {
        val socket = Socket("127.0.0.1", port)
        val all = listOf(StudentMessage.Hello(ClassroomProtocol.VERSION, MachineInfo("PC-1", "aluno", "Linux"), StudentStatus())) + messages
        val text = all.joinToString("") { ClassroomProtocol.json.encodeToString(StudentMessage.serializer(), it) + "\n" }
        socket.getOutputStream().write(text.toByteArray())
        socket.getOutputStream().flush()
        return socket
    }

    private fun live() = server.liveWork.work.value["PC-1"]

    private fun await(condition: () -> Boolean) = runBlocking { withTimeout(5_000) { while (!condition()) delay(10) } }

    @Test
    fun `codigo e foto chegam ao registro`() {
        student(StudentMessage.CodeChanged(code), StudentMessage.PreviewFrame(png(2, 2), 2, 2)).use {
            await { live()?.frame != null && live()?.code != null }
            assertEquals(code, live()!!.code)
            assertEquals(2, live()!!.frame!!.width)
        }
    }

    @Test
    fun `foto invalida e descartada sem derrubar`() {
        student(
            StudentMessage.PreviewFrame("não é base64", 10, 10),
            StudentMessage.PreviewFrame(png(2, 2), 5_000, 2),
            StudentMessage.PreviewFrame(Base64.getEncoder().encodeToString("texto".toByteArray()), 2, 2),
            StudentMessage.CodeChanged(code),
        ).use {
            await { live()?.code != null }
            assertNull(live()!!.frame)
            assertTrue(server.students.value.single().isOnline)
            assertEquals(emptyList(), escaped.map { it.toString() })
        }
    }

    @Test
    fun `live stopped limpa codigo e foto`() {
        student(StudentMessage.CodeChanged(code), StudentMessage.PreviewFrame(png(2, 2), 2, 2), StudentMessage.LiveStopped).use {
            await { live()?.isStopped == true }
            assertNull(live()!!.code)
            assertNull(live()!!.frame)
        }
    }

    @Test
    fun `codigo novo reabre depois de parar`() {
        val registry = LiveWorkRegistry()
        registry.stopped("PC-1")
        registry.codeChanged("PC-1", code)
        val work = assertNotNull(registry.work.value["PC-1"])
        assertTrue(!work.isStopped)
        assertEquals(code, work.code)
    }

    @Test
    fun `aviso desligado no professor para quem esta offline tambem`() {
        val registry = LiveWorkRegistry()
        registry.codeChanged("PC-OFF", code)
        registry.stopAll()
        assertTrue(registry.work.value["PC-OFF"]!!.isStopped)
        assertNull(registry.work.value["PC-OFF"]!!.code)
    }
}
