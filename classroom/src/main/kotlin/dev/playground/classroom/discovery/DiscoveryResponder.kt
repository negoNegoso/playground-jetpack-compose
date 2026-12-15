package dev.playground.classroom.discovery

import dev.playground.classroom.protocol.ClassroomProtocol
import dev.playground.classroom.protocol.DiscoveryRequest
import dev.playground.classroom.protocol.DiscoveryResponse
import java.io.Closeable
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.SocketException

/** Lado do professor: responde às perguntas de descoberta dos alunos. Bloqueante, rode em Dispatchers.IO. */
class DiscoveryResponder(private val teacherName: String, private val tcpPort: Int, port: Int) : Closeable {
    private val socket = DatagramSocket(null).apply {
        reuseAddress = true
        bind(InetSocketAddress(port))
    }

    /** Porta UDP em uso (útil quando o teste pede a porta 0). */
    val port: Int get() = socket.localPort

    /** Responde perguntas até o [close]. Pacote que não é pergunta deste serviço é ignorado. */
    fun run() {
        val buffer = ByteArray(2_048)
        val reply = ClassroomProtocol.json
            .encodeToString(DiscoveryResponse.serializer(), DiscoveryResponse(teacherName = teacherName, tcpPort = tcpPort))
            .toByteArray()
        while (!socket.isClosed) {
            val packet = DatagramPacket(buffer, buffer.size)
            try {
                socket.receive(packet)
            } catch (_: SocketException) {
                return // fechado em close()
            }
            if (isRequest(String(packet.data, 0, packet.length, Charsets.UTF_8))) {
                runCatching { socket.send(DatagramPacket(reply, reply.size, packet.socketAddress)) }
            }
        }
    }

    private fun isRequest(text: String): Boolean = runCatching {
        ClassroomProtocol.json.decodeFromString(DiscoveryRequest.serializer(), text).service == ClassroomProtocol.SERVICE
    }.getOrDefault(false)

    override fun close() = socket.close()
}
