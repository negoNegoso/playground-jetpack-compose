package dev.playground.app.editor

import dev.playground.app.workspace.WorkspacePaths

/** Abas abertas no editor. Imutável: cada operação devolve um novo estado. */
data class EditorTabs(
    val open: List<String> = emptyList(),
    val active: String? = null,
) {
    fun open(path: String) = copy(open = if (path in open) open else open + path, active = path)

    fun close(path: String): EditorTabs {
        val index = open.indexOf(path)
        if (index < 0) return this
        val remaining = open - path
        val nextActive = if (active != path) active else remaining.getOrNull(index) ?: remaining.lastOrNull()
        return EditorTabs(remaining, nextActive)
    }

    /** Acompanha renomeação de arquivo ou de pasta que contenha abas abertas. */
    fun renamed(from: String, to: String): EditorTabs {
        fun move(path: String) = if (WorkspacePaths.isSameOrInside(path, from)) to + path.removePrefix(from) else path
        return EditorTabs(open.map(::move), active?.let(::move))
    }

    fun removedUnder(path: String): EditorTabs =
        open.filter { WorkspacePaths.isSameOrInside(it, path) }.fold(this) { tabs, tab -> tabs.close(tab) }
}
