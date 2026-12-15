package dev.playground.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme

/** Situação de uma biblioteca no projeto aberto. */
enum class LibraryRowStatus {
    /** Vem sempre no classpath, sem declarar. */
    Included,

    /** Opcional e declarada no `build.gradle.kts`. */
    Added,

    /** Opcional e ainda não declarada. */
    Available,
}

/** Uma linha do catálogo de bibliotecas: textos prontos para a tela, sem lógica na UI. */
@Immutable
data class LibraryRowUiState(
    val id: String,
    val name: String,
    /** "grupo:artefato:versão", mostrado em fonte de código. */
    val coordinates: String,
    val description: String,
    val status: LibraryRowStatus,
)

/** Abaixo desta largura o estado e o botão descem para baixo do texto. */
val LibraryRowCompactWidth: Dp = 480.dp

/**
 * Biblioteca do catálogo embutido: nome, coordenada e descrição; à direita o estado.
 * Incluída: só a etiqueta. Adicionada: etiqueta + "Remover". Disponível: "Adicionar".
 * Em largura menor que [LibraryRowCompactWidth] o estado vai para baixo do texto.
 */
@Composable
fun LibraryRow(
    state: LibraryRowUiState,
    onAdd: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth().padding(vertical = AcademicTheme.spacing.listRowComfortable)) {
        if (maxWidth < LibraryRowCompactWidth) {
            Column(verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm)) {
                LibraryTexts(state)
                LibraryStatus(state, onAdd, onRemove)
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackMd),
            ) {
                LibraryTexts(state, Modifier.weight(1f))
                LibraryStatus(state, onAdd, onRemove)
            }
        }
    }
}

@Composable
private fun LibraryTexts(state: LibraryRowUiState, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackXxs)) {
        Text(state.name, style = MaterialTheme.typography.titleSmall, color = AcademicTheme.colors.text)
        Text(
            state.coordinates,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.primary,
        )
        Text(state.description, style = MaterialTheme.typography.bodySmall, color = AcademicTheme.colors.textMuted)
    }
}

@Composable
private fun LibraryStatus(state: LibraryRowUiState, onAdd: () -> Unit, onRemove: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm)) {
        when (state.status) {
            LibraryRowStatus.Included -> StatusPill("Incluída", PillTone.Neutral, maxLines = 1)
            LibraryRowStatus.Added -> {
                StatusPill("Adicionada", PillTone.Success, maxLines = 1)
                SecondaryButton(onClick = onRemove, size = ButtonSize.Small) {
                    Text("Remover", style = MaterialTheme.typography.labelLarge)
                }
            }
            LibraryRowStatus.Available -> PrimaryButton(onClick = onAdd, size = ButtonSize.Small) {
                Text("Adicionar", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
