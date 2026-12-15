package dev.playground.teacher.assignment

import java.awt.Component
import java.nio.file.Path
import javax.swing.JFileChooser

/** Escolha do enunciado: um arquivo .kt ou uma pasta inteira. */
fun interface AssignmentPicker {
    /** Caminho escolhido, ou null se o professor cancelar. */
    fun pick(): Path?
}

/** Janela de escolha do Swing, aceitando arquivos e pastas. */
class SwingAssignmentPicker(private val parent: Component?) : AssignmentPicker {
    override fun pick(): Path? {
        val chooser = JFileChooser().apply {
            dialogTitle = "Enunciado: escolha um arquivo .kt ou uma pasta"
            fileSelectionMode = JFileChooser.FILES_AND_DIRECTORIES
        }
        return if (chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION) chooser.selectedFile.toPath() else null
    }
}
