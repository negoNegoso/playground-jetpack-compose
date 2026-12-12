package dev.playground.classroom.teacher

import dev.playground.classroom.transport.JsonLineChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * Conexão de um aluno com fila de saída própria: quem envia (a tela do
 * professor) só coloca a linha na fila e nunca espera a rede. Um aluno lento
 * ou suspenso que deixa a fila encher é desconectado e reconecta sozinho.
 */
internal class StudentSession(
    val studentId: String,
    private val channel: JsonLineChannel,
    scope: CoroutineScope,
    capacity: Int = OUTBOX_CAPACITY,
) {
    private val outbox = Channel<String>(capacity)

    private val writer = scope.launch {
        try {
            for (line in outbox) channel.sendLine(line)
        } catch (_: Exception) {
            channel.close() // a leitura do aluno termina e o marca como "saiu da rede"
        }
    }

    /** Põe a linha na fila. false: a conexão caiu ou o aluno não está lendo (e foi desconectado). */
    fun enqueue(line: String): Boolean {
        val accepted = outbox.trySend(line).isSuccess
        if (!accepted) close()
        return accepted
    }

    fun close() {
        outbox.close()
        writer.cancel()
        channel.close()
    }

    private companion object {
        const val OUTBOX_CAPACITY = 64
    }
}
