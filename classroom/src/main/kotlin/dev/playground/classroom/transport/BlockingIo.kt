package dev.playground.classroom.transport

import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.Executors

/**
 * Despacho para o I/O bloqueante de socket. Cada conexão prende uma thread na leitura e
 * outra na escrita. O Dispatchers.IO tem só 64 threads: uma turma cheia (40 alunos, cada um
 * com leitura e escrita do lado do professor) esgota o pool, e as conexões ficam caindo e
 * reconectando. Este pool cresce conforme a necessidade e reaproveita as threads ociosas.
 */
internal object BlockingIo {
    val dispatcher: ExecutorCoroutineDispatcher =
        Executors.newCachedThreadPool { runnable -> Thread(runnable, "classroom-io").apply { isDaemon = true } }
            .asCoroutineDispatcher()
}
