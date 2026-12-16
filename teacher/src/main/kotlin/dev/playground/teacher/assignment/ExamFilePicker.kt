package dev.playground.teacher.assignment

import java.awt.Component
import java.awt.KeyboardFocusManager
import java.nio.file.Path
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

/** Escolhas de arquivo do editor de prova: a imagem e a pasta do projeto de uma questão. */
interface ExamFilePicker {
    /** Imagem PNG ou JPEG escolhida, ou null se o professor cancelar. */
    fun pickImage(): Path?

    /** Pasta do projeto da questão, ou null se o professor cancelar. */
    fun pickProjectFolder(): Path?
}

/**
 * Janelas de escolha do Swing. Abrem por cima da janela ativa (o editor de prova é uma janela própria);
 * sem janela ativa, por cima de [fallbackParent].
 */
class SwingExamFilePicker(private val fallbackParent: Component?) : ExamFilePicker {
    override fun pickImage(): Path? = show(
        JFileChooser().apply {
            dialogTitle = "Imagem da questão (PNG ou JPEG, até 500 KB)"
            fileSelectionMode = JFileChooser.FILES_ONLY
            isAcceptAllFileFilterUsed = false
            fileFilter = FileNameExtensionFilter("Imagens PNG ou JPEG", "png", "jpg", "jpeg")
        },
    )

    override fun pickProjectFolder(): Path? = show(
        JFileChooser().apply {
            dialogTitle = "Pasta do projeto da questão"
            fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        },
    )

    private fun show(chooser: JFileChooser): Path? {
        val parent = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow ?: fallbackParent
        return if (chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION) chooser.selectedFile.toPath() else null
    }
}
