package dev.playground.updater

import dev.playground.updater.install.InstallPlan
import dev.playground.updater.install.Installer
import dev.playground.updater.signing.UpdateSignature
import dev.playground.updater.source.UpdateDownloader
import dev.playground.updater.source.UpdateSource
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.nio.file.Path

/** Situação da atualização, mostrada no rodapé dos apps. */
sealed interface UpdateState {
    /** Nada a fazer: sem versão nova ou ainda não procurou. */
    data object Idle : UpdateState

    /** Baixando [version] de [source] (internet ou professor); [progress] vai de 0 a 1. */
    data class Downloading(val version: AppVersion, val source: String, val progress: Float) : UpdateState

    /** Baixado e conferido: instala ao clicar em "Atualizar" ou ao fechar o app. */
    data class Ready(val version: AppVersion, val file: Path) : UpdateState

    /** O sistema exige instalação manual (ex.: Linux). */
    data class Manual(val version: AppVersion, val instructions: String) : UpdateState
}

/**
 * Atualização automática. Falhas (sem internet, professor caiu, hash errado, assinatura inválida)
 * só voltam ao estado anterior: nunca afetam o app nem o modo prova.
 *
 * Só baixa um instalador cuja entrada no manifesto foi assinada pela chave oficial ([signature]):
 * na rede da aula qualquer máquina pode se apresentar como professor.
 */
class UpdateManager(
    private val app: AppId,
    private val platform: Platform?,
    private val current: AppVersion?,
    private val downloadsDir: Path,
    private val installer: Installer,
    parentScope: CoroutineScope,
    private val downloader: UpdateDownloader = UpdateDownloader(),
    private val signature: UpdateSignature = UpdateSignature.Official,
) {
    private val scope = CoroutineScope(
        parentScope.coroutineContext + SupervisorJob(parentScope.coroutineContext[Job]) + CoroutineExceptionHandler { _, _ -> },
    )
    private val mutex = Mutex()
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)

    /** Estado atual, para a interface observar. */
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    /** Sem versão (rodando pelo Gradle) ou sistema desconhecido: não atualiza. */
    val isEnabled: Boolean get() = current != null && platform != null

    /** Procura na internet agora e depois a cada [intervalMillis]. */
    fun checkPeriodically(source: UpdateSource, intervalMillis: Long = 6 * 60 * 60 * 1000L) {
        if (!isEnabled) return
        scope.launch {
            while (isActive) {
                check(source)
                delay(intervalMillis)
            }
        }
    }

    /** Uma fonte (internet ou professor) avisou que pode ter versão nova. */
    fun offer(source: UpdateSource) {
        if (isEnabled) scope.launch { check(source) }
    }

    /**
     * Lê o manifesto de [source] e, se houver versão mais nova que a atual (ou que a já
     * baixada), baixa e confere o instalador. Uma verificação por vez; erro volta ao
     * estado anterior.
     */
    suspend fun check(source: UpdateSource) {
        if (!isEnabled) return
        mutex.withLock {
            val before = _state.value
            if (before is UpdateState.Downloading) return
            runCatching {
                val manifest = downloader.manifest(source)
                val version = manifest.appVersion ?: return
                val known = (before as? UpdateState.Ready)?.version ?: (before as? UpdateState.Manual)?.version ?: current!!
                if (version <= known) return
                val (name, file) = manifest.fileFor(app, platform!!) ?: return
                if (!signature.verify(manifest.version, name, file)) return
                _state.value = UpdateState.Downloading(version, source.label, 0f)
                val path = downloader.download(source, name, file, downloadsDir.resolve(version.toString()).resolve(name)) { progress ->
                    _state.value = UpdateState.Downloading(version, source.label, progress)
                }
                _state.value = when (val plan = installer.plan(path)) {
                    is InstallPlan.Automatic -> UpdateState.Ready(version, path)
                    is InstallPlan.Manual -> UpdateState.Manual(version, plan.instructions)
                }
            }.onFailure { _state.value = before }
        }
    }

    /**
     * Dispara a instalação. Devolve true quando o app deve fechar em seguida
     * (o instalador espera o app fechar para trocar os arquivos).
     */
    fun install(): Boolean {
        val ready = _state.value as? UpdateState.Ready ?: return false
        return runCatching {
            when (val plan = installer.plan(ready.file)) {
                is InstallPlan.Automatic -> plan.launch().let { true }
                is InstallPlan.Manual -> false.also { _state.value = UpdateState.Manual(ready.version, plan.instructions) }
            }
        }.getOrDefault(false)
    }
}
