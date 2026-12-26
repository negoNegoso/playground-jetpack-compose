package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.Assignment
import dev.playground.classroom.protocol.AssignmentRules
import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.protocol.ReceiptCode
import dev.playground.classroom.protocol.StudentMessage
import dev.playground.classroom.protocol.TeacherMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Uma entrega já aceita: o que foi gravado e o que o aluno recebe de volta.
 *
 * @property files arquivos recebidos; vazio numa entrega que voltou do disco ([ExamSessionStore]), cujos arquivos
 *   já estão em [ExamDeliveryStore].
 * @property fileCount quantos arquivos entraram (vai no comprovante).
 */
data class Delivery(
    val files: Map<String, String>,
    val code: String,
    val submittedAtMillis: Long,
    val receivedAtMillis: Long,
    val lateByNetwork: Boolean,
    val droppedFiles: Int,
    val fileCount: Int = files.size,
)

/** Quem faz a prova (regra 3 da etapa 4): todos os livres, um semestre, ou computadores escolhidos. */
sealed interface ExamTarget {
    /** Todos os computadores conectados ("Todos os conectados"), inclusive os que conectarem depois. */
    data object AllFree : ExamTarget

    /** Quem escolheu este semestre ao conectar, inclusive quem conectar depois (regras S2 e 6d). */
    data class Semester(val semesterId: String) : ExamTarget

    /** Só os computadores da lista. Quem conectar depois fica fora até o professor incluir (regra 3). */
    data class Computers(val names: Set<String>) : ExamTarget
}

/**
 * Uma prova em andamento (ou já encerrada, para receber entregas atrasadas por rede). [endsAtMillis] nulo: sem horário.
 * [images] é uma cópia dos bytes feita no início (id da imagem para bytes): editar ou apagar a prova cadastrada
 * não muda o que os alunos recebem, nem na reconexão.
 */
data class ExamRun(
    val id: String,
    val title: String,
    /** Questões na ordem da prova, com os projetos já limpos. */
    val questions: List<ExamQuestion>,
    /** Só as imagens citadas pelas questões: cópias feitas no início da prova, somente leitura (nunca alterar os bytes). */
    val images: Map<String, ByteArray>,
    val startedAtMillis: Long,
    val endsAtMillis: Long?,
    val ended: Boolean = false,
    /**
     * Quando a prova encerrou, no relógio do professor: o clique em encerrar, ou o [endsAtMillis] quando o tempo acabou.
     * Nulo enquanto não encerrou. Conta a tolerância [ExamRegistry.END_GRACE_MILLIS] da entrega automática do fim.
     */
    val endedAtMillis: Long? = null,
    /** Última entrega de cada computador. */
    val deliveries: Map<String, Delivery> = emptyMap(),
    val target: ExamTarget = ExamTarget.AllFree,
)

sealed interface SubmitResult {
    data class Accepted(val delivery: Delivery, val receipt: TeacherMessage.ExamReceipt, val isDuplicate: Boolean) : SubmitResult
    data class Refused(val reason: String) : SubmitResult
}

/**
 * Provas da turma (etapas 4a e 4b). Várias provas podem rodar ao mesmo tempo, cada uma para um alvo, e o mesmo
 * computador pode estar em várias delas (v3.0.0), nunca em duas abertas com o mesmo título.
 * O relógio é o do professor: é dele que os alunos recebem o fim.
 *
 * Com [store], as provas sobrevivem ao app do professor fechar ou cair: começam com o que estava no disco e
 * cada mudança é gravada.
 */
