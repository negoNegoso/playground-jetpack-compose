package dev.playground.updater.install

import java.nio.file.Files
import java.nio.file.Path

/**
 * Windows: o MSI é por usuário (não pede administrador). Um script espera o
 * app fechar, instala em silêncio por cima da versão atual e reabre o app.
 */
class WindowsMsiInstaller(
    private val appPath: Path,
    private val pid: Long,
    private val runner: ProcessRunner,
) : Installer {
    override fun plan(installer: Path): InstallPlan {
        val script = installer.resolveSibling("atualizar.cmd")
        Files.writeString(script, script(installer))
        return InstallPlan.Automatic { runner.start(listOf("cmd.exe", "/c", "start", "\"\"", "/min", script.toString())) }
    }

    internal fun script(installer: Path): String = """
        @echo off
        :esperar
        tasklist /FI "PID eq $pid" 2>nul | find "$pid" >nul && (timeout /t 1 /nobreak >nul & goto esperar)
        msiexec /i "$installer" /qn /norestart
        start "" "$appPath"
    """.trimIndent().replace("\n", "\r\n") + "\r\n"
}
