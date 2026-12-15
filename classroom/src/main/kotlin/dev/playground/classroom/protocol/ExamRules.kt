package dev.playground.classroom.protocol

import java.security.MessageDigest

/** Relógio da prova: o professor manda o fim; o aluno calcula o que falta a partir do que recebeu. */
object ExamClock {
    /** Milissegundos que faltam, ou null quando a prova não tem horário. Nunca negativo. */
    fun remainingMillis(endsAtMillis: Long?, serverNowMillis: Long, localElapsedMillis: Long): Long? {
        endsAtMillis ?: return null
        val now = serverNowMillis + localElapsedMillis
        return (endsAtMillis - now).coerceAtLeast(0L)
    }
}

/** Código curto do comprovante, tirado do conteúdo: o mesmo código aparece no aluno e no professor. */
object ReceiptCode {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // sem I, O, 0 e 1
    private const val LENGTH = 6

    /** Código de 6 caracteres; não depende da ordem dos arquivos. */
    fun of(files: Map<String, String>): String {
        val digest = MessageDigest.getInstance("SHA-256")
        files.toSortedMap().forEach { (name, content) ->
            digest.update(name.toByteArray(Charsets.UTF_8))
            digest.update(0)
            digest.update(content.toByteArray(Charsets.UTF_8))
            digest.update(0)
        }
        val bytes = digest.digest()
        return buildString {
            for (i in 0 until LENGTH) append(ALPHABET[(bytes[i].toInt() and 0xFF) % ALPHABET.length])
        }
    }
}

/** Nome de pasta para um computador, sem apagar a entrega anterior de outra máquina com o mesmo nome. */
object FolderNames {
    /** [computer], ou `computer-2`, `-3`... se já existir (sem diferenciar maiúsculas). */
    fun uniqueFolder(existing: Set<String>, computer: String): String {
        val taken = existing.map { it.lowercase() }.toSet()
        if (computer.lowercase() !in taken) return computer
        var n = 2
        while ("$computer-$n".lowercase() in taken) n++
        return "$computer-$n"
    }
}
