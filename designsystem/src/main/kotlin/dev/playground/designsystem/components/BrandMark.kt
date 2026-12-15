package dev.playground.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme

/**
 * Marca dos apps na barra superior: quadrado vermelho com "{ }" e, se [appName] não
 * for nulo, o nome do app ao lado. Em janela estreita, passe null para mostrar só o quadrado.
 */
@Composable
fun BrandMark(appName: String?, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BRAND_GAP)) {
        Box(
            Modifier.size(AcademicSizes.brandMark).background(AcademicTheme.colors.brand, MaterialTheme.shapes.small),
            contentAlignment = Alignment.Center,
        ) {
            Text("{ }", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
        }
        if (appName != null) {
            Text(appName, style = MaterialTheme.typography.headlineSmall, color = AcademicTheme.colors.text, maxLines = 1)
        }
    }
}

/** Espaço entre o quadrado e o nome, como no canvas de design. */
private val BRAND_GAP = 10.dp
