package dev.playground.classroom.discovery

import dev.playground.classroom.protocol.ClassroomProtocol

/** Onde um app de professor aceita conexões. */
data class TeacherEndpoint(val host: String, val port: Int = ClassroomProtocol.TCP_PORT, val teacherName: String? = null) {
    /** Endereço para mostrar e digitar: só o host quando a porta é a padrão. */
    val address: String get() = if (port == ClassroomProtocol.TCP_PORT) host else "$host:$port"

    companion object {
        /** Lê o que o aluno digitou: "192.168.0.10" ou "192.168.0.10:47811". Null se inválido. */
        fun parse(text: String): TeacherEndpoint? {
            val trimmed = text.trim()
            if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
            val host = trimmed.substringBeforeLast(':', trimmed)
            val port = if (':' in trimmed) trimmed.substringAfterLast(':').toIntOrNull() ?: return null
            else ClassroomProtocol.TCP_PORT
            if (host.isEmpty() || port !in 1..65_535) return null
            return TeacherEndpoint(host, port)
        }
    }
}
