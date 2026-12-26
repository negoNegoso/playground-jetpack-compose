package dev.playground.teacher.update

import dev.playground.updater.AppId
import dev.playground.updater.AppVersion
import dev.playground.updater.Sha256
import dev.playground.updater.UpdateManifest
import dev.playground.updater.signing.UpdateSignature
import dev.playground.updater.source.UpdateDownloader
import dev.playground.updater.source.UpdateSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.readText

/** Situação da versão do playground guardada para distribuir na aula. */
sealed interface LibraryState {
    /** Nenhuma versão guardada. */
    data object Empty : LibraryState

    /** Baixando ou conferindo; [progress] de 0 a 1, ou null quando não dá para medir. */
    data class Working(val message: String, val progress: Float? = null) : LibraryState

    /** [version] pronta para os sistemas em [platforms]; [warning] avisa se faltou algum. */
    data class Ready(val version: AppVersion, val platforms: List<String>, val warning: String? = null) : LibraryState

    /** A última tentativa falhou; a versão anterior (se houver) continua guardada. */
    data class Failed(val message: String) : LibraryState
}

/**
 * Instaladores do playground do aluno guardados na máquina do professor, para
 * distribuir na aula sem internet. Vêm da internet (em casa) ou de uma pasta
 * baixada da release (pen drive). Só entram arquivos com SHA-256 conferido e
 * assinatura oficial ([signature]): o playground do aluno recusaria os outros.
 */
class StudentUpdateLibrary(
    private val root: Path,
    private val downloader: UpdateDownloader = UpdateDownloader(),
    private val signature: UpdateSignature = UpdateSignature.Official,
) {
    private val current: Path = root.resolve("atual")
    private val mutex = Mutex()
    private val _state = MutableStateFlow(load())

    /** Estado atual, para o painel de atualização. */
    val state: StateFlow<LibraryState> = _state.asStateFlow()

    /** Manifesto com só os instaladores de aluno que estão no disco. */
    fun manifest(): UpdateManifest? = runCatching {
        val manifest = UpdateManifest.decode(current.resolve(UpdateManifest.FILE_NAME).readText())
        manifest.copy(files = manifest.files.filterKeys { isStudentInstaller(it) && current.resolve(it).isRegularFile() })
    }.getOrNull()?.takeIf { it.files.isNotEmpty() && it.appVersion != null }

    /** Caminho de um instalador listado no manifesto (nunca fora da pasta). */
    fun file(name: String): Path? = manifest()?.files?.keys?.firstOrNull { it == name }?.let(current::resolve)

    /** Baixa da release os instaladores de aluno e troca a versão guardada só se todos conferirem. */
    suspend fun downloadFromInternet(source: UpdateSource = UpdateSource.internet()) = replace("Baixando da internet…") { staging ->
        val manifest = downloader.manifest(source)
        val wanted = manifest.files.filter { (name, file) -> isStudentInstaller(name) && signature.verify(manifest.version, name, file) }
        if (wanted.isEmpty()) throw IOException("A release não tem instaladores do playground com assinatura oficial")
        wanted.entries.forEachIndexed { index, (name, file) ->
            downloader.download(source, name, file, staging.resolve(name)) { progress ->
                _state.value = LibraryState.Working("Baixando $name", (index + progress) / wanted.size)
            }
        }
        manifest.copy(files = wanted)
    }

    /** Copia de [folder] (com o `atualizacao.json`) os instaladores de aluno cujo hash confere. */
    suspend fun importFolder(folder: Path) = replace("Conferindo os arquivos…") { staging ->
        val manifestFile = folder.resolve(UpdateManifest.FILE_NAME)
        if (!manifestFile.exists()) throw IOException("A pasta precisa ter o atualizacao.json da release")
        val manifest = UpdateManifest.decode(manifestFile.readText())
        val found = manifest.files.filter { (name, file) ->
            val path = folder.resolve(name)
            isStudentInstaller(name) && signature.verify(manifest.version, name, file) && path.isRegularFile() &&
                Files.size(path) == file.size && Sha256.of(path).equals(file.sha256, ignoreCase = true)
        }
        if (found.isEmpty()) throw IOException("Nenhum instalador do playground conferiu com o atualizacao.json e a assinatura oficial")
        found.keys.forEach { Files.copy(folder.resolve(it), staging.resolve(it), StandardCopyOption.REPLACE_EXISTING) }
        manifest.copy(files = found)
    }

    /** Monta a versão nova numa pasta à parte e só troca quando tudo deu certo. */
    private suspend fun replace(message: String, build: suspend (Path) -> UpdateManifest) = mutex.withLock {
        val before = _state.value
        _state.value = LibraryState.Working(message)
        val staging = root.resolve("novo")
        runCatching {
            withContext(Dispatchers.IO) {
                deleteRecursively(staging)
                Files.createDirectories(staging)
                val manifest = build(staging)
                Files.writeString(staging.resolve(UpdateManifest.FILE_NAME), manifest.encode())
                deleteRecursively(current)
                Files.move(staging, current)
            }
        }.fold(
            onSuccess = { _state.value = load() },
            onFailure = {
                runCatching { deleteRecursively(staging) }
                _state.value = LibraryState.Failed(it.message ?: "Não foi possível carregar a atualização")
                if (before is LibraryState.Ready) _state.value = before.copy(warning = it.message)
            },
        )
    }

    private fun load(): LibraryState {
        val manifest = manifest() ?: return LibraryState.Empty
        val platforms = manifest.files.keys.map { it.substringAfter('-').substringBeforeLast('.') }.sorted()
        return LibraryState.Ready(manifest.appVersion!!, platforms)
    }

    private fun isStudentInstaller(name: String) = name.startsWith(AppId.Student.fileName + "-") && '/' !in name && '\\' !in name

    private fun deleteRecursively(path: Path) {
        if (!path.exists()) return
        if (Files.isDirectory(path)) path.listDirectoryEntries().forEach(::deleteRecursively)
        Files.delete(path)
    }
}
