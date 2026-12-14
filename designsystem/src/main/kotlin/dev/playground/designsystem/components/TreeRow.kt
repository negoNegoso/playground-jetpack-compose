package dev.playground.designsystem.components

/** Linha da árvore de arquivos já "achatada" para exibir numa lista. */
data class TreeRow(
    val path: String,
    val name: String,
    val depth: Int,
    val isFolder: Boolean,
    val isExpanded: Boolean = false,
)
