package dev.playground.classroom.student

import dev.playground.classroom.discovery.TeacherDiscovery
import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.machine.MachineInfoProvider
import dev.playground.classroom.protocol.Assignment
import dev.playground.classroom.protocol.AssignmentRules
import dev.playground.classroom.protocol.ClassroomProtocol
import dev.playground.classroom.protocol.ExamDeliveryRules
import dev.playground.classroom.protocol.LiveCode
import dev.playground.classroom.protocol.LiveCodeRules
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.protocol.SemesterOption
import dev.playground.classroom.protocol.StudentMessage
import dev.playground.classroom.protocol.StudentStatus
import dev.playground.classroom.protocol.TeacherMessage
import dev.playground.classroom.transport.BlockingIo
import dev.playground.classroom.transport.JsonLineChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Base64

/**
 * Lado do aluno. Procura o professor, conecta e reconecta sozinho.
 *
 * Regra do professor: falhas de rede nunca afetam o playground. Tudo aqui roda
 * em segundo plano, nenhuma exceção sai deste objeto e, sem professor, o
 * playground funciona normalmente (com o modo prova ligado).
 */
class ClassroomClient(
    private val discovery: TeacherDiscovery,
    parentScope: CoroutineScope,
    private val machine: () -> MachineInfo = MachineInfoProvider::current,
    private val retryMillis: Long = 3_000,
    private val connectTimeoutMillis: Int = 3_000,
    private val keepAliveMillis: Long = ClassroomProtocol.KEEP_ALIVE_MILLIS,
    private val readTimeoutMillis: Int = ClassroomProtocol.READ_TIMEOUT_MILLIS,
    /** Cópia da pasta da prova do aluno, lida no fim (etapa 4a). */
    private val examAnswers: (examId: String) -> Map<String, String> = { emptyMap() },
    /** Onde guardar entregas sem comprovante. Nulo: sem guarda em disco. */
    pendingDir: java.nio.file.Path? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    /** Semestre escolhido pelo aluno ao conectar (etapa 4b). Nulo: "Agora não". */
    private val semesterId: String? = null,
    /**
     * Entrega de uma prova que terminou sem estar na memória (o app reabriu depois do fim), montada das pastas
     * guardadas. Vazia se a prova nunca abriu aqui: o `ExamEnded` vai para a turma toda.
     */
    private val endedExamAnswers: (examId: String) -> Map<String, String> = { emptyMap() },
) {
    /** Handler que engole exceções: o escopo do app vem da tela, que fecharia a janela com elas. */
    private val scope = CoroutineScope(
        parentScope.coroutineContext + SupervisorJob(parentScope.coroutineContext[Job]) + CoroutineExceptionHandler { _, _ -> },
    )
    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Searching())
    private val status = MutableStateFlow(StudentStatus())
    private var loop: Job? = null

    /** Socket bloqueante não responde a cancelamento: fechamos na mão ao trocar de professor. */
    @Volatile
    private var activeChannel: JsonLineChannel? = null

    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    private val _versionRejected = MutableStateFlow(false)

    /**
     * O professor recusou este playground por versão diferente (mudança de protocolo): o aluno precisa ver o aviso
     * para atualizar. Fica ligado entre as tentativas e desliga quando um professor aceita a conexão.
     */
    val versionRejected: StateFlow<Boolean> = _versionRejected.asStateFlow()

    private val _updateOffers = MutableSharedFlow<UpdateOffer>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** Professores avisando que têm versão nova do playground. */
    val updateOffers: SharedFlow<UpdateOffer> = _updateOffers.asSharedFlow()

    private val _events = MutableSharedFlow<ClassroomEvent>(extraBufferCapacity = 32)

    /** Enunciados e avisos que chegam do professor. */
    val events: SharedFlow<ClassroomEvent> = _events.asSharedFlow()

    private val _handRaised = MutableStateFlow(false)

    /** Semestres que o professor cadastrou, para a tela de escolha. Vazio até chegar a lista. */
    private val _semesters = MutableStateFlow<List<SemesterOption>>(emptyList())
    val semesters: StateFlow<List<SemesterOption>> = _semesters.asStateFlow()

    /** Escolha do aluno (nulo: ainda não escolheu). Reenviada se a conexão cair e voltar. */
    private val semesterChoice = MutableStateFlow<StudentMessage.SemesterChosen?>(null)
    val handRaised: StateFlow<Boolean> = _handRaised.asStateFlow()

    private val tracker = ExamTracker(clock)
    private val pending: PendingDelivery? = pendingDir?.let { PendingDelivery(it) }

    /** As provas do aluno (várias ao mesmo tempo), em ordem de chegada, para a tela. Vazia sem prova. */
    val exams: StateFlow<List<ExamView>> = tracker.views

    /** Quanto falta da prova [examId] (com horário), no relógio do professor. Nulo sem horário ou sem a prova. */
    fun remainingMillisOrNull(examId: String): Long? = tracker.remainingMillis(examId)

    /** Tempo da prova [examId] que já passou. Nulo sem a prova. */
    fun elapsedMillisOrNull(examId: String): Long? = tracker.elapsedMillis(examId)

    private val latestCode = MutableStateFlow<LiveCode?>(null)
    private val latestFrame = MutableStateFlow<FramePng?>(null)

    /** Conectado e com "Professor acompanhando" ligado: só assim código e foto saem daqui. */
    val isLiveSharing: StateFlow<Boolean> = _state
        .map { (it as? ConnectionState.Connected)?.settings?.showMonitoringNotice == true }
        .stateIn(scope, SharingStarted.Eagerly, false)

    /** Código do projeto aberto. Guardado e enviado quando (e se) o professor estiver acompanhando. */
    fun publishCode(code: LiveCode?) {
        if (code != null) latestCode.value = code
    }

    /** Foto do preview (PNG). Bytes iguais aos da última não são reenviados. */
    fun publishFrame(png: ByteArray, width: Int, height: Int) {
        latestFrame.value = FramePng(png, width, height)
    }

    /** Levanta ou abaixa a mão. Fica guardado e vai junto quando (re)conectar. */
    fun setHandRaised(raised: Boolean) {
        _handRaised.value = raised
    }

    /** O aluno escolheu o semestre ([semesterId] nulo: "Agora não"). */
    fun chooseSemester(semesterId: String?) {
        semesterChoice.value = StudentMessage.SemesterChosen(semesterId)
    }

    init {
        // Fim da prova sem conexão: o tempo acaba aqui, então a cópia sai daqui (ver checkOfflineEnd).
        // Na mesma volta, imagem que não chegou 30 s depois do início da prova vira aviso (ExamTracker.imageTimedOut).
        scope.launch {
            while (isActive) {
                delay(OFFLINE_CHECK_MILLIS)
                tracker.views.value.forEach { view ->
                    runCatching { checkOfflineEnd(view.examId) }
                    runCatching { tracker.imageTimedOut(view.examId) }
                }
            }
        }
    }

    fun start() = restart(chosen = null)

    /** O aluno escolheu um professor da lista ou digitou o endereço. Tem prioridade sobre a descoberta. */
    fun connectTo(teacher: TeacherEndpoint) = restart(chosen = teacher)

    fun updateStatus(newStatus: StudentStatus) {
        status.value = newStatus
    }

    fun stop() {
        activeChannel?.close()
        scope.cancel()
    }

    /**
     * Cada tentativa guarda o próprio professor-alvo numa variável local: uma
     * tentativa antiga, ainda terminando, não consegue trocar o alvo da nova.
     */
    @Synchronized
    private fun restart(chosen: TeacherEndpoint?) {
        loop?.cancel()
        activeChannel?.close()
        loop = scope.launch {
            var target = chosen
            while (isActive) {
                try {
                    val teacher = target ?: findTeacher()
                    if (teacher != null) {
                        session(teacher)
                        target = teacher // após uma queda, volta para o mesmo professor
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    // Cancelada (aluno trocou de professor): o socket fechado lança erro de IO, mas
                    // quem manda no estado agora é a nova tentativa.
                    ensureActive()
                    _state.value = ConnectionState.Searching(lastError = e.message ?: e::class.simpleName)
                }
                delay(retryMillis)
            }
        }
    }

    /** Um professor só: conecta direto. Vários: o aluno escolhe (fica esperando [connectTo]). */
    private suspend fun findTeacher(): TeacherEndpoint? {
        if (_state.value !is ConnectionState.ChoosingTeacher) _state.value = ConnectionState.Searching()
        val teachers = discovery.discover()
        return when (teachers.size) {
            0 -> null
            1 -> teachers.single()
            else -> {
                _state.value = ConnectionState.ChoosingTeacher(teachers)
                null
            }
        }
    }

    private suspend fun session(teacher: TeacherEndpoint) {
        _state.value = ConnectionState.Connecting(teacher)
        val channel = withContext(BlockingIo.dispatcher) {
            val socket = Socket()
            socket.connect(InetSocketAddress(teacher.host, teacher.port), connectTimeoutMillis)
            socket.soTimeout = readTimeoutMillis
            socket.tcpNoDelay = true
            JsonLineChannel(socket)
        }
        activeChannel = channel
        try {
            withContext(BlockingIo.dispatcher) { runSession(channel, teacher) }
        } finally {
            channel.close()
            if (activeChannel === channel) activeChannel = null
            // Cancelada (aluno trocou de professor): a nova tentativa já cuida do estado.
            if (currentCoroutineContext().isActive) _state.value = ConnectionState.Searching("Conexão com o professor perdida")
        }
    }

    /**
     * Código e foto só enquanto o aviso está ligado. Ao desligar, um único
     * [StudentMessage.LiveStopped]; ao religar (ou reconectar), reenvia o último estado.
     */
    private suspend fun publishLive(channel: JsonLineChannel) {
        var sharing = false
        var sentCode: LiveCode? = null
        var sentFrame: FramePng? = null
        // Lê o estado direto (não o StateFlow derivado): uma sessão nova com aviso desligado não deixa sair nada.
        val allowedNow = _state.map { (it as? ConnectionState.Connected)?.settings?.showMonitoringNotice == true }.distinctUntilChanged()
        combine(allowedNow, latestCode, latestFrame, ::Triple).collect { (allowed, code, frame) ->
            if (!allowed) {
                if (sharing) channel.send(StudentMessage.serializer(), StudentMessage.LiveStopped)
                sharing = false
                sentCode = null
                sentFrame = null
                return@collect
            }
            sharing = true
            if (code != null && code != sentCode) {
                // Acima do limite da linha o professor derrubaria a conexão: melhor não mandar.
                val line = ClassroomProtocol.json.encodeToString(StudentMessage.serializer(), StudentMessage.CodeChanged(LiveCodeRules.fit(code)))
                if (line.length <= LIVE_LINE_BUDGET_CHARS) channel.sendLine(line)
                sentCode = code
            }
            if (frame != null && frame != sentFrame && frame.png.size <= ClassroomProtocol.MAX_FRAME_BYTES) {
                val base64 = Base64.getEncoder().encodeToString(frame.png)
                channel.send(StudentMessage.serializer(), StudentMessage.PreviewFrame(base64, frame.width, frame.height))
                sentFrame = frame
            }
        }
    }

    private suspend fun runSession(channel: JsonLineChannel, teacher: TeacherEndpoint) = coroutineScope {
        channel.send(
            StudentMessage.serializer(),
            StudentMessage.Hello(ClassroomProtocol.VERSION, machine(), status.value, _handRaised.value, semesterId),
        )
        when (val reply = channel.receive(TeacherMessage.serializer())) {
            is TeacherMessage.Welcome -> {
                _versionRejected.value = false
                _state.value = ConnectionState.Connected(teacher, reply.teacherName, reply.settings)
                reply.updatePort?.let { _updateOffers.tryEmit(UpdateOffer(teacher.host, it)) }
            }
            is TeacherMessage.Rejected -> {
                _versionRejected.value = true
                reply.updatePort?.let { _updateOffers.tryEmit(UpdateOffer(teacher.host, it)) }
                throw IllegalStateException(reply.reason)
            }
            else -> throw IllegalStateException("O professor não respondeu")
        }
        // Entregas que ficaram sem comprovante (fim sem conexão, ou queda antes do comprovante) vão de novo.
        // Só chegam agora porque a rede falhou: vão sempre marcadas como atrasadas por rede, ou o professor
        // recusaria a de uma prova que terminou enquanto o aluno estava sem conexão.
        pending?.all()?.forEach { entry ->
            // Pendência de uma versão antiga pode ser grande demais: corta como uma entrega nova, para não reenviar para sempre.
            val files = ExamDeliveryRules.fit(entry.files).files
            val submission = StudentMessage.ExamSubmission(entry.examId, files, entry.submittedAtMillis, lateByNetwork = true)
            channel.send(StudentMessage.serializer(), submission)
        }
        val senders = launch {
            launch { status.collect { channel.send(StudentMessage.serializer(), StudentMessage.StatusChanged(it)) } }
            launch { _handRaised.collect { channel.send(StudentMessage.serializer(), StudentMessage.HandChanged(it)) } }
            launch { semesterChoice.filterNotNull().collect { channel.send(StudentMessage.serializer(), it) } }
            launch { publishLive(channel) }
            while (isActive) {
                delay(keepAliveMillis)
                channel.send(StudentMessage.serializer(), StudentMessage.KeepAlive)
            }
        }
        try {
            while (true) {
                when (val message = channel.receive(TeacherMessage.serializer()) ?: break) {
                    is TeacherMessage.SemestersAvailable -> _semesters.value = message.semesters
                    is TeacherMessage.SettingsChanged -> _state.value =
                        (_state.value as? ConnectionState.Connected)?.copy(settings = message.settings) ?: _state.value
                    is TeacherMessage.ExamStarted -> tracker.started(message.exam)
                    is TeacherMessage.ExamImage -> tracker.image(message.examId, message.imageId, message.base64)
                    is TeacherMessage.ExamExtended -> tracker.extended(message.examId, message.endsAtMillis, message.serverNowMillis)
                    is TeacherMessage.ExamEnded -> endExam(channel, message)
                    is TeacherMessage.ExamReceipt -> {
                        tracker.receipt(message)
                        pending?.clear(message.examId)
                    }
                    is TeacherMessage.ExamRefused -> {
                        tracker.refused(message.examId, message.reason)
                        pending?.clear(message.examId)
                    }
                    is TeacherMessage.UpdateAvailable -> _updateOffers.tryEmit(UpdateOffer(teacher.host, message.updatePort))
                    is TeacherMessage.AssignmentSent ->
                        _events.emit(ClassroomEvent.AssignmentReceived(AssignmentRules.sanitize(message.assignment)))
                    is TeacherMessage.AnnouncementSent ->
                        _events.emit(ClassroomEvent.AnnouncementReceived(message.text.take(MAX_ANNOUNCEMENT_CHARS)))
                    TeacherMessage.HandLowered -> _handRaised.value = false
                    is TeacherMessage.Rejected -> throw IllegalStateException(message.reason)
                    TeacherMessage.KeepAlive, is TeacherMessage.Welcome -> Unit
                }
            }
        } finally {
            senders.cancel()
            tracker.markDisconnected()
        }
    }

    /**
     * "Entregar agora" da prova [examId]: manda a cópia atual antes do fim. Pode repetir até o fim; vale a última.
     * Sem conexão, a cópia fica pendente e vai ao reconectar.
     */
    fun submitNow(examId: String) {
        val view = tracker.view(examId) ?: return
        if (view.ended || view.receipt != null) return
        scope.launch(BlockingIo.dispatcher) {
            runCatching {
                val channel = activeChannel
                if (channel != null) {
                    submitExam(channel, view.examId, late = false)
                } else {
                    pending?.save(view.examId, fittedAnswers(view.examId), clock(), lateByNetwork = false)
                }
            }
        }
    }

    /**
     * Fim da prova: copia a pasta da prova e entrega. Sem a prova na memória (o app reabriu depois do fim),
     * entrega o que [endedExamAnswers] montar das pastas guardadas.
     */
    private fun endExam(channel: JsonLineChannel, message: TeacherMessage.ExamEnded) {
        val view = tracker.view(message.examId)
        if (view == null) {
            submitReopened(channel, message.examId)
            return
        }
        val late = tracker.lateForEnd(message.examId)
        tracker.ended(message.examId, message.serverNowMillis)
        if (view.receipt != null) return
        submitExam(channel, message.examId, late)
    }

    /** Entrega das pastas guardadas de uma prova que terminou com o app fechado: atrasada por rede, por definição. */
    private fun submitReopened(channel: JsonLineChannel, examId: String) {
        val files = ExamDeliveryRules.fit(endedExamAnswers(examId)).files
        if (files.isEmpty()) return
        val now = clock()
        pending?.save(examId, files, now, lateByNetwork = true)
        channel.send(StudentMessage.serializer(), StudentMessage.ExamSubmission(examId, files, now, lateByNetwork = true))
    }

    private fun submitExam(channel: JsonLineChannel, examId: String, late: Boolean) {
        val files = fittedAnswers(examId)
        val now = clock()
        pending?.save(examId, files, now, late)
        channel.send(StudentMessage.serializer(), StudentMessage.ExamSubmission(examId, files, now, late))
    }

    /**
     * Sem conexão no fim da prova [examId]: o tempo acabou aqui. Guarda a cópia da pasta (atrasada por rede) para
     * entregar ao reconectar. Com conexão, quem avisa o fim é o professor.
     */
    private fun checkOfflineEnd(examId: String) {
        val view = tracker.view(examId) ?: return
        if (view.ended || view.receipt != null || view.endsAtMillis == null) return
        if (tracker.remainingMillis(examId) != 0L || _state.value is ConnectionState.Connected) return
        tracker.endedLocally(view.examId)
        pending?.save(view.examId, fittedAnswers(view.examId), clock(), lateByNetwork = true)
    }

    /** Entrega da prova [examId] no tamanho que o professor aceita; a prova mostra as questões que não couberam. */
    private fun fittedAnswers(examId: String): Map<String, String> {
        val fit = ExamDeliveryRules.fit(examAnswers(examId))
        tracker.measured(examId, fit.oversized)
        return fit.files
    }
}

/** De quanto em quanto tempo o aluno confere se a prova acabou sem conexão. */
private const val OFFLINE_CHECK_MILLIS = 1_000L

/** Folga em relação ao limite de 1 milhão de caracteres por linha (escape do JSON já incluído). */
private const val LIVE_LINE_BUDGET_CHARS = ClassroomProtocol.MAX_MESSAGE_CHARS - 50_000

/** PNG com igualdade por conteúdo (para não reenviar a mesma foto). */
private class FramePng(val png: ByteArray, val width: Int, val height: Int) {
    override fun equals(other: Any?) = other is FramePng && width == other.width && height == other.height && png.contentEquals(other.png)
    override fun hashCode() = png.contentHashCode()
}

/** Servidor HTTP de atualização do professor ([host]:[port]). */
data class UpdateOffer(val host: String, val port: Int)

/** O que o professor manda para o playground. */
sealed interface ClassroomEvent {
    data class AssignmentReceived(val assignment: Assignment) : ClassroomEvent
    data class AnnouncementReceived(val text: String) : ClassroomEvent
}

private const val MAX_ANNOUNCEMENT_CHARS = 2_000
