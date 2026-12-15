package dev.playground.app.classroom

import dev.playground.app.presentation.PlaygroundUiState
import dev.playground.app.presentation.PreviewState
import dev.playground.classroom.protocol.CompileStatus
import dev.playground.classroom.protocol.StudentStatus

/** Resume o estado do playground no que o professor vê no card do aluno. */
object StudentStatusMapper {
    /** Status atual (compilação, preview e arquivo aberto) para o card do professor. */
    fun from(state: PlaygroundUiState): StudentStatus {
        val compilation = state.compilation
        val compile = when {
            state.activeTab == null -> CompileStatus.Idle
            compilation.isCompiling -> CompileStatus.Compiling
            else -> when (compilation.preview) {
                PreviewState.Idle -> CompileStatus.Idle
                is PreviewState.Ready -> CompileStatus.Success
                is PreviewState.CompileError -> CompileStatus.Errors
                PreviewState.MissingEntry -> CompileStatus.MissingEntry
                is PreviewState.RuntimeError -> CompileStatus.RuntimeError
            }
        }
        val errors = (compilation.preview as? PreviewState.CompileError)?.errorCount ?: 0
        return StudentStatus(compile = compile, errorCount = if (compile == CompileStatus.Errors) errors else 0, project = state.activeProject)
    }
}
