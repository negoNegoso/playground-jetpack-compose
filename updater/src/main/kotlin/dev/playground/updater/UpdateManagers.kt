package dev.playground.updater

import dev.playground.updater.install.Installer
import kotlinx.coroutines.CoroutineScope
import java.nio.file.Path

/** Monta o [UpdateManager] do app instalado nesta máquina (fábrica). */
object UpdateManagers {
    /**
     * Detecta sistema, versão (`-Dplayground.version`) e caminho do app instalado
     * (`jpackage.app-path`). Rodando pelo Gradle, a atualização fica desligada.
     */
    fun forThisMachine(app: AppId, downloadsDir: Path, scope: CoroutineScope): UpdateManager {
        val platform = Platform.current()
        val appPath = System.getProperty("jpackage.app-path")?.let(Path::of)
        val installer = platform?.let { Installer.forPlatform(it, appPath, ProcessHandle.current().pid()) }
            ?: Installer { dev.playground.updater.install.ManualInstaller.plan(it) }
        return UpdateManager(app, platform, AppVersion.current(), downloadsDir, installer, scope)
    }
}
