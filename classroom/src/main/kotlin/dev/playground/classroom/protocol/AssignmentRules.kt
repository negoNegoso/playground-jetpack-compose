package dev.playground.classroom.protocol

/**
 * Regras de segurança para enunciados vindos da rede: o aluno só aceita
 * caminhos relativos simples, de arquivos de texto, que qualquer sistema
 * (Windows, Mac, Linux) consiga gravar, sem sair da pasta do enunciado.
 *
 * Qualquer máquina da rede pode se passar por professor, então tudo que não
 * passar aqui é descartado em silêncio, antes de chegar perto do disco.
 */
object AssignmentRules {
    /** Soma dos caracteres de todos os arquivos de um enunciado. */
    const val MAX_TOTAL_CHARS = 500_000

    /** Arquivos por enunciado. */
    const val MAX_FILES = 50

    /** Tamanho do título (vira nome de pasta no aluno). */
    const val MAX_TITLE_CHARS = 80
    private const val MAX_SEGMENT_CHARS = 120
    private const val MAX_PATH_CHARS = 200

    /** Extensões que o professor pode enviar e que o playground do aluno abre. */
    val TEXT_EXTENSIONS: Set<String> = setOf("kt", "kts", "txt", "md", "json", "xml", "csv")

    private val FORBIDDEN_CHARS = setOf('<', '>', ':', '"', '|', '?', '*')
    private val RESERVED_NAMES = setOf("con", "prn", "aux", "nul") +
        (1..9).flatMap { listOf("com$it", "lpt$it") }

    /** Nomes que o Windows reserva para dispositivos ("con", "nul.kt", "COM1"...). */
    fun isReservedName(name: String): Boolean = name.substringBefore('.').lowercase() in RESERVED_NAMES

    /** Se a extensão de [path] está em [TEXT_EXTENSIONS]. */
    fun isTextFile(path: String): Boolean = path.substringAfterLast('/').substringAfterLast('.', "").lowercase() in TEXT_EXTENSIONS

    /** Caminho normalizado ("a/b.kt"), ou null se for perigoso, inválido ou não for de texto. */
    fun safePath(path: String): String? {
        val normalized = path.replace('\\', '/')
        if (normalized.startsWith("/")) return null
        val parts = normalized.split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.isEmpty() || !parts.all(::isSafeSegment)) return null
        return parts.joinToString("/").takeIf { it.length <= MAX_PATH_CHARS && isTextFile(it) }
    }

    private fun isSafeSegment(segment: String): Boolean =
        segment != ".." &&
            !segment.startsWith(".") &&
            segment.length <= MAX_SEGMENT_CHARS &&
            !segment.endsWith(".") && !segment.endsWith(" ") &&
            segment.none { it < ' ' || it in FORBIDDEN_CHARS } &&
            !isReservedName(segment)

    /**
     * Mantém só arquivos com caminho seguro, dentro dos limites, e que possam
     * existir juntos no disco: um arquivo e uma pasta com o mesmo nome, ou dois
     * nomes que só mudam maiúsculas (iguais no Windows e no Mac), ficam só com o primeiro.
     */
    fun sanitize(assignment: Assignment): Assignment {
        var total = 0
        val files = linkedMapOf<String, String>()
        val takenFiles = mutableSetOf<String>()
        val takenFolders = mutableMapOf<String, String>() // minúsculas -> como foi escrito
        for ((path, content) in assignment.files) {
            val safe = safePath(path) ?: continue
            if (files.size >= MAX_FILES || total + content.length > MAX_TOTAL_CHARS) break
            if (conflicts(safe, takenFiles, takenFolders)) continue
            total += content.length
            files[safe] = content
            takenFiles += safe.lowercase()
            folderPrefixes(safe).forEach { takenFolders[it.lowercase()] = it }
        }
        return Assignment(assignment.title.trim().take(MAX_TITLE_CHARS).ifEmpty { "enunciado" }, files)
    }

    private fun conflicts(path: String, takenFiles: Set<String>, takenFolders: Map<String, String>): Boolean {
        val lower = path.lowercase()
        if (lower in takenFiles || lower in takenFolders) return true
        return folderPrefixes(path).any { folder ->
            val key = folder.lowercase()
            key in takenFiles || (takenFolders[key] ?: folder) != folder
        }
    }

    /** "a/b/c.kt" -> ["a", "a/b"]. */
    private fun folderPrefixes(path: String): List<String> {
        val parts = path.split('/')
        return (1 until parts.size).map { parts.subList(0, it).joinToString("/") }
    }
}
