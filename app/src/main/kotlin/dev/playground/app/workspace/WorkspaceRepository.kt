package dev.playground.app.workspace

/** Persistência do workspace. A UI nunca fala com o disco diretamente. */
interface WorkspaceRepository {
    fun load(): WorkspaceSnapshot
    fun writeFile(path: String, content: String)

    /** Cria um arquivo novo. Lança [java.nio.file.FileAlreadyExistsException] em vez de sobrescrever. */
    fun createFile(path: String, content: String)
    fun createFolder(path: String)
    fun rename(from: String, to: String)
    fun delete(path: String)
}

/** Implementação em memória, útil em testes e no futuro modo prova sem disco. */
class InMemoryWorkspaceRepository(initial: WorkspaceSnapshot = WorkspaceSnapshot()) : WorkspaceRepository {
    var snapshot: WorkspaceSnapshot = initial
        private set

    override fun load() = snapshot

    override fun writeFile(path: String, content: String) {
        snapshot = snapshot.copy(files = snapshot.files + (path to content))
    }

    override fun createFile(path: String, content: String) {
        if (path in snapshot.files) throw java.nio.file.FileAlreadyExistsException(path)
        writeFile(path, content)
    }

    override fun createFolder(path: String) {
        snapshot = snapshot.copy(folders = snapshot.folders + path)
    }

    override fun rename(from: String, to: String) {
        snapshot = WorkspaceOperations.rename(snapshot, from, to)
    }

    override fun delete(path: String) {
        snapshot = WorkspaceOperations.delete(snapshot, path)
    }
}
