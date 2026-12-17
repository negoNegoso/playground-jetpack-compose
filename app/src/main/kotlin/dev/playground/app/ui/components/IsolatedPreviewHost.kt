package dev.playground.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposePanel
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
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
    /** Recebe a camada onde o preview é desenhado, para a foto que vai ao professor. */
    capture: GraphicsLayerPreviewCapture? = null,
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
                val layer = rememberGraphicsLayer()
                DisposableEffect(layer) {
                    capture?.attach(layer)
                    onDispose { capture?.detach(layer) }
                }
                MaterialTheme {
                    // O desenho passa pela camada (para a foto) e vai para a tela normalmente.
                    Surface(
                        Modifier.fillMaxSize().drawWithContent {
                            layer.record { this@drawWithContent.drawContent() }
                            drawLayer(layer)
                        },
                    ) {
                        // Box não repassa o tamanho mínimo: o layout do aluno mede como num app real.
                        Box(Modifier.fillMaxSize()) { content() }
                    }
                }
            }
        }
    }
    SwingPanel(factory = { panel }, modifier = modifier.fillMaxSize())
    // Depois do SwingPanel: efeitos saem na ordem inversa, então o painel some antes de o SwingPanel soltá-lo.
    DisposableEffect(panel) { onDispose { panel.release() } }
}

/**
 * Tira o preview da tela antes de descartá-lo. No macOS o preview é uma camada Metal por cima da
 * janela; esconder o painel enquanto ele ainda está vivo apaga essa camada na hora. Descartar direto
 * (removeAll) a retirava sem o macOS aplicar a mudança, e o último quadro ficava por cima do editor
 * quando o painel Preview era recolhido.
 */
private fun ComposePanel.release() {
    isVisible = false
    removeAll()
}
