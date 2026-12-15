package dev.playground.teacher.update

import java.awt.Component
import java.nio.file.Path
import javax.swing.JFileChooser

/** Escolha da pasta com os instaladores baixados da release (ex.: pen drive). */
fun interface FolderPicker {
    /** Pasta escolhida, ou null se o professor cancelar. */
    fun pick(): Path?
}

/** Janela de escolha de pasta do Swing. */
class SwingFolderPicker(private val parent: Component?) : FolderPicker {
    override fun pick(): Path? {
        val chooser = JFileChooser().apply {
            dialogTitle = "Pasta com os instaladores e o atualizacao.json"
            fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        }
        return if (chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION) chooser.selectedFile.toPath() else null
    }
}
