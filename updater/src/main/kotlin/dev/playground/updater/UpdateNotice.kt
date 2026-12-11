package dev.playground.updater

/** Texto do aviso de atualização, igual nos dois apps. Null: nada a mostrar. */
data class UpdateNotice(val text: String, val actionLabel: String? = null, val details: String? = null) {
    companion object {
        fun from(state: UpdateState): UpdateNotice? = when (state) {
            UpdateState.Idle -> null
            is UpdateState.Downloading ->
                UpdateNotice("Baixando versão ${state.version} (${(state.progress * 100).toInt()}%)")
            is UpdateState.Ready -> UpdateNotice("Versão ${state.version} pronta", actionLabel = "Atualizar e reiniciar")
            is UpdateState.Manual -> UpdateNotice("Versão ${state.version} disponível", details = state.instructions)
        }
    }
}
