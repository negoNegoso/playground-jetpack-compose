package dev.playground.updater

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Publicado pelo CI junto com os instaladores (atualizacao.json): versão e
 * SHA-256 de cada arquivo. O app só instala um arquivo cujo hash confere.
 */
@Serializable
data class UpdateManifest(val version: String, val files: Map<String, ManifestFile>) {
    /** [version] interpretada; nula se o texto não for uma versão válida. */
    val appVersion: AppVersion? get() = AppVersion.parse(version)

    /** Nome e dados do instalador de [app] para [platform], se a release tiver um. */
    fun fileFor(app: AppId, platform: Platform): Pair<String, ManifestFile>? =
        platform.installerName(app).let { name -> files[name]?.let { name to it } }

    /** JSON formatado, como publicado na release. */
    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        const val FILE_NAME = "atualizacao.json"
        private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

        /** Lê o manifesto ignorando campos desconhecidos (versões futuras). */
        fun decode(text: String): UpdateManifest = json.decodeFromString(serializer(), text)
    }
}

/**
 * Um instalador da release: hash e tamanho em bytes, conferidos antes de instalar.
 *
 * @property signature assinatura Ed25519 da entrada (ver [dev.playground.updater.signing.UpdateSignature]);
 *   sem ela, o app não instala o arquivo.
 */
@Serializable
data class ManifestFile(val sha256: String, val size: Long, val signature: String? = null)
