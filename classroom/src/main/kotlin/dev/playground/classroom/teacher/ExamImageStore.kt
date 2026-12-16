package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.ExamImageRules
import dev.playground.classroom.protocol.ImageCheck
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

/**
 * Imagens dos enunciados das provas cadastradas, uma por arquivo em [dir]. O id de cada imagem é
 * `UUID.extensão` e é o nome do arquivo; ids com barra, `..` ou vazios são tratados como inexistentes.
 */
class ExamImageStore(private val dir: Path) {
    /**
     * Guarda [bytes] depois de conferi-los com [ExamImageRules]; devolve o id novo.
     * Imagem recusada vira falha com a mensagem das regras.
     */
    fun put(bytes: ByteArray): Result<String> = runCatching {
        when (val check = ExamImageRules.check(bytes)) {
            is ImageCheck.Refused -> error(check.message)
            is ImageCheck.Ok -> {
                val id = "${UUID.randomUUID()}.${check.format.extension}"
                Files.createDirectories(dir)
                Files.write(dir.resolve(id), bytes)
                id
            }
        }
    }

    /** Bytes da imagem [imageId], ou nulo se o id for inseguro, a imagem não existir ou não puder ser lida. */
    fun read(imageId: String): ByteArray? {
        val path = pathOf(imageId) ?: return null
        return runCatching { Files.readAllBytes(path) }.getOrNull()
    }

    /** Copia a imagem [imageId] para um id novo e devolve esse id. */
    fun copy(imageId: String): Result<String> = runCatching {
        val bytes = read(imageId) ?: error("Imagem não encontrada.")
        put(bytes).getOrThrow()
    }

    /** Apaga a imagem [imageId]; id inseguro ou inexistente não faz nada. */
    fun remove(imageId: String) {
        val path = pathOf(imageId) ?: return
        runCatching { Files.deleteIfExists(path) }
    }

    private fun pathOf(imageId: String): Path? {
        val unsafe = imageId.isEmpty() || "/" in imageId || "\\" in imageId || ".." in imageId
        return if (unsafe) null else dir.resolve(imageId)
    }
}
