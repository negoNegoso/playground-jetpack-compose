package dev.playground.app.presentation

import androidx.compose.ui.text.input.TextFieldValue
import dev.playground.app.examples.Example
import dev.playground.app.export.ExportTarget
import dev.playground.app.export.SaveLocationPicker
import dev.playground.app.preview.PreviewImageExporter
import dev.playground.app.ui.PlaygroundActions

/** Adapta o ViewModel à interface de eventos da tela (padrão Adapter). */
class ViewModelActions(
    private val viewModel: PlaygroundViewModel,
    private val saveLocationPicker: SaveLocationPicker,
    /** "Salvar como imagem" do Preview; null deixa o botão sem efeito (ex.: telas de teste). */
    private val previewImageExporter: PreviewImageExporter? = null,
) : PlaygroundActions {
    override fun onItemClick(path: String) = viewModel.onTreeItemClick(path)
    override fun createFile(name: String) = viewModel.createFile(name)
    override fun createFolder(name: String) = viewModel.createFolder(name)
    override fun renameSelected(newName: String) = viewModel.renameSelected(newName)
    override fun deleteSelected() = viewModel.deleteSelected()
    override fun onExampleSelected(example: Example) = viewModel.addExample(example)
    override fun onTabSelected(path: String) = viewModel.openFile(path)
    override fun onTabClosed(path: String) = viewModel.closeTab(path)
    override fun onEditorChange(value: TextFieldValue) = viewModel.onEditorChange(value)
    override fun onDiagnosticClick(item: DiagnosticItem) = viewModel.onDiagnosticClick(item)
    override fun onPreviewCrashed(error: Throwable) = viewModel.onPreviewCrashed(error)
    override fun onPasteBlocked() = viewModel.onPasteBlocked()
    override fun onOpenLibraries() = viewModel.openLibraries()
    override fun onCloseLibraries() = viewModel.closeLibraries()
    override fun onAddLibrary(id: String) = viewModel.addLibrary(id)
    override fun onRemoveLibrary(id: String) = viewModel.removeLibrary(id)

    /** Escolher o destino é coisa de UI; o ViewModel só recebe o caminho final. */
    override fun onExport(target: ExportTarget) {
        saveLocationPicker.pick(target.suggestedName)?.let { viewModel.export(target, it) }
    }

    override fun onSavePreviewImage() {
        val exporter = previewImageExporter ?: return
        viewModel.savePreviewImage(exporter::export)
    }
}
