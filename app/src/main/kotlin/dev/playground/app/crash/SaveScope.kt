package dev.playground.app.crash

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Escopo das gravações no disco, que vive o app inteiro e não depende da tela.
 *
 * O escopo da janela (`rememberCoroutineScope`) morre no primeiro erro não tratado da tela: tudo que roda nele é
 * cancelado, inclusive as gravações que ainda esperavam a pausa, e o trabalho do aluno ficava só na memória.
 * Aqui cada gravação é independente ([SupervisorJob]): uma que falha só chega em [onError].
 *
 * @param dispatcher thread das gravações. O padrão é a thread da tela (a do escopo da janela), que segue viva
 * depois de um erro na tela: a ordem entre digitar e gravar continua a mesma de antes.
 */
fun saveScope(dispatcher: CoroutineDispatcher = Dispatchers.Main, onError: (Throwable) -> Unit): CoroutineScope =
    CoroutineScope(SupervisorJob() + dispatcher + CoroutineExceptionHandler { _, error -> onError(error) })
