package dev.playground.classroom.machine

import dev.playground.classroom.protocol.MachineInfo
import java.net.InetAddress

/** Identifica o terminal do aluno sem pedir nada a ele. Nunca lança exceção. */
object MachineInfoProvider {
    /** Dados desta máquina; nome do computador cai para "computador-desconhecido" se o sistema não informar. */
    fun current(appVersion: String? = null, platform: String? = null): MachineInfo = MachineInfo(
        hostName = hostName(),
        userName = System.getProperty("user.name").orEmpty().ifBlank { "?" },
        operatingSystem = "${System.getProperty("os.name").orEmpty()} ${System.getProperty("os.version").orEmpty()}".trim(),
        appVersion = appVersion,
        platform = platform,
    )

    private fun hostName(): String =
        System.getenv("COMPUTERNAME")?.takeIf { it.isNotBlank() }
            ?: System.getenv("HOSTNAME")?.takeIf { it.isNotBlank() }
            ?: runCatching { InetAddress.getLocalHost().hostName }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: "computador-desconhecido"
}
