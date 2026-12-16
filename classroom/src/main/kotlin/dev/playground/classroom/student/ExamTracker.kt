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
)

/** Estado da prova no aluno. Mensagens de outra prova são ignoradas. */
class ExamTracker(private val clock: () -> Long) {
    private val _view = MutableStateFlow<ExamView?>(null)

    /** A prova em andamento, ou nulo sem prova. */
    val view: StateFlow<ExamView?> = _view.asStateFlow()

    /** Relógio local no último [started]: o prazo das imagens conta daqui. */
    @Volatile
    private var imagesRequestedAtMillis = 0L

    /**
     * A prova [info] começou (ou chegou de novo, ao reconectar). As imagens citadas começam em
     * [QuestionImage.Loading]; numa reconexão da mesma prova, as que já estão prontas continuam prontas.
     */
    fun started(info: ExamInfo) {
        val previous = _view.value?.takeIf { it.examId == info.id }
        // Reconectar no meio da prova: o professor manda a prova de novo, mas o comprovante já recebido continua valendo.
        val keptReceipt = previous?.receipt
        val questions = limited(info.questions)
        val images = questions.mapNotNull { it.image }.associate { ref ->
            val kept = previous?.images?.get(ref.id) as? QuestionImage.Ready
            ref.id to (kept?.takeIf { matches(it.bytes, ref) } ?: QuestionImage.Loading)
        }
        imagesRequestedAtMillis = clock()
        _view.value = ExamView(
            examId = info.id,
            title = info.title,
            questions = questions,
            images = images,
            endsAtMillis = info.endsAtMillis,
            serverNowMillis = info.serverNowMillis,
            startedAtMillis = info.serverNowMillis,
            receivedAtMillis = clock(),
            receipt = keptReceipt,
        )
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
     * ou mais (desde o último [started]) viram [QuestionImage.Failed]. Antes disso, não muda nada.
     */
    fun imageTimedOut(examId: String) {
        if (clock() - imagesRequestedAtMillis < IMAGE_TIMEOUT_MILLIS) return
        update(examId) { view ->
            if (view.images.values.none { it == QuestionImage.Loading }) return@update view
            view.copy(images = view.images.mapValues { (_, state) -> if (state == QuestionImage.Loading) QuestionImage.Failed else state })
        }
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

    fun markDisconnected() = _view.update { it?.copy(disconnected = true) }

    /** Segundos que faltam, ou null se a prova não tem horário. */
    fun remainingMillis(): Long? = _view.value?.let {
        ExamClock.remainingMillis(it.endsAtMillis, it.serverNowMillis, clock() - it.receivedAtMillis)
    }

    /** Tempo de prova que já passou, no relógio do professor (vale para prova sem horário também). */
    fun elapsedMillis(): Long? = _view.value?.let {
        it.serverNowMillis + (clock() - it.receivedAtMillis) - it.startedAtMillis
    }

    /** A entrega do fim deve ir marcada como atrasada por rede: o aluno ficou sem conexão durante a prova. */
    fun lateForEnd(): Boolean = _view.value?.disconnected == true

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
        _view.update { v -> if (v != null && v.examId == examId) change(v) else v }
    }

    companion object {
        /** Quanto o aluno espera cada imagem depois do início da prova antes de mostrar o aviso. */
        const val IMAGE_TIMEOUT_MILLIS = 30_000L
    }
}
