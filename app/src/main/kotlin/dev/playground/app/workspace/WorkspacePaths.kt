package dev.playground.app.workspace

import dev.playground.classroom.protocol.AssignmentRules

/**
 * Caminhos do workspace são sempre relativos à raiz e usam "/" (ex.: "aula1/telas/Home.kt"),
 * independentemente do sistema operacional.
 */
object WorkspacePaths {
    /** Separador dos caminhos do workspace, em qualquer sistema. */
    const val SEPARATOR = "/"
    private const val KOTLIN_EXTENSION = ".kt"
    private val INVALID_CHARS = Regex("""[\\/:*?"<>|]""")

    /** [name] dentro de [parent]; sem pai, fica na raiz. */
    fun join(parent: String?, name: String): String =
        if (parent.isNullOrEmpty()) name else "$parent$SEPARATOR$name"

    /** Pasta que contém [path], ou null na raiz. */
    fun parentOf(path: String): String? = path.substringBeforeLast(SEPARATOR, "").ifEmpty { null }

    /** Último trecho do caminho (nome do arquivo ou da pasta). */
    fun nameOf(path: String): String = path.substringAfterLast(SEPARATOR)

    /** Projeto = primeira pasta do caminho. Arquivos soltos na raiz formam o projeto raiz (null). */
    fun projectOf(path: String): String? = path.substringBefore(SEPARATOR, "").ifEmpty { null }

    /** Se [path] é [folder] ou está dentro dele (não confunde "aula1" com "aula10"). */
    fun isSameOrInside(path: String, folder: String): Boolean =
        path == folder || path.startsWith(folder + SEPARATOR)

    /** Nome de pasta a partir de um título: "Lista 1 — Navegação" vira "lista-1-navegacao". */
    fun slugOf(title: String): String =
        java.text.Normalizer.normalize(title, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(40)
            .trimEnd('-')
            .ifEmpty { "enunciado" }
            .let { if (AssignmentRules.isReservedName(it)) "enunciado-$it" else it }

    /** Se [path] é um arquivo .kt. */
    fun isKotlinFile(path: String): Boolean = path.endsWith(KOTLIN_EXTENSION)

    /** Arquivos que o workspace guarda: .kt e os de texto que um enunciado do professor pode trazer. */
    fun isWorkspaceFile(path: String): Boolean = isKotlinFile(path) || AssignmentRules.isTextFile(path)

    /** Nome de arquivo digitado pelo aluno: mantém extensões de texto aceitas (.md, .txt...), senão vira .kt. */
    fun asWorkspaceFileName(name: String): String = if (isWorkspaceFile(name)) name else asKotlinFileName(name)

    /** Garante a extensão .kt em nomes de arquivo digitados pelo aluno. */
    fun asKotlinFileName(name: String): String =
        if (name.endsWith(KOTLIN_EXTENSION)) name else name + KOTLIN_EXTENSION

    /** Retorna a mensagem de erro, ou null se o nome for válido. */
    fun validateName(name: String): String? = when {
        name.isBlank() -> "O nome não pode ficar vazio."
        name.startsWith(".") -> "O nome não pode começar com ponto."
        INVALID_CHARS.containsMatchIn(name) -> "O nome não pode ter \\ / : * ? \" < > |"
        else -> null
    }
}
