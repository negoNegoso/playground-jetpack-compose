package dev.playground.app.presentation

import androidx.compose.runtime.Immutable
import dev.playground.classroom.protocol.ExamQuestionRules
import dev.playground.designsystem.components.QuestionTabUiState
import dev.playground.designsystem.components.StatementImageUiState

/**
 * Painel "Prova" do aluno, com o texto pronto: a tela só desenha. Emitido pelo [ExamPanelViewModel];
 * nulo quando não há prova (ou depois da entrega).
 */
@Immutable
data class ExamPanelUiState(
    /** Prova a que o painel pertence: a caixa de resposta guarda o próprio texto por prova e questão. */
    val examId: String,
    /** Uma aba por questão, na ordem da prova. */
    val tabs: List<QuestionTabUiState>,
    /** Índice da questão aberta (começa em 0). */
    val selected: Int,
    /** Enunciado da questão aberta. */
    val statement: String,
    /** Imagem do enunciado da questão aberta. */
    val image: StatementImageUiState,
    /** Caixa de resposta, se a questão aberta é dissertativa. */
    val essay: EssayUiState?,
    /** Projeto da questão aberta, se ela é prática. */
    val project: ProjectUiState?,
    /** Imagem ampliada aberta numa janela própria; nula quando fechada. */
    val imageViewer: ImageViewerUiState? = null,
    /** Aviso curto quando o painel não pôde ser montado; com ele, a tela mostra só o aviso. */
    val failure: String? = null,
) {
    companion object {
        /** Painel da prova [examId] que não pôde ser montado: só o aviso [message], sem questões. */
        fun failed(examId: String, message: String) = ExamPanelUiState(
            examId = examId,
            tabs = emptyList(),
            selected = 0,
            statement = "",
            image = StatementImageUiState.None,
            essay = null,
            project = null,
            failure = message,
        )
    }
}

/** Caixa "Sua resposta" da dissertativa. */
@Immutable
data class EssayUiState(
    /** Texto da resposta na caixa, com o que foi digitado e ainda não foi gravado. */
    val text: String,
    /** Ex.: "Salvo há 1 s em questao-1.md"; nulo antes da primeira gravação. */
    val savedText: String?,
    /** Ex.: "412 de 20 000 caracteres". */
    val counterText: String,
    /** Falso com a prova encerrada (ou sem pasta de respostas): não aceita digitação. */
    val enabled: Boolean,
    /** Aviso curto quando a última gravação foi recusada; nulo se gravou. */
    val saveError: String? = null,
    /** Maior resposta aceita; a caixa corta o que passar disso. */
    val maxLength: Int = ExamQuestionRules.MAX_ESSAY_ANSWER_CHARS,
)

/** Projeto da questão prática: o botão abre [entryFile] no editor. */
@Immutable
data class ProjectUiState(
    /** Pasta do projeto no workspace (`<prova>-questao-N`). */
    val folder: String,
    /** Arquivo que o botão abre; nulo se a pasta não tem arquivo (o botão fica desativado). */
    val entryFile: String?,
    /** Texto do botão, ex.: "Abrir Login.kt". */
    val openLabel: String,
)

/** Imagem do enunciado ampliada. [bytes] são o PNG ou JPEG que chegou do professor. */
@Immutable
class ImageViewerUiState(val title: String, val bytes: ByteArray) {
    override fun equals(other: Any?): Boolean = other is ImageViewerUiState && title == other.title && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = 31 * title.hashCode() + bytes.contentHashCode()

    override fun toString(): String = "ImageViewerUiState($title, ${bytes.size} bytes)"
}
