package dev.playground.updater.install

import dev.playground.updater.Platform
import java.nio.file.Path

/** O que fazer com um instalador já baixado e conferido. */
sealed interface InstallPlan {
    /** O app pode fechar: [launch] dispara um processo que instala e reabre o app. */
    class Automatic(val launch: () -> Unit) : InstallPlan

    /** Instalação depende do usuário (ex.: .deb pede senha de administrador). */
    data class Manual(val file: Path, val instructions: String) : InstallPlan
}

/** Estratégia de instalação por sistema. */
fun interface Installer {
    /** Decide como instalar o arquivo [installer] já conferido. */
    fun plan(installer: Path): InstallPlan

    companion object {
        /**
         * [appPath] vem de jpackage.app-path (o executável instalado). Sem ele
         * (rodando pelo Gradle), não há o que substituir: a instalação vira manual.
         */
        fun forPlatform(platform: Platform, appPath: Path?, pid: Long, runner: ProcessRunner = ProcessRunner.System): Installer =
            when {
                appPath == null -> Installer { ManualInstaller.plan(it) }
                platform == Platform.Windows -> WindowsMsiInstaller(appPath, pid, runner)
                platform == Platform.Linux -> Installer { ManualInstaller.plan(it) }
                else -> MacDmgInstaller(appPath, pid, runner)
            }
    }
}

/** Inicia um processo que continua vivo depois que o app fecha. */
fun interface ProcessRunner {
    /** Inicia [command] sem esperar e sem prender a saída. */
    fun start(command: List<String>)

    companion object {
        val System = ProcessRunner { command ->
            ProcessBuilder(command).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
        }
    }
}

/** Instalação feita pelo usuário: devolve o arquivo e o que fazer com ele. */
object ManualInstaller {
    /** Instruções para [file]: comando `apt` para .deb, abrir o arquivo nos outros casos. */
    fun plan(file: Path): InstallPlan = InstallPlan.Manual(
        file,
        when {
            file.toString().endsWith(".deb") -> "Instale com: sudo apt install \"$file\""
            else -> "Abra o arquivo para instalar: $file"
        },
    )
}
