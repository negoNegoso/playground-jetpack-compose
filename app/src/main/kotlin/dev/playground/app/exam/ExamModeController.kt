package dev.playground.app.exam

/**
 * Diz se o modo prova está ativo. A política fica atrás desta interface
 * (padrão Strategy): hoje é sempre ligado, mas dá para trocar sem mexer no resto.
 */
fun interface ExamModeController {
    /** Se a cola de fora do app está bloqueada agora. */
    fun isEnabled(): Boolean
}

/** Política escolhida: o playground nunca aceita colar conteúdo de fora. */
object AlwaysOnExamMode : ExamModeController {
    override fun isEnabled() = true
}
