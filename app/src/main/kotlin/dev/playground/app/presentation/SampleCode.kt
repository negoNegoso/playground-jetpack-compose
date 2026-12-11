package dev.playground.app.presentation

/** Código inicial exibido ao abrir o playground. */
val SAMPLE_CODE = """
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun App() {
    var count by remember { mutableStateOf(0) }
    val color by animateColorAsState(if (count % 2 == 0) Color(0xFF6750A4) else Color(0xFF00897B))

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(120.dp).background(color))
        Text("Cliques: ${'$'}count", style = MaterialTheme.typography.headlineSmall)
        Button(onClick = { count++ }) { Text("Clique aqui") }
        AnimatedVisibility(visible = count >= 3) {
            Text("Você chegou a 3!")
        }
    }
}
""".trimStart()
