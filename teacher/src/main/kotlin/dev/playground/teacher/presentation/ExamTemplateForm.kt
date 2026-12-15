package dev.playground.teacher.presentation

import dev.playground.classroom.teacher.ExamRegistry

/** Resultado da validação do formulário "Nova prova" / "Editar prova". Só texto e números. */
data class ExamTemplateFormResult(
    val titleError: String?,
    val durationError: String?,
    val filesError: String?,
    /** Minutos da prova com horário; nulo: sem horário. */
    val durationMinutes: Int?,
) {
    val canSave: Boolean get() = titleError == null && durationError == null && filesError == null
}

object ExamTemplateForm {
    const val EMPTY_TITLE = "O título da prova não pode ficar vazio."
    const val BAD_DURATION = "Entre 5 minutos e 6 horas."
    const val NO_FILES = "Escolha a pasta do enunciado."

    /**
     * Confere o formulário. [timed]: com horário (regra 2 da etapa 4); [minutesText] só vale quando [timed].
     * [hasFiles]: uma prova nova precisa de enunciado; editar uma já cadastrada mantém os arquivos.
     */
    fun validate(title: String, timed: Boolean, minutesText: String, hasFiles: Boolean): ExamTemplateFormResult {
        val titleError = EMPTY_TITLE.takeIf { title.isBlank() }
        val filesError = NO_FILES.takeIf { !hasFiles }
        if (!timed) return ExamTemplateFormResult(titleError, null, filesError, durationMinutes = null)
        val minutes = minutesText.trim().toIntOrNull()
        val valid = minutes != null && minutes in ExamRegistry.MIN_MINUTES..ExamRegistry.MAX_MINUTES
        return ExamTemplateFormResult(
            titleError = titleError,
            durationError = BAD_DURATION.takeIf { !valid },
            filesError = filesError,
            durationMinutes = minutes?.takeIf { valid },
        )
    }
}
