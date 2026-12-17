package dev.playground.app.crash

import java.io.PrintWriter
import java.io.StringWriter
import java.nio.file.Path
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicReference
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

/**
 * Salva o trabalho do aluno quando o app cai ou é encerrado, e registra o erro para investigar depois.
 *
 * - Erro não tratado (na janela ou em outra thread): [onUncaughtError] grava tudo que ainda esperava a pausa e
 *   escreve `erro-<data>.txt` em [logDir].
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

    /** Último erro registrado: o Compose pode avisar o mesmo erro mais de uma vez. */
    private val lastError = AtomicReference<Throwable?>(null)

    /** Define como gravar já tudo que está pendente (os painéis nascem depois deste objeto). */
    fun onSaveNow(action: () -> Unit) = saveNow.set(action)

    /** Erro que ninguém tratou: grava o trabalho primeiro e depois registra o erro. */
    fun onUncaughtError(error: Throwable) {
        if (lastError.getAndSet(error) === error) return
        val saveFailure = save()
        runCatching { writeLog(error, saveFailure) }
    }

    /** Thread para [Runtime.addShutdownHook]: grava o trabalho quando a JVM está terminando. */
    fun shutdownHook(): Thread = Thread({ save() }, "playground-salvar-ao-sair")

    /** Registra [shutdownHook] na JVM e trata os erros de threads sem dono (rede, timers). */
    fun install() {
        Runtime.getRuntime().addShutdownHook(shutdownHook())
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            onUncaughtError(error)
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
    }

    private fun stackTraceOf(error: Throwable): String = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()

    private companion object {
        val FILE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss-SSS").withZone(ZoneId.systemDefault())
    }
}
