package dev.playground.updater.source

import dev.playground.updater.ManifestFile
import dev.playground.updater.Sha256
import dev.playground.updater.UpdateManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.Duration

/** Baixa manifesto e instaladores por HTTP, conferindo tamanho e SHA-256. */
class UpdateDownloader(
    private val client: HttpClient = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(5))
        .build(),
) {
    /** Baixa e lê o `atualizacao.json` de [source]. Lança [IOException] se não vier HTTP 200. */
    suspend fun manifest(source: UpdateSource): UpdateManifest = withContext(Dispatchers.IO) {
        val request = HttpRequest.newBuilder(source.manifestUri).timeout(Duration.ofSeconds(10)).GET().build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofInputStream())
        response.body().use { body ->
            if (response.statusCode() != 200) throw IOException("Manifesto indisponível (HTTP ${response.statusCode()})")
            // O manifesto tem poucos KB: um servidor da rede mandando sem parar não esgota a memória do app.
            val bytes = body.readNBytes(MAX_MANIFEST_BYTES + 1)
            if (bytes.size > MAX_MANIFEST_BYTES) throw IOException("Manifesto grande demais")
            UpdateManifest.decode(bytes.decodeToString())
        }
    }

    /** Baixa [name] para [destination]. Arquivo com hash errado é apagado e vira erro. */
    suspend fun download(
        source: UpdateSource,
        name: String,
        expected: ManifestFile,
        destination: Path,
        onProgress: (Float) -> Unit = {},
    ): Path = withContext(Dispatchers.IO) {
        Files.createDirectories(destination.parent)
        val partial = destination.resolveSibling("${destination.fileName}.parcial")
        val request = HttpRequest.newBuilder(source.fileUri(name)).GET().build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofInputStream())
        if (response.statusCode() != 200) throw IOException("Instalador indisponível (HTTP ${response.statusCode()})")
        try {
            response.body().use { input ->
                Files.newOutputStream(partial).use { output -> copyLimited(input, output, expected.size, onProgress) }
            }
            val actualSize = Files.size(partial)
            val actualHash = Sha256.of(partial)
            if (actualSize != expected.size || !actualHash.equals(expected.sha256, ignoreCase = true)) {
                throw IOException("Instalador corrompido ou alterado (hash não confere)")
            }
        } catch (error: Exception) {
            Files.deleteIfExists(partial)
            throw error
        }
        Files.move(partial, destination, StandardCopyOption.REPLACE_EXISTING)
    }

    /** Copia no máximo [limit] bytes: servidor mandando mais do que o manifesto diz para antes de encher o disco. */
    private fun copyLimited(input: InputStream, output: OutputStream, limit: Long, onProgress: (Float) -> Unit) {
        val buffer = ByteArray(256 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > limit) throw IOException("Instalador maior que o informado no manifesto")
            output.write(buffer, 0, read)
            if (limit > 0) onProgress((total.toFloat() / limit).coerceAtMost(1f))
        }
    }

    private companion object {
        const val MAX_MANIFEST_BYTES = 256 * 1024
    }
}
