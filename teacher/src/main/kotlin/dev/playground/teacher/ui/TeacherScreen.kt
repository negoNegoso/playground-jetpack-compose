package dev.playground.teacher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.playground.classroom.teacher.ExamTarget
import dev.playground.classroom.teacher.Semester
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.ButtonSize
import dev.playground.designsystem.components.ExamBar
import dev.playground.designsystem.components.ExamBarUiState
import dev.playground.designsystem.components.ExamFilterRow
import dev.playground.designsystem.components.OfflineBanner
import dev.playground.designsystem.components.PanelCard
import dev.playground.designsystem.components.PanelHeader
import dev.playground.designsystem.components.PrimaryButton
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.designsystem.components.StudentCardActions
import dev.playground.designsystem.components.StudentCardUiState
import dev.playground.teacher.presentation.ExamTemplateRow
import dev.playground.teacher.presentation.TeacherUiState
import dev.playground.teacher.ui.components.AnnouncementDialog
import dev.playground.teacher.ui.components.ApplyExamDialog
import dev.playground.teacher.ui.components.ConnectionPanel
import dev.playground.teacher.ui.components.ExamTemplateDialog
import dev.playground.teacher.ui.components.ExamTemplatesPanel
import dev.playground.teacher.ui.components.SemesterNameDialog
import dev.playground.teacher.ui.components.SemesterPickerDialog
import dev.playground.teacher.ui.components.SemestersPanel
import dev.playground.teacher.ui.components.StudentGrid
import dev.playground.teacher.ui.components.TeacherTopBar
import java.nio.file.Path

/** Para quem vai o aviso que está sendo escrito: turma toda ou um aluno. */
private data class AnnouncementTarget(val studentId: String?, val label: String)

/** Semestre em edição no diálogo: [id] nulo é um semestre novo. */
private data class SemesterEditing(val id: String?, val name: String)

/** Prova em edição no diálogo: [id] nulo é uma prova nova. */
private data class ExamEditing(val id: String?, val title: String, val durationMinutes: Int?)

