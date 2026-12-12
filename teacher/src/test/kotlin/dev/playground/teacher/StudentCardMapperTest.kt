package dev.playground.teacher

import dev.playground.classroom.protocol.CompileStatus
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.protocol.StudentStatus
import dev.playground.classroom.teacher.StudentPresence
import dev.playground.designsystem.components.PillTone
import dev.playground.teacher.presentation.StudentCardMapper
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import androidx.compose.ui.graphics.toComposeImageBitmap
import dev.playground.classroom.teacher.LiveWork
import dev.playground.classroom.teacher.PreviewImage

class StudentCardMapperTest {
    private val mapper = StudentCardMapper(ZoneOffset.UTC)
    private val presence = StudentPresence(
        id = "LAB1-PC03",
        machine = MachineInfo("LAB1-PC03", "aluno", "Windows 11"),
        address = "10.0.0.3",
        status = StudentStatus(CompileStatus.Errors, errorCount = 2, project = "contador"),
        connectedAtMillis = 19 * 3_600_000L + 5 * 60_000L,
    )

    @Test
    fun `aluno online mostra erros do projeto e horario de conexao`() {
        val card = mapper.map(presence)
        assertEquals("2 erros · contador", card.statusText)
        assertEquals(PillTone.Error, card.statusTone)
        assertEquals("Conectado desde 19:05", card.presenceText)
        assertEquals("aluno · Windows 11 · 10.0.0.3", card.subtitle)
    }

    @Test
    fun `aluno fora da rede mostra a hora em que saiu`() {
        val card = mapper.map(presence.copy(disconnectedAtMillis = 20 * 3_600_000L + 30 * 60_000L))
        assertEquals("Fora da rede", card.statusText)
        assertEquals("Saiu da rede às 20:30", card.presenceText)
    }

    private val frame = PreviewImage(byteArrayOf(1), 2, 2, receivedAtMillis = 19 * 3_600_000L + 7 * 60_000L + 30_000L)
    private val bitmap = java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_RGB).toComposeImageBitmap()

    @Test
    fun `aviso desligado mostra texto no lugar da miniatura`() {
        val card = mapper.map(presence, live = LiveWork(isStopped = true), bitmap = null)
        assertNull(card.thumbnail)
        assertEquals("Acompanhamento desligado", card.liveText)
    }

    @Test
    fun `aluno com erro mantem a ultima foto`() {
        val card = mapper.map(presence, live = LiveWork(frame = frame), bitmap = bitmap)
        assertSame(bitmap, card.thumbnail)
        assertEquals("Último preview que funcionou", card.liveText)
    }

    @Test
    fun `aluno compilando bem mostra a hora da foto`() {
        val ok = presence.copy(status = StudentStatus(CompileStatus.Success, project = "contador"))
        val card = mapper.map(ok, live = LiveWork(frame = frame), bitmap = bitmap)
        assertEquals("Preview das 19:07:30", card.liveText)
    }
}
