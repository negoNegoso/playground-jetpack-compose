package dev.playground.app.workspace

import dev.playground.app.workspace.WorkspacePaths.isSameOrInside

/** Operações puras sobre [WorkspaceSnapshot], compartilhadas pelo store e pelos repositórios. */
object WorkspaceOperations {

    /** Renomeia [from] para [to], levando junto tudo o que estiver dentro. */
    fun rename(snapshot: WorkspaceSnapshot, from: String, to: String): WorkspaceSnapshot {
        fun move(path: String) = if (isSameOrInside(path, from)) to + path.removePrefix(from) else path
        return WorkspaceSnapshot(
            files = snapshot.files.mapKeys { (path, _) -> move(path) },
            folders = snapshot.folders.map(::move).toSet(),
        )
    }

    /** Remove [path] e tudo o que estiver dentro. */
    fun delete(snapshot: WorkspaceSnapshot, path: String) = WorkspaceSnapshot(
        files = snapshot.files.filterKeys { !isSameOrInside(it, path) },
        folders = snapshot.folders.filterNot { isSameOrInside(it, path) }.toSet(),
    )

    /** Inclui as pastas ancestrais de [path] (criar "a/b/C.kt" cria "a" e "a/b"). */
    fun withParents(folders: Set<String>, path: String): Set<String> =
        folders + generateSequence(WorkspacePaths.parentOf(path)) { WorkspacePaths.parentOf(it) }
}
