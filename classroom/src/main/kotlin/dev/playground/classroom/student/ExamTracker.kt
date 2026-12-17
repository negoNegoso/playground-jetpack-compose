package dev.playground.classroom.student

import dev.playground.classroom.protocol.AssignmentRules
import dev.playground.classroom.protocol.ExamClock
import dev.playground.classroom.protocol.ExamDeliveryRules
import dev.playground.classroom.protocol.ExamImageRules
import dev.playground.classroom.protocol.ExamInfo
import dev.playground.classroom.protocol.ExamQuestionInfo
import dev.playground.classroom.protocol.ExamQuestionRules
import dev.playground.classroom.protocol.ImageCheck
import dev.playground.classroom.protocol.ImageRef
import dev.playground.classroom.protocol.TeacherMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Base64

/** Situação da imagem de um enunciado no aluno. */
sealed interface QuestionImage {
    /** Ainda não chegou (o professor manda logo depois do início da prova). */
    data object Loading : QuestionImage

    /** Chegou e passou na conferência (tamanho, hash e regras de imagem). [bytes] é o arquivo PNG ou JPEG. */
    class Ready(val bytes: ByteArray) : QuestionImage {
        override fun equals(other: Any?): Boolean = other is Ready && bytes.contentEquals(other.bytes)
        override fun hashCode(): Int = bytes.contentHashCode()
        override fun toString(): String = "Ready(${bytes.size} bytes)"
    }

    /** Não chegou a tempo ou chegou diferente do anunciado: a tela mostra o aviso e a prova segue. */
    data object Failed : QuestionImage
}

/** O que o aluno sabe da prova em andamento. O tempo é contado a partir do que o professor mandou. */
data class ExamView(
    val examId: String,
    val title: String,
    /** Questões na ordem da prova, com o projeto de cada uma já limpo pelas regras de segurança do aluno. */
    val questions: List<ExamQuestionInfo>,
    /** Imagem de cada enunciado, pelo id do [ImageRef] da questão. Só as imagens citadas nas questões. */
    val images: Map<String, QuestionImage> = emptyMap(),
    val endsAtMillis: Long?,
    val serverNowMillis: Long,
    /** Quando o professor começou a prova, no relógio dele. Para o tempo de prova sem horário. */
    val startedAtMillis: Long,
    /** Relógio local no instante em que a última mensagem do professor chegou. */
    val receivedAtMillis: Long,
    val ended: Boolean = false,
    val receipt: TeacherMessage.ExamReceipt? = null,
    val refusal: String? = null,
    /** A conexão caiu durante a prova: uma entrega feita depois do fim vai marcada como atrasada por rede. */
    val disconnected: Boolean = false,
    /** Questões (começam em 1) que não couberam inteiras na última entrega medida ([ExamDeliveryRules]); vazio se tudo coube. */
    val oversized: List<Int> = emptyList(),
    /** Relógio local no último `ExamStarted` desta prova: o prazo das imagens conta daqui. */
    val imagesRequestedAtMillis: Long = receivedAtMillis,
)

/**
 * Estado das provas no aluno (v3.0.0: várias ao mesmo tempo, cada uma independente). Toda mensagem leva o id
 * da prova e só mexe nela; mensagem de prova desconhecida é ignorada.
 */
class ExamTracker(private val clock: () -> Long) {
    private val _views = MutableStateFlow<List<ExamView>>(emptyList())

    /** As provas que o aluno tem, em ordem de chegada (abertas e encerradas ainda à espera da troca). Vazia sem prova. */
    val views: StateFlow<List<ExamView>> = _views.asStateFlow()

    /** A prova [examId], ou nula se o aluno não a tem. */
    fun view(examId: String): ExamView? = _views.value.firstOrNull { it.examId == examId }

