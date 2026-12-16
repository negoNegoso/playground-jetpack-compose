package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.ClassroomProtocol
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * Uma lista guardada em um arquivo JSON, usada pelos cadastros do professor (semestres, provas).
 *
 * - Grava em um arquivo temporário e troca de uma vez: uma queda no meio não deixa o arquivo pela metade.
 * Também usada pelo app do aluno (pastas de cada prova).
 *
 * - Arquivo corrompido não some: é guardado como `<nome>.corrompido` e a leitura volta vazia,
 *   para o app abrir normalmente sem apagar os dados do professor.
 */
open class JsonListFile<T>(private val file: Path, itemSerializer: KSerializer<T>) {
    private val serializer = ListSerializer(itemSerializer)

    /** Lista guardada; vazia se o arquivo não existe ou está corrompido (nunca lança). */
    open fun read(): List<T> {
        if (!Files.exists(file)) return emptyList()
        return runCatching { ClassroomProtocol.json.decodeFromString(serializer, Files.readString(file)) }
            .getOrElse {
                runCatching { Files.move(file, backupPath(), StandardCopyOption.REPLACE_EXISTING) }
                emptyList()
            }
    }

    /** Grava [items] de uma vez. Lança se o disco recusar: quem chama decide o que fazer. */
    fun write(items: List<T>) {
        Files.createDirectories(file.toAbsolutePath().parent)
        val temp = file.resolveSibling("${file.fileName}.tmp")
        Files.writeString(temp, ClassroomProtocol.json.encodeToString(serializer, items))
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    private fun backupPath(): Path = file.resolveSibling("${file.fileName}.corrompido")
}
