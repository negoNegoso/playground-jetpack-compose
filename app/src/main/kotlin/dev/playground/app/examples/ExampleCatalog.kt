package dev.playground.app.examples

/** Exemplos prontos para usar em aula. Cada um vira uma pasta de projeto. */
object ExampleCatalog {

    val all: List<Example> = listOf(
        Example(
            id = "contador",
            title = "Contador",
            description = "Estado com remember, clique e animação de cor.",
            files = mapOf("Main.kt" to code("""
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
""")),
        ),
        Example(
            id = "lista-de-tarefas",
            title = "Lista de tarefas",
            description = "TextField, LazyColumn e componente em outro arquivo.",
            files = mapOf(
                "Main.kt" to code("""
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun App() {
    val tarefas = remember { mutableStateListOf("Estudar Compose", "Fazer exercícios") }
    var novaTarefa by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = novaTarefa,
                onValueChange = { novaTarefa = it },
                label = { Text("Nova tarefa") },
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { tarefas.add(novaTarefa); novaTarefa = "" },
                enabled = novaTarefa.isNotBlank(),
            ) { Text("Adicionar") }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tarefas) { tarefa ->
                TarefaCard(tarefa, onRemover = { tarefas.remove(tarefa) })
            }
        }
    }
}
"""),
                "componentes/TarefaCard.kt" to code("""
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Componente em arquivo separado: o playground compila todos os arquivos do projeto juntos. */
@Composable
fun TarefaCard(texto: String, onRemover: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(texto, Modifier.weight(1f))
            TextButton(onClick = onRemover) { Text("Remover") }
        }
    }
}
"""),
            ),
        ),
        Example(
            id = "animacoes",
            title = "Animações",
            description = "animateDpAsState com mola e animação infinita.",
            files = mapOf("Main.kt" to code("""
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun App() {
    var expandido by remember { mutableStateOf(false) }
    val tamanho by animateDpAsState(if (expandido) 200.dp else 100.dp, spring(dampingRatio = 0.4f))
    val giro = rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing)),
    )

    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier.size(tamanho)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF6750A4))
                .clickable { expandido = !expandido },
        )
        Text("Clique no quadrado")
        Box(Modifier.size(48.dp).rotate(giro.value).background(Color(0xFFFFB300)))
    }
}
""")),
        ),
        Example(
            id = "layouts",
            title = "Layouts",
            description = "Row, Column, Box e weight.",
            files = mapOf("Main.kt" to code("""
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun App() {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Row", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Quadrado(Color(0xFFE57373)); Quadrado(Color(0xFF81C784)); Quadrado(Color(0xFF64B5F6))
        }
        Text("Box (empilhado)", style = MaterialTheme.typography.titleMedium)
        Box(Modifier.size(120.dp).background(Color(0xFFEEEEEE)), contentAlignment = Alignment.BottomEnd) {
            Quadrado(Color(0xFFFFB74D), 100)
            Quadrado(Color(0xFF9575CD), 50)
        }
        Text("weight", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth().height(40.dp)) {
            Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFF4DB6AC)))
            Box(Modifier.weight(2f).fillMaxHeight().background(Color(0xFFF06292)))
        }
    }
}

@Composable
fun Quadrado(cor: Color, lado: Int = 48) {
    Box(Modifier.size(lado.dp).background(cor))
}
""")),
        ),
    )

    val default: Example get() = all.first()

    private fun code(raw: String) = raw.removePrefix("\n")
}
