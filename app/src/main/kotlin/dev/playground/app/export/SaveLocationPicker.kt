package dev.playground.app.export

import java.awt.FileDialog
import java.awt.Frame
import java.nio.file.Path
import kotlin.io.path.isDirectory

/** Pergunta ao aluno onde salvar. Retorna null se ele cancelar. */
fun interface SaveLocationPicker {
    /** Abre a escolha com [suggestedName] preenchido. */
    fun pick(suggestedName: String): Path?
}

/** Janela nativa de "Salvar como" do sistema operacional. */
class AwtSaveLocationPicker(
    private val owner: Frame,
    private val initialDirectory: Path = defaultDirectory(),
) : SaveLocationPicker {
    override fun pick(suggestedName: String): Path? {
        val dialog = FileDialog(owner, "Salvar", FileDialog.SAVE).apply {
            directory = initialDirectory.toString()
            file = suggestedName
            isVisible = true // bloqueia até o aluno escolher
        }
        val directory = dialog.directory ?: return null
        val file = dialog.file ?: return null
        return Path.of(directory, file)
    }

    private companion object {
        /** Pasta de Downloads, se existir; senão, a pasta pessoal. */
        fun defaultDirectory(): Path {
            val home = Path.of(System.getProperty("user.home"))
            return home.resolve("Downloads").takeIf { it.isDirectory() } ?: home
        }
    }
}
