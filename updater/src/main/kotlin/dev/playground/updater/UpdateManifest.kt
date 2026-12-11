package dev.playground.updater

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Publicado pelo CI junto com os instaladores (atualizacao.json): versão e
 * SHA-256 de cada arquivo. O app só instala um arquivo cujo hash confere.
 */
@Serializable
data class UpdateManifest(val version: String, val files: Map<String, ManifestFile>) {
    val appVersion: AppVersion? get() = AppVersion.parse(version)

    fun fileFor(app: AppId, platform: Platform): Pair<String, ManifestFile>? =
        platform.installerName(app).let { name -> files[name]?.let { name to it } }

    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        const val FILE_NAME = "atualizacao.json"
        private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

        fun decode(text: String): UpdateManifest = json.decodeFromString(serializer(), text)
    }
}

@Serializable
data class ManifestFile(val sha256: String, val size: Long)
