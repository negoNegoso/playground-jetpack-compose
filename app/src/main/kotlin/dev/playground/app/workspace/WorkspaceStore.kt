package dev.playground.app.workspace

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Fonte da verdade dos arquivos. Mantém tudo em memória (resposta imediata ao
 * digitar) e grava no [repository] em segundo plano.
 *
 * No app, [scope] precisa viver mais que a tela ([dev.playground.app.crash.saveScope]): um erro não tratado
 * na janela cancela o escopo dela, e as gravações pendentes iam junto.
 */
class WorkspaceStore(
    private val repository: WorkspaceRepository,
    private val scope: CoroutineScope,
    /** Uma thread só: operações no disco acontecem na mesma ordem em que foram pedidas. */
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
    private val saveDelayMillis: Long = 300,
    /**
     * Prazo máximo de um arquivo só na memória. Quem digita sem pausa adiaria a gravação para sempre, e um
     * app encerrado à força (sem tempo de gravar nada) perderia tudo o que foi digitado desde a última pausa.
     */
    private val maxSaveDelayMillis: Long = 2_000,
) {
    /** Se nem listar a pasta der certo, o playground abre vazio (regra: sempre abre). */
    private val _snapshot = MutableStateFlow(runCatching { repository.load() }.getOrElse { WorkspaceSnapshot() })

    /** Estado atual do workspace, já com o que ainda não foi gravado em disco. */
    val snapshot: StateFlow<WorkspaceSnapshot> = _snapshot.asStateFlow()

    /** Gravações esperando a pausa. Mapa concorrente: [flushAll] também roda ao encerrar o app, em outra thread. */
    private val pendingSaves = ConcurrentHashMap<String, Job>()

    /** Gravação pelo prazo máximo de cada arquivo com mudança ainda só na memória (não é adiada a cada tecla). */
    private val deadlines = ConcurrentHashMap<String, Job>()

    /** Uma gravação no disco por vez: a de emergência (app encerrando) roda em outra thread. */
    private val writeLock = Any()

    /** Pastas só para leitura (prova que terminou): nada dentro delas muda. */
    private val lockedFolders = MutableStateFlow<Set<String>>(emptySet())

    private val _readOnlyFolders = MutableStateFlow<Set<String>>(emptySet())

    /**
     * Pastas que o editor mostra só para leitura: as travadas e as de respostas da prova (essas o
     * app ainda escreve, pela caixa de resposta; só o editor não).
     */
    val readOnlyFolders: StateFlow<Set<String>> = _readOnlyFolders.asStateFlow()

    /** Tranca [folder] e tudo dentro dele contra edição, criação, renomeação e exclusão. */
    fun lockFolder(folder: String) = lockFolders(listOf(folder))

    /** Tranca todas as [folders] (as pastas de uma prova que terminou), como [lockFolder]. */
    fun lockFolders(folders: Collection<String>) {
        lockedFolders.update { it + folders }
        _readOnlyFolders.update { it + folders }
    }

    /**
     * Estrutura travada da prova em andamento: as pastas da prova e os `questao-N.md`. Nenhum deles (nem pasta
     * que os contenha) pode ser renomeado ou apagado, senão some da entrega; o conteúdo continua editável.
     */
    private val structure = MutableStateFlow<Set<String>>(emptySet())

    /** Trava a estrutura de [paths] (pastas e respostas da prova) contra renomear e apagar, como em [structure]. */
    fun protectStructure(paths: Collection<String>) {
        structure.update { it + paths }
    }

    /** Se mexer em [path] leva junto algum item da estrutura travada (ele mesmo ou algo dentro dele). */
    private fun touchesStructure(path: String): Boolean = structure.value.any { WorkspacePaths.isSameOrInside(it, path) }

    /** O editor mostra [folder] só para leitura, mas o app continua escrevendo nela com [updateFile]. */
    fun markReadOnlyInEditor(folder: String) {
        _readOnlyFolders.update { it + folder }
    }

    /** Se o editor deve mostrar [path] só para leitura. */
    fun isReadOnly(path: String): Boolean = _readOnlyFolders.value.any { WorkspacePaths.isSameOrInside(path, it) }

    private fun isLocked(path: String): Boolean = lockedFolders.value.any { WorkspacePaths.isSameOrInside(path, it) }

    private val _writeFailures = MutableSharedFlow<Throwable>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** Gravações que o disco recusou: o conteúdo segue na memória, mas o aluno precisa saber. */
    val writeFailures: SharedFlow<Throwable> = _writeFailures.asSharedFlow()

    /** Atualiza a memória na hora e grava em disco depois de uma pausa (uma gravação por arquivo). */
    fun updateFile(path: String, content: String) {
        if (isLocked(path)) return
        val current = _snapshot.value.files
        // Arquivo que saiu da memória (ex.: criação recusada) nunca é gravado por cima.
        if (path !in current || current[path] == content) return
        _snapshot.update { it.copy(files = it.files + (path to content)) }
        lateinit var save: Job
        save = scope.launch(ioDispatcher, start = CoroutineStart.LAZY) {
            delay(saveDelayMillis)
            synchronized(writeLock) {
                // Outra tecla (ou o flush) já tomou o lugar desta gravação: quem está na fila grava.
                if (pendingSaves[path] !== save) return@synchronized
                writeLatest(path)
                // Gravado: sai da fila, para o app que fecha não reescrever o que já está no disco.
                pendingSaves.remove(path, save)
                deadlines.remove(path)?.cancel()
            }
        }
        // Troca numa operação só: a gravação de emergência (outra thread) nunca vê o arquivo fora da fila.
        pendingSaves.put(path, save)?.cancel()
        save.start()
        deadlines.computeIfAbsent(path) {
            scope.launch(ioDispatcher) {
                delay(maxSaveDelayMillis)
                deadlines.remove(path)
                // O texto mais novo, não o desta tecla: a pausa ainda grava o que vier depois.
                writeLatest(path)
            }
        }
    }

    /** Cria arquivo (e pastas ancestrais). Retorna mensagem de erro ou null. */
    fun createFile(path: String, content: String = ""): String? {
        if (isLocked(path)) return LOCKED_MESSAGE
        if (_snapshot.value.existsIgnoringCase(path)) return "Já existe um item com esse nome."
        _snapshot.update {
            it.copy(files = it.files + (path to content), folders = WorkspaceOperations.withParents(it.folders, path))
        }
        scope.launch(ioDispatcher) {
            runCatching { repository.createFile(path, content) }.onFailure { error ->
                // Já existia no disco (a memória não sabia): tira da memória para nunca sobrescrever.
                if (error is java.nio.file.FileAlreadyExistsException) {
                    _snapshot.update { it.copy(files = it.files - path) }
                }
                _writeFailures.tryEmit(error)
            }
        }
        return null
    }

    /** Cria pasta (e pastas ancestrais). Retorna mensagem de erro ou null. */
    fun createFolder(path: String): String? {
        if (isLocked(path)) return LOCKED_MESSAGE
        if (_snapshot.value.existsIgnoringCase(path)) return "Já existe um item com esse nome."
        _snapshot.update { it.copy(folders = WorkspaceOperations.withParents(it.folders + path, path)) }
        persist { createFolder(path) }
        return null
    }

    /**
     * Renomeia arquivo ou pasta. Retorna mensagem de erro ou null. Se o disco recusar
     * por já existir o destino, desfaz na memória para nunca gravar por cima.
     */
    fun rename(from: String, to: String): String? {
        if (from == to) return null
        if (isLocked(from) || isLocked(to)) return LOCKED_MESSAGE
        if (touchesStructure(from)) return EXAM_STRUCTURE_MESSAGE
        val sameItem = from.equals(to, ignoreCase = true) // só trocando maiúsculas
        val snapshot = _snapshot.value
        // Só maiúsculas: pula a checagem sem maiúsculas, mas nunca por cima de outro item com o nome exato.
        if (snapshot.exists(to) || (!sameItem && snapshot.existsIgnoringCase(to))) return "Já existe um item com esse nome."
        flushPendingUnder(from)
        _snapshot.update { WorkspaceOperations.rename(it, from, to) }
        scope.launch(ioDispatcher) {
            runCatching { repository.rename(from, to) }.onFailure { error ->
                // O disco recusou (ex.: arquivo que a memória não conhecia): volta atrás para nunca gravar por cima.
                if (error is java.nio.file.FileAlreadyExistsException) _snapshot.update { WorkspaceOperations.rename(it, to, from) }
                _writeFailures.tryEmit(error)
            }
        }
        return null
    }

    /** Apaga arquivo ou pasta. Retorna mensagem de erro (pasta trancada, estrutura da prova) ou null. */
    fun delete(path: String): String? {
        if (isLocked(path)) return LOCKED_MESSAGE
        if (touchesStructure(path)) return EXAM_STRUCTURE_MESSAGE
        cancelPendingUnder(path)
        _snapshot.update { WorkspaceOperations.delete(it, path) }
        persist { delete(path) }
        return null
    }

    /** Grava agora tudo que ainda está esperando (antes de fechar para atualizar). */
    fun flushAll() = flushPendingUnder("")

    private fun persist(action: WorkspaceRepository.() -> Unit) {
        scope.launch(ioDispatcher) { safely(action) }
    }

    /**
     * Erro de disco (nome que o sistema recusa, disco cheio, permissão) nunca
     * derruba o app: o escopo vem da tela, que fecharia a janela. O conteúdo
     * continua na memória e o aluno pode exportar.
     */
    private fun safely(action: WorkspaceRepository.() -> Unit) {
        runCatching { repository.action() }.onFailure { _writeFailures.tryEmit(it) }
    }

    /** Grava já o que estava pendente antes de mover, para não perder digitação. */
    private fun flushPendingUnder(folder: String) {
        pendingSaves.keys.filter { folder.isEmpty() || WorkspacePaths.isSameOrInside(it, folder) }.toList().forEach { path ->
            // Na trava: se a gravação da pausa já tirou o arquivo da fila, ela também já terminou de gravar.
            synchronized(writeLock) {
                pendingSaves.remove(path)?.cancel() ?: return@synchronized
                deadlines.remove(path)?.cancel()
                writeLatest(path)
            }
        }
    }

    /**
     * Grava o texto mais novo de [path], se o arquivo ainda existe. Uma gravação por vez ([writeLock], reentrante):
     * ao encerrar o app, a gravação de emergência roda em outra thread junto com a da pausa.
     */
    private fun writeLatest(path: String) = synchronized(writeLock) {
        _snapshot.value.files[path]?.let { latest -> safely { writeFile(path, latest) } }
    }

    private fun cancelPendingUnder(folder: String) {
        pendingSaves.keys.filter { WorkspacePaths.isSameOrInside(it, folder) }.forEach { pendingSaves.remove(it)?.cancel() }
        deadlines.keys.filter { WorkspacePaths.isSameOrInside(it, folder) }.forEach { deadlines.remove(it)?.cancel() }
    }
}

/** Mensagem para quem tenta mudar uma pasta só para leitura. */
const val LOCKED_MESSAGE = "Esta pasta é só para leitura: a prova já terminou."

/** Mensagem para quem tenta renomear ou apagar pela árvore uma pasta ou resposta da prova em andamento. */
const val EXAM_STRUCTURE_MESSAGE = "As pastas e respostas da prova não podem ser renomeadas nem apagadas."
