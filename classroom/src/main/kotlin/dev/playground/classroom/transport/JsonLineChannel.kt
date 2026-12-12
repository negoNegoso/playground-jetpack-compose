package dev.playground.classroom.transport

import dev.playground.classroom.protocol.ClassroomProtocol
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.Closeable
import java.io.IOException
import java.net.Socket

/**
 * Uma mensagem JSON por linha sobre um socket TCP. Chamadas bloqueantes:
 * use a partir de Dispatchers.IO.
 */
class JsonLineChannel(private val socket: Socket) : Closeable {
    private val reader: BufferedReader = socket.getInputStream().bufferedReader(Charsets.UTF_8)
    private val writer: BufferedWriter = socket.getOutputStream().bufferedWriter(Charsets.UTF_8)
    private val writeLock = Any()

    val remoteAddress: String get() = socket.inetAddress?.hostAddress ?: "?"

    fun <T> send(serializer: SerializationStrategy<T>, message: T) =
        sendLine(ClassroomProtocol.json.encodeToString(serializer, message))

    /** Envia uma mensagem já codificada (o professor codifica uma vez para a turma toda). */
    fun sendLine(line: String) {
        synchronized(writeLock) {
            writer.write(line)
            writer.write('\n'.code)
            writer.flush()
        }
    }

    /** Próxima mensagem, ou null quando o outro lado fechou a conexão. */
    fun <T> receive(deserializer: DeserializationStrategy<T>): T? {
        val line = readLine() ?: return null
        return ClassroomProtocol.json.decodeFromString(deserializer, line)
    }

    private fun readLine(): String? {
        val builder = StringBuilder()
        while (true) {
            val c = reader.read()
            if (c == -1) return if (builder.isEmpty()) null else builder.toString()
            if (c == '\n'.code) return builder.toString()
            builder.append(c.toChar())
            if (builder.length > ClassroomProtocol.MAX_MESSAGE_CHARS) throw IOException("Mensagem grande demais")
        }
    }

    override fun close() {
        runCatching { socket.close() }
    }
}
