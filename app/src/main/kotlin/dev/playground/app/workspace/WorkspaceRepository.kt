package dev.playground.app.workspace

/** Persistência do workspace. A UI nunca fala com o disco diretamente. */
interface WorkspaceRepository {
    /** Lê todos os arquivos e pastas do workspace. */
    fun load(): WorkspaceSnapshot

    /** Grava [content] em [path], criando ou sobrescrevendo o arquivo. */
    fun writeFile(path: String, content: String)


    /** Cria um arquivo novo. Lança [java.nio.file.FileAlreadyExistsException] em vez de sobrescrever. */
    fun createFile(path: String, content: String)

    /** Cria a pasta [path] (e as pastas acima, se faltarem). */
    fun createFolder(path: String)

    /** Renomeia ou move um arquivo ou pasta, com tudo o que estiver dentro. */
    fun rename(from: String, to: String)

    /** Apaga o arquivo ou a pasta [path], com tudo o que estiver dentro. */
    fun delete(path: String)
}

/** Implementação em memória, útil em testes e no futuro modo prova sem disco. */
class InMemoryWorkspaceRepository(initial: WorkspaceSnapshot = WorkspaceSnapshot()) : WorkspaceRepository {
    /** Conteúdo atual, para os testes conferirem. */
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
