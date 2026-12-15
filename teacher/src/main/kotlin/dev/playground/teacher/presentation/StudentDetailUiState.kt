package dev.playground.teacher.presentation

import dev.playground.designsystem.components.StudentCardUiState
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import dev.playground.classroom.protocol.DiagnosticSeverity
import dev.playground.classroom.teacher.LiveWork

/** Tela de um aluno: código (só leitura), problemas e preview maior. */
@Immutable
data class StudentDetailUiState(
    val card: StudentCardUiState,
    val files: List<String> = emptyList(),
    val activeFile: String? = null,
    val code: Map<String, String> = emptyMap(),
    val problems: List<ProblemUiState> = emptyList(),
    val preview: ImageBitmap? = null,
    val previewText: String? = null,
    /** Texto quando ainda não há código (ex.: aviso desligado, aluno sem arquivo aberto). */
    val emptyText: String? = null,
)

/** Um problema do compilador na tela do aluno; [location] é "arquivo:linha", só o arquivo, ou null. */
@Immutable
data class ProblemUiState(val text: String, val location: String?, val isError: Boolean)

/** Monta a tela de um aluno a partir do card e do código ao vivo recebido. */
object StudentDetailMapper {
    /** Estado da tela; sem código ao vivo, mostra o motivo em `emptyText`. */
    fun map(card: StudentCardUiState, live: LiveWork?): StudentDetailUiState {
        val code = live?.code
        return StudentDetailUiState(
            card = card,
            files = code?.files?.keys?.sorted().orEmpty(),
            activeFile = code?.activeFile,
            code = code?.files.orEmpty(),
            problems = code?.diagnostics.orEmpty().map { d ->
                ProblemUiState(
                    text = d.message,
                    location = d.file?.let { file -> d.line?.let { "$file:$it" } ?: file },
                    isError = d.severity == DiagnosticSeverity.Error,
                )
            },
            preview = card.thumbnail,
            previewText = card.liveText,
            emptyText = when {
                live?.isStopped == true -> "O aviso \"Professor acompanhando\" está desligado: o aluno não envia o código."
                code == null -> "O aluno ainda não abriu nenhum arquivo .kt."
                else -> null
            },
        )
    }
}
