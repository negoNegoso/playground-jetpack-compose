package dev.playground.teacher.network

import java.net.Inet4Address
import java.net.NetworkInterface

/** Endereços IPv4 desta máquina na rede local, para o aluno digitar quando a busca automática não achar. */
object LocalAddresses {
    /** Endereços das placas ativas (sem loopback nem virtuais); lista vazia se o sistema não informar. */
    fun current(): List<String> = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .filter { !it.isLoopbackAddress && !it.isLinkLocalAddress }
            // Endereços de rede local (192.168.x, 10.x, 172.16-31.x) primeiro.
            .sortedByDescending { it.isSiteLocalAddress }
            .map { it.hostAddress }
            .distinct()
    }.getOrDefault(emptyList())
}
