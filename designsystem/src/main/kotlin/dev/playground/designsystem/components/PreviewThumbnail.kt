package dev.playground.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme

/** Foto do preview do aluno, mantendo a proporção, com a legenda embaixo. */
@Composable
fun PreviewThumbnail(image: ImageBitmap?, caption: String?, modifier: Modifier = Modifier) {
    val colors = AcademicTheme.colors
    Column(modifier) {
        Box(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerLow),
            contentAlignment = Alignment.Center,
        ) {
            if (image != null) {
                Image(
                    image,
                    contentDescription = "Preview do aluno",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Text(
                    caption ?: "Sem preview ainda",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        if (image != null && caption != null) {
            Text(caption, style = MaterialTheme.typography.labelSmall, color = colors.textMuted, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
