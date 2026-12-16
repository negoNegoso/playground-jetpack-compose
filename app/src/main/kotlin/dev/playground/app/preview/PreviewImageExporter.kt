package dev.playground.app.preview

import dev.playground.app.export.SaveLocationPicker
import dev.playground.app.ui.components.PreviewCapture
import dev.playground.app.workspace.WorkspacePaths
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.image.BufferedImage
import java.io.IOException
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.io.path.name
import kotlin.io.path.outputStream

/** Resultado de "Salvar como imagem". */
sealed interface ExportResult {
    /** PNG gravado em [path], com [width]×[height] pixels (o tamanho real do preview). */
    data class Saved(val path: Path, val width: Int, val height: Int) : ExportResult

    /** O aluno fechou a janela de "Salvar como" sem escolher. */
    data object Cancelled : ExportResult

    /** Não deu para salvar (sem preview ou erro de disco); [message] diz o motivo. */
    data class Failed(val message: String) : ExportResult
}

/**
 * Salva o preview como PNG em tamanho real (sem a redução que vai para o professor), para o
 * professor montar wireframes de prova. Pergunta o destino por [chooser] (a mesma janela de
 * "Salvar como" do Exportar) e grava no [ioDispatcher], nunca na thread da interface.
 */
class PreviewImageExporter(
    private val capture: PreviewCapture,
    private val chooser: SaveLocationPicker,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Tira a foto, pergunta onde salvar com [suggestedName] e grava. Nunca lança exceção. */
    suspend fun export(suggestedName: String): ExportResult {
        // A foto vem antes da janela de salvar: é o preview do momento do clique.
        val image = runCatching { capture.capture() }.getOrNull() ?: return ExportResult.Failed(NO_PREVIEW)
        val chosen = chooser.pick(suggestedName) ?: return ExportResult.Cancelled
        val target = withPngExtension(chosen)
        return runCatching { withContext(ioDispatcher) { writePng(image, target) } }.fold(
            onSuccess = { ExportResult.Saved(target, image.width, image.height) },
            onFailure = { ExportResult.Failed(it.message ?: it.javaClass.simpleName) },
        )
    }

    private fun writePng(image: BufferedImage, target: Path) {
        target.outputStream().use { out ->
            if (!ImageIO.write(image, "png", out)) throw IOException("formato PNG indisponível")
        }
    }

    /** Nome e regras de "Salvar como imagem". */
    companion object {
        /** Motivo da falha quando não há preview na tela (também a dica do botão desativado). */
        const val NO_PREVIEW = "Rode o código para ter um preview."

        /** `<arquivo aberto sem extensão>.png` (ex.: "projeto/Login.kt" → "Login.png"); sem arquivo, "preview.png". */
        fun suggestedName(activeFile: String?): String =
            activeFile?.let { WorkspacePaths.nameOf(it).substringBeforeLast('.') }?.ifBlank { null }?.let { "$it.png" } ?: "preview.png"

        private fun withPngExtension(path: Path): Path =
            if (path.name.endsWith(".png", ignoreCase = true)) path else path.resolveSibling("${path.name}.png")
    }
}
