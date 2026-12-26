package dev.playground.teacher.presentation

import dev.playground.classroom.protocol.ClassroomSettings
import dev.playground.classroom.protocol.ExamImageRules
import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.protocol.ImageCheck
import dev.playground.classroom.teacher.ClassroomServer
import dev.playground.classroom.teacher.ExamImageStore
import dev.playground.classroom.teacher.ExamRun
import dev.playground.classroom.teacher.ExamTarget
import dev.playground.classroom.teacher.ExamTemplateStore
import dev.playground.classroom.teacher.LiveWork
import dev.playground.classroom.teacher.MessageTooLargeException
import dev.playground.classroom.teacher.Semester
import dev.playground.classroom.teacher.SemesterStore
import dev.playground.classroom.teacher.StudentPresence
import dev.playground.designsystem.components.ExamBarUiState
import dev.playground.teacher.assignment.AssignmentLoader
import dev.playground.teacher.presentation.ExamBarMapper
import dev.playground.teacher.presentation.ExamTemplateRow
import dev.playground.teacher.presentation.ExamTemplateRowMapper
import dev.playground.teacher.update.LibraryState
import dev.playground.teacher.update.StudentUpdatesController
import dev.playground.updater.UpdateManager
import dev.playground.updater.UpdateNotice
import dev.playground.updater.UpdateState
import dev.playground.updater.source.UpdateSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.file.Path

