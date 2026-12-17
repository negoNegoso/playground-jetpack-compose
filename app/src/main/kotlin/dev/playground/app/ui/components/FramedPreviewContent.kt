package dev.playground.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import dev.playground.designsystem.components.PhoneFrame

/**
 * O que a composição isolada do preview desenha: fundo da cor do card ([background]), a moldura de
 * celular com a hora [time] e, na tela dela, o app do aluno ([content]) com o tema Material padrão.
 *
 * Só a tela passa por [layer]: a foto do preview (salvar como imagem e professor ao vivo) não leva
 * a moldura.
 */
@Composable
internal fun FramedPreviewContent(
    background: Color,
    layer: GraphicsLayer,
    time: String,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(background)) {
        PhoneFrame(time = time, modifier = Modifier.fillMaxSize()) {
            // Tema Material padrão, como num app Android novo: o visual do playground não vaza para o código do aluno.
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
