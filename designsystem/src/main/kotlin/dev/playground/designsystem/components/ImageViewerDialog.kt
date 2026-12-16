package dev.playground.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme
import kotlin.math.roundToInt

private const val ZOOM_STEP = 1.25f
private const val ZOOM_MIN = 0.1f
private const val ZOOM_MAX = 8f
private const val FIT_DESCRIPTION = "Ajustada à janela"

/**
 * Imagem do enunciado ampliada, numa janela própria e redimensionável ([PlaygroundDialog]; um
 * diálogo desenhado na tela quebraria no app empacotado). Abre ajustada à janela ("Caber");
 * "−" e "+" mudam o zoom e a imagem rola quando passa da janela. "Fechar" chama [onClose].
 * Para obter [image] dos bytes recebidos, use [decodeStatementImage].
 */
@Composable
fun ImageViewerDialog(title: String, image: ImageBitmap, onClose: () -> Unit) {
    val window = AcademicSizes.imageViewerWindow
    PlaygroundDialog(
        title = title,
        onDismiss = onClose,
        width = window.width.value.roundToInt(),
        height = window.height.value.roundToInt(),
        resizable = true,
    ) {
        ImageViewerContent(image, onClose, Modifier.weight(1f))
    }
}

/** Conteúdo do [ImageViewerDialog]: barra de zoom e imagem. Separado da janela para testar. */
@Composable
internal fun ImageViewerContent(image: ImageBitmap, onClose: () -> Unit, modifier: Modifier = Modifier) {
    // null = ajustada à janela; senão, escala sobre o tamanho real da imagem.
    var zoom by remember(image) { mutableStateOf<Float?>(null) }
    // Escala que faz a imagem caber na área; base do primeiro "−" ou "+" a partir de "Caber".
    var fitScale by remember(image) { mutableFloatStateOf(1f) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm)) {
        val density = LocalDensity.current
        Box(
            Modifier.weight(1f).fillMaxWidth().onSizeChanged { area ->
                val scale = minOf(area.width.toFloat() / image.width, area.height.toFloat() / image.height)
                if (scale.isFinite() && scale > 0f) fitScale = scale
            },
        ) {
            Surface(color = AcademicTheme.colors.inputBackground, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxSize()) {
                val current = zoom
                val description = if (current == null) FIT_DESCRIPTION else "${(current * 100).roundToInt()}%"
                val imageSemantics = Modifier.semantics {
                    contentDescription = "Imagem ampliada"
                    stateDescription = description
                }
                if (current == null) {
                    Image(image, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().then(imageSemantics))
                } else {
                    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
                        val size = with(density) { (image.width * current).toDp() to (image.height * current).toDp() }
                        Image(
                            image,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.size(size.first.coerceAtLeast(1.dp), size.second.coerceAtLeast(1.dp)).then(imageSemantics),
                        )
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val base = zoom ?: fitScale
            SecondaryButton(onClick = { zoom = (base / ZOOM_STEP).coerceAtLeast(ZOOM_MIN) }, enabled = base > ZOOM_MIN, size = ButtonSize.Small) {
                Text("−", style = MaterialTheme.typography.labelLarge)
            }
            SecondaryButton(onClick = { zoom = null }, size = ButtonSize.Small) {
                Text("Caber", style = MaterialTheme.typography.labelLarge)
            }
            SecondaryButton(onClick = { zoom = (base * ZOOM_STEP).coerceAtMost(ZOOM_MAX) }, enabled = base < ZOOM_MAX, size = ButtonSize.Small) {
                Text("+", style = MaterialTheme.typography.labelLarge)
            }
            PrimaryButton(onClick = onClose, size = ButtonSize.Small) {
                Text("Fechar", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
