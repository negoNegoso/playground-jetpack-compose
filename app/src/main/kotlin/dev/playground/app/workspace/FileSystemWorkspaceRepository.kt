package dev.playground.app.workspace

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.moveTo
import kotlin.io.path.readText
import kotlin.io.path.relativeTo
import kotlin.io.path.walk
import kotlin.io.path.writeText

/** Guarda o workspace numa pasta do computador do aluno (ex.: ~/ComposePlayground). */
@OptIn(kotlin.io.path.ExperimentalPathApi::class)
class FileSystemWorkspaceRepository(private val root: Path) : WorkspaceRepository {

    init {
        root.createDirectories()
    }

    override fun load(): WorkspaceSnapshot {
        val entries = root.walk(kotlin.io.path.PathWalkOption.INCLUDE_DIRECTORIES)
            .filter { it != root && !isHidden(it) }
            .toList()
        return WorkspaceSnapshot(
            files = entries.filter { it.isRegularFile() && WorkspacePaths.isWorkspaceFile(it.toString()) }
                .mapNotNull { file -> readOrNull(file)?.let { relative(file) to it } }
                .toMap(),
            folders = entries.filter { it.isDirectory() }.map(::relative).toSet(),
        )
    }

    override fun writeFile(path: String, content: String) {
        resolve(path).also { it.parent.createDirectories() }.writeText(content)
    }

    override fun createFolder(path: String) {
        resolve(path).createDirectories()
    }

    override fun rename(from: String, to: String) {
        val target = resolve(to)
        target.parent.createDirectories()
        resolve(from).moveTo(target)
    }

    override fun delete(path: String) {
        val target = resolve(path)
        if (target.exists()) target.deleteRecursively()
    }

    /**
     * Um arquivo sem permissão ou enorme (ex.: um CSV de dados que o aluno largou
     * na pasta) fica de fora em vez de impedir o playground de abrir.
     */
    private fun readOrNull(file: Path): String? = runCatching {
        if (Files.size(file) > MAX_FILE_BYTES) null else file.readText()
    }.getOrNull()

    private companion object {
        const val MAX_FILE_BYTES = 1_000_000L
    }

    private fun relative(path: Path): String = path.relativeTo(root).joinToString(WorkspacePaths.SEPARATOR)

    private fun isHidden(path: Path): Boolean =
        path.relativeTo(root).any { it.toString().startsWith(".") } || Files.isHidden(path)

    /** Impede que um caminho escape da pasta do workspace. */
    private fun resolve(path: String): Path {
        val resolved = root.resolve(path.replace(WorkspacePaths.SEPARATOR, root.fileSystem.separator)).normalize()
        require(resolved.startsWith(root) && resolved != root) { "Caminho fora do workspace: $path" }
        return resolved
    }
}
