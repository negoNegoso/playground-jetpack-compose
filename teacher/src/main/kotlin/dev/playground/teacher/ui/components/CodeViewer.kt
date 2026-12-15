package dev.playground.teacher.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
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
            Text(
                shown,
                style = MaterialTheme.typography.labelMedium,
                color = AcademicTheme.colors.textMuted,
                modifier = Modifier.padding(AcademicTheme.spacing.stackSm),
            )
        }
        val source = shown?.let { code[it] }.orEmpty()
        val lines = remember(source) { CodeViewerLines.numbered(source) }
        // Cada linha é um Text: sem Trim.None ela perderia o espaçamento de linha que o texto inteiro tinha.
        val style = MaterialTheme.typography.bodySmall.copy(
            fontFamily = FontFamily.Monospace,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        )
        // Largura da linha mais comprida: a rolagem horizontal precisa dela, já que a lista não tem uma largura própria.
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val contentWidth = remember(lines, style) {
            val longest = lines.maxByOrNull { it.length } ?: ""
            with(density) { measurer.measure(longest, style).size.width.toDp() }
        }
        // Lista que só desenha as linhas visíveis: um arquivo grande não vira um único texto a cada atualização.
        // Estado novo a cada aba: a rolagem volta para o topo.
        val listState = remember(shown) { LazyListState() }
        SelectionContainer(
            Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).padding(AcademicTheme.spacing.listRowComfortable),
        ) {
            LazyColumn(Modifier.width(contentWidth), state = listState) {
                items(lines.size) { index ->
                    Text(
                        lines[index],
                        style = style,
                        color = AcademicTheme.colors.text,
                    )
                }
            }
        }
    }
}

/** Linhas do código como a tela mostra: número com largura fixa, dois espaços e o texto. Puro, para testar sem tela. */
internal object CodeViewerLines {
    fun numbered(source: String): List<String> =
        source.lines().mapIndexed { i, line -> "${(i + 1).toString().padStart(3)}  $line" }
}
