package dev.playground.updater.source

import dev.playground.updater.ManifestFile
import dev.playground.updater.Sha256
import dev.playground.updater.UpdateManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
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
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() != 200) throw IOException("Manifesto indisponível (HTTP ${response.statusCode()})")
        UpdateManifest.decode(response.body())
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
        response.body().use { input ->
            Files.newOutputStream(partial).use { output ->
                val buffer = ByteArray(256 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    total += read
                    if (expected.size > 0) onProgress((total.toFloat() / expected.size).coerceAtMost(1f))
                }
            }
        }
        val actualSize = Files.size(partial)
        val actualHash = Sha256.of(partial)
        if (actualSize != expected.size || !actualHash.equals(expected.sha256, ignoreCase = true)) {
            Files.deleteIfExists(partial)
            throw IOException("Instalador corrompido ou alterado (hash não confere)")
        }
        Files.move(partial, destination, StandardCopyOption.REPLACE_EXISTING)
    }
}
