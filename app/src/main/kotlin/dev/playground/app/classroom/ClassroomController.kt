package dev.playground.app.classroom

import dev.playground.app.exam.ExamFolders
import dev.playground.app.presentation.PlaygroundUiState
import dev.playground.app.ui.components.PreviewCapture
import dev.playground.app.workspace.WorkspaceSnapshot
import dev.playground.classroom.discovery.TeacherDiscovery
import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.discovery.UdpTeacherDiscovery
import dev.playground.classroom.machine.MachineInfoProvider
import dev.playground.classroom.protocol.Assignment
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.protocol.SemesterOption
import dev.playground.classroom.student.ClassroomClient
import dev.playground.classroom.student.ClassroomEvent
import dev.playground.classroom.student.ConnectionState
import dev.playground.classroom.student.ExamView
import dev.playground.classroom.student.UpdateOffer
import dev.playground.designsystem.components.ExamBandUiState
import dev.playground.designsystem.components.ExamSwitcherUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Liga o playground à aula do professor (padrão Facade sobre [ClassroomClient]).
 *
 * Regra do professor: se algo da rede der errado, o playground abre e funciona
 * normalmente, com o modo prova ligado. Por isso nada aqui lança exceção e
 * [create] devolve null em vez de falhar.
 */
@OptIn(kotlinx.coroutines.FlowPreview::class)
class ClassroomController private constructor(
    private val client: ClassroomClient,
    playgroundState: StateFlow<PlaygroundUiState>,
    private val workspace: StateFlow<WorkspaceSnapshot>,
    private val scope: CoroutineScope,
    onUpdateOffer: (UpdateOffer) -> Unit,
    onAssignment: (Assignment) -> Unit,
    private val frameIntervalMillis: Long,
    /** Abre as pastas da prova no playground. Devolve as pastas, ou nulo se não deu. */
    private val onExamStarted: (ExamView) -> ExamFolders?,
    /** A prova acabou ou foi entregue ("Entregar agora"): as pastas dela ficam só para leitura (regra 14). */
    private val onExamEnded: (ExamFolders) -> Unit,
    /** Arquivos da entrega montados a partir das pastas da prova. */
    private val examDelivery: (ExamFolders) -> Map<String, String>,
    /** Pastas guardadas de uma prova (de antes de o app fechar), ou nulo se ela nunca abriu aqui. */
    private val savedExamFolders: (examId: String) -> ExamFolders?,
) {
    /** Pastas de cada prova no playground, para montar a entrega no fim. */
    private val foldersByExam = ConcurrentHashMap<String, ExamFolders>()

    /** Mesmas pastas, como fluxo: o painel acompanha as da prova escolhida. */
    private val openedFolders = MutableStateFlow<Map<String, ExamFolders>>(emptyMap())

    /** Provas cujas pastas já foram travadas no fim (cada uma uma vez só). */
    private val lockedExams = ConcurrentHashMap.newKeySet<String>()

    /** Qual das provas o aluno está vendo (várias ao mesmo tempo, v3.0.0). */
    private val selection = MutableStateFlow(ExamSelection())

    /** A prova escolhida como o aluno a recebeu (questões e imagens); nula sem prova. */
    val examView: StateFlow<ExamView?> = combine(client.exams, selection) { views, chosen ->
        views.firstOrNull { it.examId == chosen.selectedId } ?: views.firstOrNull()
    }.stateIn(scope, SharingStarted.Eagerly, null)

    /** Pastas da prova escolhida no workspace (para o painel "Prova"); nulas sem prova ou antes de abrirem. */
    val examFolders: StateFlow<ExamFolders?> = combine(examView, openedFolders) { view, folders ->
        view?.let { folders[it.examId] }
    }.stateIn(scope, SharingStarted.Eagerly, null)

    /** Todas as provas que o aluno recebeu, na ordem em que chegaram. */
    val exams: StateFlow<List<ExamView>> get() = client.exams

    /** Título do painel Prova: "Prova", ou "Prova · LDDM" com duas provas ou mais. */
    val examPanelTitle: StateFlow<String> = combine(client.exams, examView) { views, view ->
        if (views.size >= 2 && view != null) "Prova · ${view.title}" else "Prova"
    }.stateIn(scope, SharingStarted.Eagerly, "Prova")

    private var frameJob: kotlinx.coroutines.Job? = null

    /** Conectado e com "Professor acompanhando" ligado. */
    val isLiveSharing: StateFlow<Boolean> get() = client.isLiveSharing
    private val announcement = MutableStateFlow<String?>(null)
    private val semesterChosen = MutableStateFlow(false)
    private val assignmentLimiter = RateLimiter(MAX_ASSIGNMENTS_PER_MINUTE, windowMillis = 60_000)

    private val connection = combine(client.state, client.versionRejected, ::Pair)

    val state: StateFlow<ClassroomUiState> = combine(connection, client.handRaised, announcement, client.semesters, semesterChosen) {
            (state, versionRejected), handRaised, announcement, semesters, chosen,
        ->
        toUiState(state, handRaised, announcement, semesters.takeUnless { chosen }.orEmpty())
            .copy(needsUpdate = versionRejected && state !is ConnectionState.Connected)
    }
        .stateIn(scope, SharingStarted.Eagerly, ClassroomUiState())

    /** Faixa da prova escolhida (tempo, comprovante). Nula sem prova. Atualiza a cada segundo. */
    val exam: StateFlow<ExamBandUiState?> = combine(examView, ticker()) { view, now ->
        // O tempo sai do rastreador (relógio do professor). O "now" só faz a faixa se redesenhar.
        ExamBandMapper.map(
            view,
            remainingMillis = view?.let { client.remainingMillisOrNull(it.examId) },
            elapsedMillis = view?.let { client.elapsedMillisOrNull(it.examId) },
        ).also { now.hashCode() }
    }.stateIn(scope, SharingStarted.Eagerly, null)

    /** Abas das provas abertas (tempo de cada uma); nulas com menos de duas provas. Atualiza a cada segundo. */
    val examTabs: StateFlow<ExamSwitcherUiState?> = combine(client.exams, selection, ticker()) { views, chosen, now ->
        ExamBandMapper.tabs(views, chosen, client::remainingMillisOrNull).also { now.hashCode() }
    }.stateIn(scope, SharingStarted.Eagerly, null)

    /** O aluno abriu a prova [examId] no seletor. */
    fun selectExam(examId: String) = selection.update { it.select(examId, client.exams.value.map(ExamView::examId)) }

    /** "Entregar agora" da prova escolhida: manda a cópia atual antes do fim. */
    fun submitNow() {
        examView.value?.let { submitNow(it.examId) }
    }

    /** "Entregar agora" da prova [examId] (a escolhida quando o aluno abriu a confirmação). */
    fun submitNow(examId: String) = client.submitNow(examId)

    private fun ticker(): Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000)
        }
    }

    init {
        scope.launch {
            runCatching {
                playgroundState.map(StudentStatusMapper::from).distinctUntilChanged().collect(client::updateStatus)
            }
        }
        scope.launch {
            runCatching {
                combine(workspace, playgroundState, LiveCodeMapper::from)
                    .distinctUntilChanged()
                    .flowOn(Dispatchers.Default)
                    .debounce(LIVE_CODE_DEBOUNCE_MILLIS)
                    .collect(client::publishCode)
            }
        }
        scope.launch { runCatching { client.updateOffers.collect { runCatching { onUpdateOffer(it) } } } }
        scope.launch {
            runCatching {
                client.events.collect { event ->
                    runCatching {
                        when (event) {
                            is ClassroomEvent.AssignmentReceived ->
                                if (assignmentLimiter.tryAcquire()) onAssignment(event.assignment)
                            is ClassroomEvent.AnnouncementReceived -> announcement.value = event.text
                        }
                    }
                }
            }
        }
        scope.launch {
            runCatching {
                client.exams.collect { views ->
                    selection.update { it.reconcile(views.map(ExamView::examId)) }
                    // Cada prova nova abre as pastas dela; cada prova que acaba trava as dela, uma vez.
                    views.forEach { view ->
                        runCatching {
                            if (!foldersByExam.containsKey(view.examId)) {
                                onExamStarted(view)?.let { folders ->
                                    foldersByExam[view.examId] = folders
                                    openedFolders.update { it + (view.examId to folders) }
                                }
                            }
                            val endedFolders = foldersByExam[view.examId]?.takeIf { view.ended || view.receipt != null }
                            // Só marca como travada quando as pastas existem (senão nunca travaria depois).
                            if (endedFolders != null && lockedExams.add(view.examId)) onExamEnded(endedFolders)
                        }
                    }
                }
            }
        }
        client.start()
    }

    /** Entrega da prova, montada no fim. Vazia se a prova não tem pastas aqui ou se a montagem falhar. */
    private fun answersOf(examId: String): Map<String, String> {
        val folders = foldersByExam[examId] ?: return emptyMap()
        return runCatching { examDelivery(folders) }.getOrDefault(emptyMap())
    }

    /**
     * Prova que terminou com o app fechado: as pastas guardadas dela ficam só para leitura e viram a entrega.
     * Vazia se a prova nunca abriu aqui ou se algo falhar.
     */
    private fun endedAnswersOf(examId: String): Map<String, String> = runCatching {
        val folders = foldersByExam[examId] ?: savedExamFolders(examId) ?: return emptyMap()
        onExamEnded(folders)
        examDelivery(folders)
    }.getOrDefault(emptyMap())

    /**
     * A cada poucos segundos, com o professor acompanhando, tira a foto do preview e
     * manda. Preview parado não é codificado de novo (economiza CPU do aluno). Qualquer falha
     * só faz a foto não ir.
     */
    fun attachPreviewCapture(capture: PreviewCapture) {
        frameJob?.cancel()
        frameJob = scope.launch {
            val encoder = ChangedFrameEncoder()
            while (isActive) {
                delay(frameIntervalMillis)
                if (!client.isLiveSharing.value) continue
                runCatching {
                    val image = capture.capture()
                    val frame = withContext(Dispatchers.Default) { encoder.encode(image) }
                    frame?.let { client.publishFrame(it.png, it.width, it.height) }
                }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
            }
        }
    }

    /** Endereço digitado pelo aluno. Devolve a mensagem de erro, ou null se aceitou. */
    fun connectTo(address: String): String? {
        val endpoint = TeacherEndpoint.parse(address) ?: return "Endereço inválido. Exemplo: 192.168.0.10"
        connectTo(endpoint)
        return null
    }

    fun connectTo(teacher: TeacherEndpoint) {
        runCatching { client.connectTo(teacher) }
    }

    fun toggleHand() {
        runCatching { client.setHandRaised(!client.handRaised.value) }
    }

    fun dismissAnnouncement() {
        announcement.value = null
    }

    /** O aluno escolhe o semestre uma vez na entrada; "Agora não" também conta como escolha. */
    fun chooseSemester(semesterId: String?) {
        semesterChosen.value = true
        client.chooseSemester(semesterId)
    }

    private fun toUiState(
        state: ConnectionState,
        handRaised: Boolean,
        announcement: String?,
        semesterChoices: List<SemesterOption>,
    ) = ClassroomUiState(
        semesterChoices = semesterChoices.takeIf { state is ConnectionState.Connected }.orEmpty(),
        showMonitoringNotice = (state as? ConnectionState.Connected)?.settings?.showMonitoringNotice == true,
        teachersToChoose = (state as? ConnectionState.ChoosingTeacher)?.teachers.orEmpty(),
        isConnected = state is ConnectionState.Connected,
        isHandRaised = handRaised,
        announcement = announcement,
    )

    companion object {
        /** Mais que isso por minuto é defeito ou abuso: o resto é ignorado. */
        private const val MAX_ASSIGNMENTS_PER_MINUTE = 10

        /** O código vai alguns segundos depois da última mudança, não a cada tecla. */
        private const val LIVE_CODE_DEBOUNCE_MILLIS = 2_000L

        private const val FRAME_INTERVAL_MILLIS = 3_000L

        fun create(
            playgroundState: StateFlow<PlaygroundUiState>,
            scope: CoroutineScope,
            discovery: TeacherDiscovery = UdpTeacherDiscovery(),
            machine: () -> MachineInfo = MachineInfoProvider::current,
            /** Arquivos do playground: o código do projeto aberto vai para o professor. */
            workspace: StateFlow<WorkspaceSnapshot> = MutableStateFlow(WorkspaceSnapshot()),
            /** Professor tem versão nova do playground para distribuir. */
            onUpdateOffer: (UpdateOffer) -> Unit = {},
            /** Enunciado do professor (já sanitizado). */
            onAssignment: (Assignment) -> Unit = {},
            /** De quanto em quanto tempo a foto do preview é tirada. */
            frameIntervalMillis: Long = FRAME_INTERVAL_MILLIS,
            /** Prova começou: abre as pastas da prova. */
            onExamStarted: (ExamView) -> ExamFolders? = { null },
            /** Onde guardar entregas sem comprovante. Nulo: não guarda em disco. */
            pendingDir: java.nio.file.Path? = null,
            /** Prova terminou: trava as pastas da prova. */
            onExamEnded: (ExamFolders) -> Unit = {},
            /** Monta a entrega a partir das pastas da prova (`questao-N.md` e `questao-N/<arquivo>`). */
            examDelivery: (ExamFolders) -> Map<String, String> = { emptyMap() },
            /** Pastas guardadas de uma prova: o app que reabre depois do fim ainda entrega (atrasada por rede). */
            savedExamFolders: (examId: String) -> ExamFolders? = { null },
        ): ClassroomController? = runCatching {
            lateinit var controller: ClassroomController
            val client = ClassroomClient(
                discovery = discovery,
                parentScope = scope,
                machine = machine,
                examAnswers = { id -> controller.answersOf(id) },
                pendingDir = pendingDir,
                endedExamAnswers = { id -> controller.endedAnswersOf(id) },
            )
            controller = ClassroomController(
                client, playgroundState, workspace, scope, onUpdateOffer, onAssignment,
                frameIntervalMillis, onExamStarted, onExamEnded, examDelivery, savedExamFolders,
            )
            controller
        }.getOrNull()
    }
}
