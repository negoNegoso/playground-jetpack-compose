package dev.playground.app.crash

import java.nio.file.Files
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CrashRecoveryTest {

    private val logs = Files.createTempDirectory("erros")
    private val events = mutableListOf<String>()
    private val recovery = CrashRecovery(logs, clock = { 1_700_000_000_000L }).apply { onSaveNow { events += "salvou" } }

    @Test
    fun `erro inesperado grava o trabalho antes de qualquer outra coisa e registra o erro`() {
        recovery.onUncaughtError(IllegalStateException("ação não mapeada"))

        assertEquals(listOf("salvou"), events)
        val log = logs.listDirectoryEntries().single()
        assertTrue(log.fileName.toString().startsWith("erro-"), "nome: ${log.fileName}")
        assertTrue("ação não mapeada" in log.readText())
        assertTrue("CrashRecoveryTest" in log.readText(), "o registro leva a pilha do erro")
    }

    @Test
    fun `falha ao gravar o trabalho nao impede o registro do erro`() {
        recovery.onSaveNow { error("disco cheio") }

        recovery.onUncaughtError(IllegalStateException("ação não mapeada"))

        val text = logs.listDirectoryEntries().single().readText()
        assertTrue("ação não mapeada" in text)
        assertTrue("disco cheio" in text, "o registro conta que a gravação também falhou")
    }

    @Test
    fun `pasta de registros recusada nao lanca`() {
        val file = Files.createTempFile("nao-e-pasta", ".txt")
        val blocked = CrashRecovery(file.resolve("erros")).apply { onSaveNow { events += "salvou" } }

        blocked.onUncaughtError(IllegalStateException("x"))

        assertEquals(listOf("salvou"), events)
    }

    @Test
    fun `app encerrado pelo sistema grava o trabalho`() {
        val hook = recovery.shutdownHook()

        hook.run()

        assertEquals(listOf("salvou"), events)
        assertTrue(logs.listDirectoryEntries().isEmpty(), "encerrar não é erro")
    }

    @Test
    fun `sem gravacao registrada nao lanca`() {
        CrashRecovery(logs).onUncaughtError(IllegalStateException("cedo demais"))

        assertEquals(1, logs.listDirectoryEntries().size)
    }

    @Test
    fun `o mesmo erro avisado duas vezes vira um registro so`() {
        val error = IllegalStateException("ação não mapeada")

        recovery.onUncaughtError(error)
        recovery.onUncaughtError(error)

        assertEquals(1, logs.listDirectoryEntries().size)
    }

    @Test
    fun `erro de outra thread so e registrado e o mesmo erro repetido vira um registro so`() {
        repeat(3) { recovery.onBackgroundError(java.net.SocketException("rede caiu")) }

        assertEquals(emptyList(), events, "o app segue aberto: nada a gravar fora da hora")
        assertEquals(1, logs.listDirectoryEntries().size)
    }

    @Test
    fun `a pasta de registros guarda so os mais recentes`() {
        var now = 1_700_000_000_000L
        val many = CrashRecovery(logs, clock = { now })

        repeat(25) {
            now += 1_000
            many.onUncaughtError(IllegalStateException("erro $it"))
        }

        val kept = logs.listDirectoryEntries().map { log -> Regex("erro (\\d+)").find(log.readText())!!.groupValues[1].toInt() }
        assertEquals((5..24).toSet(), kept.toSet(), "os 5 mais antigos saem")
    }

    @Test
    fun `o mesmo erro repetido logo em seguida vira um registro so`() {
        // O Compose avisa o erro do menu de contexto duas vezes, com objetos diferentes.
        val error = { IllegalStateException("ação não mapeada") }
        var now = 1_700_000_000_000L
        val twice = CrashRecovery(logs, clock = { now })

        twice.onUncaughtError(error())
        now += 5
        twice.onUncaughtError(error())

        assertEquals(1, logs.listDirectoryEntries().size)
    }
}
