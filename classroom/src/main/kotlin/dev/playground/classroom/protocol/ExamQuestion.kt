package dev.playground.classroom.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Questão de uma prova: enunciado, imagem opcional e projeto opcional.
 *
 * A imagem não viaja aqui: [imageId] só aponta para uma mensagem de imagem própria.
 */
@Serializable
sealed interface ExamQuestion {
    /** Enunciado, em texto. */
    val statement: String

    /** Identificador da imagem do enunciado, ou null se não tiver. */
    val imageId: String?

    /** Arquivos do projeto da questão (caminho para conteúdo); vazio se não tiver. */
    val project: Map<String, String>

    /** Questão dissertativa: o aluno responde em texto. */
    @Serializable
    @SerialName("essay")
    data class Essay(
        override val statement: String,
        override val imageId: String? = null,
        override val project: Map<String, String> = emptyMap(),
    ) : ExamQuestion

    /** Questão prática: o aluno programa no projeto da questão. */
    @Serializable
    @SerialName("practical")
    data class Practical(
        override val statement: String,
        override val imageId: String? = null,
        override val project: Map<String, String> = emptyMap(),
    ) : ExamQuestion
}
