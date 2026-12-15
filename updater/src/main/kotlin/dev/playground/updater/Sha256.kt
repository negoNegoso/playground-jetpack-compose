package dev.playground.updater

import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/** Hash SHA-256 em hexadecimal minúsculo, como no `atualizacao.json`. */
object Sha256 {
    /** Hash do arquivo em [path], lido em blocos (instaladores têm centenas de MB). */
    fun of(path: Path): String = Files.newInputStream(path).use(::of)

    /** Hash de todo o conteúdo de [input], sem fechar o stream. */
    fun of(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
