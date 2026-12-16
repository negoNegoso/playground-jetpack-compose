package dev.playground.teacher.presentation

import dev.playground.classroom.protocol.ExamImageRules
import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.protocol.ExamQuestionRules
import dev.playground.classroom.protocol.ImageCheck
import dev.playground.classroom.teacher.ExamRegistry
import dev.playground.classroom.teacher.ExamTemplate
import java.util.UUID

/** Tipo de uma questão no editor de prova. */
enum class QuestionKind {
    /** Dissertativa: o aluno responde em texto. */
    ESSAY,

    /** Prática: o aluno programa num projeto. */
    PRACTICAL,
}

/**
 * Imagem escolhida para uma questão. [imageId] nulo: imagem nova, ainda não gravada.
 * [sizeText] é o tamanho para a interface, como "38 KB".
 */
class ImageDraft(val imageId: String?, val bytes: ByteArray, val sizeText: String, val name: String) {
    /** Iguala pelo conteúdo dos bytes, não pela referência. */
    override fun equals(other: Any?): Boolean =
        other is ImageDraft && imageId == other.imageId && sizeText == other.sizeText && name == other.name &&
            bytes.contentEquals(other.bytes)

    /** Compatível com [equals]. */
    override fun hashCode(): Int = ((imageId.hashCode() * 31 + bytes.contentHashCode()) * 31 + sizeText.hashCode()) * 31 + name.hashCode()
}

/** Projeto escolhido para uma questão prática: [name] da pasta e [files] (caminho para conteúdo). */
data class ProjectDraft(val name: String, val files: Map<String, String>) {
    /** Resumo para a interface, como "login-inicial · 3 arquivos". */
    val summary: String get() = "$name · " + if (files.size == 1) "1 arquivo" else "${files.size} arquivos"
}

/** Rascunho de uma questão do editor de prova. */
data class QuestionDraft(
    /** Identifica a questão na tela e nas gravações; não muda ao mover a questão. */
    val key: String,
    /** Dissertativa ou prática. */
    val kind: QuestionKind,
    /** Enunciado digitado. */
    val statement: String,
    /** Imagem atual da questão; nulo quando não há. */
    val image: ImageDraft?,
    /** Projeto atual da questão prática; nulo quando não há. */
    val project: ProjectDraft?,
    /** Motivo de a última imagem ter sido recusada (ou de a cadastrada não abrir mais); nulo quando está tudo certo. */
    val imageError: String?,
)

/**
 * Estado imutável do editor de prova do professor: só texto e números, sem dependência de tela.
 * [id] é o da prova cadastrada (nulo: prova nova); [minutesText] é a duração digitada, usada só com [timed].
 */
