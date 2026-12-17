package dev.playground.teacher.ui

import dev.playground.classroom.teacher.ExamTarget
import dev.playground.teacher.presentation.ExamEditorState
import dev.playground.teacher.presentation.ExamPreviewUiState

/** Eventos da tela do professor, agrupados para não passar uma dúzia de lambdas soltos. */
interface TeacherActions {
    fun onShowNoticeChange(show: Boolean)
    fun onRefreshAddresses()
    fun onDismissStudent(studentId: String)
    fun onDownloadStudentUpdate()
    fun onImportStudentUpdate()
    fun onInstallSelfUpdate()

    /** [studentId] null: turma toda. */
    fun onSendAssignment(studentId: String?)
    fun onSendAnnouncement(text: String, studentId: String?)
    fun onLowerHand(studentId: String)

    /** Prova com horário ([timed]) ou sem horário, com a pasta do enunciado escolhida na hora. */
    fun onStartExam(timed: Boolean)
    fun onExtendExam(examId: String)
    fun onEndExam(examId: String)

    // Provas cadastradas: aplicar (começa uma prova nova) e duplicar.

    /** Aplica a prova cadastrada [id] para [target] (todos os conectados, um semestre ou computadores escolhidos). */
    fun onApplyExamTemplate(id: String, target: ExamTarget)
    fun onDuplicateExamTemplate(id: String)

    /** Carrega, fora da thread da tela, o estado do editor da prova cadastrada [id] (nulo: prova nova) e o entrega em [onLoaded]. */
    fun onOpenExamEditor(id: String?, onLoaded: (ExamEditorState) -> Unit)

    /** Carrega, fora da thread da tela, a prévia "como o aluno vê" da prova cadastrada [id] e a entrega em [onLoaded]. */
    fun onOpenExamPreview(id: String, onLoaded: (ExamPreviewUiState) -> Unit)

    /**
     * Salva a prova do editor; [onSaved] recebe o id quando der certo (aí o editor fecha e a prévia abre);
     * [onFailed] roda se não salvou.
     */
    fun onSaveExamTemplate(state: ExamEditorState, onFailed: () -> Unit, onSaved: (templateId: String) -> Unit)
    fun onSaveSemester(id: String?, name: String)
    fun onSetExamFilter(examId: String?)
    fun onChangeSemester(studentId: String, semesterId: String?)
    fun onRemoveSemester(id: String)

    /** Abre a tela do aluno (código ao vivo) e volta para a grade. */
    fun onOpenStudent(studentId: String)
    fun onCloseStudent()
}
