package dev.playground.teacher.ui

import dev.playground.classroom.teacher.ExamTarget
import java.nio.file.Path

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

    /** Provas cadastradas: aplicar (começa uma prova nova) e duplicar. */
    /** Aplica a prova cadastrada [id] para [target] (todos os livres ou um semestre). */
    fun onApplyExamTemplate(id: String, target: ExamTarget)
    fun onDuplicateExamTemplate(id: String)
    /** Abre o seletor de pasta do enunciado; nulo se o professor cancelar. */
    fun onPickExamFolder(): Path?
    fun onSaveExamTemplate(id: String?, title: String, durationMinutes: Int?, folder: Path?)
    fun onSaveSemester(id: String?, name: String)
    fun onSetExamFilter(examId: String?)
    fun onChangeSemester(studentId: String, semesterId: String?)
    fun onRemoveSemester(id: String)

    /** Abre a tela do aluno (código ao vivo) e volta para a grade. */
    fun onOpenStudent(studentId: String)
    fun onCloseStudent()
}
