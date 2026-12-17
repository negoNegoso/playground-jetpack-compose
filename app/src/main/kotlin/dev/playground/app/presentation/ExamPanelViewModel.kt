package dev.playground.app.presentation

import dev.playground.app.exam.ExamFolders
import dev.playground.app.exam.ExamWorkspace
import dev.playground.app.workspace.WorkspacePaths
import dev.playground.app.workspace.WorkspaceSnapshot
import dev.playground.classroom.protocol.ExamQuestionInfo
import dev.playground.classroom.protocol.ExamQuestionRules
import dev.playground.classroom.student.ExamView
import dev.playground.classroom.student.QuestionImage
import dev.playground.designsystem.components.QuestionTabUiState
import dev.playground.designsystem.components.StatementImageUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Painel "Prova" do aluno: abas das questões, enunciado e imagem, caixa da dissertativa e botão do
 * projeto da prática. A resposta é gravada em `questao-N.md` [saveDelayMillis] depois da última mudança.
 *
 * Nunca lança: o que vem do professor ([exam]) pode estar incompleto, e uma gravação recusada vira só
 * um aviso na caixa.
 */
class ExamPanelViewModel(
    /** A prova mostrada no painel (com várias provas ao mesmo tempo, a escolhida pelo aluno). */
    private val exam: StateFlow<ExamView?>,
    /** Pastas da prova mostrada no workspace; nulas até a prova abrir (ou se não abriu). */
    private val folders: StateFlow<ExamFolders?>,
    private val examWorkspace: ExamWorkspace,
    /** Arquivos do workspace: a aba da prática vira "respondida" quando o código muda. */
    workspace: StateFlow<WorkspaceSnapshot>,
    private val scope: CoroutineScope,
    /** Abre um arquivo no editor (o projeto da prática). */
    private val onOpenFile: (String) -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
    private val saveDelayMillis: Long = DEFAULT_SAVE_DELAY_MILLIS,
    /** Prazo máximo de uma resposta só na memória, mesmo com o aluno digitando sem pausa. */
    private val maxSaveDelayMillis: Long = DEFAULT_MAX_SAVE_DELAY_MILLIS,
    /** Recebe o erro quando o painel não consegue ser montado (padrão: registra no log do app). */
    private val onError: (Throwable) -> Unit = ::logPanelError,
    /**
     * Todas as provas do aluno. Com outra ainda aberta, a prova entregue segue no painel só para leitura, para
     * o painel não sumir e voltar a cada troca de aba (o layout dos painéis do aluno recomeçaria). Trocar de
     * aba só muda [exam]; esta lista já está em dia, então o painel nunca vê um estado misturado.
     */
    private val allExams: StateFlow<List<ExamView>> = MutableStateFlow(emptyList()),
    /**
     * Onde rodam as gravações das respostas. No app, um escopo que não depende da tela
     * ([dev.playground.app.crash.saveScope]): um erro na tela não pode descartar o que o aluno digitou.
     */
    private val saveScope: CoroutineScope = scope,
) {
    /**
     * O que é só do painel numa prova: questão aberta, texto digitado e resultado das gravações. Cada prova
     * tem a sua; trocar de prova e voltar mantém tudo (v3.0.0: várias provas ao mesmo tempo).
     */
    private data class Session(
        val selected: Int = 0,
        /** Texto da caixa por número da questão (começa em 1); sem entrada, vale o que está no disco. */
        val drafts: Map<Int, String> = emptyMap(),
        /** Quando cada resposta foi gravada por último (relógio de [clock]). */
        val savedAt: Map<Int, Long> = emptyMap(),
        val errors: Map<Int, String> = emptyMap(),
        /** Questão (índice) com a imagem ampliada aberta. */
        val viewer: Int? = null,
    )

    /** Sessão de cada prova, pelo id. */
    private val sessions = MutableStateFlow<Map<String, Session>>(emptyMap())

    /** Uma gravação esperando a pausa: as pastas são as da prova em que o aluno digitou, mesmo se ele trocar de prova. */
    private data class PendingSave(val folders: ExamFolders, val number: Int, val job: Job)

    /**
     * Gravações esperando a pausa, por prova e número da questão. Mapa concorrente: o fim da prova pode chegar
     * de outra thread.
     */
    private val pendingSaves = ConcurrentHashMap<Pair<String, Int>, PendingSave>()

    /**
     * Gravação pelo prazo máximo ([maxSaveDelayMillis]) de cada resposta com texto ainda só na memória. Não é
     * adiada a cada tecla: quem digita sem pausa também tem a resposta gravada.
     */
    private val deadlines = ConcurrentHashMap<Pair<String, Int>, Job>()

    /** Último erro registrado ao montar o painel, para não repetir o mesmo no log a cada tique. */
    @Volatile private var lastError: String? = null

    /** Relógio do "Salvo há…": tiquetaqueia só com a prova em andamento. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val ticks: Flow<Long> = exam.map { it != null && !it.ended }.distinctUntilChanged().flatMapLatest(::clockFor)

    /** A prova mostrada e se ela fica no painel mesmo entregue (há outra prova aberta). */
    private val shownExam: Flow<Pair<ExamView?, Boolean>> = combine(exam, allExams) { view, all ->
        view to all.any { it.examId != view?.examId && !it.isDelivered() }
    }

    /** Estado do painel; nulo sem prova ou depois da entrega (com outra prova aberta, fica só para leitura). */
    val state: StateFlow<ExamPanelUiState?> =
        combine(shownExam, folders, workspace, sessions, ticks) { (view, keepDelivered), examFolders, _, all, now ->
            val own = view?.let { all[it.examId] } ?: Session()
            runCatching { toUiState(view, examFolders?.takeIf { it.examId == view?.examId }, own, now, keepDelivered) }
                .onSuccess { lastError = null }
                .getOrElse { error ->
                    // O painel não some calado: registra (uma vez, não a cada tique) e mostra um aviso curto.
                    if (error.toString() != lastError) onError(error)
                    lastError = error.toString()
                    view?.takeUnless { it.ended && it.receipt != null && !keepDelivered }?.let { ExamPanelUiState.failed(it.examId, PANEL_FAILED) }
                }
        }.stateIn(scope, SharingStarted.Eagerly, null)

    /** Prova e pastas atuais, só se as pastas são desta prova. */
    private fun current(): Pair<ExamView, ExamFolders?>? {
        val view = exam.value ?: return null
        return view to folders.value?.takeIf { it.examId == view.examId }
    }

    /**
     * Se a prova [examId] ainda aceita resposta. Encerrada, o fim da prova já gravou os rascunhos antes de travar
     * as pastas: uma gravação atrasada só mostraria "não foi salva".
     */
    private fun isOpen(examId: String): Boolean {
        val view = exam.value?.takeIf { it.examId == examId } ?: allExams.value.firstOrNull { it.examId == examId }
        return view?.isClosed() != true
    }

    /** Sessão da prova [examId] (vazia se ainda não há). */
    private fun sessionOf(examId: String): Session = sessions.value[examId] ?: Session()

    /** Muda a sessão da prova [examId]. */
    private fun updateSession(examId: String, change: (Session) -> Session) =
        sessions.update { all -> all + (examId to change(all[examId] ?: Session())) }

    /** Abre a aba da questão [index] da prova mostrada. */
    fun select(index: Int) {
        val view = exam.value ?: return
        updateSession(view.examId) { it.copy(selected = index) }
    }

    /** O aluno digitou na caixa da dissertativa aberta: mostra já e grava depois de uma pausa. */
    fun typeAnswer(text: String) {
        val (view, folders) = current() ?: return
        folders ?: return
        if (view.isClosed()) return
        val number = sessionOf(view.examId).selected + 1
        if (view.questions.getOrNull(number - 1)?.kind != ExamQuestionInfo.ESSAY) return
        val answer = text.take(ExamQuestionRules.MAX_ESSAY_ANSWER_CHARS)
        updateSession(view.examId) { it.copy(drafts = it.drafts + (number to answer)) }
        val key = view.examId to number
        lateinit var entry: PendingSave
        val job = saveScope.launch(start = CoroutineStart.LAZY) {
            delay(saveDelayMillis)
            // Prova encerrada: a entrada fica para o flush do fim da prova, que grava antes de travar as pastas.
            if (!isOpen(view.examId)) return@launch
            save(folders, number, answer)
            // Só depois de gravar sai da fila (e só a própria entrada: uma mais nova continua para o flush). Assim
            // a gravação de emergência, que roda em outra thread, nunca encontra a fila vazia com o texto no ar.
            pendingSaves.remove(key, entry)
            deadlines.remove(key)?.cancel()
        }
        entry = PendingSave(folders, number, job)
        // Troca numa operação só: a gravação de emergência (outra thread) nunca vê a resposta fora da fila.
        pendingSaves.put(key, entry)?.job?.cancel()
        job.start()
        deadlines.computeIfAbsent(key) {
            saveScope.launch {
                delay(maxSaveDelayMillis)
                deadlines.remove(key)
                // O texto mais novo da caixa; a pausa ainda grava o que vier depois.
                if (isOpen(view.examId)) sessionOf(view.examId).drafts[number]?.let { save(folders, number, it) }
            }
        }
    }

    /**
     * Grava agora as respostas que ainda esperavam a pausa (fim da prova, app fechando ou caindo). Chamar na
     * thread do painel (a Main), a mesma das gravações; ao encerrar o app, a thread de saída também chama (a
     * Main pode estar parada). A entrega não depende disto (veja [delivery]).
     */
    fun flushPendingAnswers() {
        deadlines.keys.toList().forEach { deadlines.remove(it)?.cancel() }
        pendingSaves.keys.toList().forEach { key ->
            val pending = pendingSaves.remove(key) ?: return@forEach // já gravou sozinha
            pending.job.cancel()
            sessionOf(pending.folders.examId).drafts[pending.number]?.let { save(pending.folders, pending.number, it) }
        }
    }

    /**
     * Entrega da prova de [folders]: os arquivos das pastas, com o texto mais novo de cada dissertativa,
     * mesmo o digitado há menos de [saveDelayMillis] e ainda não gravado. Pode ser chamada de qualquer
     * thread (a entrega sai na thread de rede): só lê estados imutáveis.
     */
    fun delivery(folders: ExamFolders): Map<String, String> {
        val drafts = sessionOf(folders.examId).drafts
        return examWorkspace.delivery(folders, drafts)
    }

    /** Abre no editor o projeto da prática [index]. */
    fun openProject(index: Int) {
        val folders = current()?.second ?: return
        examWorkspace.entryFile(folders, index + 1)?.let(onOpenFile)
    }

    /** Amplia a imagem da questão [index], se ela chegou. */
    fun openImage(index: Int) {
        val view = current()?.first ?: return
        if (imageOf(view, index) is StatementImageUiState.Ready) updateSession(view.examId) { it.copy(viewer = index) }
    }

    /** Fecha a imagem ampliada. */
    fun closeImage() {
        val view = exam.value ?: return
        updateSession(view.examId) { it.copy(viewer = null) }
    }

    private fun save(folders: ExamFolders, number: Int, answer: String) {
        val error = runCatching { examWorkspace.writeAnswer(folders, number, answer) }.getOrElse { it.message ?: "erro desconhecido" }
        updateSession(folders.examId) {
            if (error == null) it.copy(savedAt = it.savedAt + (number to clock()), errors = it.errors - number)
            else it.copy(errors = it.errors + (number to error))
        }
    }

    private fun toUiState(view: ExamView?, folders: ExamFolders?, session: Session, now: Long, keepDelivered: Boolean): ExamPanelUiState? {
        // Entregue: o painel some (com outra prova aberta, fica só para leitura). Encerrada sem comprovante:
        // fica só para leitura até a entrega chegar.
        if (view == null || view.questions.isEmpty() || (view.ended && view.receipt != null && !keepDelivered)) return null
        val selected = session.selected.coerceIn(view.questions.indices)
        val question = view.questions[selected]
        val number = selected + 1
        return ExamPanelUiState(
            examId = view.examId,
            tabs = view.questions.mapIndexed { index, it -> tabOf(it, index + 1, folders, session) },
            selected = selected,
            statement = question.statement,
            image = imageOf(view, selected),
            essay = if (question.kind == ExamQuestionInfo.ESSAY) essayOf(view, folders, number, session, now) else null,
            project = if (question.kind == ExamQuestionInfo.PRACTICAL) folders?.let { projectOf(it, number) } else null,
            imageViewer = session.viewer?.let { index ->
                (imageOf(view, index) as? StatementImageUiState.Ready)?.let { ImageViewerUiState("Questão ${index + 1} · imagem", it.bytes) }
            },
        )
    }

    private fun tabOf(question: ExamQuestionInfo, number: Int, folders: ExamFolders?, session: Session): QuestionTabUiState {
        val answered = when (question.kind) {
            ExamQuestionInfo.ESSAY -> answerOf(folders, number, session).isNotBlank()
            else -> folders != null && examWorkspace.practicalChanged(folders, number, question)
        }
        val kind = if (question.kind == ExamQuestionInfo.ESSAY) "Dissertativa" else "Prática"
        return QuestionTabUiState("Questão $number", kind, answered)
    }

    private fun essayOf(view: ExamView, folders: ExamFolders?, number: Int, session: Session, now: Long): EssayUiState {
        val text = answerOf(folders, number, session)
        val file = "questao-$number.md"
        val savedText = session.savedAt[number]?.let { "Salvo há ${ago(now - it)} em $file" }
            ?: file.takeIf { number !in session.drafts && text.isNotEmpty() }?.let { "Salvo em $it" }
        return EssayUiState(
            text = text,
            savedText = savedText,
            counterText = "${grouped(text.length)} de ${grouped(ExamQuestionRules.MAX_ESSAY_ANSWER_CHARS)} caracteres",
            enabled = folders != null && !view.isClosed(),
            saveError = session.errors[number]?.let { "A resposta não foi salva ($it). Avise o professor." },
        )
    }

    private fun projectOf(folders: ExamFolders, number: Int): ProjectUiState? {
        val folder = folders.projects[number] ?: return null
        val entry = examWorkspace.entryFile(folders, number)
        val label = entry?.let { "Abrir ${WorkspacePaths.nameOf(it)}" } ?: "Abrir projeto da questão"
        return ProjectUiState(folder, entry, label)
    }

    private fun answerOf(folders: ExamFolders?, number: Int, session: Session): String =
        session.drafts[number] ?: folders?.let { examWorkspace.readAnswer(it, number) }.orEmpty()

    private fun imageOf(view: ExamView, index: Int): StatementImageUiState {
        val ref = view.questions.getOrNull(index)?.image ?: return StatementImageUiState.None
        return when (val image = view.images[ref.id]) {
            is QuestionImage.Ready -> StatementImageUiState.Ready(image.bytes)
            QuestionImage.Failed -> StatementImageUiState.Failed
            QuestionImage.Loading, null -> StatementImageUiState.Loading
        }
    }

    /** Relógio do "Salvo há…": um tique por segundo só com a prova em andamento; fora dela, parado. */
    private fun clockFor(running: Boolean): Flow<Long> =
        if (!running) {
            flowOf(clock())
        } else {
            flow {
                while (true) {
                    emit(clock())
                    delay(TICK_MILLIS)
                }
            }
        }

    companion object {
        /** Espera depois da última tecla antes de gravar a resposta. */
        const val DEFAULT_SAVE_DELAY_MILLIS = 500L

        /** Prazo máximo de uma resposta só na memória enquanto o aluno digita sem pausa. */
        const val DEFAULT_MAX_SAVE_DELAY_MILLIS = 2_000L

        private const val TICK_MILLIS = 1_000L

        /** Aviso no lugar das questões quando o painel não pôde ser montado. */
        const val PANEL_FAILED = "Não deu para mostrar a prova. Avise o professor."

        private val log: System.Logger = System.getLogger(ExamPanelViewModel::class.java.name)

        private fun logPanelError(error: Throwable) = log.log(System.Logger.Level.WARNING, "Painel da prova não montou", error)

        /** "1 s", "42 s", "3 min": nunca "0 s", que parece que não salvou. */
        internal fun ago(millis: Long): String {
            val seconds = (millis / 1_000).coerceAtLeast(1)
            return if (seconds < 60) "$seconds s" else "${seconds / 60} min"
        }

        /** 20000 → "20 000", como no canvas. */
        internal fun grouped(value: Int): String = value.toString().reversed().chunked(3).joinToString(" ").reversed()
    }
}

/** Prova entregue: a mesma regra que tira o painel (assim o painel não some e volta entre duas abas). */
private fun ExamView.isDelivered(): Boolean = ended && receipt != null

/** Prova que não aceita mais resposta: acabou ou já foi entregue ("Entregar agora" vale como entrega final). */
private fun ExamView.isClosed(): Boolean = ended || receipt != null
