package dev.playground.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.playground.app.presentation.PreviewState
import dev.playground.app.preview.PreviewImageExporter
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.PanelActionButton
import dev.playground.designsystem.components.PillTone
import dev.playground.designsystem.components.StatusPill

/** Mostra o composable do aluno ou o motivo de não haver preview. */
@Composable
fun PreviewPane(
    preview: PreviewState,
    isCompiling: Boolean,
    onPreviewCrashed: (Throwable) -> Unit,
    modifier: Modifier = Modifier,
    capture: GraphicsLayerPreviewCapture? = null,
) {
    // Cabeçalho e recolher ficam no CollapsiblePanel de quem chama.
    Column(modifier.fillMaxSize()) {
        // Margem interna: o preview é um painel nativo e não respeitaria os cantos arredondados do card.
        Box(Modifier.weight(1f).padding(AcademicTheme.spacing.stackSm)) {
            when (preview) {
                is PreviewState.Ready -> key(preview.version) {
                    IsolatedPreviewHost(content = preview.content, onCrash = onPreviewCrashed, capture = capture)
                }
                PreviewState.Idle -> Placeholder(if (isCompiling) "Compilando…" else "Abra um arquivo .kt para ver o preview.")
                PreviewState.MissingEntry -> Placeholder("Crie a função de entrada do preview:\n\n@Composable\nfun App() { ... }")
                is PreviewState.CompileError -> Placeholder("O código tem ${preview.errorCount} erro(s).\nVeja o painel Problemas.")
                is PreviewState.RuntimeError -> Placeholder("O preview quebrou ao executar:\n${preview.message}")
            }
        }
    }
}

/**
 * Ações da barra do Preview: a pílula de status e "Salvar como imagem". O botão só fica ativo com
 * preview na tela; sem ele, a dica diz para rodar o código. [compact] (painel estreito) deixa só o ícone;
 * [showStatus] = false (painel estreitíssimo) tira a pílula, que o rodapé já repete como "Compilando…".
 */
@Composable
fun PreviewHeaderActions(
    preview: PreviewState,
    isCompiling: Boolean,
    compact: Boolean,
    showStatus: Boolean = true,
    onSaveImage: () -> Unit,
) {
    if (showStatus) PreviewStatusPill(preview, isCompiling)
    PanelActionButton(
        label = SAVE_IMAGE_LABEL,
        glyph = SAVE_IMAGE_GLYPH,
        onClick = onSaveImage,
        enabled = preview is PreviewState.Ready,
        hint = PreviewImageExporter.NO_PREVIEW,
        compact = compact,
    )
}

private const val SAVE_IMAGE_LABEL = "Salvar como imagem"

/** Seta para baixo com traço: "baixar/salvar", no mesmo estilo de glifo dos outros botões utilitários. */
private const val SAVE_IMAGE_GLYPH = "⤓"

/** Pílula de status do preview, mostrada no cabeçalho do painel. */
@Composable
fun PreviewStatusPill(preview: PreviewState, isCompiling: Boolean) {
    when {
        isCompiling -> StatusPill("Compilando", PillTone.Warning)
        preview is PreviewState.Ready -> StatusPill("Ao vivo", PillTone.Success)
        preview is PreviewState.CompileError || preview is PreviewState.RuntimeError -> StatusPill("Com erro", PillTone.Error)
        else -> StatusPill("Parado", PillTone.Neutral)
    }
}

@Composable
private fun Placeholder(text: String) {
    Box(Modifier.fillMaxSize().padding(AcademicTheme.spacing.stackLg), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = AcademicTheme.colors.textMuted,
            textAlign = TextAlign.Center,
        )
    }
}
