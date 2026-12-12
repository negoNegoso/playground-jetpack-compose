package dev.playground.teacher.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme

/**
 * Código do aluno, só leitura, uma aba por arquivo. Começa na aba que o aluno
 * está editando; depois o professor troca à vontade (a escolha fica enquanto o arquivo existir).
 */
@Composable
fun CodeViewer(files: List<String>, activeFile: String?, code: Map<String, String>, modifier: Modifier = Modifier) {
    var chosen by remember { mutableStateOf<String?>(null) }
    val shown = chosen?.takeIf { it in files } ?: activeFile?.takeIf { it in files } ?: files.firstOrNull()
    Column(modifier) {
        if (files.size > 1) {
            PrimaryScrollableTabRow(selectedTabIndex = files.indexOf(shown).coerceAtLeast(0), edgePadding = 0.dp) {
                files.forEach { file ->
                    Tab(selected = file == shown, onClick = { chosen = file }, text = { Text(file, style = MaterialTheme.typography.labelMedium) })
                }
            }
        } else if (shown != null) {
            Text(shown, style = MaterialTheme.typography.labelMedium, color = AcademicTheme.colors.textMuted, modifier = Modifier.padding(8.dp))
        }
        val source = shown?.let { code[it] }.orEmpty()
        val text = remember(source) { source.lines().mapIndexed { i, line -> "${(i + 1).toString().padStart(3)}  $line" }.joinToString("\n") }
        SelectionContainer(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(12.dp),
        ) {
            Text(
                text,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                color = AcademicTheme.colors.text,
            )
        }
    }
}
