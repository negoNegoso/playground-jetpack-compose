package dev.playground.app.exam

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.writeText

/**
 * Qualquer um liga o modo prova; desligar exige a senha do professor. O estado
 * fica gravado em [stateFile] (fora da pasta de trabalho), então fechar e abrir
 * o app não desliga a prova.
 *
 * [passwordHash] vem do build (-PteacherPassword). Sem ele (build de
 * desenvolvimento), desligar não pede senha.
 */
class PasswordExamMode(
    private val stateFile: Path,
    private val passwordHash: String?,
) : ExamModeController {

    private val _isEnabled = MutableStateFlow(stateFile.exists())
    override val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    override val requiresPasswordToDisable: Boolean get() = passwordHash != null

    override fun enable() {
        stateFile.parent?.createDirectories()
        stateFile.writeText("on")
        _isEnabled.value = true
    }

    override fun disable(password: String): Boolean {
        if (passwordHash != null && hash(password) != passwordHash) return false
        stateFile.deleteIfExists()
        _isEnabled.value = false
        return true
    }

    companion object {
        private const val SALT = "compose-playground:prova:"
        private const val RESOURCE = "/exam.properties"
        private const val HASH_KEY = "teacherPasswordHash"

        /** Mesmo algoritmo usado pelo Gradle ao gerar o recurso. */
        fun hash(password: String): String =
            MessageDigest.getInstance("SHA-256").digest((SALT + password).toByteArray())
                .joinToString("") { "%02x".format(it) }

        /** Lê o hash da senha embutido no app pelo build, se houver. */
        fun bundledPasswordHash(): String? =
            PasswordExamMode::class.java.getResourceAsStream(RESOURCE)?.use { stream ->
                java.util.Properties().apply { load(stream) }.getProperty(HASH_KEY)?.takeIf { it.isNotBlank() }
            }
    }
}
