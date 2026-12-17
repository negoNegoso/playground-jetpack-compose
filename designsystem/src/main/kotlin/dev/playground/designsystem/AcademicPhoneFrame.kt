package dev.playground.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Tokens da moldura de celular do preview ([dev.playground.designsystem.components.PhoneFrame]).
 *
 * São cores de "aparelho", fixas: não vêm do [AcademicTheme], porque a moldura é desenhada dentro
 * da composição isolada do preview, que usa o MaterialTheme padrão (o visual do playground não vaza
 * para o código do aluno). Os valores "Compact" valem quando a moldura tem até [compactMaxWidth].
 */
object AcademicPhoneFrame {
    /** Corpo do aparelho (borda em volta da tela). */
    val body: Color = Color(0xFF1F1F1F)

    /** Fundo da tela, atrás do app do aluno e da barra de status. */
    val screen: Color = Color.White

    /** Hora, câmera e bateria da barra de status. */
    val statusContent: Color = Color(0xFF1F1F1F)

    /** Espessura da borda do corpo. */
    val bezel: Dp = 12.dp

    /** Espessura da borda em moldura compacta. */
    val bezelCompact: Dp = 6.dp

    /** Raio dos cantos do corpo. O raio da tela é este menos a borda. */
    val bodyCorner: Dp = 36.dp

    /** Raio dos cantos do corpo em moldura compacta. */
    val bodyCornerCompact: Dp = 22.dp

    /** Altura da barra de status (o app do aluno começa abaixo dela). */
    val statusBarHeight: Dp = 24.dp

    /** Altura da barra de status em moldura compacta. */
    val statusBarHeightCompact: Dp = 20.dp

    /** Margem lateral da barra de status. */
    val statusBarPadding: Dp = 16.dp

    /** Margem lateral da barra de status em moldura compacta. */
    val statusBarPaddingCompact: Dp = 12.dp

    /** Tamanho da hora na barra de status. */
    val statusText: TextUnit = 12.sp

    /** Tamanho da hora em moldura compacta. */
    val statusTextCompact: TextUnit = 11.sp

    /** Diâmetro da câmera "furinho" no centro da barra de status. */
    val camera: Dp = 10.dp

    /**
     * Menor largura da barra de status (sem as margens) em que a câmera ainda aparece. Abaixo disso
     * ela sai, para não encostar na hora (ex.: Preview estreitíssimo em janela de 360 dp).
     */
    val cameraMinStatusWidth: Dp = 120.dp

    /** Ícone de bateria à direita da barra de status. */
    val battery: DpSize = DpSize(20.dp, 10.dp)

    /** Maior largura da moldura em que ela fica compacta (borda, raio e barra mais finos). */
    val compactMaxWidth: Dp = 360.dp
}
