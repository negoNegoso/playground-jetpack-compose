package dev.playground.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.LocalWindowExceptionHandlerFactory
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.playground.app.classroom.ClassroomController
import dev.playground.app.crash.CrashRecovery
import dev.playground.app.crash.recoveringWindowExceptionHandlerFactory
import dev.playground.app.crash.saveScope
import dev.playground.app.exam.AlwaysOnExamMode
import dev.playground.app.exam.ExamFolderStore
import dev.playground.app.exam.ExamWorkspace
import dev.playground.app.exam.PasteGuard
import dev.playground.app.examples.ExampleCatalog
import dev.playground.app.export.AwtSaveLocationPicker
import dev.playground.app.presentation.ExamPanelUiState
import dev.playground.app.presentation.ExamPanelViewModel
import dev.playground.app.presentation.PlaygroundViewModel
import dev.playground.app.presentation.PreviewPipeline
import dev.playground.app.presentation.ViewModelActions
import dev.playground.app.preview.ClassLoaderPreviewLoader
import dev.playground.app.preview.PreviewImageExporter
import dev.playground.app.ui.PlaygroundScreen
import dev.playground.app.ui.components.GraphicsLayerPreviewCapture
import dev.playground.app.ui.components.classroom.ClassroomActions
import dev.playground.app.ui.components.classroom.ClassroomStatus
import dev.playground.app.ui.components.classroom.SemesterChoiceDialog
import dev.playground.app.ui.components.exam.ExamPanel
import dev.playground.app.ui.components.exam.ExamPanelActions
import dev.playground.app.ui.components.exam.SubmitExamDialog
import dev.playground.app.ui.components.exam.SubmitExamUiState
import dev.playground.app.workspace.FileSystemWorkspaceRepository
import dev.playground.app.workspace.WorkspaceStore
import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.machine.MachineInfoProvider
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.AnnouncementBanner
import dev.playground.designsystem.components.ExamBand
import dev.playground.designsystem.components.ExamSwitcher
import dev.playground.designsystem.components.UpdateBadge
import dev.playground.engine.EmbeddedKotlinCompiler
import dev.playground.updater.AppId
import dev.playground.updater.AppVersion
import dev.playground.updater.Platform
import dev.playground.updater.UpdateManagers
import dev.playground.updater.UpdateNotice
import dev.playground.updater.source.UpdateSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicReference

/** Pasta dos arquivos do aluno. Pode ser trocada com -Dplayground.workspace=/outro/caminho. */
private fun workspaceRoot(): Path =
    System.getProperty("playground.workspace")?.let(Path::of)
        ?: Path.of(System.getProperty("user.home"), "ComposePlayground")

fun main() {
    // O preview roda num painel Swing próprio (isolamento). Popups e diálogos precisam
    // ser janelas reais para aparecer por cima dele.
    System.setProperty("compose.layers.type", "WINDOW")
    // Antes de tudo: se o app cair ou for encerrado à força, o trabalho do aluno é gravado.
    val recovery = CrashRecovery(errorsDir()).also(CrashRecovery::install)
    runPlayground(recovery, saveScope(onError = recovery::onUncaughtError))
}

/** Registros de erros inesperados (fora do workspace, que o aluno vê). */
private fun errorsDir(): Path = Path.of(System.getProperty("user.home"), ".compose-playground", "erros")

/** Downloads da atualização automática (fora do workspace, que o aluno vê). */
private fun updatesDir(): Path = Path.of(System.getProperty("user.home"), ".compose-playground", "atualizacao")

/**
 * @param saves escopo das gravações no disco, separado do escopo da janela: um erro na tela não descarta o
 * trabalho do aluno.
 */
