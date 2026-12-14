package dev.playground.designsystem.components

import androidx.compose.runtime.Immutable

/** Pedido para o editor rolar e posicionar o cursor. [id] distingue pedidos repetidos. */
@Immutable
data class EditorNavigation(val path: String, val line: Int, val id: Long)

