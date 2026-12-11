package dev.playground.classroom.discovery

import dev.playground.classroom.protocol.ClassroomProtocol
import dev.playground.classroom.protocol.DiscoveryRequest
import dev.playground.classroom.protocol.DiscoveryResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException

/**
 * O aluno manda uma pergunta em broadcast e o professor responde direto.
 * Só a máquina do professor recebe conexões, então os computadores dos alunos
 * não precisam de regra de firewall (respostas a broadcast são liberadas).
 */
class UdpTeacherDiscovery(
    private val port: Int = ClassroomProtocol.DISCOVERY_PORT,
    private val waitMillis: Int = 1_500,
    private val extraTargets: List<InetAddress> = listOf(InetAddress.getLoopbackAddress()),
) : TeacherDiscovery {

    override suspend fun discover(): List<TeacherEndpoint> = withContext(Dispatchers.IO) {
        DatagramSocket().use { socket ->
            socket.broadcast = true
            val payload = ClassroomProtocol.json.encodeToString(DiscoveryRequest.serializer(), DiscoveryRequest()).toByteArray()
            (broadcastAddresses() + extraTargets).distinct().forEach { target ->
                runCatching { socket.send(DatagramPacket(payload, payload.size, target, port)) }
            }
            collectResponses(socket)
        }
    }

    private fun collectResponses(socket: DatagramSocket): List<TeacherEndpoint> {
        val found = linkedMapOf<String, TeacherEndpoint>()
        val deadline = System.currentTimeMillis() + waitMillis
        val buffer = ByteArray(2_048)
        while (true) {
            val remaining = deadline - System.currentTimeMillis()
            if (remaining <= 0) break
            socket.soTimeout = remaining.toInt()
            val packet = DatagramPacket(buffer, buffer.size)
            try {
                socket.receive(packet)
            } catch (_: SocketTimeoutException) {
                break
            }
            val response = parse(String(packet.data, 0, packet.length, Charsets.UTF_8)) ?: continue
            val endpoint = TeacherEndpoint(packet.address.hostAddress, response.tcpPort, response.teacherName)
            found.putIfAbsent("${endpoint.teacherName}:${endpoint.port}", endpoint)
        }
        return found.values.toList()
    }

    private fun parse(text: String): DiscoveryResponse? = runCatching {
        ClassroomProtocol.json.decodeFromString(DiscoveryResponse.serializer(), text)
    }.getOrNull()?.takeIf { it.service == ClassroomProtocol.SERVICE && it.protocolVersion == ClassroomProtocol.VERSION }

    private fun broadcastAddresses(): List<InetAddress> {
        val perInterface = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.interfaceAddresses }
                .mapNotNull { it.broadcast }
        }.getOrDefault(emptyList())
        return perInterface + InetAddress.getByName("255.255.255.255")
    }
}