    /**
     * A prova [info] começou (ou chegou de novo, ao reconectar). As imagens citadas começam em
     * [QuestionImage.Loading]; numa reconexão da mesma prova, as que já estão prontas continuam prontas e ela
     * fica no mesmo lugar da lista. Uma prova nova entra no fim e tira da lista as encerradas que já têm
     * comprovante (como a prova nova substituía a velha quando havia uma só).
     */
    @Synchronized
    fun started(info: ExamInfo) {
        val previous = view(info.id)
        // Reconectar no meio da prova: o professor manda a prova de novo, mas o comprovante já recebido continua valendo.
        val keptReceipt = previous?.receipt
        val questions = limited(info.questions)
        val images = questions.mapNotNull { it.image }.associate { ref ->
            val kept = previous?.images?.get(ref.id) as? QuestionImage.Ready
            ref.id to (kept?.takeIf { matches(it.bytes, ref) } ?: QuestionImage.Loading)
        }
        val now = clock()
        val view = ExamView(
            examId = info.id,
            title = info.title,
            questions = questions,
            images = images,
            endsAtMillis = info.endsAtMillis,
            serverNowMillis = info.serverNowMillis,
            // Reconexão: o tempo de prova continua contando do início de verdade.
            startedAtMillis = previous?.startedAtMillis ?: info.serverNowMillis,
            receivedAtMillis = now,
            receipt = keptReceipt,
            imagesRequestedAtMillis = now,
        )
        _views.update { list ->
            if (previous != null) list.map { if (it.examId == info.id) view else it }
            else list.filterNot { it.ended && (it.receipt != null || it.refusal != null) } + view
        }
    }

    /**
     * Chegou a imagem [imageId] da prova [examId] em [base64]. Só vale se uma questão a cita e os bytes
     * batem com o [ImageRef] (tamanho e SHA-256) e com [ExamImageRules]; senão vira [QuestionImage.Failed].
     * Imagem de outra prova, de id desconhecido ou já pronta é ignorada.
     */
    fun image(examId: String, imageId: String, base64: String) = update(examId) { view ->
        val ref = view.questions.firstNotNullOfOrNull { q -> q.image?.takeIf { it.id == imageId } }
        if (ref == null || view.images[imageId] is QuestionImage.Ready) return@update view
        val bytes = decode(base64, ref)
        val state = if (bytes != null && matches(bytes, ref)) QuestionImage.Ready(bytes) else QuestionImage.Failed
        view.copy(images = view.images + (imageId to state))
    }

    /**
     * Prazo das imagens da prova [examId]: as que estão em [QuestionImage.Loading] há [IMAGE_TIMEOUT_MILLIS]
     * ou mais (desde o último [started] dela) viram [QuestionImage.Failed]. Antes disso, não muda nada.
     */
    fun imageTimedOut(examId: String) = update(examId) { view ->
        val waiting = clock() - view.imagesRequestedAtMillis < IMAGE_TIMEOUT_MILLIS
        if (waiting || view.images.values.none { it == QuestionImage.Loading }) return@update view
        view.copy(images = view.images.mapValues { (_, state) -> if (state == QuestionImage.Loading) QuestionImage.Failed else state })
    }

    /** Altera o fim da prova [examId] (prorrogação), no relógio do professor. */
    fun extended(examId: String, endsAtMillis: Long, serverNowMillis: Long) =
        update(examId) { it.copy(endsAtMillis = endsAtMillis, serverNowMillis = serverNowMillis, receivedAtMillis = clock()) }

    fun ended(examId: String, serverNowMillis: Long) =
        update(examId) { it.copy(ended = true, serverNowMillis = serverNowMillis, receivedAtMillis = clock()) }

    /** Fim detectado aqui, sem o professor (o tempo acabou com a conexão caída). */
    fun endedLocally(examId: String) = update(examId) { it.copy(ended = true) }

    fun receipt(receipt: TeacherMessage.ExamReceipt) = update(receipt.examId) { it.copy(receipt = receipt) }

    /** A última entrega da prova [examId] foi medida: [questions] não couberam inteiras (vazio: tudo coube). */
    fun measured(examId: String, questions: List<Int>) = update(examId) { it.copy(oversized = questions) }

