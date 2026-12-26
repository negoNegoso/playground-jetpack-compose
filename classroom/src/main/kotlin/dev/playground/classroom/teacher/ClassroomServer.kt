package dev.playground.classroom.teacher

import dev.playground.classroom.discovery.DiscoveryResponder
import dev.playground.classroom.protocol.Assignment
import dev.playground.classroom.protocol.AssignmentRules
import dev.playground.classroom.protocol.ClassroomProtocol
import dev.playground.classroom.protocol.ClassroomSettings
import dev.playground.classroom.protocol.ExamImageRules
import dev.playground.classroom.protocol.ExamInfo
import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.protocol.ExamQuestionInfo
import dev.playground.classroom.protocol.ImageRef
import dev.playground.classroom.protocol.LiveCodeRules
import dev.playground.classroom.protocol.SemesterOption
import dev.playground.classroom.protocol.StudentMessage
import dev.playground.classroom.protocol.TeacherMessage
import dev.playground.classroom.transport.BlockingIo
import dev.playground.classroom.transport.JsonLineChannel
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.ServerSocket
import java.net.Socket
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Servidor do app do professor: responde à descoberta (UDP), aceita os alunos (TCP)
 * e mantém a lista de presença.
 */
class ClassroomServer(
    private val teacherName: String,
    parentScope: CoroutineScope,
    private val tcpPort: Int = ClassroomProtocol.TCP_PORT,
    private val discoveryPort: Int = ClassroomProtocol.DISCOVERY_PORT,
    val registry: PresenceRegistry = PresenceRegistry(),
    /** Código, problemas e foto do preview de cada aluno (etapa 3). */
    val liveWork: LiveWorkRegistry = LiveWorkRegistry(),
    private val keepAliveMillis: Long = ClassroomProtocol.KEEP_ALIVE_MILLIS,
    private val readTimeoutMillis: Int = ClassroomProtocol.READ_TIMEOUT_MILLIS,
    /** A prova em andamento (etapa 4a). */
    val exam: ExamRegistry = ExamRegistry(),
    /** Onde as entregas são gravadas. Sem ele, a entrega não recebe comprovante. */
    private val deliveries: ExamDeliveryStore? = null,
    /** Teto de conexões abertas (total e por endereço): uma máquina abrindo conexões sem parar não derruba o professor. */
    private val limiter: ConnectionLimiter = ConnectionLimiter(),
) {
    /**
     * Escopo próprio, com handler que engole exceções: o escopo do app vem da
     * tela (Compose), que fecha a janela com qualquer exceção solta. Um aluno
     * caindo nunca pode derrubar o app do professor.
     */
    private val scope = CoroutineScope(
        parentScope.coroutineContext + SupervisorJob(parentScope.coroutineContext[Job]) + BlockingIo.dispatcher +
            CoroutineExceptionHandler { _, _ -> },
    )
    private val sessions = ConcurrentHashMap<Long, StudentSession>()
    private val nextSessionId = AtomicLong()
    private val _settings = MutableStateFlow(ClassroomSettings())
    private val examEndsAnnounced = ConcurrentHashMap.newKeySet<String>()
    private val semesterOptions = MutableStateFlow<List<SemesterOption>>(emptyList())
    private val watching = java.util.concurrent.atomic.AtomicBoolean(false)
    private val _deliveryFailure = MutableStateFlow<String?>(null)

    /** Último problema ao gravar uma entrega, para o professor ver. Nulo quando tudo certo. */
    val deliveryFailure: StateFlow<String?> = _deliveryFailure.asStateFlow()

    @Volatile
    private var updatePort: Int? = null
    private var serverSocket: ServerSocket? = null
    private var responder: DiscoveryResponder? = null

    val students: StateFlow<List<StudentPresence>> get() = registry.students
    val settings: StateFlow<ClassroomSettings> = _settings.asStateFlow()

    /** Abre as portas. Devolve a porta TCP usada (útil quando [tcpPort] é 0, nos testes). */
    fun start(): Int {
        val server = ServerSocket(tcpPort).also { serverSocket = it }
        responder = DiscoveryResponder(teacherName, server.localPort, discoveryPort).also { r -> scope.launch { runCatching { r.run() } } }
        scope.launch { runCatching { acceptLoop(server) } }
        // Provas que voltaram do disco (o app fechou no meio): o horário delas volta a ser conferido.
        if (exam.runs.value.isNotEmpty()) watchExams()
        return server.localPort
    }

    val discoveryPortInUse: Int? get() = responder?.port

    fun updateSettings(settings: ClassroomSettings) {
        _settings.value = settings
        if (!settings.showMonitoringNotice) liveWork.stopAll() // inclusive quem está offline agora
        broadcast(TeacherMessage.SettingsChanged(settings))
    }

    /** Há versão nova do playground no servidor HTTP [port]: avisa todos os alunos. */
    fun offerUpdate(port: Int) {
        updatePort = port
        broadcast(TeacherMessage.UpdateAvailable(port))
    }

    /**
     * Envia um enunciado. [to]: id do aluno, ou null para a turma toda. Devolve quantos alunos
     * vão receber. Não espera a rede. Lança [MessageTooLargeException] se o aluno fosse recusar.
     */
    fun sendAssignment(assignment: Assignment, to: String? = null): Int =
        send(TeacherMessage.AssignmentSent(assignment), to)

    /** Envia um aviso. [to]: id do aluno, ou null para a turma toda. Devolve quantos receberam. */
    fun sendAnnouncement(text: String, to: String? = null): Int = send(TeacherMessage.AnnouncementSent(text), to)

    /**
     * Troca o semestre de um aluno (regra S5). Recusa quem está numa prova em andamento:
     * a prova dele já foi definida pelo semestre anterior. Falso se recusou.
     */
    fun changeSemester(studentId: String, semesterId: String?): Boolean {
        if (exam.openRunsOf(studentId).isNotEmpty()) return false
        registry.semesterChanged(studentId, semesterId)
        return true
    }

    /** Semestres cadastrados pelo professor: os alunos que conectarem (e os já conectados) recebem a lista. */
    fun publishSemesters(semesters: List<Semester>) {
        val options = semesters.map { SemesterOption(it.id, it.name) }
        semesterOptions.value = options
        broadcast(TeacherMessage.SemestersAvailable(options))
    }

    /** Serializa "quem recebe qual prova" (conexão, semestre escolhido, prova nova): cada prova chega uma vez só. */
    private val examOfferLock = Any()

    /** Aluno escolheu o semestre ao conectar. Se há provas desse semestre, ele entra nelas agora (e continua nas que já fazia). */
    private fun chooseSemester(studentId: String, session: StudentSession?, semesterId: String?) {
        registry.semesterChanged(studentId, semesterId)
        synchronized(examOfferLock) {
            exam.claim(studentId, semesterId).forEach { run ->
                session?.let { current -> examLines(run).forEach(current::enqueue) }
            }
        }
    }

    /** Tira da lista um computador que saiu da rede, junto com o código ao vivo dele. */
    fun dismiss(studentId: String) {
        if (registry.students.value.any { it.id == studentId && !it.isOnline }) {
            registry.dismiss(studentId)
            liveWork.forget(studentId)
        }
    }

    /**
     * Começa uma prova para o [target] (etapa 4b) com [questions] e os bytes das [images] (id para bytes,
     * copiados agora). Vários podem rodar ao mesmo tempo. Os alunos que conectarem depois entram na prova
     * do seu alvo, se ela ainda estiver rodando. Cada aluno recebe [TeacherMessage.ExamStarted] e, logo
     * depois, um [TeacherMessage.ExamImage] por imagem.
     *
     * Lança [MessageTooLargeException], sem registrar a prova, se o [TeacherMessage.ExamStarted] passaria
     * do limite que o aluno aceita ([ClassroomProtocol.MAX_MESSAGE_CHARS]).
     */
    fun startExam(
        title: String,
        questions: List<ExamQuestion>,
        images: Map<String, ByteArray>,
        durationMinutes: Int?,
        target: ExamTarget = ExamTarget.AllFree,
    ): Boolean {
        checkExamFits(title, questions, images, timed = durationMinutes != null)
        if (!exam.start(title, questions, images, durationMinutes, target)) return false
        val run = exam.runs.value.last()
        offerExam(run)
        watchExams()
        return true
    }

    /** Manda a prova para os conectados que o alvo alcança, mesmo os que já estão em outra prova. */
    private fun offerExam(run: ExamRun) = synchronized(examOfferLock) {
        val lines by lazy { examLines(run) } // codifica as imagens uma vez para a turma toda
        // Uma vez por computador: com uma conexão antiga do mesmo computador ainda na lista, a prova vai para
        // todas as conexões dele (a viva inclusive), não só para a primeira que aparecer.
        sessions.values.groupBy { it.studentId }.forEach { (studentId, studentSessions) ->
            val semester = registry.students.value.firstOrNull { it.id == studentId }?.semesterId
            exam.claim(studentId, semester).forEach { claimed ->
                val claimedLines = if (claimed.id == run.id) lines else examLines(claimed)
                studentSessions.forEach { session -> claimedLines.forEach(session::enqueue) }
            }
        }
    }

    /** Prorroga a prova [examId] com horário. As outras provas não mudam. */
    fun extendExam(examId: String, minutes: Int): Boolean {
        if (!exam.extend(examId, minutes)) return false
        exam.runs.value.firstOrNull { it.id == examId }?.endsAtMillis?.let { end ->
            broadcast(TeacherMessage.ExamExtended(examId, end, System.currentTimeMillis()))
        }
        return true
    }

    /** Encerra a prova [examId] agora. Os alunos dela entregam ao receber a mensagem. */
    fun endExam(examId: String): Boolean {
        if (!exam.end(examId)) return false
        announceEnd(examId)
        return true
    }

    /** Prorroga a prova com horário, para todos os conectados. */
    fun extendExam(minutes: Int): Boolean {
        if (!exam.extend(minutes)) return false
        exam.current.value?.let { run ->
            run.endsAtMillis?.let { end -> broadcast(TeacherMessage.ExamExtended(run.id, end, System.currentTimeMillis())) }
        }
        return true
    }

    /** Encerra a prova agora. Os alunos entregam ao receber a mensagem. */
    fun endExam(): Boolean {
        if (!exam.end()) return false
        exam.current.value?.let { announceEnd(it.id) }
        return true
    }

    /** Uma vez só por servidor: confere o horário de todas as provas e avisa cada fim uma vez. */
    private fun watchExams() {
        if (!watching.compareAndSet(false, true)) return
        scope.launch {
            while (isActive) {
                delay(EXAM_TICK_MILLIS)
                exam.expireIfDue()
                exam.runs.value.filter { it.ended }.forEach { announceEnd(it.id) }
            }
        }
    }

    private fun announceEnd(examId: String) {
        if (examEndsAnnounced.add(examId)) {
            broadcast(TeacherMessage.ExamEnded(examId, System.currentTimeMillis()))
        }
    }

    /**
     * Codifica, antes de registrar, o [TeacherMessage.ExamStarted] no pior caso (id do tamanho real, números
     * com o máximo de dígitos): [encode] lança [MessageTooLargeException] se o aluno fosse recusar.
     */
    private fun checkExamFits(title: String, questions: List<ExamQuestion>, images: Map<String, ByteArray>, timed: Boolean) {
        val cleanTitle = AssignmentRules.sanitize(Assignment(title, emptyMap())).title
        val endsAt = if (timed) Long.MAX_VALUE else null
        encode(TeacherMessage.ExamStarted(examInfo(PROBE_EXAM_ID, cleanTitle, questions, images, endsAt, Long.MAX_VALUE)))
    }

    /** A prova como sai para o aluno: o [TeacherMessage.ExamStarted] e, em seguida, um [TeacherMessage.ExamImage] por imagem. */
    private fun examLines(run: ExamRun): List<String> {
        val info = examInfo(run.id, run.title, run.questions, run.images, run.endsAtMillis, System.currentTimeMillis())
        val images = run.images.map { (id, bytes) ->
            encode(TeacherMessage.ExamImage(run.id, id, Base64.getEncoder().encodeToString(bytes)))
        }
        return listOf(encode(TeacherMessage.ExamStarted(info))) + images
    }

    private fun examInfo(
        id: String,
        title: String,
        questions: List<ExamQuestion>,
        images: Map<String, ByteArray>,
        endsAtMillis: Long?,
        serverNowMillis: Long,
    ) = ExamInfo(
        id = id,
        title = title,
        questions = questions.map { question ->
            val image = question.imageId?.let { id ->
                images[id]?.let { bytes -> ImageRef(id, bytes.size, ExamImageRules.sha256(bytes)) }
            }
            ExamQuestionInfo.from(question, image)
        },
        endsAtMillis = endsAtMillis,
        serverNowMillis = serverNowMillis,
    )

    /**
     * Grava a entrega e responde. O comprovante só sai depois de gravado: se a gravação falhar,
     * o aluno não recebe comprovante e reenvia ao reconectar.
     */
    private fun handleSubmission(studentId: String, message: StudentMessage.ExamSubmission) {
        when (val result = exam.recordSubmission(studentId, message)) {
            is SubmitResult.Refused -> send(TeacherMessage.ExamRefused(message.examId, result.reason), to = studentId)
            is SubmitResult.Accepted -> {
                val title = exam.runs.value.firstOrNull { it.id == message.examId }?.title ?: return
                val failure = deliveries?.save(title, message.examId, studentId, studentId, result.delivery)?.exceptionOrNull()
                if (failure != null) {
                    _deliveryFailure.value = "Não foi possível gravar a entrega de $studentId: ${failure.message ?: failure::class.simpleName}"
                    return
                }
                send(result.receipt, to = studentId)
            }
        }
    }

    /** Professor atendeu o aluno: a mão abaixa nos dois lados. */
    fun lowerHand(studentId: String) {
        registry.lowerHand(studentId)
        send(TeacherMessage.HandLowered, studentId)
    }

    private fun broadcast(message: TeacherMessage) {
        send(message, to = null)
    }

    /** Codifica uma vez e põe na fila de cada aluno. Devolve quantos computadores diferentes vão receber. */
    private fun send(message: TeacherMessage, to: String?): Int {
        val line = encode(message)
        return sessions.values
            .filter { to == null || it.studentId == to }
            .filter { it.enqueue(line) }
            .distinctBy { it.studentId } // conexão antiga do mesmo computador, ainda não expirada
            .size
    }

    private fun encode(message: TeacherMessage): String {
        val line = ClassroomProtocol.json.encodeToString(TeacherMessage.serializer(), message)
        if (line.length > ClassroomProtocol.MAX_MESSAGE_CHARS) throw MessageTooLargeException()
        return line
    }

    fun stop() {
        exam.flush() // a última mudança das provas chega ao disco antes de o app fechar
        runCatching { serverSocket?.close() }
        runCatching { responder?.close() }
        sessions.values.forEach { it.close() }
        scope.cancel()
    }

    private fun acceptLoop(server: ServerSocket) {
        while (scope.isActive && !server.isClosed) {
            val socket = runCatching { server.accept() }.getOrNull() ?: continue
            val address = socket.inetAddress?.hostAddress ?: "?"
            if (!limiter.tryAcquire(address)) {
                runCatching { socket.close() }
                continue
            }
            scope.launch {
                try {
                    handle(socket)
                } finally {
                    limiter.release(address)
                }
            }
        }
    }

    private suspend fun handle(socket: Socket) {
        socket.soTimeout = readTimeoutMillis
        socket.tcpNoDelay = true
        val channel = JsonLineChannel(socket)
        val sessionId = nextSessionId.incrementAndGet()
        var studentId: String? = null
        var session: StudentSession? = null
        var keepAlive: Job? = null
        try {
            val hello = channel.receive(StudentMessage.serializer()) as? StudentMessage.Hello ?: return
            if (hello.protocolVersion != ClassroomProtocol.VERSION) {
                val reason = "Versões diferentes do playground e do app do professor. Atualize os dois."
                channel.send(TeacherMessage.serializer(), TeacherMessage.Rejected(reason, updatePort))
                return
            }
            studentId = hello.machine.hostName
            val current = StudentSession(studentId, channel, scope).also { session = it }
            // Welcome entra na fila antes de a sessão ficar visível: é sempre a primeira mensagem.
            val welcomeSettings = _settings.value
            val welcomeUpdatePort = updatePort
            current.enqueue(encode(TeacherMessage.Welcome(teacherName, welcomeSettings, welcomeUpdatePort)))
            // A sessão fica visível e recebe as provas no mesmo passo que offerExam: uma prova que começa
            // agora chega uma vez só (por aqui ou por lá), nunca nas duas.
            synchronized(examOfferLock) {
                sessions[sessionId] = current
                // Provas rodando quando o aluno conectou: ele entra em cada uma (nova ou de antes da queda) com o tempo que falta.
                exam.claim(studentId, hello.semesterId)
                exam.runsOf(studentId).forEach { run ->
                    if (!run.ended) {
                        examLines(run).forEach(current::enqueue)
                    } else if (studentId !in run.deliveries) {
                        // Encerrada sem entrega dele: quem caiu no meio manda a cópia da pasta, marcada como atrasada.
                        current.enqueue(encode(TeacherMessage.ExamEnded(run.id, System.currentTimeMillis())))
                    }
                }
            }
            // Mudou entre o Welcome e a sessão ficar visível? O broadcast não pegou este aluno: reenvia.
            _settings.value.takeIf { it != welcomeSettings }?.let { current.enqueue(encode(TeacherMessage.SettingsChanged(it))) }
            updatePort?.takeIf { it != welcomeUpdatePort }?.let { current.enqueue(encode(TeacherMessage.UpdateAvailable(it))) }
            semesterOptions.value.takeIf { it.isNotEmpty() }?.let { current.enqueue(encode(TeacherMessage.SemestersAvailable(it))) }
            registry.connected(sessionId, hello.machine, channel.remoteAddress, hello.status, hello.handRaised, hello.semesterId)
            val keepAliveLine = encode(TeacherMessage.KeepAlive)
            keepAlive = scope.launch {
                while (isActive) {
                    delay(keepAliveMillis)
                    if (!current.enqueue(keepAliveLine)) break
                }
            }
            while (true) {
                when (val message = channel.receive(StudentMessage.serializer()) ?: break) {
                    is StudentMessage.StatusChanged -> registry.statusChanged(sessionId, studentId, message.status)
                    is StudentMessage.HandChanged -> registry.handChanged(sessionId, studentId, message.raised)
                    is StudentMessage.ExamSubmission -> handleSubmission(studentId, message)
                    // Aviso desligado no professor: o código ao vivo não entra, mesmo de cliente antigo ou com bug.
                    is StudentMessage.CodeChanged -> if (_settings.value.showMonitoringNotice) {
                        liveWork.codeChanged(studentId, LiveCodeRules.fit(message.code))
                    }
                    is StudentMessage.PreviewFrame -> PreviewFrames.decode(message.png, message.width, message.height)
                        ?.takeIf { _settings.value.showMonitoringNotice }
                        ?.let { frame -> liveWork.frameReceived(studentId, frame.png, frame.width, frame.height) }
                    StudentMessage.LiveStopped -> liveWork.stopped(studentId)
                    is StudentMessage.SemesterChosen -> chooseSemester(studentId, session, message.semesterId)
                    StudentMessage.KeepAlive, is StudentMessage.Hello -> Unit
                }
            }
        } catch (_: Exception) {
            // Timeout, cabo desligado, JSON inválido: tudo vira "saiu da rede".
        } finally {
            keepAlive?.cancel()
            sessions.remove(sessionId)
            session?.close()
            channel.close()
            studentId?.let { registry.disconnected(sessionId, it) }
        }
    }
}

/** Intervalo em que o professor confere o horário da prova. */
private const val EXAM_TICK_MILLIS = 500L

/** Id com o tamanho do de uma prova de verdade (ver [ExamRegistry]), para medir a mensagem antes de registrar. */
private const val PROBE_EXAM_ID = "00000000"

/** A mensagem passaria do limite que o aluno aceita ([ClassroomProtocol.MAX_MESSAGE_CHARS]). */
class MessageTooLargeException : IllegalArgumentException("Enunciado grande demais para enviar pela rede")
