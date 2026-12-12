package dev.playground.classroom.student

import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PendingDeliveryTest {
    private lateinit var dir: java.nio.file.Path
    private lateinit var pending: PendingDelivery

    @BeforeTest
    fun setUp() {
        dir = Files.createTempDirectory("pendentes")
        pending = PendingDelivery(dir)
    }

    @AfterTest
    fun tearDown() {
        dir.toFile().deleteRecursively()
    }

    @Test
    fun guardaEEntregaDepoisDeReiniciar() {
        pending.save("p1", mapOf("Main.kt" to "x"), submittedAtMillis = 5L, lateByNetwork = true)
        val again = PendingDelivery(dir).all()
        assertEquals(1, again.size)
        assertEquals("p1", again[0].examId)
        assertEquals(mapOf("Main.kt" to "x"), again[0].files)
        assertTrue(again[0].lateByNetwork)
    }

    @Test
    fun comprovanteLimpaAPendencia() {
        pending.save("p1", mapOf("Main.kt" to "x"), 5L, false)
        pending.clear("p1")
        assertTrue(pending.all().isEmpty())
    }

    @Test
    fun arquivoCorrompidoNaoDerrubaNada() {
        Files.writeString(dir.resolve("pending-lixo.json"), "{ isto não é json")
        assertTrue(pending.all().isEmpty())
    }
}
