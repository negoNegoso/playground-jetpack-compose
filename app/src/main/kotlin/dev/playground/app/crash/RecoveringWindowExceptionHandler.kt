package dev.playground.app.crash

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.DefaultWindowExceptionHandlerFactory
import androidx.compose.ui.window.WindowExceptionHandler
import androidx.compose.ui.window.WindowExceptionHandlerFactory

/**
 * Erros da janela passam primeiro por [recovery] (grava o trabalho e registra o erro) e depois seguem o
 * caminho padrão do Compose ([fallback]: aviso de erro e fechar a janela).
 */
@OptIn(ExperimentalComposeUiApi::class)
fun recoveringWindowExceptionHandlerFactory(
    recovery: CrashRecovery,
    fallback: WindowExceptionHandlerFactory = DefaultWindowExceptionHandlerFactory,
): WindowExceptionHandlerFactory = WindowExceptionHandlerFactory { window ->
    recoveringWindowExceptionHandler(recovery, fallback.exceptionHandler(window))
}

/** Decora [next] (padrão Decorator): antes dele, [recovery] grava o trabalho e registra o erro. */
@OptIn(ExperimentalComposeUiApi::class)
fun recoveringWindowExceptionHandler(recovery: CrashRecovery, next: WindowExceptionHandler): WindowExceptionHandler =
    WindowExceptionHandler { error ->
        recovery.onUncaughtError(error)
        next.onException(error)
    }