    fun refused(examId: String, reason: String) = update(examId) { it.copy(refusal = reason) }

    /** A conexão caiu: vale para todas as provas que o aluno tem. */
    fun markDisconnected() = _views.update { list -> list.map { it.copy(disconnected = true) } }

    /** Quanto falta da prova [examId], ou nulo se ela não tem horário (ou o aluno não a tem). */
    fun remainingMillis(examId: String): Long? = view(examId)?.let {
        ExamClock.remainingMillis(it.endsAtMillis, it.serverNowMillis, clock() - it.receivedAtMillis)
    }

    /** Tempo da prova [examId] que já passou, no relógio do professor (vale para prova sem horário também). Nulo sem a prova. */
    fun elapsedMillis(examId: String): Long? = view(examId)?.let {
        it.serverNowMillis + (clock() - it.receivedAtMillis) - it.startedAtMillis
    }

    /** A entrega do fim da prova [examId] deve ir marcada como atrasada por rede: o aluno ficou sem conexão durante ela. */
    fun lateForEnd(examId: String): Boolean = view(examId)?.disconnected == true

    /**
     * Qualquer máquina da rede pode se passar por professor: fica só o que uma prova permite. Tipos desconhecidos
     * saem, cada tipo para em [ExamQuestionRules.MAX_PER_KIND] e os projetos (já limpos pelas regras de segurança)
     * são cortados para a entrega inteira caber em [AssignmentRules.MAX_FILES] arquivos.
     */
    private fun limited(questions: List<ExamQuestionInfo>): List<ExamQuestionInfo> {
        val seen = mutableMapOf<String, Int>()
        val kept = questions.filter { question ->
            val known = question.kind == ExamQuestionInfo.ESSAY || question.kind == ExamQuestionInfo.PRACTICAL
            val count = seen.getOrDefault(question.kind, 0) + 1
            seen[question.kind] = count
            known && count <= ExamQuestionRules.MAX_PER_KIND
        }
        var practicalsLeft = kept.count { it.kind == ExamQuestionInfo.PRACTICAL }
        // Cada prática ainda por vir guarda lugar para pelo menos um arquivo.
        var budget = AssignmentRules.MAX_FILES - kept.count { it.kind == ExamQuestionInfo.ESSAY }
        return kept.map { question ->
            // O professor é de confiança, mas o nome dos arquivos ainda passa pelas regras de segurança.
            val safe = ExamQuestionRules.sanitizeProject(question.project)
            if (question.kind != ExamQuestionInfo.PRACTICAL) return@map question.copy(project = safe)
            practicalsLeft--
            val project = safe.entries.take((budget - practicalsLeft).coerceAtLeast(0)).associate { it.key to it.value }
            budget -= project.size.coerceAtLeast(1)
            question.copy(project = project)
        }
    }

    /** Bytes de [base64], ou nulo se não é base64 ou o texto já é grande demais para o [ref] (não decodifica à toa). */
    private fun decode(base64: String, ref: ImageRef): ByteArray? {
        if (ref.bytes !in 0..ExamImageRules.MAX_BYTES || base64.length > (ref.bytes / 3 + 1) * 4) return null
        return runCatching { Base64.getDecoder().decode(base64) }.getOrNull()
    }

    private fun matches(bytes: ByteArray, ref: ImageRef): Boolean =
        bytes.size == ref.bytes && ExamImageRules.sha256(bytes) == ref.sha256 && ExamImageRules.check(bytes) is ImageCheck.Ok

    private fun update(examId: String, change: (ExamView) -> ExamView) {
        _views.update { list -> list.map { if (it.examId == examId) change(it) else it } }
    }

    companion object {
        /** Quanto o aluno espera cada imagem depois do início da prova antes de mostrar o aviso. */
        const val IMAGE_TIMEOUT_MILLIS = 30_000L
    }
}
