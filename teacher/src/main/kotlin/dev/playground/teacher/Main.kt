package dev.playground.teacher

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.playground.classroom.machine.MachineInfoProvider
import dev.playground.classroom.teacher.ClassroomServer
import dev.playground.classroom.teacher.ExamDeliveryStore
import dev.playground.classroom.teacher.ExamImageStore
import dev.playground.classroom.teacher.ExamRegistry
import dev.playground.classroom.teacher.ExamSessionStore
import dev.playground.classroom.teacher.ExamTarget
import dev.playground.classroom.teacher.ExamTemplateStore
import dev.playground.classroom.teacher.SemesterStore
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme
import dev.playground.teacher.assignment.SwingAssignmentPicker
import dev.playground.teacher.assignment.SwingExamFilePicker
import dev.playground.teacher.network.LocalAddresses
import dev.playground.teacher.presentation.ExamEditorState
import dev.playground.teacher.presentation.ExamPreviewUiState
import dev.playground.teacher.presentation.TeacherViewModel
import dev.playground.teacher.ui.TeacherActions
import dev.playground.teacher.ui.TeacherScreen
import dev.playground.teacher.ui.components.CloseWithOpenExamDialog
import dev.playground.teacher.update.StudentUpdateLibrary
import dev.playground.teacher.update.StudentUpdatesController
import dev.playground.teacher.update.SwingFolderPicker
import dev.playground.updater.AppId
import dev.playground.updater.UpdateManagers
import java.nio.file.Path

/** Pasta do app do professor (instaladores guardados para a aula, downloads). */
private val dataDir: Path = Path.of(System.getProperty("user.home"), ".playground-professor")

