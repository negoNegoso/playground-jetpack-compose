package dev.playground.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO

/** Situação da imagem do enunciado, do ponto de vista da tela. */
sealed interface StatementImageUiState {
    /** A questão não tem imagem. */
    data object None : StatementImageUiState

    /** A imagem existe, mas ainda não chegou do professor. */
    data object Loading : StatementImageUiState

    /**
     * A imagem chegou: [bytes] são o arquivo PNG ou JPEG. O componente decodifica; se os
     * bytes não decodificarem, mostra o mesmo aviso de [Failed] (nunca lança).
     */
    class Ready(val bytes: ByteArray) : StatementImageUiState {
        override fun equals(other: Any?): Boolean = other is Ready && bytes.contentEquals(other.bytes)

        override fun hashCode(): Int = bytes.contentHashCode()

        override fun toString(): String = "Ready(${bytes.size} bytes)"
    }

    /** A imagem não chegou ou veio errada (tamanho, hash, formato). */
    data object Failed : StatementImageUiState
}

/** Aviso mostrado quando a imagem do enunciado falha ou não decodifica. */
const val STATEMENT_IMAGE_FAILED = "A imagem não chegou. Avise o professor."

/** Descrição da imagem do enunciado para leitores de tela (e testes). */
const val STATEMENT_IMAGE_DESCRIPTION = "Imagem da questão. Clique para ampliar"

/**
 * Decodifica os bytes de uma imagem PNG ou JPEG. Devolve null se não for imagem ou se o
 * conteúdo estiver corrompido; nunca lança. O [ImageViewerDialog] recebe o resultado.
 */
fun decodeStatementImage(bytes: ByteArray): ImageBitmap? = try {
    // ImageIO confere o arquivo inteiro (CRC e compressão do PNG); o Skia aceitaria
    // um PNG truncado e desenharia lixo cinza no lugar do aviso.
    ImageIO.read(ByteArrayInputStream(bytes))?.toComposeImageBitmap()
} catch (_: Exception) {
    null
}

/**
 * Enunciado de uma questão: o texto e, abaixo, a imagem (se houver). A imagem cabe na
 * largura, até [AcademicSizes.statementImageMaxHeight] de altura, com "Clique para ampliar";
 * o clique chama [onOpenImage]. Imagem que falhou (ou não decodifica) vira o aviso
 * "A imagem não chegou. Avise o professor."
 */
@Composable
fun QuestionStatement(
    text: String,
    image: StatementImageUiState,
    onOpenImage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackMd)) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = AcademicTheme.colors.text)
        when (image) {
            StatementImageUiState.None -> Unit
            StatementImageUiState.Loading -> ImageLoading()
            StatementImageUiState.Failed -> ImageFailed()
            is StatementImageUiState.Ready -> {
                val bitmap = remember(image) { decodeStatementImage(image.bytes) }
                if (bitmap == null) ImageFailed() else StatementImage(bitmap, onOpenImage)
            }
        }
    }
}

@Composable
private fun StatementImage(bitmap: ImageBitmap, onOpenImage: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackXs)) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            alignment = Alignment.CenterStart,
            modifier = Modifier.fillMaxWidth().heightIn(max = AcademicSizes.statementImageMaxHeight)
                .clip(MaterialTheme.shapes.small)
                .clickable(onClick = onOpenImage)
                .semantics {
                    contentDescription = STATEMENT_IMAGE_DESCRIPTION
                    role = Role.Image
                },
        )
        Text("Clique para ampliar", style = MaterialTheme.typography.bodySmall, color = AcademicTheme.colors.textMuted)
    }
}

@Composable
private fun ImageLoading() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm)) {
        CircularProgressIndicator(
            color = AcademicTheme.colors.brand,
            strokeWidth = AcademicSizes.tabIndicator,
            modifier = Modifier.size(AcademicTheme.spacing.stackMd),
        )
        Text("Carregando a imagem…", style = MaterialTheme.typography.bodySmall, color = AcademicTheme.colors.textMuted)
    }
}

@Composable
private fun ImageFailed() {
    Surface(color = AcademicTheme.colors.warningContainer, contentColor = AcademicTheme.colors.warning, shape = MaterialTheme.shapes.medium) {
        Text(
            STATEMENT_IMAGE_FAILED,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth().padding(AcademicTheme.spacing.listRowComfortable),
        )
    }
}
