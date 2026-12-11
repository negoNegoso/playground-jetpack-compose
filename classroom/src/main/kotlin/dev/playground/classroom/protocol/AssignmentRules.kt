package dev.playground.classroom.protocol

/**
 * Regras de segurança para enunciados vindos da rede: o aluno só aceita
 * caminhos relativos simples, sem sair da pasta do enunciado.
 */
object AssignmentRules {
    const val MAX_TOTAL_CHARS = 500_000
    const val MAX_FILES = 50

    /** Caminho normalizado ("a/b.kt"), ou null se for perigoso ou inválido. */
    fun safePath(path: String): String? {
        val parts = path.replace('\\', '/').split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.isEmpty() || path.startsWith("/") || path.contains(':')) return null
        if (parts.any { it == ".." || it.startsWith(".") || it.any { c -> c < ' ' } }) return null
        return parts.joinToString("/")
    }

    /** Mantém só arquivos com caminho seguro, dentro dos limites. */
    fun sanitize(assignment: Assignment): Assignment {
        var total = 0
        val files = linkedMapOf<String, String>()
        for ((path, content) in assignment.files) {
            val safe = safePath(path) ?: continue
            if (files.size >= MAX_FILES || total + content.length > MAX_TOTAL_CHARS) break
            total += content.length
            files[safe] = content
        }
        return Assignment(assignment.title.trim().take(80).ifEmpty { "enunciado" }, files)
    }
}
