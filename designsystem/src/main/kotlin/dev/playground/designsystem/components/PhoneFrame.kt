package dev.playground.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import dev.playground.designsystem.AcademicPhoneFrame

/** Tags de teste do [PhoneFrame]. */
object PhoneFrameTags {
    /** Barra de status (hora, câmera e bateria). */
    const val STATUS_BAR = "phoneFrame.statusBar"

    /** Câmera "furinho" no centro da barra de status (some em moldura estreitíssima). */
    const val CAMERA = "phoneFrame.camera"

    /** Área da tela onde o app do aluno é desenhado, abaixo da barra de status. */
    const val SCREEN = "phoneFrame.screen"
}

/**
 * Moldura de celular em volta do preview: corpo com cantos arredondados, tela recortada, barra de
 * status com [time], câmera e bateria. A tela ocupa todo o espaço que a moldura recebe (sem tamanho
 * fixo de aparelho) e [content] é medido no que sobra abaixo da barra de status.
 *
 * Até [AcademicPhoneFrame.compactMaxWidth] a moldura fica compacta (borda, raio e barra mais finos).
 * Não lê o tema do app: pode ser usada dentro da composição isolada do preview.
 *
 * @param time hora mostrada na barra de status, já formatada (ex.: "09:41").
 * @param content o app do aluno.
 */
@Composable
fun PhoneFrame(time: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier) {
        val metrics = if (maxWidth <= AcademicPhoneFrame.compactMaxWidth) PhoneFrameMetrics.Compact else PhoneFrameMetrics.Regular
        Box(
            Modifier
                .fillMaxSize()
                .background(AcademicPhoneFrame.body, RoundedCornerShape(metrics.bodyCorner))
                .padding(metrics.bezel),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(metrics.bodyCorner - metrics.bezel))
                    .background(AcademicPhoneFrame.screen),
            ) {
                StatusBar(time, metrics)
                Box(Modifier.fillMaxWidth().weight(1f).testTag(PhoneFrameTags.SCREEN)) { content() }
            }
        }
    }
}

/**
 * Barra de status falsa: hora à esquerda, câmera no centro, bateria à direita. A câmera só aparece
 * com pelo menos [AcademicPhoneFrame.cameraMinStatusWidth], para não encostar na hora.
 */
@Composable
private fun StatusBar(time: String, metrics: PhoneFrameMetrics) {
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(metrics.statusBarHeight)
            .padding(horizontal = metrics.statusBarPadding)
            .testTag(PhoneFrameTags.STATUS_BAR),
    ) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                time,
                style = TextStyle(color = AcademicPhoneFrame.statusContent, fontSize = metrics.statusText, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
            )
            BatteryIcon()
        }
        if (maxWidth >= AcademicPhoneFrame.cameraMinStatusWidth) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(AcademicPhoneFrame.camera)
                    .background(AcademicPhoneFrame.statusContent, CircleShape)
                    .testTag(PhoneFrameTags.CAMERA),
            )
        }
    }
}

/** Bateria desenhada à mão (contorno, carga e polo), para não depender de fonte de ícones. */
@Composable
private fun BatteryIcon() {
    Canvas(Modifier.size(AcademicPhoneFrame.battery)) {
        val color = AcademicPhoneFrame.statusContent
        val tip = size.width * BATTERY_TIP_RATIO
        val bodyWidth = size.width - tip
        val radius = CornerRadius(size.height * BATTERY_CORNER_RATIO)
        val stroke = size.height * BATTERY_STROKE_RATIO
        drawRoundRect(color, Offset(stroke / 2, stroke / 2), Size(bodyWidth - stroke, size.height - stroke), radius, Stroke(stroke))
        val inset = stroke * 2
        drawRoundRect(color, Offset(inset, inset), Size((bodyWidth - inset * 2) * BATTERY_LEVEL, size.height - inset * 2), radius / 2f)
        drawRoundRect(color, Offset(bodyWidth, size.height * 0.3f), Size(tip, size.height * 0.4f), radius / 2f)
    }
}

/** Medidas da moldura em cada modo, lidas dos tokens de [AcademicPhoneFrame]. */
private enum class PhoneFrameMetrics(
    val bezel: Dp,
    val bodyCorner: Dp,
    val statusBarHeight: Dp,
    val statusBarPadding: Dp,
    val statusText: TextUnit,
) {
    Regular(
        AcademicPhoneFrame.bezel,
        AcademicPhoneFrame.bodyCorner,
        AcademicPhoneFrame.statusBarHeight,
        AcademicPhoneFrame.statusBarPadding,
        AcademicPhoneFrame.statusText,
    ),
    Compact(
        AcademicPhoneFrame.bezelCompact,
        AcademicPhoneFrame.bodyCornerCompact,
        AcademicPhoneFrame.statusBarHeightCompact,
        AcademicPhoneFrame.statusBarPaddingCompact,
        AcademicPhoneFrame.statusTextCompact,
    ),
}

private const val BATTERY_TIP_RATIO = 0.1f
private const val BATTERY_CORNER_RATIO = 0.2f
private const val BATTERY_STROKE_RATIO = 0.1f
private const val BATTERY_LEVEL = 0.7f