data class ExamEditorState(
    val id: String?,
    val title: String,
    val timed: Boolean,
    val minutesText: String,
    val questions: List<QuestionDraft>,
) {
    /** Quantidade de questões dissertativas. */
    val essayCount: Int get() = questions.count { it.kind == QuestionKind.ESSAY }

    /** Quantidade de questões práticas. */
    val practicalCount: Int get() = questions.count { it.kind == QuestionKind.PRACTICAL }

    /** Cabe mais uma dissertativa. */
    val canAddEssay: Boolean get() = essayCount < ExamQuestionRules.MAX_PER_KIND

    /** Cabe mais uma prática. */
    val canAddPractical: Boolean get() = practicalCount < ExamQuestionRules.MAX_PER_KIND

    /** Composição da prova, como "Dissertativas 2 de 2 · Práticas 1 de 2". */
    val compositionText: String
        get() = "Dissertativas $essayCount de ${ExamQuestionRules.MAX_PER_KIND} · " +
            "Práticas $practicalCount de ${ExamQuestionRules.MAX_PER_KIND}"

    /** Tamanho da prova, como "Tamanho: 41 mil de 300 mil caracteres". */
    val sizeText: String
        get() = "Tamanho: ${ExamQuestionRules.totalChars(toQuestions { null }) / 1000} mil de " +
            "${ExamQuestionRules.MAX_EXAM_CHARS / 1000} mil caracteres"

    /** Tudo que impede salvar: título, duração e regras das questões; vazio quando a prova está pronta. */
    val errors: List<String>
        get() = buildList {
            if (title.isBlank()) add(EMPTY_TITLE)
            if (timed && minutesText.trim().toIntOrNull()?.let { it in ExamRegistry.MIN_MINUTES..ExamRegistry.MAX_MINUTES } != true) {
                add(BAD_DURATION)
            }
            ExamQuestionRules.problems(toQuestions { null }).forEach { add(it.message) }
        }

    /**
     * Pode salvar: sem erros e sem questão que ficou sem imagem por causa de um erro (imagem recusada sem imagem
     * anterior, ou cadastrada que sumiu). Imagem recusada que manteve a anterior só mostra o erro.
     */
    val canSave: Boolean get() = errors.isEmpty() && questions.none { it.imageError != null && it.image == null }

    /** Minutos da prova com horário; nulo quando sem horário ou inválido. */
    val durationMinutes: Int?
        get() = if (timed) minutesText.trim().toIntOrNull()?.takeIf { it in ExamRegistry.MIN_MINUTES..ExamRegistry.MAX_MINUTES } else null

    /** Acrescenta uma questão vazia de [kind] no fim; nada muda se o tipo já está no limite. */
    fun addQuestion(kind: QuestionKind): ExamEditorState {
        val allowed = if (kind == QuestionKind.ESSAY) canAddEssay else canAddPractical
        return if (allowed) copy(questions = questions + blank(kind)) else this
    }

    /** Move a questão [key] [delta] posições (negativo sobe); nas pontas nada muda. */
    fun move(key: String, delta: Int): ExamEditorState {
        val from = questions.indexOfFirst { it.key == key }
        val to = from + delta
        if (from < 0 || to !in questions.indices) return this
        val list = questions.toMutableList()
        list.add(to, list.removeAt(from))
        return copy(questions = list)
    }

    /** Remove a questão [key]. */
    fun remove(key: String): ExamEditorState = copy(questions = questions.filterNot { it.key == key })

    /** Aplica [change] à questão [key]. */
    fun edit(key: String, change: (QuestionDraft) -> QuestionDraft): ExamEditorState =
        copy(questions = questions.map { if (it.key == key) change(it) else it })

    /**
     * Anexa a imagem [bytes] à questão [key] se passar em [ExamImageRules.check]; senão grava o motivo em
     * `imageError` e mantém a imagem anterior; imagem de corpo quebrado (que não decodifica) também é recusada.
     * Decodifica em miniatura, então chame fora da thread da tela. [fileSize] é o tamanho real do arquivo (quando [bytes] é só o começo
     * dele): acima do limite a imagem é recusada com esse tamanho na mensagem.
     */
    fun attachImage(key: String, name: String, bytes: ByteArray, fileSize: Long = bytes.size.toLong()): ExamEditorState =
        edit(key) {
            val check = if (fileSize > ExamImageRules.MAX_BYTES) ExamImageRules.tooLarge(fileSize) else ExamImageRules.check(bytes)
            when (check) {
                is ImageCheck.Refused -> it.copy(imageError = check.message)
                is ImageCheck.Ok ->
                    if (ImageThumbnails.decode(bytes) == null) {
                        it.copy(imageError = UNREADABLE_IMAGE)
                    } else {
                        it.copy(image = ImageDraft(null, bytes, kbText(bytes), name), imageError = null)
                    }
            }
        }

    /** Tira a imagem da questão [key] e limpa o erro dela (inclusive "imagem não encontrada"). */
    fun removeImage(key: String): ExamEditorState = edit(key) { it.copy(image = null, imageError = null) }

    /**
     * Converte o rascunho em questões. [imageIdFor] devolve o id da imagem de cada questão que tem imagem (a imagem
     * nova recebe o id ao ser gravada, por questão e não por conteúdo); nulo deixa a questão sem imagem.
     */
    fun toQuestions(imageIdFor: (QuestionDraft) -> String?): List<ExamQuestion> = questions.map {
        val imageId = if (it.image != null) imageIdFor(it) else null
        val project = it.project?.files.orEmpty()
        when (it.kind) {
            QuestionKind.ESSAY -> ExamQuestion.Essay(it.statement, imageId, project)
            QuestionKind.PRACTICAL -> ExamQuestion.Practical(it.statement, imageId, project)
        }
    }

    /** Fábricas do estado. */
    companion object {
        /** Mensagem de título vazio. */
        const val EMPTY_TITLE = "O título da prova não pode ficar vazio."

        /** Mensagem de duração fora de 5 minutos a 6 horas. */
        const val BAD_DURATION = "Entre 5 minutos e 6 horas."

        /** Mensagem da imagem cadastrada que não abre mais (apagada ou corrompida no disco). */
        const val MISSING_IMAGE = "A imagem desta questão não foi encontrada. Escolha de novo."

        /** Mensagem da imagem escolhida cujo conteúdo não decodifica (corpo quebrado). */
        const val UNREADABLE_IMAGE = "Não foi possível abrir esta imagem."

        /** Tamanho para a interface, arredondado para cima em KB, como "38 KB". */
        private fun kbText(bytes: ByteArray): String = "${ExamImageRules.kilobytes(bytes.size.toLong())} KB"

        private fun blank(kind: QuestionKind) =
            QuestionDraft(UUID.randomUUID().toString(), kind, statement = "", image = null, project = null, imageError = null)

        /** Prova nova: uma dissertativa e uma prática vazias, sem horário. */
        fun empty(): ExamEditorState = ExamEditorState(
            id = null,
            title = "",
            timed = false,
            minutesText = "",
            questions = listOf(blank(QuestionKind.ESSAY), blank(QuestionKind.PRACTICAL)),
        )

        /** Abre [template] para edição; [images] devolve os bytes de cada imagem (nulo: sumiu do disco). */
        fun from(template: ExamTemplate, images: (String) -> ByteArray?): ExamEditorState = ExamEditorState(
            id = template.id,
            title = template.title,
            timed = template.durationMinutes != null,
            minutesText = template.durationMinutes?.toString().orEmpty(),
            questions = template.questions.mapIndexed { index, q ->
                val image = q.imageId?.let { imageId ->
                    images(imageId)?.let { ImageDraft(imageId, it, kbText(it), "Imagem ${index + 1}") }
                }
                QuestionDraft(
                    key = UUID.randomUUID().toString(),
                    kind = if (q is ExamQuestion.Practical) QuestionKind.PRACTICAL else QuestionKind.ESSAY,
                    statement = q.statement,
                    image = image,
                    project = q.project.takeIf { it.isNotEmpty() }?.let { ProjectDraft("Projeto", it) },
                    imageError = MISSING_IMAGE.takeIf { q.imageId != null && image == null },
                )
            },
        )
    }
}
