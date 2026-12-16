package dev.playground.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.playground.designsystem.AcademicTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

private const val INDENT = "    "

/** Editor de código: números de linha, destaque de sintaxe, Tab = 4 espaços e "ir para linha". */
@Composable
fun CodeEditor(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    navigation: EditorNavigation?,
    modifier: Modifier = Modifier,
    /** Avisa que a ida à linha foi feita, para quem chama não repeti-la (ex.: ao trocar de aba). */
    onNavigationApplied: (EditorNavigation) -> Unit = {},
    /** Só leitura: dá para selecionar e copiar, não para mudar o texto. */
    readOnly: Boolean = false,
) {
    val highlighter = remember { KotlinSyntaxHighlighter() }
    val transformation = remember(highlighter) { highlighter.asVisualTransformation() }
    val scroll = rememberScrollState()
    val focus = remember { FocusRequester() }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val textStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = dev.playground.designsystem.AcademicCodeText.fontSize,
        lineHeight = dev.playground.designsystem.AcademicCodeText.lineHeight,
        color = AcademicTheme.colors.text,
    )

    val currentOnApplied = rememberUpdatedState(onNavigationApplied)
    val currentNavigation = rememberUpdatedState(navigation)
    // Um único coletor: só uma ida nova (outro id) interrompe a rolagem em curso. Quando quem chama
    // passa a mandar null (ida já feita), a rolagem continua até o fim.
    LaunchedEffect(Unit) {
        snapshotFlow { currentNavigation.value }
            .filterNotNull()
            .distinctUntilChangedBy { it.id }
            .collectLatest { target ->
                currentOnApplied.value(target)
                focus.requestFocus()
                // Editor recém-aberto (outra aba, ou painel reaberto) ainda não mediu o texto: espera a medida.
                val result = snapshotFlow { layout }.filterNotNull().first()
                val line = (target.line - 1).coerceIn(0, result.lineCount - 1)
                scroll.animateScrollTo((result.getLineTop(line) - 80).toInt().coerceAtLeast(0))
            }
    }

    // Sem quebra automática de linha (como numa IDE): a numeração fica sempre alinhada.
    val lineCount = value.text.count { it == '\n' } + 1
    val gutterWidth = (lineCount.toString().length.coerceAtLeast(2) * 9 + 24).dp
    BoxWithConstraints(modifier.fillMaxSize()) {
        val viewportWidth = maxWidth - gutterWidth
        // Fundo da numeração ocupa a altura toda, mesmo com arquivo curto.
        Box(Modifier.width(gutterWidth).fillMaxHeight().background(AcademicTheme.colors.inputBackground))
        Row(Modifier.fillMaxSize().verticalScroll(scroll)) {
            LineNumbers(lineCount, textStyle, Modifier.width(gutterWidth))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                readOnly = readOnly,
                textStyle = textStyle,
                visualTransformation = transformation,
                cursorBrush = SolidColor(AcademicTheme.colors.brand),
                onTextLayout = { layout = it },
                modifier = Modifier
                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp)
                    .horizontalScroll(rememberScrollState())
                    .widthIn(min = viewportWidth - 12.dp)
                    .focusRequester(focus)
                    .onTabKey { if (!readOnly) onValueChange(value.insertIndent()) },
            )
        }
    }
}

/** Tab insere espaços em vez de trocar o foco. */
private fun Modifier.onTabKey(action: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    if (event.key != Key.Tab || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    if (!event.isShiftPressed) action()
    true
}

@Composable
private fun LineNumbers(lineCount: Int, textStyle: TextStyle, modifier: Modifier = Modifier) {
    Text(
        text = (1..lineCount).joinToString("\n"),
        style = textStyle.copy(color = AcademicTheme.colors.textMuted.copy(alpha = 0.7f), textAlign = TextAlign.End),
        modifier = modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
    )
}

private fun TextFieldValue.insertIndent(): TextFieldValue {
    val start = selection.min
    val newText = text.replaceRange(start, selection.max, INDENT)
    return copy(text = newText, selection = TextRange(start + INDENT.length))
}