@OptIn(ExperimentalComposeUiApi::class)
private fun runPlayground(recovery: CrashRecovery, saves: CoroutineScope) = application {
    var onClose: () -> Unit = {}
    // Erro não tratado na janela: grava o trabalho e registra o erro antes do aviso padrão.
    CompositionLocalProvider(LocalWindowExceptionHandlerFactory provides recoveringWindowExceptionHandlerFactory(recovery)) {
        Window(
            // Atualização baixada e pronta é instalada ao fechar.
            onCloseRequest = { runCatching { onClose() }; exitApplication() },
            title = "Compose Playground",
            state = rememberWindowState(size = AcademicSizes.studentWindow),
        ) {
            val scope = rememberCoroutineScope()
            val pasteGuard = remember { PasteGuard(AlwaysOnExamMode) }
            val workspace = remember { WorkspaceStore(FileSystemWorkspaceRepository(workspaceRoot()), saves) }
            val examWorkspace = remember { ExamWorkspace(workspace, ExamFolderStore(examFoldersFile())) }
            // O painel nasce depois do controller (lê a prova dele), mas o fim da prova precisa gravá-lo antes de travar,
            // e a entrega (na thread de rede) precisa do texto que ele ainda não gravou.
            val examPanelRef = remember { AtomicReference<ExamPanelViewModel?>() }
            val viewModel = remember {
                PlaygroundViewModel(
                    workspace = workspace,
                    pipeline = PreviewPipeline(EmbeddedKotlinCompiler(), ClassLoaderPreviewLoader()),
                    scope = scope,
                    defaultExample = ExampleCatalog.default,
                )
            }
            val previewCapture = remember { GraphicsLayerPreviewCapture() }
            val actions = remember(viewModel) {
                val picker = AwtSaveLocationPicker(window)
                ViewModelActions(viewModel, picker, PreviewImageExporter(previewCapture, picker))
            }
            val state by viewModel.state.collectAsState()
            val updates = remember { UpdateManagers.forThisMachine(AppId.Student, updatesDir(), scope) }
            // Null se a parte de rede falhar: o playground segue normal, com o modo prova ligado.
            val classroom = remember(viewModel) {
                updates.checkPeriodically(UpdateSource.internet())
                ClassroomController.create(
                    playgroundState = viewModel.state,
                    workspace = workspace.snapshot,
                    scope = scope,
                    machine = { MachineInfoProvider.current(AppVersion.current()?.toString(), Platform.current()?.id) },
                    onUpdateOffer = { updates.offer(UpdateSource.teacher(it.host, it.port)) },
                    onAssignment = { viewModel.importAssignment(it.title, it.files) },
                    onExamStarted = { view -> examWorkspace.open(view).also { viewModel.importExam(view.title, it) } },
                    pendingDir = examPendingDirectory(),
                    onExamEnded = { folders ->
                        examPanelRef.get()?.flushPendingAnswers()
                        examWorkspace.lock(folders)
                    },
                    // O painel soma à entrega o que foi digitado há menos de 500 ms e ainda não está no disco.
                    examDelivery = { folders -> examPanelRef.get()?.delivery(folders) ?: examWorkspace.delivery(folders) },
                    // O app reabriu depois do fim: as pastas guardadas ainda viram a entrega.
                    savedExamFolders = examWorkspace::saved,
                )
            }
            LaunchedEffect(classroom) { classroom?.attachPreviewCapture(previewCapture) }
            val examPanel = remember(classroom) {
                classroom?.let {
                    ExamPanelViewModel(
                        it.examView,
                        it.examFolders,
                        examWorkspace,
                        allExams = it.exams,
                        workspace = workspace.snapshot,
                        scope = scope,
                        onOpenFile = viewModel::openFile,
                        saveScope = saves,
                    )
                }.also(examPanelRef::set)
            }
            val examState by remember(examPanel) { examPanel?.state ?: MutableStateFlow(null) }.collectAsState()
            val examPanelTitle by remember(classroom) { classroom?.examPanelTitle ?: MutableStateFlow("Prova") }.collectAsState()
            val saveNow: () -> Unit = {
                examPanel?.flushPendingAnswers()
                viewModel.flushPendingSaves()
            }
            // Se a janela cair ou o app for encerrado à força, grava o mesmo que ao fechar.
            SideEffect { recovery.onSaveNow(saveNow) }
            val installUpdate: () -> Boolean = {
                saveNow()
                updates.install()
            }
            // Fechar no meio da prova não instala a atualização: o app voltaria mais devagar (ou com outra versão).
            onClose = {
                val examOpen = classroom?.exams?.value?.any { !it.ended && it.receipt == null } == true
                if (examOpen) saveNow() else installUpdate()
            }
            val updateNotice by remember(updates) { updates.state.map(UpdateNotice::from) }.collectAsState(null)

            AcademicTheme {
                PlaygroundScreen(
                    state = state,
                    examples = ExampleCatalog.all,
                    pasteGuard = pasteGuard,
                    actions = actions,
                    statusBarTrailing = {
                        updateNotice?.let { notice ->
                            UpdateBadge(notice.text, notice.actionLabel, { if (installUpdate()) exitApplication() }, details = notice.details)
                        }
                        classroom?.let { ClassroomSection(it, examState) }
                    },
                    banner = {
                        classroom?.let {
                            ExamSwitcherSection(it)
                            AnnouncementSection(it)
                        }
                    },
                    previewCapture = previewCapture,
                    examPanelTitle = examPanelTitle,
                    examPanel = examPanel?.let { panel ->
                        examState?.let { state ->
                            { showEditor ->
                                val currentShowEditor by rememberUpdatedState(showEditor)
                                val panelActions = remember(panel) { ExamPanelAdapter(panel, viewModel) { currentShowEditor() } }
                                ExamPanel(state, pasteGuard, panelActions)
                            }
                        }
                    },
                )
            }
        }
    }
}

