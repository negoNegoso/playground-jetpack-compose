package dev.playground.app.exam

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalClipboard

/** Troca o clipboard de tudo que estiver em [content] pela versão com o bloqueio do modo prova. */
@Composable
fun ProvideGuardedClipboard(guard: PasteGuard, onPasteBlocked: () -> Unit, content: @Composable () -> Unit) {
    val system = LocalClipboard.current
    val currentOnBlocked = rememberUpdatedState(onPasteBlocked)
    val guarded = remember(system, guard) { GuardedClipboard(system, guard) { currentOnBlocked.value() } }
    CompositionLocalProvider(LocalClipboard provides guarded, content = content)
}