/** Tela do professor: só desenha [state] e repassa eventos para [actions]. */
@Composable
fun TeacherScreen(
    state: TeacherUiState,
    exams: List<ExamBarUiState>,
    examTemplates: List<ExamTemplateRow> = emptyList(),
    semesters: List<Semester> = emptyList(),
    examFilter: String? = null,
    actions: TeacherActions,
) {
    val spacing = AcademicTheme.spacing
    var announcementTarget by remember { mutableStateOf<AnnouncementTarget?>(null) }
    var examEditing by remember { mutableStateOf<ExamEditing?>(null) }
    var examFolder by remember { mutableStateOf<Path?>(null) }
    var semesterEditing by remember { mutableStateOf<SemesterEditing?>(null) }
    var semesterStudent by remember { mutableStateOf<String?>(null) }
    var applyingId by remember { mutableStateOf<String?>(null) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column {
            TeacherTopBar(
                onlineCount = state.onlineCount,
                offlineCount = state.offlineCount,
                raisedHandsCount = state.raisedHandsCount,
                notice = state.notice,
                selfUpdate = state.selfUpdate,
                onInstallSelfUpdate = actions::onInstallSelfUpdate,
            )
            Row(
                Modifier.weight(1f).padding(spacing.gutter),
                horizontalArrangement = Arrangement.spacedBy(spacing.gutter),
            ) {
                PanelCard(Modifier.width(AcademicSizes.teacherSidePanelWidth).fillMaxHeight()) {
                    ConnectionPanel(
                        server = state.server,
                        showMonitoringNotice = state.showMonitoringNotice,
                        onShowNoticeChange = actions::onShowNoticeChange,
                        onRefreshAddresses = actions::onRefreshAddresses,
                        studentUpdate = state.studentUpdate,
                        onDownloadUpdate = actions::onDownloadStudentUpdate,
                        onImportUpdate = actions::onImportStudentUpdate,
                    )
                }
                val detail = state.detail
                if (detail != null) {
                    PanelCard(Modifier.weight(1f).fillMaxHeight()) {
                        StudentDetailScreen(detail, onBack = actions::onCloseStudent)
                    }
                } else PanelCard(Modifier.weight(1f).fillMaxHeight()) {
                    PanelHeader("Computadores dos alunos") {
                        SecondaryButton(
                            onClick = { announcementTarget = AnnouncementTarget(null, "a turma") },
                            size = ButtonSize.Small,
                        ) { Text("Aviso para a turma…", style = MaterialTheme.typography.labelMedium) }
                        SecondaryButton(onClick = { actions.onStartExam(timed = false) }, size = ButtonSize.Small) {
                            Text("Prova sem horário…", style = MaterialTheme.typography.labelMedium)
                        }
                        SecondaryButton(onClick = { actions.onStartExam(timed = true) }, size = ButtonSize.Small) {
                            Text("Prova com horário…", style = MaterialTheme.typography.labelMedium)
                        }
                        PrimaryButton(onClick = { actions.onSendAssignment(null) }, size = ButtonSize.Small) {
                            Text("Enviar enunciado…", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    exams.forEach { bar ->
                        ExamBar(
                            state = bar,
                            onExtend = { actions.onExtendExam(bar.examId) },
                            onEnd = { actions.onEndExam(bar.examId) },
                            modifier = Modifier.padding(top = spacing.stackMd),
                        )
                    }
                    ExamTemplatesPanel(
                        rows = examTemplates,
                        onApply = { id ->
                            if (semesters.isEmpty() && state.examComputers.isEmpty()) {
                                actions.onApplyExamTemplate(id, ExamTarget.AllFree)
                            } else {
                                applyingId = id
                            }
                        },
                        onEdit = { id ->
                            examTemplates.firstOrNull { it.id == id }?.let {
                                examFolder = null
                                examEditing = ExamEditing(it.id, it.title, it.durationMinutes)
                            }
                        },
                        onDuplicate = actions::onDuplicateExamTemplate,
                        onNew = {
                            examFolder = null
                            examEditing = ExamEditing(null, "", null)
                        },
                        modifier = Modifier.padding(horizontal = spacing.stackMd, vertical = spacing.stackMd),
                    )
                    SemestersPanel(
                        semesters = semesters,
                        onNew = { semesterEditing = SemesterEditing(null, "") },
                        onRename = { id -> semesters.firstOrNull { it.id == id }?.let { semesterEditing = SemesterEditing(it.id, it.name) } },
                        onRemove = actions::onRemoveSemester,
                        modifier = Modifier.padding(horizontal = spacing.stackMd, vertical = spacing.stackMd),
                    )
                    if (state.offlineCount > 0) OfflineBanner(state.offlineCount, Modifier.padding(spacing.stackMd))
                    if (exams.isNotEmpty()) {
                        ExamFilterRow(
                            exams = exams,
                            selectedExamId = examFilter,
                            onSelect = actions::onSetExamFilter,
                            modifier = Modifier.padding(horizontal = spacing.stackMd, vertical = spacing.stackSm),
                        )
                    }
                    StudentGrid(
                        students = state.students,
                        actionsFor = { student ->
                            cardActions(
                                student,
                                actions,
                                openAnnouncement = { announcementTarget = it },
                                openSemester = { semesterStudent = it },
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    applyingId?.let { id ->
        ApplyExamDialog(
            examTitle = examTemplates.firstOrNull { it.id == id }?.title.orEmpty(),
            semesters = semesters,
            computers = state.examComputers,
            onApply = { actions.onApplyExamTemplate(id, it) },
            onDismiss = { applyingId = null },
        )
    }

    semesterStudent?.let { studentId ->
        SemesterPickerDialog(
            semesters = semesters,
            onPick = { actions.onChangeSemester(studentId, it) },
            onDismiss = { semesterStudent = null },
        )
    }

    semesterEditing?.let { editing ->
        SemesterNameDialog(
            isNew = editing.id == null,
            initialName = editing.name,
            onSave = { actions.onSaveSemester(editing.id, it) },
            onDismiss = { semesterEditing = null },
        )
    }

    examEditing?.let { editing ->
        ExamTemplateDialog(
            isNew = editing.id == null,
            initialTitle = editing.title,
            initialDurationMinutes = editing.durationMinutes,
            folderName = examFolder?.fileName?.toString(),
            onPickFolder = { actions.onPickExamFolder()?.let { examFolder = it } },
            onSave = { draft -> actions.onSaveExamTemplate(editing.id, draft.title, draft.durationMinutes, examFolder) },
            onDismiss = { examEditing = null },
        )
    }

    announcementTarget?.let { target ->
        AnnouncementDialog(
            recipient = target.label,
            onSend = { actions.onSendAnnouncement(it, target.studentId) },
            onDismiss = { announcementTarget = null },
        )
    }
}

private fun cardActions(
    student: StudentCardUiState,
    actions: TeacherActions,
    openAnnouncement: (AnnouncementTarget) -> Unit,
    openSemester: (String) -> Unit,
) = object : StudentCardActions {
    override fun onChangeSemester() = openSemester(student.id)
    override fun onDismiss() = actions.onDismissStudent(student.id)
    override fun onLowerHand() = actions.onLowerHand(student.id)
    override fun onSendAnnouncement() = openAnnouncement(AnnouncementTarget(student.id, student.title))
    override fun onSendAssignment() = actions.onSendAssignment(student.id)
    override fun onOpen() = actions.onOpenStudent(student.id)
}