/** Liga o painel "Prova" ao ViewModel dele; abrir o projeto também mostra o editor (padrão Adapter). */
private class ExamPanelAdapter(
    private val panel: ExamPanelViewModel,
    private val playground: PlaygroundViewModel,
    private val showEditor: () -> Unit,
) : ExamPanelActions {
    override fun select(index: Int) = panel.select(index)
    override fun typeAnswer(text: String) = panel.typeAnswer(text)
    override fun openProject(index: Int) {
        panel.openProject(index)
        showEditor()
    }
    override fun openImage(index: Int) = panel.openImage(index)
    override fun closeImage() = panel.closeImage()
    override fun onPasteBlocked() = playground.onPasteBlocked()
}

@Composable
private fun ClassroomSection(controller: ClassroomController, examPanel: ExamPanelUiState?) {
    val state by controller.state.collectAsState()
    val actions = remember(controller) {
        object : ClassroomActions {
            override fun connectTo(address: String) = controller.connectTo(address)
            override fun connectTo(teacher: TeacherEndpoint) = controller.connectTo(teacher)
            override fun toggleHand() = controller.toggleHand()
        }
    }
    ClassroomStatus(state, actions)
    val exam by controller.exam.collectAsState()
    // "Entregar agora…" pergunta antes: a entrega antes do fim é a final (canvas: Aluno · Confirmar Entregar agora).
    var confirm by remember { mutableStateOf<SubmitExamUiState?>(null) }
    exam?.let { band ->
        ExamBand(band, onSubmitNow = {
            controller.examView.value?.let { view ->
                confirm = SubmitExamUiState.of(view.examId, view.title, examPanel?.takeIf { it.examId == view.examId }?.tabs)
            }
        })
    }
    // A prova da janela acabou (ou foi entregue) com ela aberta: não há mais o que confirmar.
    val exams by controller.exams.collectAsState()
    val shown = confirm?.takeIf { state -> exams.any { it.examId == state.examId && !it.ended && it.receipt == null } }
    shown?.let { state ->
        SubmitExamDialog(
            state,
            onConfirm = {
                controller.submitNow(state.examId)
                confirm = null
            },
            onDismiss = { confirm = null },
        )
    }
}

/** Abas das provas abertas, acima dos painéis; só aparecem com duas provas ou mais. */
@Composable
private fun ExamSwitcherSection(controller: ClassroomController) {
    val tabs by controller.examTabs.collectAsState()
    tabs?.let { ExamSwitcher(it, onSelect = controller::selectExam) }
}

@Composable
private fun AnnouncementSection(controller: ClassroomController) {
    val state by controller.state.collectAsState()
    state.announcement?.let { AnnouncementBanner(it, controller::dismissAnnouncement) }
    if (state.semesterChoices.isNotEmpty()) {
        SemesterChoiceDialog(state.semesterChoices, onChoose = controller::chooseSemester)
    }
}

/** Pastas de cada prova no workspace (fora do workspace, que o aluno vê): o app reabre as mesmas. */
private fun examFoldersFile(): Path = Path.of(System.getProperty("user.home"), ".compose-playground", "pastas-das-provas.json")

/** Entregas de prova que ainda não tiveram comprovante: ficam aqui até o professor confirmar. */
private fun examPendingDirectory(): java.nio.file.Path =
    java.nio.file.Paths.get(System.getProperty("user.home"), ".compose-playground", "entregas-pendentes")
