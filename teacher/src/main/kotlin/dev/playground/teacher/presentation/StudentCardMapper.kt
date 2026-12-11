package dev.playground.teacher.presentation

import dev.playground.classroom.protocol.CompileStatus
import dev.playground.classroom.teacher.StudentPresence
import dev.playground.designsystem.components.PillTone
import dev.playground.updater.AppVersion
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Converte a presença vinda da rede nos textos do card. */
class StudentCardMapper(private val zone: ZoneId = ZoneId.systemDefault()) {
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

    fun map(presence: StudentPresence, latestVersion: AppVersion? = null): StudentCardUiState {
        val version = AppVersion.parse(presence.machine.appVersion)
        val (statusText, tone) = statusOf(presence)
        return StudentCardUiState(
            id = presence.id,
            title = presence.machine.hostName,
            subtitle = listOfNotNull(
                presence.machine.userName,
                presence.machine.operatingSystem,
                presence.address,
                version?.let { "v$it" },
            ).joinToString(" · "),
            statusText = statusText,
            statusTone = tone,
            presenceText = presence.disconnectedAtMillis
                ?.let { "Saiu da rede às ${time(it)}" }
                ?: "Conectado desde ${time(presence.connectedAtMillis)}",
            isOnline = presence.isOnline,
            isOutdated = version != null && latestVersion != null && version < latestVersion,
            isHandRaised = presence.isHandRaised,
        )
    }

    private fun statusOf(presence: StudentPresence): Pair<String, PillTone> {
        if (!presence.isOnline) return "Fora da rede" to PillTone.Error
        val status = presence.status
        val project = status.project?.let { " · $it" }.orEmpty()
        return when (status.compile) {
            CompileStatus.Idle -> "Sem arquivo aberto" to PillTone.Neutral
            CompileStatus.Compiling -> "Compilando$project" to PillTone.Warning
            CompileStatus.Success -> "Compila$project" to PillTone.Success
            CompileStatus.Errors -> "${status.errorCount} erro${if (status.errorCount == 1) "" else "s"}$project" to PillTone.Error
            CompileStatus.MissingEntry -> "Falta fun App()$project" to PillTone.Warning
            CompileStatus.RuntimeError -> "Erro ao rodar$project" to PillTone.Error
        }
    }

    private fun time(millis: Long): String = timeFormat.format(Instant.ofEpochMilli(millis).atZone(zone))
}
