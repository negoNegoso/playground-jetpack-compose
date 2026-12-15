package dev.playground.classroom.protocol

/**
 * Limites do código ao vivo, aplicados pelo aluno antes de enviar e pelo
 * professor ao receber (não confia em quem mandou).
 */
object LiveCodeRules {
    /** Problemas do compilador enviados por vez. */
    const val MAX_DIAGNOSTICS = 200

    /** Tamanho de cada mensagem de problema. */
    const val MAX_DIAGNOSTIC_CHARS = 500

    /** Projeto grande demais vira só o arquivo ativo (cortado no limite). */
    fun fit(code: LiveCode): LiveCode {
        val withinLimits = code.files.size <= AssignmentRules.MAX_FILES &&
            code.files.values.sumOf { it.length.toLong() } <= AssignmentRules.MAX_TOTAL_CHARS
        val files = if (withinLimits) {
            code.files
        } else {
            val active = code.activeFile?.let { name -> code.files[name]?.let { name to it } }
            active?.let { (name, content) -> mapOf(name to content.take(AssignmentRules.MAX_TOTAL_CHARS)) }.orEmpty()
        }
        val diagnostics = code.diagnostics.take(MAX_DIAGNOSTICS).map { it.copy(message = it.message.take(MAX_DIAGNOSTIC_CHARS)) }
        return code.copy(files = files, diagnostics = diagnostics)
    }
}
