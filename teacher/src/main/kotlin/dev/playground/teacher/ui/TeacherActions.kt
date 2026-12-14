package dev.playground.teacher.ui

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
    fun onExtendExam()
    fun onEndExam()

    /** Provas cadastradas: aplicar (começa uma prova nova) e duplicar. */
    fun onApplyExamTemplate(id: String)
    fun onDuplicateExamTemplate(id: String)

    /** Abre a tela do aluno (código ao vivo) e volta para a grade. */
    fun onOpenStudent(studentId: String)
    fun onCloseStudent()
}
