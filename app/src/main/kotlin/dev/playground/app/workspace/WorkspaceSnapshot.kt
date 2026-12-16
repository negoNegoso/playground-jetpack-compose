package dev.playground.app.workspace

import dev.playground.engine.dependencies.BuildScriptParser

/** Fotografia imutável do workspace: conteúdo de cada arquivo e pastas existentes. */
data class WorkspaceSnapshot(
    val files: Map<String, String> = emptyMap(),
    val folders: Set<String> = emptySet(),
) {
    /** Se [path] é um arquivo ou pasta existente (diferenciando maiúsculas). */
    fun exists(path: String): Boolean = path in files || path in folders

    /** No Windows e no Mac "Main.kt" e "main.kt" são o mesmo arquivo. */
    fun existsIgnoringCase(path: String): Boolean =
        files.keys.any { it.equals(path, ignoreCase = true) } || folders.any { it.equals(path, ignoreCase = true) }

    /**
     * Primeiro nome livre para uma pasta de 1º nível: [baseName], [baseName]-2, ...
     * A comparação ignora maiúsculas: no Windows e no Mac "Lista-1" e "lista-1" são a mesma pasta.
     */
    fun freeTopLevelName(baseName: String): String {
        val taken = (files.keys + folders).mapTo(mutableSetOf()) { it.substringBefore(WorkspacePaths.SEPARATOR).lowercase() }
        return generateSequence(1) { it + 1 }
            .map { if (it == 1) baseName else "$baseName-$it" }
            .first { it.lowercase() !in taken }
    }

    /** Se [path] é uma pasta. */
    fun isFolder(path: String): Boolean = path in folders

    /** Arquivos .kt do projeto que contém [path], com caminhos relativos à pasta do projeto. */
    fun projectSources(path: String): Map<String, String> {
        val project = WorkspacePaths.projectOf(path)
        return files
            .filterKeys { WorkspacePaths.isKotlinFile(it) && WorkspacePaths.projectOf(it) == project }
            .mapKeys { (key, _) -> if (project == null) key else key.removePrefix(project + WorkspacePaths.SEPARATOR) }
            .toSortedMap()
    }

    /** O `build.gradle.kts` da raiz do projeto que contém [path] (subpastas não valem), ou null. */
    fun buildScript(path: String): String? =
        files[WorkspacePaths.join(WorkspacePaths.projectOf(path), BuildScriptParser.FILE_NAME)]
}
