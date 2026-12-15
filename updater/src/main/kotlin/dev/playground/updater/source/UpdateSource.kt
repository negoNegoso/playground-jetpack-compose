package dev.playground.updater.source

import dev.playground.updater.UpdateManifest
import java.net.URI

/**
 * De onde vem uma atualização. Internet (releases do GitHub) e rede da aula
 * (app do professor) falam HTTP do mesmo jeito: [baseUrl]/atualizacao.json e
 * [baseUrl]/<arquivo>.
 */
data class UpdateSource(val label: String, val baseUrl: String) {
    /** Endereço do `atualizacao.json` desta fonte. */
    val manifestUri: URI get() = fileUri(UpdateManifest.FILE_NAME)

    /** Endereço do arquivo [name] (um instalador) desta fonte. */
    fun fileUri(name: String): URI = URI.create("${baseUrl.trimEnd('/')}/$name")

    companion object {
        /** Releases deste repositório; "latest" ignora as pre-releases de PR. */
        const val GITHUB_LATEST = "https://github.com/negoNegoso/playground-jetpack-compose/releases/latest/download"

        /** Releases do GitHub (ou outro [baseUrl], nos testes). */
        fun internet(baseUrl: String = GITHUB_LATEST) = UpdateSource("internet", baseUrl)

        /** Servidor de atualização do app do professor. */
        fun teacher(host: String, port: Int) = UpdateSource("professor", "http://$host:$port/atualizacao")
    }
}
