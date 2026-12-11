package dev.playground.app.exam

import kotlinx.coroutines.flow.StateFlow

/**
 * Liga/desliga o modo prova. A política (senha, sempre ligado, por instalador)
 * fica atrás desta interface (padrão Strategy); o resto do app não muda.
 */
interface ExamModeController {
    val isEnabled: StateFlow<Boolean>

    /** Se desligar exige senha do professor (a UI pede a senha só nesse caso). */
    val requiresPasswordToDisable: Boolean

    fun enable()

    /** Retorna true se desligou. */
    fun disable(password: String): Boolean
}