class ExamRegistry(
    private val store: ExamSessionStore? = null,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val restored = store?.load()
    private val _runs = MutableStateFlow(restored?.runs.orEmpty())

    /** Todas as provas da sessão, em ordem de início (encerradas continuam, para entregas atrasadas). */
    val runs: StateFlow<List<ExamRun>> = _runs.asStateFlow()

    /** A prova iniciada por último: é o que a barra do professor mostra enquanto houver uma só. */
    private val _current = MutableStateFlow(restored?.runs?.lastOrNull())
    val current: StateFlow<ExamRun?> = _current.asStateFlow()

    /** Todas as provas da sessão em que o computador entrou, inclusive as encerradas (para a cópia atrasada), em ordem de início. */
    @Synchronized
    fun runsOf(computer: String): List<ExamRun> {
        val ids = assigned[computer] ?: return emptyList()
        return _runs.value.filter { it.id in ids }
    }

    /** Provas ainda abertas do computador, em ordem de início. */
    @Synchronized
    fun openRunsOf(computer: String): List<ExamRun> = runsOf(computer).filterNot { it.ended }

    /** Em quais provas cada computador entrou (ids). */
    private val assigned: MutableMap<String, MutableSet<String>> =
        restored?.assigned?.mapValuesTo(mutableMapOf()) { it.value.toMutableSet() } ?: mutableMapOf()

    private val _inExam = MutableStateFlow(inExamOf(_runs.value))

    /** Computador para os títulos das provas abertas em que ele está (sem entrada: em nenhuma). Para o diálogo "Aplicar". */
    val inExam: StateFlow<Map<String, List<String>>> = _inExam.asStateFlow()

    /**
     * Inicia a prova para [target] com [questions] e os bytes das [images] (id para bytes), copiados agora.
     * Os projetos passam por [AssignmentRules.sanitize]; questão cuja imagem não veio em [images] fica sem imagem.
     * Falso se a duração está fora de 5 a 360 minutos, se já há prova aberta com o mesmo título para o mesmo
     * alvo, ou se a lista de computadores fica vazia. A regra de composição só vale no cadastro.
     */
    @Synchronized
    fun start(
        title: String,
        questions: List<ExamQuestion>,
        images: Map<String, ByteArray>,
        durationMinutes: Int?,
        target: ExamTarget = ExamTarget.AllFree,
    ): Boolean {
        if (durationMinutes != null && durationMinutes !in MIN_MINUTES..MAX_MINUTES) return false
        expireIfDue() // prova com horário que acabou agora não conta como aberta
        val now = clock()
        val cleanTitle = AssignmentRules.sanitize(Assignment(title, emptyMap())).title
        val cleanQuestions = questions.map { question ->
            val project = AssignmentRules.sanitize(Assignment(cleanTitle, question.project)).files
            val imageId = question.imageId?.takeIf { it in images }
            when (question) {
                is ExamQuestion.Essay -> question.copy(project = project, imageId = imageId)
                is ExamQuestion.Practical -> question.copy(project = project, imageId = imageId)
            }
        }
        val copiedImages = cleanQuestions.mapNotNull { it.imageId }.distinct().associateWith { images.getValue(it).copyOf() }
        // Clique duplo em "Aplicar" para o mesmo alvo não abre uma segunda prova igual (ela ficaria vazia e,
        // depois do fim da primeira, mandaria a mesma prova de novo a quem já entregou).
        if (_runs.value.any { !it.ended && it.title == cleanTitle && it.target == target }) return false
        // Quem já está numa prova aberta com o mesmo título fica fora (clique duplo em "Aplicar" não duplica).
        val repeated = _inExam.value.filterValues { cleanTitle in it }.keys
        val finalTarget = if (target is ExamTarget.Computers) ExamTarget.Computers(target.names - repeated) else target
        if (finalTarget is ExamTarget.Computers && finalTarget.names.isEmpty()) return false
        val id = UUID.randomUUID().toString().take(8)
        store?.saveImages(id, copiedImages)
        publish(
            _runs.value + ExamRun(
                id = id,
                title = cleanTitle,
                questions = cleanQuestions,
                images = copiedImages,
                startedAtMillis = now,
                endsAtMillis = durationMinutes?.let { now + it * 60_000L },
                target = finalTarget,
            ),
        )
        return true
    }

    /** Prorroga a prova com horário [examId]. Falso sem prova com horário em andamento. */
    @Synchronized
    fun extend(examId: String, minutes: Int): Boolean {
        val run = _runs.value.firstOrNull { it.id == examId } ?: return false
        val end = run.endsAtMillis ?: return false
        if (run.ended || minutes !in 1..MAX_EXTENSION_MINUTES) return false
        publish(_runs.value.map { if (it.id == examId) it.copy(endsAtMillis = end + minutes * 60_000L) else it })
        return true
    }

    /** Prorroga a última prova com horário (uso da barra de uma prova só). */
    @Synchronized
    fun extend(minutes: Int): Boolean = current.value?.id?.let { extend(it, minutes) } ?: false

    /** Encerra a prova [examId] agora. Falso se ela não existe ou já tinha encerrado. */
    @Synchronized
    fun end(examId: String): Boolean {
        val run = _runs.value.firstOrNull { it.id == examId } ?: return false
        if (run.ended) return false
        val now = clock()
        publish(_runs.value.map { if (it.id == examId) it.copy(ended = true, endedAtMillis = now) else it })
        return true
    }

    /** Encerra a última prova (uso da barra de uma prova só). */
    @Synchronized
    fun end(): Boolean = current.value?.id?.let { end(it) } ?: false

    /** Encerra sozinhas as provas com horário que chegaram ao fim. Chamar periodicamente. */
    @Synchronized
    fun expireIfDue() {
        val now = clock()
        val changed = _runs.value.map { run ->
            val end = run.endsAtMillis
            // O fim é o horário marcado, mesmo que a conferência aconteça um pouco depois.
            if (!run.ended && end != null && now >= end) run.copy(ended = true, endedAtMillis = end) else run
        }
        if (changed != _runs.value) publish(changed)
    }

    /**
     * As provas em que este computador entra agora: as abertas do seu alvo (regras 3 e 6d) em que ele ainda não
     * está, em ordem de início. Pula a prova cujo título ele já tem numa prova aberta. Vazia se não há nenhuma nova.
     */
    @Synchronized
    fun claim(computer: String, semesterId: String?): List<ExamRun> {
        expireIfDue()
        val mine = assigned.getOrPut(computer) { mutableSetOf() }
        val titles = openRunsOf(computer).mapTo(mutableSetOf()) { it.title }
        val mineRuns = runsOf(computer)
        val claimed = _runs.value.filter { run ->
            !run.ended && run.id !in mine && matches(run.target, computer, semesterId) &&
                !mineRuns.any { it.title == run.title && it.wasOpenWhen(run) } && titles.add(run.title)
        }
        if (claimed.isEmpty()) return emptyList()
        claimed.forEach { mine += it.id }
        publishInExam()
        persist()
        return claimed
    }

    /**
     * Esta prova (do aluno) já estava aberta quando [other] começou. Mesma prova aplicada a alvos que se
     * cruzam (todos e um semestre): quem fez a primeira não recebe a segunda, nem depois que a primeira acaba.
     * Aplicada de novo depois do fim, ela volta normalmente.
     */
    private fun ExamRun.wasOpenWhen(other: ExamRun): Boolean =
        startedAtMillis <= other.startedAtMillis && (endedAtMillis ?: Long.MAX_VALUE) > other.startedAtMillis

    private fun matches(target: ExamTarget, computer: String, semesterId: String?): Boolean = when (target) {
        ExamTarget.AllFree -> true
        is ExamTarget.Semester -> target.semesterId == semesterId
        is ExamTarget.Computers -> computer in target.names
    }

    private fun publish(runs: List<ExamRun>) {
        // "Em prova" antes das provas: quem combina os dois nunca vê prova encerrada com aluno ainda nela.
        _inExam.value = inExamOf(runs)
        _runs.value = runs
        _current.value = runs.lastOrNull()
        persist()
    }

    /** Espera a última mudança chegar ao disco: chamar antes de o app fechar. */
    fun flush() {
        store?.awaitWrites()
    }

    private fun persist() {
        store?.save(_runs.value, assigned)
    }

    private fun publishInExam() {
        _inExam.value = inExamOf(_runs.value)
    }

    private fun inExamOf(runs: List<ExamRun>): Map<String, List<String>> {
        val open = runs.filterNot { it.ended }
        return assigned.mapValues { (_, ids) -> open.filter { it.id in ids }.map { it.title } }.filterValues { it.isNotEmpty() }
    }

    /**
     * Grava a entrega do computador. Depois do fim, a entrega sem a marca de atraso por rede só entra até
     * [END_GRACE_MILLIS] após o encerramento (é a entrega automática de quem recebeu o `ExamEnded`) e vale
     * como no prazo; passada a janela é recusada. A entrega marcada como atrasada por rede entra a qualquer hora.
     * Reenvio com o mesmo conteúdo devolve o comprovante anterior, sem gravar de novo.
     */
    @Synchronized
    fun recordSubmission(computer: String, submission: StudentMessage.ExamSubmission): SubmitResult {
        expireIfDue()
        val run = _runs.value.firstOrNull { it.id == submission.examId }
            ?: return SubmitResult.Refused("Nenhuma prova em andamento.")
        val isIn = assigned[computer]?.contains(run.id) == true || matches(run.target, computer, semesterId = null)
        if (!isIn) return SubmitResult.Refused("Entrega de outra prova.")

        val kept = AssignmentRules.sanitize(Assignment(run.title, submission.files)).files
        val dropped = submission.files.size - kept.size
        val code = ReceiptCode.of(kept)
        val existing = run.deliveries[computer]
        // Reenvio da mesma entrega (comprovante perdido) recebe o comprovante de novo, mesmo depois da tolerância.
        if (existing != null && existing.code == code) {
            return SubmitResult.Accepted(existing, receiptOf(run.id, existing), isDuplicate = true)
        }
        if (run.ended && !submission.lateByNetwork && !withinEndGrace(run)) return SubmitResult.Refused("A prova já terminou.")
        // Depois do fim, uma entrega atrasada nunca substitui a que chegou no prazo: o aluno recebe o comprovante dela.
        if (run.ended && existing != null && !existing.lateByNetwork && !withinEndGrace(run)) {
            return SubmitResult.Accepted(existing, receiptOf(run.id, existing), isDuplicate = true)
        }

        val now = clock()
        val delivery = Delivery(
            files = kept,
            code = code,
            submittedAtMillis = submission.submittedAtMillis,
            receivedAtMillis = now,
            // Só é atrasada se a prova já terminou: reenvio sem rede com a prova aberta chegou no prazo.
            lateByNetwork = submission.lateByNetwork && run.ended,
            droppedFiles = dropped,
        )
        publish(_runs.value.map { if (it.id == run.id) it.copy(deliveries = it.deliveries + (computer to delivery)) else it })
        return SubmitResult.Accepted(delivery, receiptOf(run.id, delivery), isDuplicate = false)
    }

    /** A prova encerrou há no máximo [END_GRACE_MILLIS]. */
    private fun withinEndGrace(run: ExamRun): Boolean {
        val endedAt = run.endedAtMillis ?: return false
        return clock() - endedAt <= END_GRACE_MILLIS
    }

    private fun receiptOf(examId: String, delivery: Delivery) = TeacherMessage.ExamReceipt(
        examId = examId,
        receivedAtMillis = delivery.receivedAtMillis,
        fileCount = delivery.fileCount,
        code = delivery.code,
        droppedFiles = delivery.droppedFiles,
        lateByNetwork = delivery.lateByNetwork,
    )

    companion object {
        const val MIN_MINUTES = 5
        const val MAX_MINUTES = 360
        const val MAX_EXTENSION_MINUTES = 60

        /**
         * Tolerância depois do fim da prova para a entrega sem a marca de atraso por rede.
         * O aluno só manda a entrega automática do fim depois de receber o `ExamEnded`, quando a prova já
         * está encerrada aqui; essa entrega chega dentro desta janela e vale como no prazo. Passada a janela,
         * só entra a entrega marcada como atrasada por rede.
         */
        const val END_GRACE_MILLIS = 60_000L
    }
}
