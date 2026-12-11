package dev.playground.app.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun StatusBar(isCompiling: Boolean, lastCompileMillis: Long?, notice: String?, modifier: Modifier = Modifier) {
    val text = when {
        isCompiling -> "Compilando…"
        lastCompileMillis != null -> "Compilado em ${lastCompileMillis} ms"
        else -> "Pronto"
    }
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Text(text, style = MaterialTheme.typography.labelMedium)
        if (notice != null) {
            Text(
                notice,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 24.dp),
            )
        }
    }
}
