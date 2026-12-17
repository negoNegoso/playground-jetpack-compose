package dev.playground.app.crash

import java.io.PrintWriter
import java.io.StringWriter
import java.nio.file.Path
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicReference
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.writeText

/**
 * Salva o trabalho do aluno quando o app cai ou é encerrado, e registra o erro para investigar depois.
 *
 * - Erro que derruba a janela: [onUncaughtError] grava tudo que ainda esperava a pausa e escreve
 *   `erro-<data>.txt` em [logDir] (só os [MAX_LOGS] mais recentes ficam).
 * - Erro sem dono em outra thread (o app segue aberto): [onBackgroundError] só registra, uma vez por erro.
 * - App encerrado pelo sistema (fechar à força, desligar, sair da sessão): [shutdownHook] grava tudo.
 *
 * Nunca lança: é o último recurso, e uma falha aqui não pode esconder o erro original.
 *
 * @property logDir pasta dos registros de erro (fora do workspace, que o aluno vê).
 */
class CrashRecovery(
    private val logDir: Path,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val saveNow = AtomicReference<() -> Unit> { }

    /**
     * Último erro registrado (assinatura e hora): o Compose pode avisar o mesmo erro mais de uma vez, até com
     * objetos diferentes.
     */
    private val lastError = AtomicReference<Pair<String, Long>?>(null)

    /** Erros de outras threads já registrados (tipo e mensagem): um erro que se repete não enche a pasta. */
    private val backgroundSeen = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** Define como gravar já tudo que está pendente (os painéis nascem depois deste objeto). */
    fun onSaveNow(action: () -> Unit) = saveNow.set(action)

    /** Erro que ninguém tratou: grava o trabalho primeiro e depois registra o erro. */
    fun onUncaughtError(error: Throwable) {
        val now = clock()
        val signature = signatureOf(error)
        val previous = lastError.getAndSet(signature to now)
        if (previous != null && previous.first == signature && now - previous.second < REPEAT_WINDOW_MILLIS) return
        val saveFailure = save()
        runCatching { writeLog(error, saveFailure) }
    }

    /** Erro sem dono fora da janela (rede, timers): o app segue aberto, então só registra (uma vez por erro). */
    fun onBackgroundError(error: Throwable) {
        if (backgroundSeen.add(signatureOf(error))) runCatching { writeLog(error, saveFailure = null) }
    }

    /** Thread para [Runtime.addShutdownHook]: grava o trabalho quando a JVM está terminando. */
    fun shutdownHook(): Thread = Thread({ save() }, "playground-salvar-ao-sair")

    /** Registra [shutdownHook] na JVM e trata os erros de threads sem dono (rede, timers). */
    fun install() {
        Runtime.getRuntime().addShutdownHook(shutdownHook())
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            onBackgroundError(error)
            previous?.uncaughtException(thread, error) ?: error.printStackTrace()
        }
    }

    /** Grava o pendente; devolve o erro da gravação, se houve. */
    private fun save(): Throwable? = runCatching { saveNow.get().invoke() }.exceptionOrNull()

    private fun writeLog(error: Throwable, saveFailure: Throwable?) {
        val time = Instant.ofEpochMilli(clock())
        val text = buildString {
            appendLine("Erro inesperado em ${DateTimeFormatter.ISO_INSTANT.format(time)}")
            appendLine("Versão: ${System.getProperty("playground.version") ?: "desenvolvimento"}")
            appendLine()
            append(stackTraceOf(error))
            saveFailure?.let {
                appendLine()
                appendLine("A gravação do trabalho também falhou:")
                append(stackTraceOf(it))
            }
        }
        logDir.createDirectories()
        logDir.resolve("erro-${FILE_TIME.format(time)}.txt").writeText(text)
        // O nome começa pela data: em ordem alfabética, os mais antigos vêm primeiro.
        logDir.listDirectoryEntries("erro-*.txt").sorted().dropLast(MAX_LOGS).forEach { it.deleteIfExists() }
    }

    /** Tipo, mensagem e onde aconteceu: o mesmo erro, mesmo em outro objeto. */
    private fun signatureOf(error: Throwable): String = "${error.javaClass.name}: ${error.message} @ ${error.stackTrace.firstOrNull()}"

    private fun stackTraceOf(error: Throwable): String = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()

    private companion object {
        /** Registros guardados; os mais antigos saem. */
        const val MAX_LOGS = 20

        /** O mesmo erro de novo dentro deste intervalo é o mesmo aviso repetido. */
        const val REPEAT_WINDOW_MILLIS = 10_000L

        val FILE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss-SSS").withZone(ZoneId.systemDefault())
    }
}
