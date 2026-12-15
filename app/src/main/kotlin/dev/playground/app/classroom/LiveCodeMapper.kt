package dev.playground.app.classroom

import dev.playground.app.presentation.PlaygroundUiState
import dev.playground.app.workspace.WorkspacePaths
import dev.playground.app.workspace.WorkspaceSnapshot
import dev.playground.classroom.protocol.DiagnosticSeverity
import dev.playground.classroom.protocol.LiveCode
import dev.playground.classroom.protocol.LiveDiagnostic
import dev.playground.engine.Severity
import dev.playground.engine.dependencies.BuildScriptParser

/** O que o professor vê do playground: os .kt e o `build.gradle.kts` do projeto aberto e os problemas do compilador. */
object LiveCodeMapper {
    /** Código do projeto da aba ativa, ou null sem arquivo aberto. */
    fun from(snapshot: WorkspaceSnapshot, state: PlaygroundUiState): LiveCode? {
        val active = state.activeTab ?: return null
        val project = WorkspacePaths.projectOf(active)
        return LiveCode(
            project = project,
            activeFile = relative(active, project),
            files = snapshot.projectSources(active) +
                snapshot.buildScript(active)?.let { mapOf(BuildScriptParser.FILE_NAME to it) }.orEmpty(),
            diagnostics = state.compilation.diagnostics.map { item ->
                LiveDiagnostic(
                    severity = when (item.diagnostic.severity) {
                        Severity.ERROR -> DiagnosticSeverity.Error
                        Severity.WARNING -> DiagnosticSeverity.Warning
                        Severity.INFO -> DiagnosticSeverity.Info
                    },
                    message = item.diagnostic.message,
                    file = item.workspacePath?.let { relative(it, project) },
                    line = item.diagnostic.line,
                    column = item.diagnostic.column,
                )
            },
        )
    }

    private fun relative(path: String, project: String?): String =
        if (project == null) path else path.removePrefix(project + WorkspacePaths.SEPARATOR)
}
