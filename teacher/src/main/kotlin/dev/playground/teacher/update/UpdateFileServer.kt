package dev.playground.teacher.update

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import dev.playground.updater.UpdateManifest
import java.io.Closeable
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.Executors

/**
 * Servidor HTTP da aula: entrega o atualizacao.json e os instaladores da
 * [library] para os playgrounds dos alunos. Só serve arquivos do manifesto.
 */
class UpdateFileServer(private val library: StudentUpdateLibrary, port: Int = DEFAULT_PORT) : Closeable {
    private val server = HttpServer.create(InetSocketAddress(port), 0).apply {
        executor = Executors.newFixedThreadPool(8) { Thread(it, "atualizacao-http").apply { isDaemon = true } }
        createContext("/atualizacao/") { exchange -> runCatching { handle(exchange) }; exchange.close() }
        start()
    }

    /** Porta HTTP em uso, anunciada aos alunos. */
    val port: Int get() = server.address.port

    private fun handle(exchange: HttpExchange) {
        val name = exchange.requestURI.path.removePrefix("/atualizacao/")
        if (name == UpdateManifest.FILE_NAME) {
            val body = library.manifest()?.encode()?.toByteArray() ?: return exchange.sendResponseHeaders(404, -1)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
            return
        }
        val file = library.file(name) ?: return exchange.sendResponseHeaders(404, -1)
        exchange.sendResponseHeaders(200, Files.size(file))
        exchange.responseBody.use { out -> Files.newInputStream(file).use { it.copyTo(out, 256 * 1024) } }
    }

    override fun close() = server.stop(0)

    companion object {
        const val DEFAULT_PORT = 47812
    }
}
