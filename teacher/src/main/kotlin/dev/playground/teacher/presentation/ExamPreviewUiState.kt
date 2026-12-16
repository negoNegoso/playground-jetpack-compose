package dev.playground.teacher.presentation

import androidx.compose.runtime.Immutable
import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.protocol.ExamQuestionRules
import dev.playground.classroom.teacher.ExamTemplate
import dev.playground.designsystem.components.QuestionTabUiState
import dev.playground.designsystem.components.StatementImageUiState

/** Uma questão na prévia "como o aluno vê". */
@Immutable
data class PreviewQuestionUiState(
    /** Aba da questão, igual à do aluno (sem resposta). */
    val tab: QuestionTabUiState,
    /** Enunciado. */
    val statement: String,
    /** Imagem do enunciado: pronta, com falha (não abre) ou nenhuma. */
    val image: StatementImageUiState,
    /** Dissertativa (caixa de resposta desabilitada) ou prática (lista de arquivos do projeto). */
    val isEssay: Boolean,
    /** Arquivos do projeto da questão, em ordem alfabética; vazio se não tiver. */
    val projectFiles: List<String>,
)

/** Janela "Prévia da prova · como o aluno vê", com o texto pronto: a tela só desenha. */
@Immutable
data class ExamPreviewUiState(
    /** Prova cadastrada mostrada; "Voltar e editar" reabre o editor dela. */
    val templateId: String,
    /** Título da prova, na faixa da prova. */
    val title: String,
    /** Tempo da faixa, parado: "Faltam 60:00 · tempo parado" ou "Tempo de prova 00:00 · tempo parado". */
    val timeText: String,
    /** Questões na ordem da prova. */
    val questions: List<PreviewQuestionUiState>,
    /** Itens da conferência ([ExamCheck]). */
    val checks: List<CheckItem>,
    /** Contador da caixa de resposta vazia, igual ao do aluno: "0 de 20 000 caracteres". */
    val answerCounterText: String = EMPTY_ANSWER_COUNTER,
) {
    companion object {
        /** Prévia de [template]; cada imagem é lida uma vez só de [images] (bytes pelo id, nulo se não existe mais). */
        fun of(template: ExamTemplate, images: (String) -> ByteArray?): ExamPreviewUiState {
            val loaded = template.questions.mapNotNull { it.imageId }.distinct().associateWith(images)
            val timeText = template.durationMinutes
                ?.let { "Faltam %02d:00 · tempo parado".format(it) }
                ?: "Tempo de prova 00:00 · tempo parado"
            return ExamPreviewUiState(
                templateId = template.id,
                title = template.title,
                timeText = timeText,
                questions = template.questions.mapIndexed { index, question ->
                    val essay = question is ExamQuestion.Essay
                    PreviewQuestionUiState(
                        tab = QuestionTabUiState("Questão ${index + 1}", if (essay) "Dissertativa" else "Prática", answered = false),
                        statement = question.statement,
                        image = imageOf(question.imageId?.let { it to loaded[it] }),
                        isEssay = essay,
                        projectFiles = question.project.keys.sorted(),
                    )
                },
                checks = ExamCheck.of(template, loaded::get),
            )
        }

        private fun imageOf(image: Pair<String, ByteArray?>?): StatementImageUiState {
            val bytes = image?.second
            return when {
                image == null -> StatementImageUiState.None
                bytes != null && ExamCheck.opens(bytes) -> StatementImageUiState.Ready(bytes)
                else -> StatementImageUiState.Failed
            }
        }
    }
}

/** Agrupa os milhares com espaço, como o contador do aluno: 20000 vira "20 000". */
private fun grouped(value: Int): String = value.toString().reversed().chunked(3).joinToString(" ").reversed()

private val EMPTY_ANSWER_COUNTER = "0 de ${grouped(ExamQuestionRules.MAX_ESSAY_ANSWER_CHARS)} caracteres"