/** Liga o servidor da aula à tela do professor. */
class TeacherViewModel(
    private val server: ClassroomServer,
    private val scope: CoroutineScope,
    private val addresses: () -> List<String>,
    private val studentUpdates: StudentUpdatesController,
    private val selfUpdate: UpdateManager,
    private val mapper: StudentCardMapper = StudentCardMapper(),
    /** Onde ler o enunciado do disco: fora da thread da tela. */
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    /** Onde montar os cards (decodifica as fotos dos alunos): fora da thread da tela. */
    computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    /** Provas cadastradas (etapa 4b). Nulo: sem cadastro (testes e instalações antigas). */
    private val templates: ExamTemplateStore? = null,
    /** Imagens dos enunciados das provas cadastradas. Nulo: sem cadastro. */
    private val images: ExamImageStore? = null,
    /** Semestres cadastrados (etapa 4b). Nulo: sem cadastro. */
    private val semesters: SemesterStore? = null,
) {
    private val selectedStudent = MutableStateFlow<String?>(null)
    private val examFilter = MutableStateFlow<String?>(null)

    /** Prova escolhida no filtro da grade; nulo: todos os alunos. */
    val examFilterState: StateFlow<String?> = examFilter.asStateFlow()
    private val imageCache = PreviewImageCache()
    private val serverState = MutableStateFlow<ServerUiState>(ServerUiState.Starting)
    private val notice = MutableStateFlow<String?>(null)
    private val savingExam = MutableStateFlow(false)
    private val templateRows = MutableStateFlow<List<ExamTemplateRow>>(emptyList())
    private val semesterList = MutableStateFlow<List<Semester>>(emptyList())

    /** Semestres cadastrados, para a tela "Semestres". */
    val semestersState: StateFlow<List<Semester>> = semesterList.asStateFlow()

    /** Provas cadastradas, na ordem do cadastro, para a tela "Provas cadastradas". */
    val examTemplates: StateFlow<List<ExamTemplateRow>> = templateRows.asStateFlow()
    private var noticeJob: Job? = null
    private var sendJob: Job? = null

    /** Atualizações (dos alunos e do próprio app) juntas, para o combine abaixo continuar tipado. */
    private data class Updates(val library: LibraryState, val self: UpdateState)

    /** Alunos, código ao vivo e aluno aberto juntos (mesmo motivo). */
    private data class ExamSnapshot(val students: List<StudentPresence>, val runs: List<ExamRun>, val inExam: Map<String, List<String>>)

    private data class Classroom(
        val exams: ExamSnapshot,
        val live: Map<String, LiveWork>,
        val selected: String?,
        val examFilter: String?,
        val semesters: List<Semester>,
    )

    val state: StateFlow<TeacherUiState> =
        combine(
            serverState,
            combine(
                // Recalcula também quando uma prova começa, termina ou recebe alguém (quem está em prova, filtro por prova).
                combine(server.students, server.exam.runs, server.exam.inExam, ::ExamSnapshot),
                server.liveWork.work,
                selectedStudent,
                examFilter,
                semesterList,
                ::Classroom,
            ),
            server.settings,
            combine(studentUpdates.state, selfUpdate.state, ::Updates),
            notice,
        ) { serverUi, classroom, settings, updates, noticeText ->
            val latest = (updates.library as? LibraryState.Ready)?.version
            imageCache.retainOnly(classroom.exams.students.mapTo(mutableSetOf()) { it.id })
            val names = classroom.semesters.associate { it.id to it.name }
            val filterRun = classroom.examFilter?.let { id -> classroom.exams.runs.firstOrNull { it.id == id } }
            val visible = classroom.exams.students.filter { presence ->
                filterRun == null ||
                    ExamAudience.reaches(filterRun.target, presence) ||
                    server.exam.runsOf(presence.id).any { it.id == filterRun.id }
            }
            val cards = visible.map { presence ->
                val live = classroom.live[presence.id]
                mapper.map(
                    presence,
                    latest,
                    live,
                    live?.frame?.let { imageCache.bitmapOf(presence.id, it) },
                    semesterName = presence.semesterId?.let(names::get),
                )
            }
            TeacherUiState(
                server = serverUi,
                students = cards,
                detail = classroom.selected?.let { id ->
                    cards.firstOrNull { it.id == id }?.let { StudentDetailMapper.map(it, classroom.live[id]) }
                },
                showMonitoringNotice = settings.showMonitoringNotice,
                studentUpdate = updates.library,
                selfUpdate = UpdateNotice.from(updates.self),
                notice = noticeText,
                examComputers = ExamComputerMapper.map(
                    students = classroom.exams.students,
                    inExam = classroom.exams.inExam,
                    semesterNames = names,
                ),
            )
        }.flowOn(computeDispatcher).stateIn(scope, SharingStarted.Eagerly, TeacherUiState())

    /** Abre a tela do aluno (código, problemas e preview). */
    fun openStudent(studentId: String) {
        selectedStudent.value = studentId
    }

    fun closeStudent() {
        selectedStudent.value = null
    }

    fun start() {
        studentUpdates.start()
        selfUpdate.checkPeriodically(UpdateSource.internet())
        serverState.value = runCatching { server.start() }.fold(
            onSuccess = { ServerUiState.Running(addresses()) },
            onFailure = {
                ServerUiState.Failed(
                    "Não foi possível abrir a porta da aula (${it.message}). " +
                        "Feche outra janela do Playground Professor e abra de novo.",
                )
            },
        )
    }

    fun refreshAddresses() {
        if (serverState.value is ServerUiState.Running) serverState.value = ServerUiState.Running(addresses())
    }

    fun setShowMonitoringNotice(show: Boolean) = server.updateSettings(ClassroomSettings(showMonitoringNotice = show))

    fun dismiss(studentId: String) = server.dismiss(studentId)

    /** Uma faixa por prova: as em andamento primeiro, depois as encerradas; a mais nova no topo. */
    val exams: StateFlow<List<ExamBarUiState>> = combine(server.exam.runs, ticker(), server.students) { runs, now, students ->
        val connected = students.count { it.isOnline }
        runs.asReversed().mapNotNull { ExamBarMapper.map(it, now, connectedCount = connected) }.sortedBy { it.isEnded }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    // Problema ao gravar uma entrega aparece como aviso, para o professor ver.
    init {
        scope.launch { server.deliveryFailure.filterNotNull().collect { showNotice(it) } }
        reloadExamTemplates()
        reloadSemesters()
    }

    /** Cria (id nulo) ou renomeia um semestre. Erros de nome vão para o aviso da tela. */
    fun saveSemester(id: String?, name: String) {
        val store = semesters ?: return showNotice("Semestres indisponíveis.")
        scope.launch {
            val result = withContext(ioDispatcher) {
                if (id == null) store.add(name).map { } else store.rename(id, name)
            }
            reloadSemesters()
            showNotice(result.fold(onSuccess = { "Semestre \"$name\" salvo." }, onFailure = { it.message ?: "Não foi possível salvar o semestre." }))
        }
    }

    /** Remove um semestre do cadastro. As provas em andamento não mudam. */
    fun removeSemester(id: String) {
        val store = semesters ?: return
        scope.launch {
            withContext(ioDispatcher) { store.remove(id) }
            reloadSemesters()
        }
    }

    /** Filtra a grade por prova ([examId]); nulo mostra todos os alunos. */
    fun setExamFilter(examId: String?) {
        examFilter.value = examId
    }

    /** Troca o semestre de um aluno que não está numa prova (regra S5). */
    fun changeSemester(studentId: String, semesterId: String?) {
        showNotice(
            if (server.changeSemester(studentId, semesterId)) "Semestre trocado."
            else "Este aluno está numa prova em andamento. O semestre só muda depois dela.",
        )
    }

    /** Relê os semestres do disco (fora da thread da tela). */
    fun reloadSemesters() {
        scope.launch {
            val list = withContext(ioDispatcher) { semesters?.all().orEmpty() }
            semesterList.value = list
            server.publishSemesters(list)
        }
    }

    /** Relê o cadastro de provas do disco (fora da thread da tela). */
    fun reloadExamTemplates() {
        scope.launch {
            templateRows.value = withContext(ioDispatcher) {
                templates?.all().orEmpty().map(ExamTemplateRowMapper::map)
            }
        }
    }

    /**
     * Aplica uma prova cadastrada: inicia uma prova nova com as questões, as imagens e o horário dela (regra P2),
     * para [target] (regra 3). Várias podem rodar ao mesmo tempo, cada uma para um grupo. As imagens são lidas
     * do disco agora; a que não abre não impede a prova: a questão vai sem ela e o professor é avisado.
     */
    fun applyExamTemplate(id: String, target: ExamTarget = ExamTarget.AllFree) {
        scope.launch {
            val template = withContext(ioDispatcher) { templates?.all()?.firstOrNull { it.id == id } }
            if (template == null) {
                showNotice("Prova cadastrada não encontrada.")
                return@launch
            }
            if (!template.isComplete) {
                showNotice("A prova \"${template.title}\" está incompleta. Edite antes de aplicar.")
                return@launch
            }
            val loaded = withContext(ioDispatcher) {
                template.questions.mapNotNull { it.imageId }.distinct()
                    .mapNotNull { imageId -> readImage(imageId)?.let { imageId to it } }
                    .toMap()
            }
            val missing = template.questions.withIndex()
                .filter { (_, question) -> question.imageId != null && question.imageId !in loaded }
                .map { "A imagem da questão ${it.index + 1} não abriu e foi enviada sem ela." }
            val started = try {
                server.startExam(template.title, template.questions, loaded, template.durationMinutes, target)
            } catch (_: MessageTooLargeException) {
                // Cabe no limite da prova, mas o JSON escapado passaria do que o aluno aceita numa linha.
                showNotice("A prova \"${template.title}\" é grande demais para enviar aos alunos.")
                return@launch
            }
            showNotice(
                when {
                    started -> (listOf("Prova \"${template.title}\" começou.") + missing).joinToString(" ")
                    target is ExamTarget.Computers -> "Os computadores escolhidos já estão na prova \"${template.title}\"."
                    else -> "A prova \"${template.title}\" já está aberta para esses alunos."
                },
            )
        }
    }

    /** Bytes da imagem que ainda cumprem as regras; nulo se não abriu. */
    private fun readImage(imageId: String): ByteArray? =
        images?.read(imageId)?.takeIf { ExamImageRules.check(it) is ImageCheck.Ok }

    /**
     * Estado do editor para a prova cadastrada [id], com as imagens lidas do disco; [id] nulo ou de prova
     * que não existe mais abre uma prova nova. Lê o disco no ioDispatcher, nunca na thread da tela.
     */
    suspend fun editorFor(id: String?): ExamEditorState = withContext(ioDispatcher) {
        val template = id?.let { templates?.all()?.firstOrNull { it.id == id } }
        if (template == null) ExamEditorState.empty() else ExamEditorState.from(template) { imageId -> images?.read(imageId) }
    }

    /** Abre o editor da prova [id] (nulo: prova nova) sem travar a tela; [onLoaded] recebe o estado pronto. */
    fun openExamEditor(id: String?, onLoaded: (ExamEditorState) -> Unit) {
        scope.launch { onLoaded(editorFor(id)) }
    }

    /**
     * Prévia "como o aluno vê" da prova cadastrada [id], com a conferência e as imagens lidas do disco
     * (no ioDispatcher, nunca na thread da tela). Nula se a prova não existe mais.
     */
    suspend fun previewFor(id: String): ExamPreviewUiState? = withContext(ioDispatcher) {
        templates?.all()?.firstOrNull { it.id == id }?.let { template -> ExamPreviewUiState.of(template) { images?.read(it) } }
    }

    /** Abre a prévia da prova [id] sem travar a tela; [onLoaded] recebe o estado pronto. Prova que sumiu só avisa. */
    fun openExamPreview(id: String, onLoaded: (ExamPreviewUiState) -> Unit) {
        scope.launch {
            val preview = previewFor(id)
            if (preview == null) showNotice("Prova cadastrada não encontrada.") else onLoaded(preview)
        }
    }

    /**
     * Salva a prova do editor: grava antes as imagens novas, depois cria (id nulo) ou atualiza a prova.
     * Deu certo: avisa e chama [onSaved] com o id da prova. Falhou: avisa o motivo, chama [onFailed] e não chama [onSaved]
     * (as imagens novas gravadas nessa tentativa são apagadas).
     */
    fun saveExamTemplate(state: ExamEditorState, onFailed: () -> Unit = {}, onSaved: (templateId: String) -> Unit) {
        val store = templates
        val imageStore = images
        if (store == null || imageStore == null) {
            showNotice("Provas cadastradas indisponíveis.")
            onFailed()
            return
        }
        // Clique duplo: enquanto uma gravação roda, as outras são ignoradas.
        if (!savingExam.compareAndSet(false, true)) return
        scope.launch {
            try {
                val result = withContext(ioDispatcher) {
                    val written = mutableListOf<String>()
                    runCatching {
                        // Por questão (key), não por igualdade do rascunho: duas questões com a mesma imagem não deixam cópia órfã.
                        val newIds = state.questions.filter { it.image != null && it.image.imageId == null }
                            .associate { q -> q.key to imageStore.put(q.image!!.bytes).getOrThrow().also(written::add) }
                        val questions = state.toQuestions { it.image?.imageId ?: newIds[it.key] }
                        val id = state.id
                        if (id == null) {
                            store.add(state.title, questions, state.durationMinutes).getOrThrow().id
                        } else {
                            store.update(id, state.title, questions, state.durationMinutes).getOrThrow()
                            id
                        }
                    }.onFailure { written.forEach(imageStore::remove) }
                }
                reloadExamTemplates()
                result.fold(
                    onSuccess = { id ->
                        showNotice("Prova \"${state.title.trim()}\" salva.")
                        onSaved(id)
                    },
                    onFailure = {
                        showNotice("Não foi possível salvar a prova: ${it.message}")
                        onFailed()
                    },
                )
            } finally {
                savingExam.value = false
            }
        }
    }

    /** Duplica uma prova cadastrada (regra P2) e atualiza a lista. */
    fun duplicateExamTemplate(id: String) {
        scope.launch {
            withContext(ioDispatcher) { templates?.duplicate(id) }
            reloadExamTemplates()
        }
    }

    /**
     * Inicia a prova rápida com a pasta [path]: vira uma questão prática só, com os arquivos da pasta como projeto
     * (a regra de composição só vale no cadastro). [durationMinutes] nulo: sem horário.
     */
    fun startExam(path: Path, durationMinutes: Int?) {
        scope.launch {
            val result = runCatching {
                val assignment = withContext(ioDispatcher) { AssignmentLoader.load(path) }
                val question = ExamQuestion.Practical(FOLDER_EXAM_STATEMENT, project = assignment.files)
                if (server.startExam(assignment.title, listOf(question), emptyMap(), durationMinutes)) {
                    "Prova \"${assignment.title}\" começou."
                } else {
                    "A prova \"${assignment.title}\" já está aberta para todos os conectados."
                }
            }.getOrElse {
                // A pasta cabe no limite do enunciado, mas a prova inteira passaria do que o aluno aceita.
                if (it is MessageTooLargeException) FOLDER_TOO_LARGE else "Não foi possível iniciar a prova: ${it.message}"
            }
            showNotice(result)
        }
    }

    fun extendExam(examId: String, minutes: Int) {
        showNotice(if (server.extendExam(examId, minutes)) "Prova prorrogada em $minutes minutos." else "Não foi possível prorrogar a prova.")
    }

    fun endExam(examId: String) {
        showNotice(if (server.endExam(examId)) "Prova encerrada. As entregas estão chegando." else "Esta prova já não está em andamento.")
    }

    private fun ticker(): Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000)
        }
    }

    /** Envia o arquivo ou a pasta [path] como enunciado. [to]: um aluno, ou null para a turma. */
    fun sendAssignment(path: Path, to: String? = null) {
        if (sendJob?.isActive == true) {
            showNotice("Ainda preparando o enunciado anterior. Espere terminar para enviar outro.")
            return
        }
        showNotice("Preparando o enunciado…", autoHide = false)
        sendJob = scope.launch {
            val result = runCatching {
                val assignment = withContext(ioDispatcher) { AssignmentLoader.load(path) }
                "Enunciado \"${assignment.title}\" enviado para ${plural(server.sendAssignment(assignment, to))}."
            }.getOrElse { "Não foi possível enviar o enunciado: ${it.message}" }
            showNotice(result)
        }
    }

    fun sendAnnouncement(text: String, to: String? = null) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        // Durante a preparação de um enunciado, o aviso fica até o resultado do envio substituí-lo.
        showNotice("Aviso enviado para ${plural(server.sendAnnouncement(trimmed, to))}.", autoHide = sendJob?.isActive != true)
    }

    fun lowerHand(studentId: String) = server.lowerHand(studentId)

    private fun plural(count: Int) = if (count == 1) "1 aluno" else "$count alunos"

    /** [autoHide] false: fica até o próximo aviso (ex.: enquanto o enunciado é preparado). */
    private fun showNotice(text: String, autoHide: Boolean = true) {
        notice.value = text
        noticeJob?.cancel()
        if (!autoHide) return
        noticeJob = scope.launch {
            delay(NOTICE_MILLIS)
            notice.value = null
        }
    }

    fun downloadStudentUpdate() = studentUpdates.downloadFromInternet()

    fun importStudentUpdate(folder: Path) = studentUpdates.importFolder(folder)

    /** true: o app deve fechar para o instalador trocar os arquivos. */
    fun installSelfUpdate(): Boolean = selfUpdate.install()

    /** Há prova aberta: fechar o app deixa os alunos sem professor até ele abrir de novo (as provas voltam do disco). */
    fun hasOpenExams(): Boolean = server.exam.runs.value.any { !it.ended }

    fun stop() {
        studentUpdates.stop()
        server.stop()
    }

    private companion object {
        const val NOTICE_MILLIS = 6_000L

        /** Enunciado da questão prática única da prova rápida por pasta. */
        const val FOLDER_EXAM_STATEMENT = "Veja os arquivos do projeto."

        /** Aviso da prova rápida por pasta que passaria do limite da mensagem para o aluno. */
        const val FOLDER_TOO_LARGE = "A pasta é grande demais para enviar como prova."
    }
}
