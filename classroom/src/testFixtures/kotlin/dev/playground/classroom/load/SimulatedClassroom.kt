package dev.playground.classroom.load

import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.protocol.ClassroomProtocol
import dev.playground.classroom.protocol.LiveCode
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.student.ClassroomClient
import kotlinx.coroutines.CoroutineScope
import java.awt.Color
import java.awt.Font
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/**
 * Turma simulada para medir desempenho (PES-12): [size] alunos conectados ao mesmo professor,
 * cada um com nome de computador próprio, mandando código e foto do preview como o playground.
 *
 * As fotos são codificadas uma vez na criação e alternadas a cada [tick], para a CPU gasta
 * aqui não se misturar com a do professor quando os dois rodam no mesmo processo.
 */
class SimulatedClassroom(
    private val teacher: TeacherEndpoint,
    private val size: Int,
    scope: CoroutineScope,
    private val frameWidth: Int = 640,
    private val frameHeight: Int = 400,
) {
    private val frames: List<List<ByteArray>> = List(size) { student -> List(FRAMES_PER_STUDENT) { frame(student, it) } }
    private var round = 0

    /** Os clientes reais, um por aluno. */
    val clients: List<ClassroomClient> = List(size) { i ->
        ClassroomClient(
            discovery = { emptyList() },
            parentScope = scope,
            machine = { MachineInfo(hostName(i), "aluno", "Simulado") },
            retryMillis = 500,
            keepAliveMillis = ClassroomProtocol.KEEP_ALIVE_MILLIS,
            readTimeoutMillis = ClassroomProtocol.READ_TIMEOUT_MILLIS,
        )
    }

    /** Conecta todos ao professor e manda o código inicial. */
    fun connect() {
        clients.forEachIndexed { i, client ->
            client.connectTo(teacher)
            client.publishCode(code(i))
        }
    }

    /** Uma rodada: cada aluno manda uma foto diferente da anterior (preview mudou). */
    fun tick() {
        round++
        clients.forEachIndexed { i, client -> client.publishFrame(frames[i][round % FRAMES_PER_STUDENT], frameWidth, frameHeight) }
    }

    fun stop() = clients.forEach { it.stop() }

    private fun code(i: Int) = LiveCode(
        project = "aula",
        activeFile = "Main.kt",
        files = mapOf("Main.kt" to "@Composable\nfun App() {\n    Text(\"Aluno $i\")\n}\n"),
        diagnostics = emptyList(),
    )

    /** Foto parecida com um preview de verdade: fundo, barra, textos e um botão. */
    private fun frame(student: Int, variant: Int): ByteArray {
        val image = BufferedImage(frameWidth, frameHeight, BufferedImage.TYPE_INT_RGB)
        image.createGraphics().run {
            color = Color.WHITE
            fillRect(0, 0, frameWidth, frameHeight)
            color = Color(0x1B, 0x3A, 0x6B)
            fillRect(0, 0, frameWidth, 56)
            color = Color.WHITE
            font = Font(Font.SANS_SERIF, Font.BOLD, 20)
            drawString("App do aluno ${hostName(student)}", 16, 36)
            color = Color.DARK_GRAY
            font = Font(Font.SANS_SERIF, Font.PLAIN, 16)
            repeat(8) { line -> drawString("Item ${line + 1} · cliques: ${variant * 3 + line}", 24, 96 + line * 32) }
            color = Color(0x6A, 0x1B, 0x9A)
            fillRoundRect(frameWidth - 180, frameHeight - 72, 156, 48, 24, 24)
            dispose()
        }
        return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
    }

    companion object {
        private const val FRAMES_PER_STUDENT = 2

        fun hostName(i: Int) = "PC-%02d".format(i + 1)
    }
}
