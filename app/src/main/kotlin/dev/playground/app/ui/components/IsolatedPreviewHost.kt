package dev.playground.app.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.awt.ComposePanel
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.window.WindowExceptionHandler
import java.awt.Dimension
import javax.swing.SwingUtilities

/**
 * Roda o código do aluno numa composição separada (ComposePanel próprio).
 * Se ele lançar exceção, só este painel quebra: o editor continua vivo e o
 * erro é repassado para [onCrash].
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun IsolatedPreviewHost(
    content: @Composable () -> Unit,
    onCrash: (Throwable) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnCrash = rememberUpdatedState(onCrash)
    val panel = remember {
        ComposePanel().apply {
            // Tamanho fixo: sem isso o SwingPanel mede o conteúdo do aluno com altura
            // infinita, o que quebra LazyColumn e afins. O tamanho real vem do layout.
            preferredSize = Dimension(1, 1)
            exceptionHandler = WindowExceptionHandler { error ->
                SwingUtilities.invokeLater { currentOnCrash.value(error) }
            }
            setContent {
                // Tema Material padrão, como num app Android novo: o visual do
                // playground não vaza para o código do aluno.
                MaterialTheme {
                    Surface(Modifier.fillMaxSize()) {
                        // Box não repassa o tamanho mínimo: o layout do aluno mede como num app real.
                        Box(Modifier.fillMaxSize()) { content() }
                    }
                }
            }
        }
    }
    DisposableEffect(panel) { onDispose { panel.removeAll() } }
    SwingPanel(factory = { panel }, modifier = modifier.fillMaxSize())
}
