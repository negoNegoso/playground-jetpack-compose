package dev.playground.designsystem.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

/** Um card da grade: textos prontos para a tela, sem lógica na UI. */
@Immutable
data class StudentCardUiState(
    val id: String,
    val title: String,
    val subtitle: String,
    val statusText: String,
    val statusTone: PillTone,
    val presenceText: String,
    val isOnline: Boolean,
    /** Playground mais antigo que a versão que o professor tem para distribuir. */
    val isOutdated: Boolean = false,
    val isHandRaised: Boolean = false,
    /** Foto do preview do aluno (código ao vivo); null sem foto ou com o aviso desligado. */
    val thumbnail: ImageBitmap? = null,
    /** Legenda da foto: "Acompanhamento desligado", "Último preview que funcionou"... */
    val liveText: String? = null,
)
