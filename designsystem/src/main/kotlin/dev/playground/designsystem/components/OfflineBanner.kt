package dev.playground.designsystem.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.playground.designsystem.AcademicTheme

/** Alerta de computadores que saíram da rede (importante durante a prova). */
@Composable
fun OfflineBanner(count: Int, modifier: Modifier = Modifier) {
    val text = if (count == 1) "1 computador saiu da rede." else "$count computadores saíram da rede."
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.errorContainer) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(AcademicTheme.spacing.stackMd),
        )
    }
}