fun main() = application {
    var viewModelRef: TeacherViewModel? = null
    // Fechar (ou atualizar, que fecha) com prova aberta pede confirmação: guarda a ação até o professor decidir.
    var pendingExit by remember { mutableStateOf<ExitReason?>(null) }
    val exit: (ExitReason) -> Unit = { reason ->
        // Atualização baixada e pronta é instalada ao fechar.
        val installing = viewModelRef?.installSelfUpdate() == true
        if (reason == ExitReason.Close || installing) {
            viewModelRef?.stop() // grava as provas em andamento antes de a JVM encerrar
            exitApplication()
        }
    }
    val requestExit: (ExitReason) -> Unit = { reason ->
        if (viewModelRef?.hasOpenExams() == true) pendingExit = reason else exit(reason)
    }
    Window(
        onCloseRequest = { requestExit(ExitReason.Close) },
        title = "Playground Professor",
        state = rememberWindowState(size = AcademicSizes.teacherWindow),
    ) {
        val scope = rememberCoroutineScope()
        val viewModel = remember {
            val teacherName = MachineInfoProvider.current().let { "${it.userName} (${it.hostName})" }
            val server = ClassroomServer(
                teacherName,
                scope,
                // Provas em andamento ficam no disco: fechar ou cair no meio não perde a prova.
                exam = ExamRegistry(store = ExamSessionStore(dataDir.resolve("provas-em-andamento"))),
                deliveries = ExamDeliveryStore(dataDir.resolve("entregas-provas")),
            )
            val examImages = ExamImageStore(dataDir.resolve("imagens-das-provas"))
            TeacherViewModel(
                templates = ExamTemplateStore(dataDir.resolve("provas-cadastradas.json"), examImages),
                images = examImages,
                semesters = SemesterStore(dataDir.resolve("semestres.json")),
                server = server,
                scope = scope,
                addresses = LocalAddresses::current,
                studentUpdates = StudentUpdatesController(StudentUpdateLibrary(dataDir.resolve("playground-alunos")), server, scope),
                selfUpdate = UpdateManagers.forThisMachine(AppId.Teacher, dataDir.resolve("atualizacao-professor"), scope),
            ).also { it.start() }
        }
        viewModelRef = viewModel
        val folderPicker = remember { SwingFolderPicker(window) }
        DisposableEffect(viewModel) { onDispose { viewModel.stop() } }
        val state by viewModel.state.collectAsState()
        val exams by viewModel.exams.collectAsState()
        val examTemplates by viewModel.examTemplates.collectAsState()
        val semesters by viewModel.semestersState.collectAsState()
        val examFilter by viewModel.examFilterState.collectAsState()

        val assignmentPicker = remember { SwingAssignmentPicker(window) }
        val examFilePicker = remember { SwingExamFilePicker(window) }
        val actions = remember(viewModel) {
            object : TeacherActions {
                override fun onShowNoticeChange(show: Boolean) = viewModel.setShowMonitoringNotice(show)
                override fun onRefreshAddresses() = viewModel.refreshAddresses()
                override fun onDismissStudent(studentId: String) = viewModel.dismiss(studentId)
                override fun onDownloadStudentUpdate() = viewModel.downloadStudentUpdate()
                override fun onImportStudentUpdate() {
                    folderPicker.pick()?.let(viewModel::importStudentUpdate)
                }
                override fun onInstallSelfUpdate() = requestExit(ExitReason.Update)
                override fun onSendAssignment(studentId: String?) {
                    assignmentPicker.pick()?.let { viewModel.sendAssignment(it, studentId) }
                }
                override fun onSendAnnouncement(text: String, studentId: String?) = viewModel.sendAnnouncement(text, studentId)
                override fun onLowerHand(studentId: String) = viewModel.lowerHand(studentId)
                override fun onStartExam(timed: Boolean) {
                    // Com horário: 30 minutos por enquanto; a escolha de duração vem na próxima tela.
                    assignmentPicker.pick()?.let { viewModel.startExam(it, if (timed) EXAM_MINUTES else null) }
                }
                override fun onExtendExam(examId: String) = viewModel.extendExam(examId, EXTENSION_MINUTES)
                override fun onEndExam(examId: String) = viewModel.endExam(examId)
                override fun onApplyExamTemplate(id: String, target: ExamTarget) = viewModel.applyExamTemplate(id, target)
                override fun onDuplicateExamTemplate(id: String) = viewModel.duplicateExamTemplate(id)
                override fun onOpenExamEditor(id: String?, onLoaded: (ExamEditorState) -> Unit) = viewModel.openExamEditor(id, onLoaded)
                override fun onOpenExamPreview(id: String, onLoaded: (ExamPreviewUiState) -> Unit) = viewModel.openExamPreview(id, onLoaded)
                override fun onSaveSemester(id: String?, name: String) = viewModel.saveSemester(id, name)
                override fun onSetExamFilter(examId: String?) = viewModel.setExamFilter(examId)
                override fun onChangeSemester(studentId: String, semesterId: String?) = viewModel.changeSemester(studentId, semesterId)
                override fun onRemoveSemester(id: String) = viewModel.removeSemester(id)
                override fun onSaveExamTemplate(state: ExamEditorState, onFailed: () -> Unit, onSaved: (templateId: String) -> Unit) =
                    viewModel.saveExamTemplate(state, onFailed, onSaved)
                override fun onOpenStudent(studentId: String) = viewModel.openStudent(studentId)
                override fun onCloseStudent() = viewModel.closeStudent()
            }
        }

        AcademicTheme {
            TeacherScreen(
                state = state,
                exams = exams,
                examTemplates = examTemplates,
                semesters = semesters,
                examFilter = examFilter,
                actions = actions,
                examFilePicker = examFilePicker,
            )
            pendingExit?.let { reason ->
                CloseWithOpenExamDialog(
                    updating = reason == ExitReason.Update,
                    onConfirm = { pendingExit = null; exit(reason) },
                    onDismiss = { pendingExit = null },
                )
            }
        }
    }
}

/** Por que o app vai fechar: o X da janela ou o botão de atualizar. */
private enum class ExitReason { Close, Update }

private const val EXAM_MINUTES = 30
private const val EXTENSION_MINUTES = 5
