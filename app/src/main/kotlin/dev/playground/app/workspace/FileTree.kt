package dev.playground.app.workspace

import dev.playground.designsystem.components.TreeRow

/** Monta as linhas da árvore de arquivos do painel lateral. */
object FileTree {

    /** Pastas primeiro, depois arquivos, em ordem alfabética; filhos só aparecem se a pasta estiver aberta. */
    fun rows(snapshot: WorkspaceSnapshot, expanded: Set<String>): List<TreeRow> {
        val allFolders = snapshot.files.keys.fold(snapshot.folders) { acc, path -> WorkspaceOperations.withParents(acc, path) }
        val children: Map<String?, List<Pair<String, Boolean>>> =
            (allFolders.map { it to true } + snapshot.files.keys.map { it to false })
                .groupBy { (path, _) -> WorkspacePaths.parentOf(path) }

        fun visit(parent: String?, depth: Int): List<TreeRow> =
            children[parent].orEmpty()
                .sortedWith(compareBy({ !it.second }, { WorkspacePaths.nameOf(it.first).lowercase() }))
                .flatMap { (path, isFolder) ->
                    val open = isFolder && path in expanded
                    val row = TreeRow(path, WorkspacePaths.nameOf(path), depth, isFolder, open)
                    if (open) listOf(row) + visit(path, depth + 1) else listOf(row)
                }

        return visit(null, 0)
    }
}
