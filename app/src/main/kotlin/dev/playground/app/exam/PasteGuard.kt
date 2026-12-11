package dev.playground.app.exam

import java.security.MessageDigest

/**
 * Regra do modo prova: só é permitido colar texto que foi copiado (ou recortado)
 * dentro do próprio playground. Guarda apenas o hash do que foi copiado.
 */
class PasteGuard(private val examMode: ExamModeController = AlwaysOnExamMode) {

    private val internalCopies = mutableSetOf<String>()

    fun recordInternalCopy(text: String) {
        internalCopies += fingerprint(text)
    }

    fun allowsPaste(text: String): Boolean = !examMode.isEnabled() || fingerprint(text) in internalCopies

    /** Quebras de linha mudam entre sistemas e ao passar pelo clipboard; normalizamos antes do hash. */
    private fun fingerprint(text: String): String {
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
