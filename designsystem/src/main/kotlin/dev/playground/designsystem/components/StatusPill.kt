package dev.playground.designsystem.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme

/** Tons de status: fundo pouco saturado com texto de alto contraste. */
enum class PillTone { Brand, Error, Warning, Success, Neutral }

/** Pílula de status (não clicável, para não ser confundida com botão). */
@Composable
fun StatusPill(text: String, tone: PillTone, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    val (background, content) = tone.colors()
    Surface(color = background, contentColor = content, shape = AcademicTheme.pill, modifier = modifier) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun PillTone.colors(): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    val extra = AcademicTheme.colors
    return when (this) {
        PillTone.Brand -> extra.brandTint to scheme.primary
        PillTone.Error -> scheme.errorContainer to scheme.onErrorContainer
        PillTone.Warning -> extra.warningContainer to extra.warning
        PillTone.Success -> extra.successContainer to extra.success
        PillTone.Neutral -> extra.inputBackground to extra.textMuted
    }
}
